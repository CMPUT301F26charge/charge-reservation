// Lists an owner's bookings and opens reservation details and rejection confirmation.
package com.charge.reservation.owner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.repository.ReservationRepository
import com.charge.reservation.reservation.ReservationDetailsScreen
import com.charge.reservation.reservation.bookingCampsiteName
import com.charge.reservation.ui.CampsiteDetailSection
import java.time.LocalDate

/**
 * Displays reservation categories for campsites owned by the current owner.
 */
enum class OwnerReservationCategory {
    ACTIVE, PAST, CANCELLED
}

/**
 * Classifies reservations by their status and checkout date.
 */
object OwnerReservationFilter {
    /**
     * Returns the matching reservations in check-in order.
     * @param reservations the owner's reservation records.
     * @param category the group to show.
     * @param today the local date used to separate active and past stays.
     */
    fun filter(
        reservations: List<Reservation>,
        category: OwnerReservationCategory,
        today: LocalDate = LocalDate.now()
    ): List<Reservation> {
        return reservations.filter { reservation ->
            when (category) {
                OwnerReservationCategory.ACTIVE ->
                    reservation.status == ReservationStatus.CONFIRMED &&
                        reservation.checkOutDate?.isAfter(today) == true

                OwnerReservationCategory.PAST ->
                    reservation.status == ReservationStatus.CONFIRMED &&
                        reservation.checkOutDate?.let {
                            !it.isAfter(today)
                        } == true

                OwnerReservationCategory.CANCELLED ->
                    reservation.status == ReservationStatus.CANCELLED ||
                        reservation.status == ReservationStatus.REJECTED
            }
        }.sortedBy { it.checkInDate }
    }
}

/**
 * Lists reservations for the current owner's campsites and opens their details.
 * Displays guest names when available and allows the owner to reject upcoming stays.
 *
 * @param ownerId Firebase UID of the current owner.
 * @param campsites Campsites to display after filtering by [ownerId].
 */
@Composable
fun OwnerReservationsScreen(
    ownerId: String,
    campsites: List<Campsite>
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val repository = remember { ReservationRepository() }
    val ownedCampsites = campsites.filter {
        it.ownerId == ownerId
    }
    val campsiteIds = ownedCampsites.map { it.id }
    val campsiteNames = ownedCampsites.associate {
        it.id to it.name
    }

    var category by remember {
        mutableStateOf(OwnerReservationCategory.ACTIVE)
    }
    var records by remember(ownerId, campsiteIds) {
        mutableStateOf<Map<String, List<Reservation>>>(emptyMap())
    }
    var loadedIds by remember(ownerId, campsiteIds) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var loadError by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Reservation?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var detailsReservationId by remember(ownerId) {
        mutableStateOf<String?>(null)
    }

    DisposableEffect(ownerId, campsiteIds, retry) {
        records = emptyMap()
        loadedIds = emptySet()
        loadError = null

        val listeners = campsiteIds.map { campsiteId ->
            repository.listenToCampsiteReservations(
                campsiteId = campsiteId,
                onSuccess = { reservations ->
                    records = records + (campsiteId to reservations)
                    loadedIds = loadedIds + campsiteId
                },
                onFailure = { exception ->
                    loadError = exception.message
                        ?: "Unable to load reservations."
                }
            )
        }

        onDispose {
            listeners.forEach { it.remove() }
        }
    }

    val reservations = records.values.flatten()
    val visibleReservations = OwnerReservationFilter.filter(reservations, category)

    BackHandler(enabled = detailsReservationId != null) {
        detailsReservationId = null
    }

    val openReservationId = detailsReservationId
    if (openReservationId != null) {
        val reservation = reservations.find { it.id == openReservationId }

        ReservationDetailsScreen(
            reservation = reservation,
            campsiteName = reservation?.let {
                campsiteNames.bookingCampsiteName(it.campsiteId)
            } ?: "Campsite unavailable",
            onBackClick = { detailsReservationId = null }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Owner reservations", style = typography.headlineSmall, color = colors.onSurface)

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OwnerReservationCategory.entries.forEach { item ->
                FilterChip(
                    selected = category == item,
                    onClick = { category = item },
                    label = {
                        Text(
                            when (item) {
                                OwnerReservationCategory.ACTIVE -> "Active"
                                OwnerReservationCategory.PAST -> "Past"
                                OwnerReservationCategory.CANCELLED -> "Cancelled"
                            }
                        )
                    }
                )
            }
        }

        actionError?.let {
            Text(it, color = colors.error)
        }

        when {
            loadError != null -> {
                Text(
                    loadError.orEmpty(),
                    color = colors.error
                )
                Button(onClick = { retry++ }) {
                    Text("Retry")
                }
            }

            loadedIds.size < campsiteIds.size -> {
                CircularProgressIndicator()
                Text("Loading reservations...")
            }

            visibleReservations.isEmpty() -> {
                Text(
                    when (category) {
                        OwnerReservationCategory.ACTIVE ->
                            "No active reservations."
                        OwnerReservationCategory.PAST ->
                            "No past reservations."
                        OwnerReservationCategory.CANCELLED ->
                            "No cancelled or rejected reservations."
                    },
                    color = colors.onSurfaceVariant
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(visibleReservations, key = { it.id }) { reservation ->
                        CampsiteDetailSection(
                            title = campsiteNames.bookingCampsiteName(reservation.campsiteId),
                            modifier = Modifier.clickable(onClickLabel = "Open reservation details") {
                                detailsReservationId = reservation.id
                            }
                        ) {
                            Text("Reservation: ${reservation.id}")
                            val guestName = reservation.entrantDisplayName?.trim()
                                ?.takeIf { it.isNotEmpty() } ?: "Name unavailable"
                            Text("Guest: $guestName")
                            Text("Check-in: ${reservation.checkInDate}")
                            Text("Check-out: ${reservation.checkOutDate}")
                            Text("Guests: ${reservation.guestCount ?: 0}")
                            Text("Status: ${reservation.status.name}")
                            if (category == OwnerReservationCategory.CANCELLED) {
                                reservation.statusChangedAt?.let { changedAt ->
                                    Text("Status changed on: $changedAt")
                                }
                            }

                            reservation.statusChangeReason?.let {
                                Text("Reason: $it")
                            }

                            if (
                                reservation.status ==
                                    ReservationStatus.CONFIRMED &&
                                reservation.checkInDate
                                    ?.isAfter(LocalDate.now()) == true
                            ) {
                                OutlinedButton(
                                    enabled = !submitting,
                                    onClick = {
                                        actionError = null
                                        selected = reservation
                                    }
                                ) {
                                    Text("Reject reservation")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { reservation ->
        AlertDialog(
            onDismissRequest = {
                if (!submitting) selected = null
            },
            title = { Text("Reject reservation?") },
            shape = MaterialTheme.shapes.large,
            containerColor = colors.surface,
            text = {
                Text(
                    "This will reject the reservation and restore " +
                        "the booked campsite availability."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !submitting,
                    onClick = {
                        submitting = true
                        repository.rejectReservation(
                            reservationId = reservation.id,
                            onSuccess = {
                                submitting = false
                                selected = null
                                category = OwnerReservationCategory.CANCELLED
                            },
                            onFailure = { exception ->
                                submitting = false
                                selected = null
                                actionError = exception.message
                                    ?: "Unable to reject reservation."
                            }
                        )
                    }
                ) {
                    Text(if (submitting) "Rejecting..." else "Reject", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !submitting,
                    onClick = { selected = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
