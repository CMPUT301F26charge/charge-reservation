// Displays a campsite's details and management actions for its owner.
package com.charge.reservation.owner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

import com.charge.reservation.model.AvailabilityDay
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.qr.CampsiteQrButton
import com.charge.reservation.ui.CampsiteDetailSection
import com.charge.reservation.ui.CampsitePhoto
import com.charge.reservation.ui.rememberDefaultCampsitePhotoUrl

/**
 * Displays the campsite details in the shared section style, with owner booking and lottery controls.
 * The photo uses the shared Firebase placeholder if the promotional image is unavailable.
 * Availability and lottery loads report their status in their own sections.
 * Registration status refreshes once per second using the device clock.
 *
 * @param campsite the saved campsite to display, or null when it cannot be found.
 * @param availabilityDays nightly capacity and bookings for this campsite.
 * @param isLoadingAvailability whether nightly availability is loading.
 * @param availabilityError availability error to display, or empty after a successful load.
 * @param lotteries saved lotteries associated with this campsite.
 * @param isLoadingLotteries whether a lottery request is pending.
 * @param lotteriesError load failure message, or empty when no error exists.
 * @param onRetryLotteries retries loading the saved lotteries.
 * @param onRetryAvailability retries loading nightly availability.
 * @param onViewBookedDatesClick opens this campsite's booked dates.
 * @param onViewEntrantsClick opens the entrant list for the selected lottery ID.
 * @param onEditCampsiteClick opens the editor for this campsite.
 * @param onCreateLotteryClick opens the form for a new lottery.
 * @param onEditLotteryClick opens the editor for the selected undrawn lottery ID.
 * @param onShareLotteryClick opens an invitation screen for a creator's lottery.
 * @param onJoinSharedLotteryClick opens the code form for this campsite.
 * @param onMessageReservationClick opens messaging for this campsite's reservations.
 */
