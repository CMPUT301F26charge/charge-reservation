// User story: US 02.08.01 (#45) - As a campsite owner, I want to reject a reservation.
//
// Coverage note: the "Reject reservation" button lives in OwnerReservationsScreen, which reads
// reservations from Firestore, and ReservationRepository.rejectReservation writes to Firestore.
// This file tests the capacity released by a rejection (cases moved from
// ReservationCancellationTest) and what the entrant sees for a rejected reservation.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.notifications.lotterynotifications.LotteryBookingConfirmedScreen
import com.charge.reservation.owner.OwnerReservationCategory
import com.charge.reservation.owner.OwnerReservationFilter
import com.charge.reservation.reservation.ActiveReservationFilter
import com.charge.reservation.reservation.ReservationCancellation
import com.charge.reservation.reservation.ReservationDetailsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

/** Tests the effects of an owner rejecting a reservation. */
@RunWith(AndroidJUnit4::class)
class RejectReservationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 11, 28)

    private val rejected = Reservation(
        id = "res-1",
        campsiteId = "pine",
        entrantId = "entrant-1",
        checkInDate = today.plusDays(5),
        checkOutDate = today.plusDays(7),
        guestCount = 3,
        status = ReservationStatus.REJECTED,
        statusChangedAt = Instant.parse("2026-11-28T18:00:00Z"),
        statusChangeReason = "Campsite closed for maintenance"
    )

    // ------------------------------------------------------------------
    // Released capacity (moved from ReservationCancellationTest)
    // ------------------------------------------------------------------

    @Test
    fun rejectionRestoresGuestCapacity() {
        assertEquals(
            4L,
            ReservationCancellation.restoredBookedGuests(7L, 10L, 3)
        )
    }

    @Test
    fun rejectionCanRestoreAllBookedCapacity() {
        assertEquals(
            0L,
            ReservationCancellation.restoredBookedGuests(3L, 10L, 3)
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectionCannotProduceNegativeBookedGuests() {
        ReservationCancellation.restoredBookedGuests(2L, 10L, 3)
    }

    @Test(expected = IllegalArgumentException::class)
    fun inconsistentCapacityPreventsRejection() {
        ReservationCancellation.restoredBookedGuests(11L, 10L, 3)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidGuestCountPreventsAvailabilityRestoration() {
        ReservationCancellation.restoredBookedGuests(5L, 10L, 0)
    }

    @Test
    fun rejectedNightsAreReleased() {
        assertEquals(
            listOf(today.plusDays(5), today.plusDays(6)),
            ReservationCancellation.bookedNights(rejected.checkInDate!!, rejected.checkOutDate!!)
        )
    }

    // ------------------------------------------------------------------
    // Where a rejected reservation appears
    // ------------------------------------------------------------------

    @Test
    fun rejectedReservationMovesToTheOwnersCancelledList() {
        assertTrue(OwnerReservationFilter.filter(listOf(rejected), OwnerReservationCategory.ACTIVE, today).isEmpty())
        assertEquals(
            listOf(rejected),
            OwnerReservationFilter.filter(listOf(rejected), OwnerReservationCategory.CANCELLED, today)
        )
    }

    @Test
    fun rejectedReservationLeavesTheEntrantsActiveList() {
        assertTrue(ActiveReservationFilter.filter(listOf(rejected), "entrant-1", today).isEmpty())
    }

    @Test
    fun rejectedReservationCannotBeCancelledByTheEntrant() {
        assertFalse(ReservationCancellation.canCancel(rejected, "entrant-1", today))
    }

    @Test
    fun entrantSeesTheRejectionAndReason() {
        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = rejected,
                campsiteName = "Pine Lake",
                entrantId = "entrant-1",
                onCancelReservation = { _, _, _ -> },
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Status: REJECTED").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Rejected on: 2026-11-28T18:00:00Z").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Reason: Campsite closed for maintenance").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cancel Reservation").assertDoesNotExist()
    }

    @Test
    fun usedInvitationShowsTheReservationWasRejected() {
        composeRule.setContent {
            LotteryBookingConfirmedScreen(
                lotteryName = "Pine Lake Lottery",
                lotteryCode = "LOT-123",
                campsiteName = "Pine Lake",
                reservation = rejected,
                onBack = {}
            )
        }

        composeRule.onNodeWithText("Reservation rejected").assertIsDisplayed()
    }
}
