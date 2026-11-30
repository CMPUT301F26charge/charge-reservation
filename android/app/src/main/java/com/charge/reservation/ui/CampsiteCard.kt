// Renders the compact cards shared by Explore and the owner's campsite list.
package com.charge.reservation.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.charge.reservation.model.Campsite
import java.util.Locale

/**
 * Shows a compact, clickable campsite listing with the photo beside the details.
 * @param campsite the listing to display.
 * @param defaultPhotoUrl the shared photo to use when a listing has no usable photo.
 * @param onClick opens the selected campsite's details.
 */
@Composable
fun CampsiteCard(
    campsite: Campsite,
    defaultPhotoUrl: String? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp)
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CampsitePhoto(
                campsite = campsite,
                defaultPhotoUrl = defaultPhotoUrl,
                modifier = Modifier.width(112.dp).fillMaxHeight()
            )

            Column(
                modifier = Modifier.weight(1f).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = campsite.name,
                    style = typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${campsite.location} • Maximum ${campsite.maxOccupancy ?: "?"} guests",
                    style = typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = campsite.averageRating?.let {
                        "Rating: ★ ${String.format(Locale.US, "%.1f", it)}"
                    } ?: "No ratings yet",
                    style = typography.labelLarge,
                    color = if (campsite.averageRating == null) colors.onSurfaceVariant else colors.primary
                )
            }
        }
    }
}
