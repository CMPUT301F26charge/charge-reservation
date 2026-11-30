package com.charge.reservation.message

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private data class ReservationRecipient(
    val id: String,
    val entrantId: String,
    val dates: String
)

@Composable
fun ReservationMessagingScreen(campsiteId: String) {
    val db = remember { FirebaseFirestore.getInstance() }
    var recipients by remember { mutableStateOf<List<ReservationRecipient>>(emptyList()) }
    var selected by remember { mutableStateOf<ReservationRecipient?>(null) }
    var content by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }

    DisposableEffect(campsiteId) {
        var generation = 0
        var disposed = false

        val listener = db.collection("reservations")
            .whereEqualTo("campsiteId", campsiteId)
            .whereEqualTo("status", "CONFIRMED")
            .addSnapshotListener { snapshot, error ->
                val currentGeneration = ++generation

                if (error != null) {
                    loading = false
                    recipients = emptyList()
                    selected = null
                    feedback = error.localizedMessage ?: "Unable to load reservations."
                    return@addSnapshotListener
                }

                val documents = snapshot?.documents.orEmpty()
                val lotteryIds = documents.mapNotNull {
                    it.getString("lotteryId")?.takeIf { id -> id.isNotBlank() }
                }.distinct()

                val zones = mutableMapOf<String, ZoneId>()
                var remaining = lotteryIds.size

                fun publishRecipients() {
                    if (disposed || currentGeneration != generation) return

                    recipients = documents.mapNotNull { doc ->
                        val checkout = runCatching {
                            LocalDate.parse(doc.getString("checkOutDate"))
                        }.getOrNull()

                        val entrant = doc.getString("entrantId").orEmpty()
                        val zone = zones[doc.getString("lotteryId")]
                            ?: ZoneOffset.UTC

                        if (checkout == null ||
                            !checkout.isAfter(LocalDate.now(zone)) ||
                            entrant.isBlank()
                        ) return@mapNotNull null

                        ReservationRecipient(
                            doc.id,
                            entrant,
                            "${doc.get("checkInDate")} to ${doc.get("checkOutDate")}"
                        )
                    }

                    if (recipients.none { it.id == selected?.id }) {
                        selected = null
                    }

                    loading = false
                }

                if (lotteryIds.isEmpty()) {
                    publishRecipients()
                } else {
                    lotteryIds.forEach { id ->
                        db.collection("lotteries").document(id).get()
                            .addOnCompleteListener { task ->
                                if (disposed || currentGeneration != generation) {
                                    return@addOnCompleteListener
                                }

                                if (!task.isSuccessful) {
                                    generation++
                                    recipients = emptyList()
                                    selected = null
                                    loading = false
                                    feedback = "Unable to verify reservation time zones."
                                    return@addOnCompleteListener
                                }

                                zones[id] = runCatching {
                                    ZoneId.of(task.result.getString("timeZone"))
                                }.getOrDefault(ZoneOffset.UTC)

                                remaining--

                                if (remaining == 0) {
                                    publishRecipients()
                                }
                            }
                    }
                }
            }

        onDispose {
            disposed = true
            listener.remove()
        }
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Message a reservation holder",
            style = MaterialTheme.typography.headlineSmall)

        Text(feedback)

        if (loading) {
            CircularProgressIndicator()
        } else if (recipients.isEmpty()) {
            Text("No active reservations.")
        }

        LazyColumn(Modifier.weight(1f)) {
            items(recipients, key = { it.id }) { recipient ->
                OutlinedButton(
                    enabled = !sending,
                    onClick = {
                        selected = recipient
                        content = ""
                    }
                ) {
                    Text("${recipient.entrantId}\n${recipient.dates}")
                }
            }
        }

        selected?.let { recipient ->
            Text("Recipient: ${recipient.entrantId}")

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Message") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !sending
            )

            Button(
                enabled = content.isNotBlank() && !sending,
                onClick = {
                    sending = true
                    FirebaseFunctions.getInstance()
                        .getHttpsCallable("sendReservationMessage")
                        .call(mapOf(
                            "reservationId" to recipient.id,
                            "content" to content.trim()
                        ))
                        .addOnSuccessListener {
                            sending = false
                            content = ""
                            selected = null
                            feedback = "Message sent."
                        }
                        .addOnFailureListener {
                            sending = false
                            feedback = it.localizedMessage ?: "Message failed."
                        }
                }
            ) {
                Text("Send message")
            }
        }
    }
}

@Composable
fun ReservationMessagesScreen(userId: String, admin: Boolean = false) {
    val db = remember { FirebaseFirestore.getInstance() }
    var messages by remember { mutableStateOf<List<String>>(emptyList()) }
    var errorText by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }

    DisposableEffect(userId, admin) {
        val collection = db.collection("messages")
        val query = if (admin) collection
            else collection.whereEqualTo("recipientId", userId)

        val listener = query.addSnapshotListener { snapshot, error ->
            loading = false
            if (error != null) {
                errorText = error.localizedMessage ?: "Unable to load messages."
            } else {
                messages = snapshot?.documents
                    ?.sortedByDescending { it.getTimestamp("createdAt") }
                    ?.map {
                        "From: ${it.getString("senderId")}\n" +
                        "To: ${it.getString("recipientId")}\n" +
                        "${it.getString("content")}\n" +
                        "${it.getTimestamp("createdAt")?.toDate() ?: ""}"
                    } ?: emptyList()
            }
        }

        onDispose { listener.remove() }
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            if (admin) "Message logs" else "Messages",
            style = MaterialTheme.typography.headlineSmall
        )

        if (errorText.isNotBlank()) Text(errorText)

        if (loading) {
            CircularProgressIndicator()
        } else if (messages.isEmpty()) {
            Text("No messages.")
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages) { message ->
                Card(Modifier.fillMaxWidth()) {
                    Text(message, Modifier.padding(16.dp))
                }
            }
        }
    }
}