@Composable
fun OwnerCampsiteDetailsScreen(
    campsite: Campsite?,
    availabilityDays: List<AvailabilityDay>,
    isLoadingAvailability: Boolean,
    availabilityError: String,
    lotteries: List<Lottery>,
    isLoadingLotteries: Boolean,
    lotteriesError: String,
    onRetryLotteries: () -> Unit,
    onRetryAvailability: () -> Unit,
    onViewBookedDatesClick: () -> Unit,
    onViewEntrantsClick: (String) -> Unit,
    onEditCampsiteClick: () -> Unit,
    onCreateLotteryClick: () -> Unit,
    onEditLotteryClick: (String) -> Unit,
    onShareLotteryClick: (String) -> Unit,
    onJoinSharedLotteryClick: () -> Unit,
    onMessageReservationClick: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    var now by remember(campsite?.id) {
        mutableStateOf(Instant.now())
    }

    LaunchedEffect(campsite?.id) {
        while (isActive) {
            now = Instant.now()
            delay(1_000L)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        if (campsite == null) {
            Text("Campsite not found.", style = typography.titleLarge, color = colors.onSurface)
            return@Column
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Campsite details", style = typography.titleLarge, color = colors.onSurface)
            CampsitePhoto(
                campsite = campsite,
                defaultPhotoUrl = rememberDefaultCampsitePhotoUrl(),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.large)
            )

            Text(campsite.name, style = typography.headlineSmall, color = colors.onSurface)
            if (campsite.location.isNotBlank()) {
                Text(campsite.location, style = typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            Text(
                text = campsite.averageRating?.let { average ->
                    val count = if (campsite.ratingCount > 0) " (${campsite.ratingCount})" else ""
                    "★ ${String.format(Locale.US, "%.2f", average)}$count"
                } ?: "No ratings yet",
                style = typography.labelLarge,
                color = colors.onSurfaceVariant
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onEditCampsiteClick) {
                    Text("Edit campsite")
                }
                CampsiteQrButton(campsite)
            }
        }

        CampsiteDetailSection("Overview") {
            Text(
                text = campsite.maxOccupancy?.let { "Up to $it guests" }
                    ?: "Guest limit unavailable",
                color = colors.onSurface
            )
            Text(campsite.description.ifBlank { "No description provided" })
            Text("Tags: ${campsite.tags.joinToString().ifBlank { "None" }}")
        }

        CampsiteDetailSection("Bookings") {
            Text(
                text = campsite.pricePerNight?.let { String.format(Locale.US, "$%.2f per night", it) }
                    ?: "Price unavailable",
                style = typography.titleSmall,
                color = colors.onSurface
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onViewBookedDatesClick) {
                    Text("View booked dates")
                }
                TextButton(onClick = onMessageReservationClick) {
                    Text("Message reservation holder")
                }
            }

            Text("Nightly availability", style = typography.titleSmall, color = colors.onSurface)
            when {
                isLoadingAvailability -> Text("Loading availability...")

                availabilityError.isNotEmpty() -> {
                    Text(availabilityError, color = colors.error)
                    TextButton(onClick = onRetryAvailability) {
                        Text("Retry availability")
                    }
                }

                availabilityDays.isEmpty() -> Text("No availability specified.")

                else -> availabilityDays.forEach { day ->
                    val capacity = day.guestCapacity ?: 0
                    val remaining = capacity - day.bookedGuests

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(day.date?.toString() ?: "Date unavailable", color = colors.onSurface)
                        Text("$capacity total · ${day.bookedGuests} booked · $remaining remaining")
                    }
                }
            }
        }

        CampsiteDetailSection("Location") {
            Text(campsite.location.ifBlank { "Location unavailable" })
            Text(
                if (campsite.latitude != null && campsite.longitude != null) {
                    "Map coordinates: ${campsite.latitude}, ${campsite.longitude}"
                } else {
                    "Map coordinates unavailable"
                }
            )
        }

        CampsiteDetailSection("Rules & cancellation") {
            Text(campsite.rules.ifBlank { "No rules provided" })
            Text(campsite.cancellationPolicy.ifBlank { "No cancellation policy provided" })
        }

        CampsiteDetailSection("Saved lotteries") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onCreateLotteryClick) {
                    Text("Create lottery")
                }
                OutlinedButton(onClick = onJoinSharedLotteryClick) {
                    Text("Join shared lottery")
                }
            }

            when {
                isLoadingLotteries -> {
                    Text("Loading lotteries...")
                }

                lotteriesError.isNotEmpty() -> {
                    Text(
                        text = lotteriesError,
                        color = colors.error
                    )

                    Button(onClick = onRetryLotteries) {
                        Text("Retry")
                    }
                }

                lotteries.isEmpty() -> {
                    Text("No lotteries published for this campsite.")
                }

                else -> {
                    lotteries.forEachIndexed { index, lottery ->
                        if (index > 0) {
                            HorizontalDivider()
                        }

                        val opens = lottery.registrationStartAt
                        val closes = lottery.registrationEndAt

                        val registrationStatus = when {
                            opens == null || closes == null -> "Unavailable"
                            now.isBefore(opens) -> "Not open yet"
                            now.isBefore(closes) -> "Open"
                            else -> "Closed"
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Registration: $registrationStatus",
                                style = typography.titleSmall,
                                color = colors.onSurface
                            )

                            Text(
                                "Registration opens: " +
                                        lotteryDateTimeText(
                                            lottery.registrationStartAt,
                                            lottery.timeZone
                                        )
                            )

                            Text(
                                "Registration closes: " +
                                        lotteryDateTimeText(
                                            lottery.registrationEndAt,
                                            lottery.timeZone
                                        )
                            )

                            Text("Earliest check-in: ${lottery.bookingStartDate}")
                            Text("Latest checkout: ${lottery.bookingEndDate}")

                            Text(
                                "Booking deadline: " +
                                        lotteryDateTimeText(
                                            lottery.bookingDeadline,
                                            lottery.timeZone
                                        )
                            )

                            Text("Number of winners: ${lottery.winnerCount}")
                            Text("Waitlist limit: ${lottery.waitlistCapacity ?: "No limit"}")

                            if (lottery.ownerId == campsite.ownerId) {
                                if (lottery.drawCompletedAt == null) {
                                    Button(onClick = { onEditLotteryClick(lottery.id) }) {
                                        Text("Edit lottery")
                                    }
                                    Button(onClick = { onShareLotteryClick(lottery.id) }) {
                                        Text("Invite another owner")
                                    }
                                }

                                Button(onClick = { onViewEntrantsClick(lottery.id) }) {
                                    Text("View entrants")
                                }
                            } else {
                                Text("Shared lottery managed by its creator")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Formats a saved instant in the lottery's stored time zone.
 *
 * @return date, time and zone ID, or "Not specified" for missing values.
 */
private fun lotteryDateTimeText(
    instant: Instant?,
    timeZone: ZoneId?
): String {
    if (instant == null || timeZone == null) {
        return "Not specified"
    }

    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm VV")
    return instant.atZone(timeZone).format(formatter)
}
