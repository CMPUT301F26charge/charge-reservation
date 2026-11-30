// Shows the owner's campsite cards and opens the campsite registration form.
package com.charge.reservation.owner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.charge.reservation.R
import com.charge.reservation.model.Campsite
import com.charge.reservation.ui.CampsiteCard
import com.charge.reservation.ui.rememberDefaultCampsitePhotoUrl

/**
 * Displays active listings with the same photo cards as Explore.
 *
 * @param currentOwnerId identifies the owner whose active listings are shown.
 * @param campsites listings to filter by owner and removal status.
 * @param onCampsiteClick opens the selected listing using its campsite ID.
 * @param onRegisterCampsiteClick opens the form for a new campsite.
 */
@Composable
fun OwnerCampsiteListScreen(
    currentOwnerId: String,
    campsites: List<Campsite>,
    onCampsiteClick: (String) -> Unit,
    onRegisterCampsiteClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val ownerCampsites = OwnerCampsiteFilter.filter(
        campsites = campsites,
        ownerId = currentOwnerId
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "My Campsites",
                style = typography.headlineSmall,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRegisterCampsiteClick) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = "Register a campsite",
                    tint = colors.primary
                )
            }
        }

        if (ownerCampsites.isEmpty()) {
            Text("No registered campsites yet.", color = colors.onSurfaceVariant)
        } else {
            val defaultPhotoUrl = rememberDefaultCampsitePhotoUrl()

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(ownerCampsites, key = { it.id }) { campsite ->
                    CampsiteCard(
                        campsite = campsite,
                        defaultPhotoUrl = defaultPhotoUrl,
                        onClick = { onCampsiteClick(campsite.id) }
                    )
                }
            }
        }
    }
}
