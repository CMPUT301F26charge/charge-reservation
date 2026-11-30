// Shows notification preferences and the account deletion confirmation.
package com.charge.reservation.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.charge.reservation.ui.CampsiteDetailSection

/**
 * Shows account settings, including notification preferences for eligible entrants.
 * @param notificationEnabled the saved preference for lottery and owner notifications.
 * @param isSavingNotificationPreference disables the switch while saving.
 * @param notificationSaveError the preference save error, or empty if there is none.
 * @param onNotificationEnabledChange saves a preference change, or null when unavailable.
 * @param isDeletingProfile disables deletion while the confirmed request is running.
 * @param deleteProfileError the deletion error, or empty if there is none.
 * @param onDeleteProfileConfirmed requests deletion after the user confirms.
 */
@Composable
fun ProfileSettingsScreen(
    notificationEnabled: Boolean,
    isSavingNotificationPreference: Boolean,
    notificationSaveError: String,
    onNotificationEnabledChange: ((Boolean) -> Unit)?,
    isDeletingProfile: Boolean,
    deleteProfileError: String,
    onDeleteProfileConfirmed: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)

        if (onNotificationEnabledChange != null) {
            CampsiteDetailSection("Notifications") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lottery and owner notifications",
                        modifier = Modifier.weight(1f)
                    )

                    Switch(
                        checked = notificationEnabled,
                        onCheckedChange = onNotificationEnabledChange,
                        enabled = !isSavingNotificationPreference,
                        modifier = Modifier.semantics {
                            contentDescription = "Lottery and owner notifications"
                        }
                    )
                }

                Text("You can view lottery results in My lotteries.")

                if (isSavingNotificationPreference) {
                    Text("Saving preference…")
                }

                if (notificationSaveError.isNotEmpty()) {
                    Text(notificationSaveError, color = colors.error)
                }
            }
        }

        CampsiteDetailSection("Account") {
            OutlinedButton(
                onClick = { showDeleteDialog = true },
                enabled = !isDeletingProfile,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, colors.error),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = colors.error
                )
            ) {
                if (isDeletingProfile) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.error
                    )
                } else {
                    Text("Delete profile")
                }
            }

            if (deleteProfileError.isNotEmpty()) {
                Text(
                    text = deleteProfileError,
                    color = colors.error
                )
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete profile?") },
            shape = MaterialTheme.shapes.large,
            containerColor = colors.surface,
            text = {
                Text(
                    "This permanently deletes your profile. " +
                        "This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteProfileConfirmed()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = colors.error
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
