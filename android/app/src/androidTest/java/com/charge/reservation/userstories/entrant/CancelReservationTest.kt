// User story: US 01.07.01 (#18) - As an entrant, I want to cancel my campsite reservation.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.reservation.ReservationCancellation
import com.charge.reservation.reservation.ReservationDetailsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests cancellation eligibility and the nights released by a cancellation
 * (moved from the ReservationCancellationTest unit test), and the cancellation
 * interface (moved from ReservationCancellationScreenTest).
 */
@RunWith(AndroidJUnit4::class)
class CancelReservationTest {

    @get:Rule
    val composeRule = createComposeRule()

    // ------------------------------------------------------------------
    // Eligibility and released nights (moved from ReservationCancellationTest)
    // ------------------------------------------------------------------

    private val today = LocalDate.of(2026, 11, 26)

    private val reservation = Reservation(
        id = "res-1",
        entrantId = "entrant-1",
        campsiteId = "site-1",
        checkInDate = LocalDate.of(2026, 12, 10),
        checkOutDate = LocalDate.of(2026, 12, 12),
        guestCount = 3,
        status = ReservationStatus.CONFIRMED
    )

    @Test
    fun ownerCanCancelUpcomingReservation() {
        assertTrue(
            ReservationCancellation.canCancel(
                reservation, "entrant-1", today
            )
        )
    }

    @Test
    fun otherEntrantCannotCancelReservation() {
        assertFalse(
            ReservationCancellation.canCancel(
                reservation, "entrant-2", today
            )
        )
    }

    @Test
    fun cancelledReservationCannotBeCancelledAgain() {
        val cancelled = reservation.copy(
            status = ReservationStatus.CANCELLED
        )

        assertFalse(
            ReservationCancellation.canCancel(
                cancelled, "entrant-1", today
            )
        )
    }

    @Test
    fun rejectedReservationCannotBeCancelled() {
        val rejected = reservation.copy(
            status = ReservationStatus.REJECTED
        )

        assertFalse(
            ReservationCancellation.canCancel(
                rejected, "entrant-1", today
            )
        )
    }

    @Test
    fun pastReservationCannotBeCancelled() {
        val past = reservation.copy(
            checkInDate = today.minusDays(5),
            checkOutDate = today.minusDays(3)
        )

        assertFalse(
            ReservationCancellation.canCancel(
                past, "entrant-1", today
            )
        )
    }

    @Test
    fun reservationStartingTodayCannotBeCancelled() {
        val current = reservation.copy(
            checkInDate = today
        )

        assertFalse(
            ReservationCancellation.canCancel(
                current, "entrant-1", today
            )
        )
    }

    @Test
    fun invalidGuestCountPreventsCancellation() {
        val invalid = reservation.copy(guestCount = 0)

        assertFalse(
            ReservationCancellation.canCancel(
                invalid, "entrant-1", today
            )
        )
    }

    @Test
    fun missingDatesPreventCancellation() {
        val invalid = reservation.copy(checkInDate = null)

        assertFalse(
            ReservationCancellation.canCancel(
                invalid, "entrant-1", today
            )
        )
    }

    @Test
    fun blankEntrantIdCannotCancel() {
        assertFalse(
            ReservationCancellation.canCancel(
                reservation.copy(entrantId = ""), "", today
            )
        )
    }

    @Test
    fun bookedNightsExcludeCheckoutDate() {
        val nights = ReservationCancellation.bookedNights(
            LocalDate.of(2026, 12, 10),
            LocalDate.of(2026, 12, 12)
        )

        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 11)
            ),
            nights
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidDateRangeIsRejected() {
        ReservationCancellation.bookedNights(today, today)
    }

    // ------------------------------------------------------------------
    // Cancellation interface (moved from ReservationCancellationScreenTest)
    // ------------------------------------------------------------------

    private val upcoming = Reservation(
        id = "res-1",
        campsiteId = "site-1",
        entrantId = "entrant-1",
        checkInDate = LocalDate.now().plusDays(5),
        checkOutDate = LocalDate.now().plusDays(7),
        guestCount = 2
    )

    @Test
    fun cancelButtonIsDisplayed() {
        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = upcoming,
                campsiteName = "Pine Lake",
                entrantId = "entrant-1",
                onCancelReservation = { _, _, _ -> },
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Cancel Reservation")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun cancellationRequiresConfirmation() {
        var cancelCount = 0

        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = upcoming,
                campsiteName = "Pine Lake",
                entrantId = "entrant-1",
                onCancelReservation = { _, _, _ ->
                    cancelCount++
                },
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Cancel Reservation")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithText("Cancel Reservation?")
            .assertIsDisplayed()

        composeRule.onNodeWithText("Keep Reservation")
            .performClick()

        composeRule.onNodeWithText("Cancel Reservation?")
            .assertDoesNotExist()

        composeRule.runOnIdle {
            assertEquals(0, cancelCount)
        }
    }

    @Test
    fun successfulCancellationShowsMessage() {
        var cancelledId = ""

        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = upcoming,
                campsiteName = "Pine Lake",
                entrantId = "entrant-1",
                onCancelReservation = { id, onSuccess, _ ->
                    cancelledId = id
                    onSuccess()
                },
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Cancel Reservation")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithText("Confirm Cancellation")
            .performClick()

        composeRule.onNodeWithText(
            "Reservation cancelled successfully."
        ).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Cancel Reservation")
            .assertDoesNotExist()

        composeRule.runOnIdle {
            assertEquals("res-1", cancelledId)
        }
    }

    @Test
    fun failedCancellationShowsError() {
        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = upcoming,
                campsiteName = "Pine Lake",
                entrantId = "entrant-1",
                onCancelReservation = { _, _, onFailure ->
                    onFailure(Exception("Test failure"))
                },
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Cancel Reservation")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithText("Confirm Cancellation")
            .performClick()

        composeRule.onNodeWithText(
            "Unable to cancel reservation."
        ).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Cancel Reservation")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun otherEntrantCannotCancelReservationFromTheScreen() {
        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = upcoming,
                campsiteName = "Pine Lake",
                entrantId = "entrant-2",
                onCancelReservation = { _, _, _ -> },
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Cancel Reservation")
            .assertDoesNotExist()
    }

    @Test
    fun cancelledReservationCannotBeCancelledAgainFromTheScreen() {
        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = upcoming.copy(
                    status = ReservationStatus.CANCELLED
                ),
                campsiteName = "Pine Lake",
                entrantId = "entrant-1",
                onCancelReservation = { _, _, _ -> },
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Cancel Reservation")
            .assertDoesNotExist()
    }
}
