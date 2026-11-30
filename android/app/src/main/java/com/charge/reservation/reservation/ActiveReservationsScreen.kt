// Shows the entrant's active bookings and links to their reservation history.
package com.charge.reservation.reservation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.charge.reservation.model.Reservation
import com.charge.reservation.ui.CampsiteDetailSection
import java.time.LocalDate

/**
 * Displays the entrant's confirmed upcoming and ongoing reservations.
 *
 * Cancelled, rejected, completed, and other entrants'
 * reservations are excluded from the active list.
 * Provides navigation to past and cancelled reservations.
 * @param onReservationClick opens the selected reservation by ID.
 * @param onPastReservationsClick opens past reservations when supplied.
 * @param onCancelledReservationsClick opens cancelled reservations when supplied.
 * @param onBackClick leaves the booking list.
 */
@Composable
fun ActiveReservationsScreen(
    entrantId: String,
    reservations: List<Reservation>,
    campsiteNames: Map<String, String>,
    onReservationClick: (String) -> Unit,
    today: LocalDate = LocalDate.now(),
    onPastReservationsClick: (() -> Unit)? = null,
    onCancelledReservationsClick: (() -> Unit)? = null,
    onBackClick: () -> Unit
) {
    val activeReservations = ActiveReservationFilter.filter(
        reservations = reservations,
        entrantId = entrantId,
        today = today
    )

    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ReservationScreenHeader("My Active Reservations", onBackClick)

        if (onPastReservationsClick != null || onCancelledReservationsClick != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onPastReservationsClick != null) {
                    OutlinedButton(onClick = onPastReservationsClick) {
                        Text("View Past Reservations")
                    }
                }
                if (onCancelledReservationsClick != null) {
                    OutlinedButton(onClick = onCancelledReservationsClick) {
                        Text("View Cancelled Reservations")
                    }
                }
            }
        }

        if (activeReservations.isEmpty()) {
            Text("You have no active reservations.", color = colors.onSurfaceVariant)
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(
                    items = activeReservations,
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
                        Text("Status: ${reservation.status}")
                    }
                }
            }
        }
    }
}
