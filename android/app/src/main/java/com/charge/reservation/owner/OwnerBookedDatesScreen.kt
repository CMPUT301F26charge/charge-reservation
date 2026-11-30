// Shows the upcoming and ongoing reservations for an owner's campsite.
package com.charge.reservation.owner

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.charge.reservation.model.Reservation
import com.charge.reservation.repository.ReservationRepository
import com.charge.reservation.ui.CampsiteDetailSection
import java.time.LocalDate

/**
 * Displays upcoming and ongoing confirmed stays and offers a retry if loading fails.
 * @param campsiteId identifies the campsite whose stays are shown.
 * @param campsiteName the listing name shown above the dates.
 */
@Composable
fun OwnerBookedDatesScreen(
    campsiteId: String,
    campsiteName: String
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val repository = remember { ReservationRepository() }
    var reservations by remember(campsiteId) {
        mutableStateOf<List<Reservation>>(emptyList())
    }
    var isLoading by remember(campsiteId) { mutableStateOf(true) }
    var loadFailed by remember(campsiteId) { mutableStateOf(false) }
    var retryCount by remember(campsiteId) { mutableIntStateOf(0) }

    DisposableEffect(campsiteId, retryCount) {
        isLoading = true
        loadFailed = false

        val listener = repository.listenToConfirmedCampsiteReservations(
            campsiteId = campsiteId,
            onSuccess = { updatedReservations ->
                reservations = updatedReservations
                isLoading = false
                loadFailed = false
            },
            onFailure = { exception ->
                Log.e("OwnerBookedDates", "Could not load booked dates", exception)
                isLoading = false
                loadFailed = true
            }
        )

        onDispose { listener.remove() }
    }

    val today = LocalDate.now()
    val bookedStays = reservations.filter { reservation ->
        val checkIn = reservation.checkInDate ?: return@filter false
        val checkOut = reservation.checkOutDate ?: return@filter false
        checkOut.isAfter(checkIn) && checkOut.isAfter(today)
    }.sortedBy { it.checkInDate }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Booked dates", style = typography.titleLarge, color = colors.onSurface)
            Text(campsiteName, style = typography.bodyMedium, color = colors.onSurfaceVariant)
        }

        when {
            isLoading -> CircularProgressIndicator()

            loadFailed -> {
                Text("Could not load booked dates.", color = colors.error)
                Button(onClick = { retryCount++ }) {
                    Text("Retry")
                }
            }

            bookedStays.isEmpty() -> Text(
                "No upcoming or ongoing bookings.",
                color = colors.onSurfaceVariant
            )

            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(bookedStays, key = { it.id }) { reservation ->
                    val checkIn = reservation.checkInDate ?: return@items
                    val checkOut = reservation.checkOutDate ?: return@items
                    val firstBookedNight = maxOf(checkIn, today)
                    val lastBookedNight = checkOut.minusDays(1)
                    val bookedNights = if (firstBookedNight == lastBookedNight) {
                        firstBookedNight.toString()
                    } else {
                        "$firstBookedNight to $lastBookedNight"
                    }

                    CampsiteDetailSection("Booked nights: $bookedNights") {
                        Text("Reservation ID: ${reservation.id}")
                        Text("Check-in: $checkIn")
                        Text("Check-out: $checkOut")
                    }
                }
            }
        }
    }
}