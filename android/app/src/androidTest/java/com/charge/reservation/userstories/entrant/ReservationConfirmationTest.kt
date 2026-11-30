// User story: US 01.05.01 (#14) - As an entrant, I want to receive confirmation of my campsite reservation.
package com.charge.reservation.userstories.entrant

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.booking.BookingConfirmation
import com.charge.reservation.booking.BookingUiState
import com.charge.reservation.booking.InvitationBookingContent
import com.charge.reservation.booking.InvitationDetails
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.model.LotteryParticipation
import com.charge.reservation.model.ParticipationStatus
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.notifications.lotterynotifications.LotteryBookingConfirmedScreen
import com.charge.reservation.reservation.ActiveReservationFilter
import com.charge.reservation.reservation.BookingResult
import com.charge.reservation.reservation.ReservationConfirmationScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests reservation confirmation outcomes. The first three cases were moved
 * from ReservationConfirmationScreenTest, and the "Invitation Used" case from
 * LotteryScreenTest (LotteryNotificationScreensTest).
 */
@RunWith(AndroidJUnit4::class)
class ReservationConfirmationTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun successfulBookingDisplaysConfirmation() {
        val reservation = Reservation(
            id = "RES-001",
            campsiteId = "camp-001",
            entrantId = "entrant-001",
            checkInDate = LocalDate.of(2026, 11, 10),
            checkOutDate = LocalDate.of(2026, 11, 12),
            status = ReservationStatus.CONFIRMED
        )

        rule.setContent {
            ReservationConfirmationScreen(
                result = BookingResult.Success(
                    reservation = reservation,
                    campsiteName = "Pine Lake Campground"
                ),
                onDoneClick = {}
            )
        }

        rule.onNodeWithText(
            "Reservation Confirmed!"
        ).assertExists()

        rule.onNodeWithText(
            "Reservation ID: RES-001"
        ).assertExists()

        rule.onNodeWithText(
            "Campsite: Pine Lake Campground"
        ).assertExists()

        rule.onNodeWithText(
            "Check-in: 2026-11-10"
        ).assertExists()

        rule.onNodeWithText(
            "Check-out: 2026-11-12"
        ).assertExists()
    }

    @Test
    fun failedBookingDoesNotDisplaySuccess() {
        rule.setContent {
            ReservationConfirmationScreen(
                result = BookingResult.Failure(
                    "Selected dates are unavailable."
                ),
                onDoneClick = {}
            )
        }

        rule.onNodeWithText(
            "Reservation Failed"
        ).assertExists()

        rule.onNodeWithText(
            "Selected dates are unavailable."
        ).assertExists()

        rule.onNodeWithText(
            "Reservation Confirmed!"
        ).assertDoesNotExist()
    }

    @Test
    fun cancelledReservationDoesNotDisplaySuccess() {
        val reservation = Reservation(
            id = "RES-002",
            status = ReservationStatus.CANCELLED
        )

        rule.setContent {
            ReservationConfirmationScreen(
                result = BookingResult.Success(
                    reservation,
                    "Pine Lake Campground"
                ),
                onDoneClick = {}
            )
        }

        rule.onNodeWithText(
            "Reservation Confirmed!"
        ).assertDoesNotExist()

        rule.onNodeWithText(
            "Reservation could not be confirmed."
        ).assertExists()
    }

    @Test
    fun doneButtonClosesTheConfirmation() {
        var doneClicks = 0

        rule.setContent {
            ReservationConfirmationScreen(
                result = BookingResult.Failure("Selected dates are unavailable."),
                onDoneClick = { doneClicks++ }
            )
        }

        rule.onNodeWithText("Done").performClick()

        rule.runOnIdle { assertEquals(1, doneClicks) }
    }

    @Test
    fun invitationBookingShowsConfirmationAfterBooking() {
        val checkIn = LocalDate.of(2027, 6, 5)
        var doneReservationId: String? = null
        val state = BookingUiState(
            loading = false,
            details = InvitationDetails(
                lottery = Lottery(id = "lottery-1", campsiteIds = listOf("pine")),
                participationDocId = "lottery-1_entrant-1",
                participation = LotteryParticipation(
                    lotteryId = "lottery-1",
                    entrantId = "entrant-1",
                    status = ParticipationStatus.USED
                ),
                campsites = listOf(Campsite(id = "pine", name = "Pine Lake"))
            ),
            selectedCampsiteId = "pine",
            confirmation = BookingConfirmation(
                reservationId = "res-42",
                campsiteName = "Pine Lake",
                checkIn = checkIn,
                checkOut = checkIn.plusDays(2),
                guestCount = 2
            )
        )

        rule.setContent {
            InvitationBookingContent(
                state = state,
                onBack = {},
                onDone = { doneReservationId = it },
                onRetry = {},
                onSelectCampsite = {},
                onGuestCountChange = {},
                onNightTapped = {},
                onClearSelection = {},
                onBook = {},
                onMessageShown = {}
            )
        }

        rule.onNodeWithText("Reservation Confirmed!").assertIsDisplayed()
        rule.onNodeWithText("Reservation ID: res-42").assertIsDisplayed()
        rule.onNodeWithText("Campsite: Pine Lake").assertIsDisplayed()
        rule.onNodeWithText("Check-in: 2027-06-05").assertIsDisplayed()
        rule.onNodeWithText("Check-out: 2027-06-07").assertIsDisplayed()

        rule.onNodeWithText("Done").performClick()
        rule.runOnIdle { assertEquals("res-42", doneReservationId) }
    }

    @Test
    fun confirmedReservationAppearsInActiveReservations() {
        val today = LocalDate.of(2027, 6, 1)
        val confirmed = Reservation(
            id = "res-42",
            entrantId = "entrant-1",
            checkInDate = today.plusDays(4),
            checkOutDate = today.plusDays(6),
            status = ReservationStatus.CONFIRMED
        )

        val active = ActiveReservationFilter.filter(listOf(confirmed), "entrant-1", today)

        assertEquals(listOf("res-42"), active.map { it.id })
    }

    /** Moved from LotteryScreenTest: the used invitation shows the booked reservation. */
    @Test
    fun confirmed_showsReservationDetails() {
        rule.setContent {
            LotteryBookingConfirmedScreen(
                lotteryName = "Test Lake Lottery",
                lotteryCode = "LOT-999",
                campsiteName = "Test Lake",
                reservation = Reservation(id = "res-1", campsiteId = "c1", guestCount = 2),
                onBack = {}
            )
        }

        rule.onNodeWithText("Invitation Used").assertIsDisplayed()
        rule.onNodeWithText("You're booked!").assertIsDisplayed()
        rule.onNodeWithText("Campsite: Test Lake").assertIsDisplayed()
        rule.onNodeWithText("Guests: 2").assertIsDisplayed()
        rule.onNodeWithText("Reservation ID: res-1").assertIsDisplayed()
    }
}
