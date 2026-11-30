package com.charge.reservation.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Identifies an active campsite owner for administrative moderation.
 */
data class ModeratedOwner(
    val id: String,
    val name: String,
    val email: String
)

/**
 * Allows an administrator to select an owner and confirm
 * removal of their owner privileges.
 */
@Composable
fun OwnerPrivilegeScreen(
    onRemoveOwner: (
        String,
        () -> Unit,
        (Exception) -> Unit
    ) -> Unit
) {
    val db = remember { FirebaseFirestore.getInstance() }

    var owners by remember {
        mutableStateOf<List<ModeratedOwner>>(emptyList())
    }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf<String?>(null) }
    var selected by remember {
        mutableStateOf<ModeratedOwner?>(null)
    }
    var retry by remember { mutableIntStateOf(0) }

    DisposableEffect(retry) {
        loading = true
        error = null

        val listener = db.collection("users")
            .whereEqualTo("isOwner", true)
            .addSnapshotListener { snapshot, exception ->
                loading = false

                if (exception != null) {
                    error = exception.message
                        ?: "Unable to load owners."
                } else {
                    owners = snapshot?.documents.orEmpty()
                        .filter {
                            it.getBoolean("removed") != true
                        }
                        .map {
                            ModeratedOwner(
                                id = it.id,
                                name = it.getString("name").orEmpty(),
                                email = it.getString("email").orEmpty()
                            )
                        }
                        .sortedBy { it.name }
                }
            }

        onDispose { listener.remove() }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Manage owner privileges",
            style = MaterialTheme.typography.headlineSmall
        )

        Text("Select an owner to remove their owner privileges.")

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            Button(onClick = { retry++ }) {
                Text("Retry")
            }
        }

        success?.let { Text(it) }

        when {
            loading -> CircularProgressIndicator()

            owners.isEmpty() && error == null ->
                Text("No active campsite owners.")

            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(owners, key = { it.id }) { owner ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement =
                                Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                owner.name.ifBlank { owner.id },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(owner.email)
                            Text("Profile ID: ${owner.id}")

                            OutlinedButton(
                                enabled = !busy,
                                onClick = {
                                    error = null
                                    success = null
                                    selected = owner
                                }
                            ) {
                                Text("Remove owner privileges")
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { owner ->
        AlertDialog(
            onDismissRequest = {
                if (!busy) selected = null
            },
            title = {
                Text("Remove owner privileges?")
            },
            text = {
                Text(
                    "${owner.name} will lose owner access. " +
                    "Affected listings and lotteries will become " +
                    "unavailable, and future reservations will " +
                    "be cancelled. Their entrant account and " +
                    "historical records will be preserved."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        onRemoveOwner(
                            owner.id,
                            {
                                busy = false
                                selected = null
                                success = "Owner privileges removed."
                            },
                            { exception ->
                                busy = false
                                selected = null
                                error = exception.message
                                    ?: "Unable to remove privileges."
                            }
                        )
                    }
                ) {
                    Text(if (busy) "Removing..." else "Remove")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = { selected = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
