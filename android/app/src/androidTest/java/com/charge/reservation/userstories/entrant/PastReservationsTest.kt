// User story: US 01.06.02 (#17) - As an entrant, I want to view a list of my past reservations.
package com.charge.reservation.userstories.entrant

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.reservation.PastReservationFilter
import com.charge.reservation.reservation.PastReservationsScreen
import com.charge.reservation.reservation.ReservationDetailsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests filtering of past reservations (moved from the PastReservationFilterTest
 * unit test) and the past reservations screen (moved from PastReservationsScreenTest).
 */
@RunWith(AndroidJUnit4::class)
class PastReservationsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 11, 26)

    /**
     * Creates a reservation with configurable test values.
     */
    private fun reservation(
        id: String,
        entrantId: String = "entrant-1",
        status: ReservationStatus = ReservationStatus.CONFIRMED,
        checkInDate: LocalDate = today.minusDays(5),
        checkOutDate: LocalDate? = today.minusDays(2)
    ): Reservation {
        return Reservation(
            id = id,
            entrantId = entrantId,
            status = status,
            checkInDate = checkInDate,
            checkOutDate = checkOutDate
        )
    }

    // ------------------------------------------------------------------
    // Filtering (moved from PastReservationFilterTest)
    // ------------------------------------------------------------------

    @Test
    fun completedReservationIsIncluded() {
        val result = PastReservationFilter.filter(
            listOf(reservation("res-1")),
            "entrant-1",
            today
        )

        assertEquals(1, result.size)
        assertEquals("res-1", result.first().id)
    }

    @Test
    fun upcomingAndOngoingReservationsAreExcluded() {
        val records = listOf(
            reservation(
                "res-2",
                checkInDate = today.plusDays(1),
                checkOutDate = today.plusDays(3)
            ),
            reservation(
                "res-3",
                checkOutDate = today.plusDays(1)
            )
        )

        val result = PastReservationFilter.filter(
            records, "entrant-1", today
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun cancelledAndRejectedReservationsAreExcluded() {
        val records = listOf(
            reservation("res-4", status = ReservationStatus.CANCELLED),
            reservation("res-5", status = ReservationStatus.REJECTED)
        )

        val result = PastReservationFilter.filter(
            records, "entrant-1", today
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun anotherEntrantsReservationIsExcluded() {
        val result = PastReservationFilter.filter(
            listOf(reservation("res-6", entrantId = "entrant-2")),
            "entrant-1",
            today
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun missingCheckoutDateIsExcluded() {
        val result = PastReservationFilter.filter(
            listOf(reservation("res-7", checkOutDate = null)),
            "entrant-1",
            today
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun checkoutTodayIsIncluded() {
        val result = PastReservationFilter.filter(
            listOf(reservation("res-8", checkOutDate = today)),
            "entrant-1",
            today
        )

        assertEquals(1, result.size)
    }

    // ------------------------------------------------------------------
    // Past reservations screen (moved from PastReservationsScreenTest)
    // ------------------------------------------------------------------

    private val pastReservation = Reservation(
        id = "res-1",
        campsiteId = "site-1",
        entrantId = "entrant-1",
        checkInDate = today.minusDays(5),
        checkOutDate = today.minusDays(3),
        guestCount = 4
    )

    /** Checks that past reservation information is displayed. */
    @Test
    fun pastReservationIsDisplayed() {
        composeRule.setContent {
            PastReservationsScreen(
                entrantId = "entrant-1",
                reservations = listOf(pastReservation),
                campsiteNames = mapOf("site-1" to "Pine Lake"),
                onReservationClick = {},
                today = today,
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Pine Lake").assertIsDisplayed()
        composeRule.onNodeWithText("Reservation: res-1").assertIsDisplayed()
        composeRule.onNodeWithText("Check-in: 2026-11-21").assertIsDisplayed()
        composeRule.onNodeWithText("Check-out: 2026-11-23").assertIsDisplayed()
    }

    /** Checks that selecting a reservation can open its details. */
    @Test
    fun openPastReservationDetails() {
        composeRule.setContent {
            val selected = remember {
                mutableStateOf(false)
            }

            if (selected.value) {
                ReservationDetailsScreen(
                    reservation = pastReservation,
                    campsiteName = "Pine Lake",
                    onBackClick = { selected.value = false }
                )
            } else {
                PastReservationsScreen(
                    entrantId = "entrant-1",
                    reservations = listOf(pastReservation),
                    campsiteNames = mapOf("site-1" to "Pine Lake"),
                    onReservationClick = {
                        selected.value = it == pastReservation.id
                    },
                    today = today,
                    onBackClick = {}
                )
            }
        }

        composeRule.onNodeWithText("Pine Lake").performClick()
        composeRule.onNodeWithText("Reservation Details").assertIsDisplayed()
        composeRule.onNodeWithText("Reservation ID: res-1").assertIsDisplayed()

        composeRule.onNodeWithText("Back").performClick()
        composeRule.onNodeWithText("My Past Reservations").assertIsDisplayed()
    }

    /** Checks the empty-state message and back button. */
    @Test
    fun emptyPastReservations() {
        var backClicked = false

        composeRule.setContent {
            PastReservationsScreen(
                entrantId = "entrant-1",
                reservations = emptyList(),
                campsiteNames = emptyMap(),
                onReservationClick = {},
                today = today,
                onBackClick = { backClicked = true }
            )
        }

        composeRule.onNodeWithText(
            "You have no past reservations."
        ).assertIsDisplayed()

        composeRule.onNodeWithText("Back").performClick()

        composeRule.runOnIdle {
            assertTrue(backClicked)
        }
    }

    @Test
    fun upcomingAndCancelledStaysAreNotListedAsPast() {
        composeRule.setContent {
            PastReservationsScreen(
                entrantId = "entrant-1",
                reservations = listOf(
                    pastReservation.copy(id = "res-upcoming",
                        checkInDate = today.plusDays(2), checkOutDate = today.plusDays(4)),
                    pastReservation.copy(id = "res-cancelled", status = ReservationStatus.CANCELLED)
                ),
                campsiteNames = mapOf("site-1" to "Pine Lake"),
                onReservationClick = {},
                today = today,
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("You have no past reservations.").assertIsDisplayed()
        composeRule.onNodeWithText("Pine Lake").assertDoesNotExist()
    }
}
