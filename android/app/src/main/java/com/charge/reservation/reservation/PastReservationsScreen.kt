// Shows the entrant's past or cancelled bookings and opens their details.
package com.charge.reservation.reservation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.ui.CampsiteDetailSection
import java.time.LocalDate

/**
 * Shows the entrant's completed stays or their cancelled and rejected bookings.
 *
 * @param showCancelled Whether to show cancelled and rejected bookings.
 * @param onReservationClick Opens the selected reservation by ID.
 * @param onBackClick Returns to the active reservation list.
 */
@Composable
fun PastReservationsScreen(
    entrantId: String,
    reservations: List<Reservation>,
    campsiteNames: Map<String, String>,
    onReservationClick: (String) -> Unit,
    today: LocalDate = LocalDate.now(),
    showCancelled: Boolean = false,
    onBackClick: () -> Unit
) {
    val pastReservations = if (showCancelled) {
        reservations.filter { reservation ->
            reservation.entrantId == entrantId &&
                (reservation.status == ReservationStatus.CANCELLED ||
                    reservation.status == ReservationStatus.REJECTED)
        }
    } else {
        PastReservationFilter.filter(
            reservations = reservations,
            entrantId = entrantId,
            today = today
        )
    }

    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ReservationScreenHeader(
            title = if (showCancelled) "My Cancelled Reservations" else "My Past Reservations",
            onBackClick = onBackClick
        )

        if (pastReservations.isEmpty()) {
            Text(
                if (showCancelled) "You have no cancelled reservations."
                else "You have no past reservations.",
                color = colors.onSurfaceVariant
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(
                    items = pastReservations,
                    key = { it.id }
                ) { reservation ->
                    CampsiteDetailSection(
                        title = campsiteNames.bookingCampsiteName(reservation.campsiteId),
                        modifier = Modifier.clickable(onClickLabel = "Open reservation details") {
                            onReservationClick(reservation.id)
                        }
                    ) {
                        Text("Reservation: ${reservation.id}")
                        Text("Check-in: ${reservation.checkInDate ?: "Not specified"}")
                        Text("Check-out: ${reservation.checkOutDate ?: "Not specified"}")
                        if (showCancelled) {
                            Text("Status: ${reservation.status}")
                        }
                    }
                }
            }
        }
    }
}
