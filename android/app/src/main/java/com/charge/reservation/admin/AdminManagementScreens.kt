package com.charge.reservation.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.charge.reservation.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun AdminCampsitesRoute() {
    val repo = remember { AdminManagementRepository() }
    val scope = rememberCoroutineScope()
    var records by remember { mutableStateOf(emptyList<AdminCampsiteRecord>()) }
    var selected by remember { mutableStateOf<AdminCampsiteRecord?>(null) }
    var summary by remember { mutableStateOf<AdminRemovalSummary?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var retry by remember { mutableStateOf(0) }
    var confirm by remember { mutableStateOf(false) }

    LaunchedEffect(retry) {
        loading = true
        error = ""
        try { records = repo.loadCampsites() }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = e.message ?: "Could not load campsites." }
        finally { loading = false }
    }
    LaunchedEffect(selected?.campsite?.id) {
        summary = null
        selected?.let {
            try { summary = repo.campsiteRemovalSummary(it.campsite.id) }
            catch (_: Exception) { summary = null }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Browse campsites", fontSize = 26.sp)
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary)
        when {
            loading -> CircularProgressIndicator()
            error.isNotBlank() -> { Text(error); Button(onClick = { retry++ }) { Text("Retry") } }
            records.isEmpty() -> Text("No registered campsites found.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(records, key = { it.campsite.id }) { item ->
                    Card(Modifier.fillMaxWidth().clickable { selected = item }) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(item.campsite.name.ifBlank { "Unnamed campsite" }, fontSize = 18.sp)
                            Text(item.campsite.location)
                            Text("Owner: ${item.ownerName} (${item.ownerEmail})")
                            Text(if (item.campsite.removed) "Removed" else "Active")
                            Text("ID: ${item.campsite.id}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    selected?.let { item ->
        AlertDialog(
            onDismissRequest = { if (!busy) selected = null },
            title = { Text(item.campsite.name.ifBlank { "Campsite details" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Location: ${item.campsite.location}")
                    Text("Owner: ${item.ownerName} (${item.ownerEmail})")
                    Text("Owner ID: ${item.campsite.ownerId}")
                    Text("Campsite ID: ${item.campsite.id}")
                    Text("Description: ${item.campsite.description}")
                    Text("Maximum occupancy: ${item.campsite.maxOccupancy ?: "Not set"}")
                    Text("Status: ${if (item.campsite.removed) "Removed" else "Active"}")
                    summary?.let {
                        Text("Confirmed reservations: ${it.confirmedReservations}")
                        Text("Lotteries containing this campsite: ${it.lotteryRecords}")
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !item.campsite.removed && !busy, onClick = { confirm = true }) {
                    Text("Remove campsite")
                }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Close") } }
        )
    }

    if (confirm && selected != null) {
        val item = selected!!
        AlertDialog(
            onDismissRequest = { if (!busy) confirm = false },
            title = { Text("Remove campsite?") },
            text = {
                Text("The campsite will be hidden, removed from lottery booking choices, and its future confirmed reservations cancelled. Historical records are preserved.")
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            repo.removeCampsite(item.campsite.id)
                            records = records.map {
                                if (it.campsite.id == item.campsite.id) it.copy(campsite = it.campsite.copy(removed = true)) else it
                            }
                            message = "Campsite removed."
                            confirm = false
                            selected = null
                        } catch (e: Exception) { message = e.message ?: "Campsite removal failed." }
                        finally { busy = false }
                    }
                }) { Text(if (busy) "Removing..." else "Confirm removal") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AdminProfilesRoute() {
    val repo = remember { AdminManagementRepository() }
    val scope = rememberCoroutineScope()
    var profiles by remember { mutableStateOf(emptyList<UserProfile>()) }
    var selected by remember { mutableStateOf<UserProfile?>(null) }
    var summary by remember { mutableStateOf<AdminRemovalSummary?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var retry by remember { mutableStateOf(0) }
    var confirm by remember { mutableStateOf(false) }

    LaunchedEffect(retry) {
        loading = true
        error = ""
        try { profiles = repo.loadProfiles() }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = e.message ?: "Could not load profiles." }
        finally { loading = false }
    }
    LaunchedEffect(selected?.id) {
        summary = null
        selected?.let {
            try { summary = repo.profileRemovalSummary(it.id) }
            catch (_: Exception) { summary = null }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Browse profiles", fontSize = 26.sp)
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary)
        when {
            loading -> CircularProgressIndicator()
            error.isNotBlank() -> { Text(error); Button(onClick = { retry++ }) { Text("Retry") } }
            profiles.isEmpty() -> Text("No profiles found.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(profiles, key = { it.id }) { profile ->
                    Card(Modifier.fillMaxWidth().clickable { selected = profile }) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(profile.name.ifBlank { "Unnamed profile" }, fontSize = 18.sp)
                            Text(profile.email)
                            Text("ID: ${profile.id}", style = MaterialTheme.typography.bodySmall)
                            Text(buildList {
                                if (profile.isEntrant) add("Entrant")
                                if (profile.isOwner) add("Owner")
                                if (profile.isAdmin) add("Admin")
                            }.joinToString(" • ").ifBlank { "No active roles" })
                            Text(if (profile.removed) "Removed" else "Active")
                        }
                    }
                }
            }
        }
    }

    selected?.let { profile ->
        AlertDialog(
            onDismissRequest = { if (!busy) selected = null },
            title = { Text(profile.name.ifBlank { "Profile details" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("ID: ${profile.id}")
                    Text("Email: ${profile.email}")
                    Text("Phone: ${profile.phoneNumber}")
                    Text("Entrant: ${profile.isEntrant}")
                    Text("Owner: ${profile.isOwner}")
                    Text("Admin: ${profile.isAdmin}")
                    Text("Status: ${if (profile.removed) "Removed" else "Active"}")
                    summary?.let {
                        Text("Confirmed entrant reservations: ${it.confirmedReservations}")
                        Text("Lottery entries/invitations: ${it.lotteryRecords}")
                        Text("Owned campsites: ${it.ownedCampsites}")
                        Text("Owned lotteries: ${it.ownedLotteries}")
                    }
                }
            },
            confirmButton = {
                Row {
                    if (profile.isOwner && !profile.isAdmin && !profile.removed) {
                        TextButton(enabled = !busy, onClick = {
                            busy = true
                            scope.launch {
                                try {
                                    repo.removeOwnerRole(profile.id)
                                    val updated = profile.copy(isOwner = false)
                                    profiles = profiles.map { if (it.id == profile.id) updated else it }
                                    selected = updated
                                    message = "Owner role removed."
                                } catch (e: Exception) { message = e.message ?: "Could not remove owner role." }
                                finally { busy = false }
                            }
                        }) { Text("Remove owner role") }
                    }
                    TextButton(enabled = !busy && !profile.removed, onClick = { confirm = true }) {
                        Text("Remove profile")
                    }
                }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Close") } }
        )
    }

    if (confirm && selected != null) {
        val profile = selected!!
        AlertDialog(
            onDismissRequest = { if (!busy) confirm = false },
            title = { Text("Remove profile?") },
            text = {
                Text("Waiting entries will be withdrawn, unused invitations cancelled, future reservations cancelled, and owned campsites/lotteries disabled. Historical records are kept.")
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            repo.removeProfile(profile.id)
                            val updated = profile.copy(isEntrant = false, isOwner = false, isAdmin = false, removed = true)
                            profiles = profiles.map { if (it.id == profile.id) updated else it }
                            selected = updated
                            message = "Profile removed."
                            confirm = false
                        } catch (e: Exception) { message = e.message ?: "Profile removal failed." }
                        finally { busy = false }
                    }
                }) { Text(if (busy) "Removing..." else "Confirm removal") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AdminNotificationLogsRoute() {
    val repo = remember { AdminManagementRepository() }
    var logs by remember { mutableStateOf(emptyList<AdminNotificationLog>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var retry by remember { mutableStateOf(0) }

    LaunchedEffect(retry) {
        loading = true
        error = ""
        try { logs = repo.loadNotificationLogs() }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = e.message ?: "Could not load notification logs." }
        finally { loading = false }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Notification logs", fontSize = 26.sp)
        Text("One record per recipient. Read status is not collected.")
        when {
            loading -> CircularProgressIndicator()
            error.isNotBlank() -> { Text(error); Button(onClick = { retry++ }) { Text("Retry") } }
            logs.isEmpty() -> Text("No notification records found.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(logs, key = { it.id }) { log ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(log.type, style = MaterialTheme.typography.titleMedium)
                            Text(log.content)
                            Text("Sender: ${log.senderId ?: "System"}")
                            Text("Recipient: ${log.recipientId}")
                            Text("Status: ${when (log.sendStatus) {
                                "SENT" -> "Sent"
                                "SKIPPED" -> "Skipped (notifications muted)"
                                "FAILED" -> "Failed"
                                else -> log.sendStatus
                            }}")
                            Text("Time: ${log.createdAt.ifBlank { "Unavailable" }}")
                            log.lotteryId?.let { Text("Lottery: $it") }
                            log.reservationId?.let { Text("Reservation: $it") }
                            log.campsiteId?.let { Text("Campsite: $it") }
                            log.announcementId?.let { Text("Announcement: $it") }
                        }
                    }
                }
            }
        }
    }
}
