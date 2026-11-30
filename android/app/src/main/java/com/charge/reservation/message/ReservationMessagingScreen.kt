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
        val listener = db.collection("reservations")
            .whereEqualTo("campsiteId", campsiteId)
            .addSnapshotListener { snapshot, error ->
                loading = false
                if (error != null) {
                    feedback = error.localizedMessage ?: "Unable to load reservations."
                } else {
                    recipients = snapshot?.documents?.mapNotNull { doc ->
                        val checkout = runCatching {
                            LocalDate.parse(doc.getString("checkOutDate"))
                        }.getOrNull()

                        val entrant = doc.getString("entrantId").orEmpty()

                        if (doc.getString("status") != "CONFIRMED" ||
                            checkout == null ||
                            !checkout.isAfter(LocalDate.now()) ||
                            entrant.isBlank()
                        ) return@mapNotNull null

                        ReservationRecipient(
                            doc.id,
                            entrant,
                            "${doc.get("checkInDate")} to ${doc.get("checkOutDate")}"
                        )
                    } ?: emptyList()
                }
            }

        onDispose { listener.remove() }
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
