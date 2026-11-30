// Shows the Explore campsite details and defines the sections shared with the owner screen.
package com.charge.reservation.ui

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.charge.reservation.LotteryButtonState
import com.charge.reservation.R
import com.charge.reservation.model.AvailabilityDay
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Shows the Explore campsite details, including its photo, availability, policies, and lottery action.
 * @param campsite selected campsite
 * @param onBack returns to campsite browsing
 * @param lottery the selected lottery whose settings and join action are shown.
 * @param lotteryChoices all lottery listings linked to the campsite.
 * @param onSelectLottery receives the ID chosen by the entrant.
 * @param waitlistCount current number of waitlisted entrants
 * @param lotteryButtonState controls the join or leave action.
 * @param isLotteryActionWorking whether a lottery action is running
 * @param lotteryActionError error displayed after a failed action
 * @param now device time shared with the join button to display registration status
 * @param onLotteryAction called when the join/leave button is selected
 * @param onRatingClick called when the average rating is selected, to open the reviews
 */
@Composable
fun CampsiteDetailsScreen(
    campsite: Campsite,
    onBack: () -> Unit,
    lottery: Lottery? = null,
    waitlistCount: Int = 0,
    lotteryButtonState: LotteryButtonState = LotteryButtonState.UNAVAILABLE,
    isLotteryActionWorking: Boolean = false,
    lotteryActionError: String = "",
    availabilityDays: List<AvailabilityDay> = emptyList(),
    isLoadingAvailability: Boolean = true,
    availabilityError: String = "",
    now: Instant = Instant.now(),
    onLotteryAction: () -> Unit = {},
    onRatingClick: () -> Unit = {},
    lotteryChoices: List<Lottery> = emptyList(),
    onSelectLottery: (String) -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val uriHandler = LocalUriHandler.current
    val defaultPhotoUrl = rememberDefaultCampsitePhotoUrl()

    val registrationOpen = lottery?.registrationStartAt?.let { start ->
        lottery.registrationEndAt?.let { end ->
            !now.isBefore(start) && now.isBefore(end)
        }
    } ?: false

    val waitlistFull = lottery?.waitlistCapacity?.let { capacity ->
        waitlistCount >= capacity
    } ?: false

    val availableDays = availabilityDays.filter { day ->
        day.date != null && !day.date.isBefore(LocalDate.now()) &&
                (day.guestCapacity ?: 0) > day.bookedGuests
    }.sortedBy { it.date }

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
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_nav_back),
                        contentDescription = "Back"
                    )
                }
                Text("Campsite details", style = typography.titleLarge, color = colors.onSurface)
            }

            CampsitePhoto(
                campsite = campsite,
                defaultPhotoUrl = defaultPhotoUrl,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.large)
            )

            Text(campsite.name, style = typography.headlineSmall, color = colors.onSurface)
            Text(campsite.location, style = typography.bodyMedium, color = colors.onSurfaceVariant)

            TextButton(
                onClick = onRatingClick,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp)
            ) {
                Text(
                    campsite.averageRating?.let { average ->
                        val count = if (campsite.ratingCount > 0) {
                            " (${campsite.ratingCount})"
                        } else {
                            ""
                        }
                        "★ ${String.format(Locale.US, "%.2f", average)}$count  Reviews"
                    } ?: "No ratings yet  Reviews"
                )
            }
        }

        CampsiteDetailSection("Overview") {
            Text("Up to ${campsite.maxOccupancy ?: "?"} guests", color = colors.onSurface)
            Text(campsite.description.ifBlank { "No amenities provided" })
            Text("Tags: ${campsite.tags.joinToString().ifBlank { "None" }}")
        }

        CampsiteDetailSection("Availability & price") {
            Text("Available dates", style = typography.titleSmall, color = colors.onSurface)
            when {
                isLoadingAvailability -> Text("Loading available dates...")
                availabilityError.isNotEmpty() -> Text(availabilityError, color = colors.error)
                availableDays.isEmpty() -> Text("No available nights.")
                else -> availableDays.forEach { day ->
                    val spots = (day.guestCapacity ?: 0) - day.bookedGuests
                    Text("${day.date}: $spots guest spaces available")
                }
            }

            Text(
                campsite.pricePerNight?.let {
                    "\$${String.format(Locale.US, "%.2f", it)} per night"
                } ?: "Price unavailable",
                style = typography.titleSmall,
                color = colors.onSurface
            )
        }

        CampsiteDetailSection(
            title = "Location",
            modifier = Modifier.clickable(onClickLabel = "View map location") {
                val query = if (campsite.latitude != null && campsite.longitude != null) {
                    "${campsite.latitude},${campsite.longitude}"
                } else {
                    campsite.location
                }

                try {
                    val mapQuery = if (campsite.latitude != null &&
                        campsite.longitude != null
                    ) {
                        "$query(${campsite.name})"
                    } else {
                        query
                    }

                    uriHandler.openUri(
                        "geo:0,0?q=${Uri.encode(mapQuery)}"
                    )
                } catch (exception: Exception) {
                    uriHandler.openUri(
                        "https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}"
                    )
                }
            }
        ) {
            Text(campsite.location)
            Text("View map location", style = typography.labelLarge, color = colors.primary)
        }

        CampsiteDetailSection("Rules & cancellation") {
            Text(campsite.rules.ifBlank { "No rules provided" })
            Text(campsite.cancellationPolicy.ifBlank { "No cancellation policy provided" })
        }

        CampsiteDetailSection("Lottery") {
            if (lottery != null && lotteryChoices.size > 1) {
                var showLotteryChoices by remember(campsite.id) { mutableStateOf(false) }

                Box {
                    OutlinedButton(
                        onClick = { showLotteryChoices = true },
                        enabled = !isLotteryActionWorking
                    ) {
                        Text("Choose lottery (LOT-${lottery.id.take(6).uppercase()})")
                    }

                    DropdownMenu(
                        expanded = showLotteryChoices,
                        onDismissRequest = { showLotteryChoices = false }
                    ) {
                        for (choice in lotteryChoices) {
                            val code = "LOT-${choice.id.take(6).uppercase()}"
                            val start = choice.bookingStartDate
                            val end = choice.bookingEndDate
                            val label = if (start != null && end != null) {
                                "$code · $start to $end"
                            } else {
                                code
                            }

                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    showLotteryChoices = false
                                    onSelectLottery(choice.id)
                                }
                            )
                        }
                    }
                }
            }

            if (lottery == null) {
                Text("No lottery available for this campsite.")
            } else {
                val dateTimeFormat = DateTimeFormatter
                    .ofPattern("MMM d, yyyy h:mm a z", Locale.getDefault())
                    .withZone(lottery.timeZone ?: ZoneId.systemDefault())
                val bookingDateFormat =
                    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

                Text(
                    "Registration opens: " +
                        (lottery.registrationStartAt?.let(dateTimeFormat::format) ?: "Not set")
                )
                Text(
                    "Registration closes: " +
                        (lottery.registrationEndAt?.let(dateTimeFormat::format) ?: "Not set")
                )
                Text(
                    "Earliest check-in: " +
                        (lottery.bookingStartDate?.format(bookingDateFormat) ?: "Not set")
                )
                Text(
                    "Latest check-out: " +
                        (lottery.bookingEndDate?.format(bookingDateFormat) ?: "Not set")
                )
                Text(
                    "Booking deadline: " +
                        (lottery.bookingDeadline?.let(dateTimeFormat::format) ?: "Not set")
                )
                Text("Number of winners: ${lottery.winnerCount ?: "Not set"}")
                Text("Waitlist: $waitlistCount" + (lottery.waitlistCapacity?.let { " / $it" } ?: " (no limit)"))

                val status = when {
                    lottery.drawCompletedAt != null -> "Draw completed"
                    registrationOpen && waitlistFull -> "Waitlist full"
                    registrationOpen -> "Registration open"
                    lottery.registrationStartAt != null &&
                        now.isBefore(lottery.registrationStartAt) -> "Not open yet"
                    else -> "Registration closed"
                }
                Text("Status: $status", style = typography.labelLarge, color = colors.onSurface)
            }

            Button(
                onClick = onLotteryAction,
                enabled = lotteryButtonState.enabled && !isLotteryActionWorking,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (lotteryButtonState == LotteryButtonState.LEAVE)
                        colors.error
                    else
                        colors.primary,
                    contentColor = if (lotteryButtonState == LotteryButtonState.LEAVE)
                        colors.onError
                    else
                        colors.onPrimary
                )
            ) {
                if (isLotteryActionWorking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current
                    )
                } else {
                    Text(lotteryButtonState.label)
                }
            }

            if (lotteryButtonState == LotteryButtonState.LEAVE) {
                Text("You're on the waitlist.", style = typography.bodySmall, color = colors.primary)
            }

            if (lotteryActionError.isNotEmpty()) {
                Text(lotteryActionError, style = typography.bodySmall, color = colors.error)
            }
        }
    }
}

/**
 * Displays a titled, outlined detail card used by the Explore and owner screens.
 * @param title the visible section heading.
 * @param modifier applied to the card, such as when the Location section is clickable.
 * @param content the section's text and controls, arranged vertically.
 */
@Composable
internal fun CampsiteDetailSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = colors.surface,
            contentColor = colors.onSurfaceVariant
        ),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                content()
            }
        }
    }
}
