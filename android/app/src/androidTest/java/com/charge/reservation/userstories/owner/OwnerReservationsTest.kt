// User stories:
//   US 02.07.01 (#42) - As a campsite owner, I want to view a list of active reservations.
//   US 02.07.02 (#43) - As a campsite owner, I want to view a list of past reservations.
//   US 02.07.03 (#44) - As a campsite owner, I want to view a list of cancelled reservations.
// Combined because the three lists are tabs of one screen backed by one filter
// (OwnerReservationFilter), as in the original OwnerReservationFilterTest.
//
// Coverage note: OwnerReservationsScreen creates its own ReservationRepository and listens to
// Firestore, so the lists cannot be filled with test data; the tabs and empty states are tested
// with an owner who has no campsites, and the grouping is tested through OwnerReservationFilter.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.owner.OwnerReservationCategory
import com.charge.reservation.owner.OwnerReservationFilter
import com.charge.reservation.owner.OwnerReservationsScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests grouping an owner's reservations into active, past and cancelled
 * (cases moved from OwnerReservationFilterTest) and the reservation tabs.
 */
@RunWith(AndroidJUnit4::class)
class OwnerReservationsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 11, 28)

    private val active = Reservation(
        id = "active",
        checkInDate = today.plusDays(1),
        checkOutDate = today.plusDays(4),
        status = ReservationStatus.CONFIRMED
    )

    private val past = active.copy(
        id = "past",
        checkInDate = today.minusDays(5),
        checkOutDate = today.minusDays(1)
    )

    private val cancelled = active.copy(
        id = "cancelled",
        status = ReservationStatus.CANCELLED
    )

    private val rejected = active.copy(
        id = "rejected",
        status = ReservationStatus.REJECTED
    )

    private val reservations = listOf(
        active, past, cancelled, rejected
    )

    // ------------------------------------------------------------------
    // US 02.07.01: active reservations (moved from OwnerReservationFilterTest)
    // ------------------------------------------------------------------

    @Test
    fun activeReservationsExcludePastAndCancelled() {
        assertEquals(
            listOf(active),
            OwnerReservationFilter.filter(
                reservations,
                OwnerReservationCategory.ACTIVE,
                today
            )
        )
    }

    @Test
    fun ongoingStayIsActive() {
        val ongoing = active.copy(id = "ongoing", checkInDate = today.minusDays(1))

        assertEquals(
            listOf(ongoing),
            OwnerReservationFilter.filter(listOf(ongoing), OwnerReservationCategory.ACTIVE, today)
        )
    }

    @Test
    fun activeReservationsAreInCheckInOrder() {
        val later = active.copy(id = "later", checkInDate = today.plusDays(10), checkOutDate = today.plusDays(12))

        assertEquals(
            listOf("active", "later"),
            OwnerReservationFilter.filter(listOf(later, active), OwnerReservationCategory.ACTIVE, today)
                .map { it.id }
        )
    }

    // ------------------------------------------------------------------
    // US 02.07.02: past reservations (moved from OwnerReservationFilterTest)
    // ------------------------------------------------------------------

    @Test
    fun pastReservationsExcludeCancelledAndActive() {
        assertEquals(
            listOf(past),
            OwnerReservationFilter.filter(
                reservations,
                OwnerReservationCategory.PAST,
                today
            )
        )
    }

    @Test
    fun checkoutTodayIsPast() {
        val completed = active.copy(
            checkInDate = today.minusDays(2),
            checkOutDate = today
        )

        assertEquals(
            listOf(completed),
            OwnerReservationFilter.filter(
                listOf(completed),
                OwnerReservationCategory.PAST,
                today
            )
        )
    }

    // ------------------------------------------------------------------
    // US 02.07.03: cancelled reservations (moved from OwnerReservationFilterTest)
    // ------------------------------------------------------------------

    @Test
    fun cancelledReservationsIncludeRejected() {
        assertEquals(
            listOf(cancelled, rejected),
            OwnerReservationFilter.filter(
                reservations,
                OwnerReservationCategory.CANCELLED,
                today
            )
        )
    }

    @Test
    fun cancelledPastStaysStayInTheCancelledList() {
        val cancelledPast = past.copy(id = "cancelled-past", status = ReservationStatus.CANCELLED)

        assertEquals(
            emptyList<Reservation>(),
            OwnerReservationFilter.filter(listOf(cancelledPast), OwnerReservationCategory.PAST, today)
        )
        assertEquals(
            listOf(cancelledPast),
            OwnerReservationFilter.filter(listOf(cancelledPast), OwnerReservationCategory.CANCELLED, today)
        )
    }

    @Test
    fun emptyReservationsReturnEmptyList() {
        OwnerReservationCategory.entries.forEach { category ->
            assertEquals(
                emptyList<Reservation>(),
                OwnerReservationFilter.filter(
                    emptyList(),
                    category,
                    today
                )
            )
        }
    }

    // ------------------------------------------------------------------
    // Reservation tabs
    // ------------------------------------------------------------------

    @Test
    fun tabsSwitchBetweenTheThreeLists() {
        composeRule.setContent {
            OwnerReservationsScreen(ownerId = "owner-1", campsites = emptyList())
        }

        composeRule.onNodeWithText("Owner reservations").assertIsDisplayed()
        composeRule.onNodeWithText("No active reservations.").assertIsDisplayed()

        composeRule.onNodeWithText("Past").performClick()
        composeRule.onNodeWithText("No past reservations.").assertIsDisplayed()

        composeRule.onNodeWithText("Cancelled").performClick()
        composeRule.onNodeWithText("No cancelled or rejected reservations.").assertIsDisplayed()

        composeRule.onNodeWithText("Active").performClick()
        composeRule.onNodeWithText("No active reservations.").assertIsDisplayed()
    }
}
