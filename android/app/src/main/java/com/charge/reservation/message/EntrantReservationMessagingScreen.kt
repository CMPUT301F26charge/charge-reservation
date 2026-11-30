// Lets an entrant send a message to the owner of one of their reservations.
package com.charge.reservation.message

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.functions.FirebaseFunctions

/**
 * Sends a message for a reservation. The callable function verifies ownership
 * of the reservation and resolves the intended campsite owner on the server.
 */
@Composable
fun EntrantReservationMessagingScreen(
    reservationId: String,
    onBackClick: () -> Unit
) {
    var message by rememberSaveable(reservationId) { mutableStateOf("") }
    var sending by rememberSaveable(reservationId) { mutableStateOf(false) }
    var feedback by rememberSaveable(reservationId) { mutableStateOf("") }
    var feedbackIsError by rememberSaveable(reservationId) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBackClick, enabled = !sending) {
            Text("Back")
        }

        Text("Message campsite owner", style = MaterialTheme.typography.titleLarge)
        Text(
            "Your reservation: $reservationId",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = message,
            onValueChange = {
                message = it.take(4000)
                feedback = ""
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Message") },
            minLines = 4,
            maxLines = 6,
            enabled = !sending
        )

        if (feedback.isNotBlank()) {
            Text(
                feedback,
                color = if (feedbackIsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        }

        Button(
            onClick = {
                sending = true
                feedback = ""
                FirebaseFunctions.getInstance()
                    .getHttpsCallable("sendEntrantReservationMessage")
                    .call(
                        mapOf(
                            "reservationId" to reservationId,
                            "content" to message.trim()
                        )
                    )
                    .addOnSuccessListener {
                        sending = false
                        message = ""
                        feedbackIsError = false
                        feedback = "Message sent to the campsite owner."
                    }
                    .addOnFailureListener { exception ->
                        sending = false
                        feedbackIsError = true
                        feedback = exception.localizedMessage
                            ?: "Could not send the message. Please try again."
                    }
            },
            enabled = message.isNotBlank() && !sending,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (sending) "Sending..." else "Send message")
        }
    }
}
