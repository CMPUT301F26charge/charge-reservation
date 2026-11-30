// User story: US 02.06.01 (#41) - As a campsite owner, I want to view the currently booked dates
// for my campsite.
//
// Coverage note: OwnerBookedDatesScreen creates its own ReservationRepository and listens to
// Firestore directly, so its list cannot be rendered with test data. This file covers the way
// into that screen and the night calculation used when bookings are made or released.
// Injecting the repository (as ReviewsScreen does) would allow the list itself to be tested.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Campsite
import com.charge.reservation.owner.OwnerCampsiteDetailsScreen
import com.charge.reservation.reservation.ReservationCancellation
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Tests opening the booked dates view and which nights a booking occupies. */
@RunWith(AndroidJUnit4::class)
class BookedDatesTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun ownerCanOpenBookedDatesFromCampsiteDetails() {
        var opened = 0

        composeRule.setContent {
            ChargeReservationTheme {
                OwnerCampsiteDetailsScreen(
                    campsite = Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake"),
                    availabilityDays = emptyList(),
                    isLoadingAvailability = false,
                    availabilityError = "",
                    lotteries = emptyList(),
                    isLoadingLotteries = false,
                    lotteriesError = "",
                    onRetryLotteries = {},
                    onRetryAvailability = {},
                    onViewBookedDatesClick = { opened++ },
                    onViewEntrantsClick = {},
                    onEditCampsiteClick = {},
                    onCreateLotteryClick = {},
                    onEditLotteryClick = {},
                    onShareLotteryClick = {},
                    onJoinSharedLotteryClick = {}
                )
            }
        }

        composeRule.onNodeWithText("View booked dates").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun bookingOccupiesEveryNightExceptCheckout() {
        val nights = ReservationCancellation.bookedNights(
            LocalDate.of(2027, 6, 5),
            LocalDate.of(2027, 6, 8)
        )

        assertEquals(
            listOf(LocalDate.of(2027, 6, 5), LocalDate.of(2027, 6, 6), LocalDate.of(2027, 6, 7)),
            nights
        )
    }

    @Test
    fun oneNightStayOccupiesOneNight() {
        val nights = ReservationCancellation.bookedNights(
            LocalDate.of(2027, 6, 5),
            LocalDate.of(2027, 6, 6)
        )

        assertEquals(listOf(LocalDate.of(2027, 6, 5)), nights)
    }
}
