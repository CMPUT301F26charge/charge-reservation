// Displays a campsite's details and management actions for its owner.
package com.charge.reservation.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

import com.charge.reservation.model.AvailabilityDay
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.qr.CampsiteQrButton
import com.charge.reservation.ui.CampsitePhoto
import com.charge.reservation.ui.rememberDefaultCampsitePhotoUrl

/**
 * Displays the campsite photo, details, availability and lottery settings.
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
            .statusBarsPadding() //keep content below status bar
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Campsite details",
            style = MaterialTheme.typography.titleLarge
        )

        if (campsite == null) {
            Text("Campsite not found.")
            return@Column
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CampsitePhoto(
                campsite = campsite,
                defaultPhotoUrl = rememberDefaultCampsitePhotoUrl(),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.large)
            )

            Text(
                text = campsite.name,
                style = MaterialTheme.typography.headlineSmall
            )

            if (campsite.location.isNotBlank()) {
                Text(
                    text = campsite.location,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onEditCampsiteClick) {
                Text("Edit campsite")
            }
            CampsiteQrButton(campsite)
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Overview", style = MaterialTheme.typography.titleMedium)
                Text("Description: ${campsite.description}")

                Text(
                    "Maximum occupancy: " +
                            (campsite.maxOccupancy?.toString()
                                ?: "Not specified")
                )

                Text(
                    "Price per night: " +
                            (campsite.pricePerNight?.let {
                                "$" + String.format("%.2f", it)
                            } ?: "Not specified")
                )

                Text(
                    "Average rating: " +
                            (campsite.averageRating?.toString()
                                ?: "No ratings yet")
                )

                Text(
                    "Tags: " +
                            campsite.tags.joinToString()
                                .ifBlank { "None" }
                )

                Text("Rules: ${campsite.rules}")
                Text(
                    "Cancellation policy: " +
                            campsite.cancellationPolicy
                )

                Text(
                    "Map coordinates: " +
                            if (
                                campsite.latitude != null &&
                                campsite.longitude != null
                            ) {
                                "${campsite.latitude}, ${campsite.longitude}"
                            } else {
                                "Not provided"
                            }
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Bookings", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onViewBookedDatesClick) {
                        Text("View booked dates")
                    }
                    TextButton(onClick = onMessageReservationClick) {
                        Text("Message reservation holder")
                    }
                }

                Text("Nightly availability", style = MaterialTheme.typography.titleSmall)
                when {
                    isLoadingAvailability -> Text("Loading availability...")

                    availabilityError.isNotEmpty() -> {
                        Text(availabilityError, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onRetryAvailability) {
                            Text("Retry availability")
                        }
                    }

                    availabilityDays.isEmpty() -> Text("No availability specified.")

                    else -> availabilityDays.forEach { day ->
                        val capacity = day.guestCapacity ?: 0
                        val remaining = capacity - day.bookedGuests

                        Text("Night of ${day.date}")
                        Text("Total guest spaces: $capacity")
                        Text("Booked guests: ${day.bookedGuests}")
                        Text("Remaining spaces: $remaining")
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Saved lotteries", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onCreateLotteryClick) {
                    Text("Create lottery")
                }
                OutlinedButton(onClick = onJoinSharedLotteryClick) {
                    Text("Join shared lottery")
                }
            }
        }

        when {
            isLoadingLotteries -> {
                Text("Loading lotteries...")
            }

            lotteriesError.isNotEmpty() -> {
                Text(
                    text = lotteriesError,
                    color = MaterialTheme.colorScheme.error
                )

                Button(onClick = onRetryLotteries) {
                    Text("Retry")
                }
            }

            lotteries.isEmpty() -> {
                Text("No lotteries published for this campsite.")
            }

            else -> {

                lotteries.forEach { lottery ->
                    val opens = lottery.registrationStartAt
                    val closes = lottery.registrationEndAt

                    val registrationStatus = when {
                        opens == null || closes == null -> "Unavailable"
                        now.isBefore(opens) -> "Not open yet"
                        now.isBefore(closes) -> "Open"
                        else -> "Closed"
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Registration: $registrationStatus")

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
