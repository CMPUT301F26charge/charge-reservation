// Lets owners message reservation holders and displays received messages.
package com.charge.reservation.message

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.charge.reservation.repository.CampsiteRepository
import com.charge.reservation.ui.CampsiteDetailSection
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Identifies a reservation that can still receive a message.
 * @property id the reservation ID sent to the message endpoint.
 * @property dates the stay date range displayed beside the recipient.
 * @property guestName the name saved on the reservation, or a fallback for older bookings.
 */
private data class ReservationRecipient(
    val id: String,
    val dates: String,
    val guestName: String
)

/**
 * Lets the owner select an active reservation and send its holder a message.
 * The form reports loading and send errors and keeps the draft after a failed send.
 * @param campsiteId identifies the campsite whose reservations can be selected.
 */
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

                        val guestName = (doc.get("entrantDisplayName") as? String)?.trim()
                            ?.takeIf { it.isNotEmpty() } ?: "Name unavailable"
                        ReservationRecipient(
                            id = doc.id,
                            dates = "${doc.get("checkInDate")} to ${doc.get("checkOutDate")}",
                            guestName = guestName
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

    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Message a reservation holder", style = typography.titleLarge, color = colors.onSurface)

        if (feedback.isNotBlank()) {
            Text(feedback, color = colors.onSurfaceVariant)
        }

        when {
            loading -> CircularProgressIndicator()
            recipients.isEmpty() -> Text("No active reservations.", color = colors.onSurfaceVariant)
            else -> Text("Select a reservation", style = typography.titleMedium)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(recipients, key = { it.id }) { recipient ->
                CampsiteDetailSection(
                    title = recipient.dates,
                    modifier = Modifier.clickable(enabled = !sending, onClickLabel = "Select reservation") {
                        selected = recipient
                        content = ""
                    }
                ) {
                    Text("Reservation holder: ${recipient.guestName}")
                }
            }
        }

        selected?.let { recipient ->
            CampsiteDetailSection("Write message") {
                Text("Recipient: ${recipient.guestName}")

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Message") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !sending,
                    minLines = 2,
                    maxLines = 4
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
                    Text(if (sending) "Sending..." else "Send message")
                }
            }
        }
    }
}

/**
 * The message fields used in the personal inbox and the admin log.
 * @property id the message document ID, used to identify the row.
 * @property campsiteId the listing that sent the message.
 * @property senderId the sender reference displayed in the admin log.
 * @property recipientId the recipient reference displayed in the admin log.
 * @property content the message body.
 * @property sentAt the printable timestamp, or empty for a pending message.
 */
private data class ReservationMessage(
    val id: String,
    val campsiteId: String?,
    val senderId: String?,
    val recipientId: String?,
    val senderName: String?,
    val recipientName: String?,
    val content: String,
    val sentAt: String
)

/**
 * Displays reservation messages newest first, or message logs for an administrator.
 * The personal inbox identifies the sender by campsite name when available.
 * @param userId identifies the recipient when displaying a personal inbox.
 * @param admin whether to display the administrator's message logs.
 */
@Composable
fun ReservationMessagesScreen(userId: String, admin: Boolean = false) {
    val db = remember { FirebaseFirestore.getInstance() }
    val campsiteRepository = remember { CampsiteRepository() }
    var campsiteNames by remember(userId, admin) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    var messages by remember(userId, admin) {
        mutableStateOf<List<ReservationMessage>>(emptyList())
    }
    var errorText by remember(userId, admin) { mutableStateOf("") }
    var loading by remember(userId, admin) { mutableStateOf(true) }

    DisposableEffect(userId, admin) {
        val campsiteListener = if (admin) null else campsiteRepository.listenToActiveCampsites(
            onSuccess = { campsites -> campsiteNames = campsites.associate { it.id to it.name } },
            onFailure = { campsiteNames = emptyMap() }
        )

        val collection = db.collection("messages")
        val query = if (admin) collection
            else collection.whereEqualTo("recipientId", userId)

        val listener = query.addSnapshotListener { snapshot, error ->
            loading = false
            if (error != null) {
                errorText = error.localizedMessage ?: "Unable to load messages."
            } else {
                errorText = ""
                messages = snapshot?.documents.orEmpty()
                    .sortedByDescending { it.getTimestamp("createdAt") }
                    .map { document ->
                        ReservationMessage(
                            id = document.id,
                            campsiteId = document.getString("campsiteId"),
                            senderId = document.getString("senderId"),
                            recipientId = document.getString("recipientId"),
                            senderName = document.getString("senderName"),
                            recipientName = document.getString("recipientName"),
                            content = document.getString("content").orEmpty(),
                            sentAt = document.getTimestamp("createdAt")?.toDate()?.toString().orEmpty()
                        )
                    }
            }
        }

        onDispose {
            listener.remove()
            campsiteListener?.remove()
        }
    }

    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            if (admin) "Message logs" else "Messages",
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface
        )

        if (errorText.isNotBlank()) Text(errorText, color = colors.error)

        if (loading) {
            CircularProgressIndicator()
        } else if (messages.isEmpty()) {
            Text("No messages.", color = colors.onSurfaceVariant)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(messages, key = { it.id }) { message ->
                val sender = if (admin) {
                    message.senderName?.takeIf { it.isNotBlank() }
                        ?: message.senderId
                        ?: "Unknown sender"
                } else {
                    message.senderName?.takeIf { it.isNotBlank() }
                        ?: message.campsiteId?.let { campsiteNames[it] }?.trim()
                            ?.takeIf { it.isNotEmpty() }
                        ?: "Campsite owner"
                }

                CampsiteDetailSection("From: $sender") {
                    if (admin) {
                        Text(
                            "To: ${message.recipientName?.takeIf { it.isNotBlank() }
                                ?: message.recipientId
                                ?: "Unknown recipient"}"
                        )
                    }
                    Text(message.content, color = colors.onSurface)
                    if (message.sentAt.isNotEmpty()) {
                        Text(message.sentAt, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
