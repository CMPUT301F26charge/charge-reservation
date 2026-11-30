// User story: US 01.06.01 (#16) - As an entrant, I want to view a list of my active reservations.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.reservation.ActiveReservationFilter
import com.charge.reservation.reservation.ActiveReservationsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests filtering of an entrant's active reservations (moved from the
 * ActiveReservationFilterTest unit test) and the active reservations screen.
 */
@RunWith(AndroidJUnit4::class)
class ActiveReservationsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 11, 5)

    /**
     * Creates a reservation with configurable test values.
     */
    private fun reservation(
        id: String,
        entrantId: String = "entrant-1",
        status: ReservationStatus = ReservationStatus.CONFIRMED,
        checkOutDate: LocalDate? = today.plusDays(3)
    ): Reservation {
        return Reservation(
            id = id,
            entrantId = entrantId,
            status = status,
            checkInDate = today,
            checkOutDate = checkOutDate
        )
    }

    // ------------------------------------------------------------------
    // Filtering (moved from ActiveReservationFilterTest)
    // ------------------------------------------------------------------

    @Test
    fun upcomingConfirmedReservationIsIncluded() {
        val result = ActiveReservationFilter.filter(
            listOf(reservation("res-1")),
            "entrant-1",
            today
        )

        assertEquals(1, result.size)
        assertEquals("res-1", result.first().id)
    }

    @Test
    fun ongoingReservationIsIncluded() {
        val ongoing = reservation(
            id = "res-2",
            checkOutDate = today.plusDays(1)
        ).copy(checkInDate = today.minusDays(2))

        val result = ActiveReservationFilter.filter(
            listOf(ongoing),
            "entrant-1",
            today
        )

        assertEquals(1, result.size)
    }

    @Test
    fun completedReservationIsExcluded() {
        val result = ActiveReservationFilter.filter(
            listOf(reservation("res-3", checkOutDate = today.minusDays(1))),
            "entrant-1",
            today
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun cancelledAndRejectedReservationsAreExcluded() {
        val records = listOf(
            reservation("res-4", status = ReservationStatus.CANCELLED),
            reservation("res-5", status = ReservationStatus.REJECTED)
        )

        val result = ActiveReservationFilter.filter(records, "entrant-1", today)

        assertTrue(result.isEmpty())
    }

    @Test
    fun anotherEntrantsReservationIsExcluded() {
        val result = ActiveReservationFilter.filter(
            listOf(reservation("res-6", entrantId = "entrant-2")),
            "entrant-1",
            today
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun missingCheckoutDateIsExcluded() {
        val result = ActiveReservationFilter.filter(
            listOf(reservation("res-7", checkOutDate = null)),
            "entrant-1",
            today
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun checkoutTodayIsExcluded() {
        val result = ActiveReservationFilter.filter(
            listOf(reservation("res-8", checkOutDate = today)),
            "entrant-1",
            today
        )

        assertTrue(result.isEmpty())
    }

    // ------------------------------------------------------------------
    // Active reservations screen
    // ------------------------------------------------------------------

    @Test
    fun activeReservationShowsCampsiteDatesAndStatus() {
        composeRule.setContent {
            ActiveReservationsScreen(
                entrantId = "entrant-1",
                reservations = listOf(reservation("res-1").copy(campsiteId = "site-1")),
                campsiteNames = mapOf("site-1" to "Pine Lake"),
                onReservationClick = {},
                today = today,
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("My Active Reservations").assertIsDisplayed()
        composeRule.onNodeWithText("Pine Lake").assertIsDisplayed()
        composeRule.onNodeWithText("Reservation: res-1").assertIsDisplayed()
        composeRule.onNodeWithText("Check-in: 2026-11-05").assertIsDisplayed()
        composeRule.onNodeWithText("Check-out: 2026-11-08").assertIsDisplayed()
        composeRule.onNodeWithText("Status: CONFIRMED").assertIsDisplayed()
    }

    @Test
    fun selectingAReservationOpensItsDetails() {
        var selectedId = ""

        composeRule.setContent {
            ActiveReservationsScreen(
                entrantId = "entrant-1",
                reservations = listOf(reservation("res-1").copy(campsiteId = "site-1")),
                campsiteNames = mapOf("site-1" to "Pine Lake"),
                onReservationClick = { selectedId = it },
                today = today,
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Pine Lake").performClick()

        composeRule.runOnIdle { assertEquals("res-1", selectedId) }
    }

    @Test
    fun cancelledAndCompletedReservationsAreNotListed() {
        composeRule.setContent {
            ActiveReservationsScreen(
                entrantId = "entrant-1",
                reservations = listOf(
                    reservation("res-cancelled", status = ReservationStatus.CANCELLED),
                    reservation("res-done", checkOutDate = today.minusDays(1))
                ),
                campsiteNames = emptyMap(),
                onReservationClick = {},
                today = today,
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("You have no active reservations.").assertIsDisplayed()
        composeRule.onNodeWithText("Reservation: res-cancelled").assertDoesNotExist()
        composeRule.onNodeWithText("Reservation: res-done").assertDoesNotExist()
    }

    @Test
    fun unknownCampsiteShowsUnavailable() {
        composeRule.setContent {
            ActiveReservationsScreen(
                entrantId = "entrant-1",
                reservations = listOf(reservation("res-1").copy(campsiteId = "site-9")),
                campsiteNames = emptyMap(),
                onReservationClick = {},
                today = today,
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Campsite unavailable").assertIsDisplayed()
    }

    @Test
    fun pastAndCancelledListsCanBeOpened() {
        var pastClicks = 0
        var cancelledClicks = 0

        composeRule.setContent {
            ActiveReservationsScreen(
                entrantId = "entrant-1",
                reservations = emptyList(),
                campsiteNames = emptyMap(),
                onReservationClick = {},
                today = today,
                onPastReservationsClick = { pastClicks++ },
                onCancelledReservationsClick = { cancelledClicks++ },
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("View Past Reservations").performClick()
        composeRule.onNodeWithText("View Cancelled Reservations").performClick()

        composeRule.runOnIdle {
            assertEquals(1, pastClicks)
            assertEquals(1, cancelledClicks)
        }
    }
}
