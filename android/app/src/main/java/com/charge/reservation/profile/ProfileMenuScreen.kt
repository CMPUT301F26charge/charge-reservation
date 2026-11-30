// Lists the signed-in user's profile destinations and opens Messages from the floating button.
package com.charge.reservation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.charge.reservation.R

/**
 * Shows the profile destinations and the Messages shortcut.
 * @param onPersonalInfoClick opens the personal information form.
 * @param onNotificationsClick opens received notifications.
 * @param onSettingsClick opens account and notification settings.
 * @param onPoliciesClick opens the app's policies.
 * @param onMessagesClick opens the received messages list.
 */
@Composable
fun ProfileMenuScreen(
    onPersonalInfoClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onPoliciesClick: () -> Unit,
    onMessagesClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val destinations = listOf(
        "Personal information" to onPersonalInfoClick,
        "Notifications" to onNotificationsClick,
        "Settings" to onSettingsClick,
        "Policies" to onPoliciesClick
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Profile", style = typography.headlineSmall, color = colors.onSurface)
            for ((label, onClick) in destinations) {
                OutlinedCard(
                    onClick = onClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.outlinedCardColors(containerColor = colors.surface)
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.padding(16.dp),
                        style = typography.titleMedium,
                        color = colors.onSurface
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = onMessagesClick,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_message),
                contentDescription = "Messages"
            )
        }
    }
}
