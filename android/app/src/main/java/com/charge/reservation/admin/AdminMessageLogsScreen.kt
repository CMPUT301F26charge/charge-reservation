// Reviews retained reservation messages with administrator-only server access.
package com.charge.reservation.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.charge.reservation.ui.CampsiteDetailSection
import com.google.firebase.functions.FirebaseFunctions

private data class LogParty(val name: String, val status: String?)
private data class AdminMessageLog(
    val id: String, val senderId: String, val recipientId: String,
    val reservationId: String, val campsiteId: String,
    val sender: LogParty, val recipient: LogParty, val campsite: LogParty,
    val content: String, val sentAt: String
)

private fun Map<*, *>.party(key: String): LogParty {
    val value = this[key] as? Map<*, *>
    return LogParty(value?.get("name") as? String ?: "Unknown", value?.get("status") as? String)
}

/** Shows paged historical messages; opening a row reveals the complete saved content. */
@Composable
fun AdminMessageLogsScreen(userId: String) {
    var records by remember(userId) { mutableStateOf<List<AdminMessageLog>>(emptyList()) }
    var cursor by remember(userId) { mutableStateOf<String?>(null) }
    var loading by remember(userId) { mutableStateOf(false) }
    var error by remember(userId) { mutableStateOf("") }
    var selected by remember(userId) { mutableStateOf<AdminMessageLog?>(null) }
    var disposed by remember(userId) { mutableStateOf(false) }

    fun load(reset: Boolean) {
        if (loading) return
        loading = true
        error = ""
        val params = if (reset || cursor == null) emptyMap<String, String>() else mapOf("cursor" to cursor.orEmpty())
        FirebaseFunctions.getInstance().getHttpsCallable("listAdminMessageLogs").call(params)
            .addOnSuccessListener { result ->
                if (!disposed) {
                    val data = result.data as? Map<*, *>
                    val rows = (data?.get("messages") as? List<*>).orEmpty().mapNotNull { raw ->
                        val row = raw as? Map<*, *> ?: return@mapNotNull null
                        val id = row["id"] as? String ?: return@mapNotNull null
                        AdminMessageLog(id, row["senderId"] as? String ?: "", row["recipientId"] as? String ?: "",
                            row["reservationId"] as? String ?: "", row["campsiteId"] as? String ?: "",
                            row.party("sender"), row.party("recipient"), row.party("campsite"),
                            row["content"] as? String ?: "", row["sentAt"] as? String ?: "Unknown time")
                    }
                    records = (if (reset) rows else records + rows).distinctBy { it.id }.sortedByDescending { it.sentAt }
                    cursor = data?.get("nextCursor") as? String
                    loading = false
                }
            }.addOnFailureListener { e ->
                if (!disposed) {
                    error = e.localizedMessage ?: "Unable to load message logs."
                    if (reset) { records = emptyList(); cursor = null }
                    loading = false
                }
            }
    }
    DisposableEffect(userId) {
        disposed = false
        load(true)
        onDispose { disposed = true }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Message logs", style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = { load(true) }, enabled = !loading) { Text("Refresh") }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        if (loading) CircularProgressIndicator()
        if (!loading && error.isBlank() && records.isEmpty()) Text("No messages.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(records, key = { it.id }) { record ->
                CampsiteDetailSection("From: ${record.sender.name}", modifier = Modifier.clickable { selected = record }) {
                    Text("To: ${record.recipient.name}")
                    Text("Campsite: ${record.campsite.name}")
                    listOf("Sender" to record.sender, "Recipient" to record.recipient, "Campsite" to record.campsite).forEach { (role, party) ->
                        party.status?.let { Text("$role: $it", color = MaterialTheme.colorScheme.error) }
                    }
                    Text(record.sentAt)
                    Text(record.content.take(120) + if (record.content.length > 120) "…" else "")
                    Text("View full message", color = MaterialTheme.colorScheme.primary)
                }
            }
            if (cursor != null) item { OutlinedButton(onClick = { load(false) }, enabled = !loading) { Text("Load more") } }
        }
    }
    selected?.let { record ->
        AlertDialog(onDismissRequest = { selected = null }, title = { Text("Message details") },
            text = {
                Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sender: ${record.sender.name} (${record.senderId})")
                    record.sender.status?.let { Text(it) }
                    Text("Recipient: ${record.recipient.name} (${record.recipientId})")
                    record.recipient.status?.let { Text(it) }
                    Text("Campsite: ${record.campsite.name} (${record.campsiteId})")
                    record.campsite.status?.let { Text(it) }
                    Text("Reservation: ${record.reservationId}")
                    Text("Sent: ${record.sentAt}")
                    HorizontalDivider()
                    Text(record.content)
                }
            }, confirmButton = { TextButton(onClick = { selected = null }) { Text("Close") } })
    }
}
