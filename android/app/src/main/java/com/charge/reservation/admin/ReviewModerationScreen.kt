package com.charge.reservation.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions

private data class ModerationEntry(
    val id: String,
    val campsiteId: String,
    val raterId: String,
    val author: String,
    val score: Long,
    val review: String
)

/** Allows administrators to inspect and moderate campsite feedback. */
@Composable
fun ReviewModerationScreen() {
    val db = remember { FirebaseFirestore.getInstance() }
    val functions = remember { FirebaseFunctions.getInstance() }

    var entries by remember {
        mutableStateOf<List<ModerationEntry>>(emptyList())
    }
    var campsiteNames by remember {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    var selected by remember {
        mutableStateOf<ModerationEntry?>(null)
    }
    var action by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }

    DisposableEffect(db) {
        val ratings = db.collection("ratings")
            .addSnapshotListener { snapshot, error ->
                loading = false
                if (error != null) {
                    message = error.localizedMessage ?: "Unable to load ratings."
                } else {
                    entries = snapshot?.documents?.mapNotNull { doc ->
                        val score = doc.getLong("score")
                            ?: return@mapNotNull null

                        ModerationEntry(
                            id = doc.id,
                            campsiteId = doc.getString("campsiteId").orEmpty(),
                            raterId = doc.getString("raterId").orEmpty(),
                            author = doc.getString("raterName")
                                ?: doc.getString("raterId").orEmpty(),
                            score = score,
                            review = doc.getString("text").orEmpty()
                        )
                    } ?: emptyList()
                }
            }

        val campsites = db.collection("campsites")
            .addSnapshotListener { snapshot, error ->
                if (error == null) {
                    campsiteNames = snapshot?.documents?.associate {
                        it.id to (it.getString("name")
                            ?: it.getString("title") ?: it.id)
                    } ?: emptyMap()
                }
            }

        onDispose {
            ratings.remove()
            campsites.remove()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Manage ratings and reviews",
            style = MaterialTheme.typography.headlineSmall
        )

        if (message.isNotBlank()) {
            Text(message)
        }

        if (loading) {
            CircularProgressIndicator()
        } else if (entries.isEmpty()) {
            Text("No ratings or reviews available.")
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(entries, key = { it.id }) { entry ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Campsite: " +
                                (campsiteNames[entry.campsiteId]
                                    ?: entry.campsiteId)
                        )
                        Text("Author: ${entry.author}")
                        Text("Entrant ID: ${entry.raterId}")
                        Text("Rating: ${entry.score}/5")
                        Text(entry.review.ifBlank { "No written review" })

                        OutlinedButton(
                            enabled = !busy,
                            onClick = {
                                action = "removeRating"
                                selected = entry
                            }
                        ) {
                            Text("Remove rating")
                        }

                        if (entry.review.isNotBlank()) {
                            OutlinedButton(
                                enabled = !busy,
                                onClick = {
                                    action = "removeReview"
                                    selected = entry
                                }
                            ) {
                                Text("Remove review")
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { entry ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("Confirm removal") },
            text = {
                Text(
                    if (action == "removeRating")
                        "Remove this rating and its associated review?"
                    else
                        "Remove the written review and preserve its rating?"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val requestedAction = action
                    selected = null
                    busy = true
                    message = ""

                    functions.getHttpsCallable("moderateReview")
                        .call(
                            mapOf(
                                "campsiteId" to entry.campsiteId,
                                "raterId" to entry.raterId,
                                "action" to requestedAction
                            )
                        )
                        .addOnSuccessListener {
                            busy = false
                            message = "Removal successful."
                        }
                        .addOnFailureListener {
                            busy = false
                            message = it.localizedMessage
                                ?: "Removal failed."
                        }
                }) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
