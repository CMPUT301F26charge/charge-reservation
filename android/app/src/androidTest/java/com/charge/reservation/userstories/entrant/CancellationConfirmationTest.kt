// User story: US 01.07.02 (#19) - As an entrant, I want to receive confirmation of my campsite
// cancellation by notification or downloadable CSV.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.reservation.PastReservationsScreen
import com.charge.reservation.reservation.ReservationCsv
import com.charge.reservation.reservation.ReservationDetailsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

/**
 * Tests the cancellation confirmation CSV (moved from the CancellationCsvTest
 * unit test) and the confirmation download and cancelled history
 * (moved from CancellationConfirmationScreenTest).
 */
@RunWith(AndroidJUnit4::class)
class CancellationConfirmationTest {

    @get:Rule
    val composeRule = createComposeRule()

    // ------------------------------------------------------------------
    // Confirmation CSV (moved from CancellationCsvTest)
    // ------------------------------------------------------------------

    private val cancelledReservation = Reservation(
        id = "res-1",
        campsiteId = "site-1",
        entrantId = "entrant-1",
        checkInDate = LocalDate.of(2026, 12, 10),
        checkOutDate = LocalDate.of(2026, 12, 12),
        status = ReservationStatus.CANCELLED,
        statusChangedAt = Instant.parse("2026-11-27T06:00:00Z")
    )

    @Test
    fun csvContainsCancellationDetails() {
        val csv = ReservationCsv.generateCancellation(
            cancelledReservation, "Pine Lake"
        )

        val expected =
            "Reservation ID,Campsite,Check-in,Check-out,Status,Cancellation Time\r\n" +
                    "\"res-1\",\"Pine Lake\",\"2026-12-10\",\"2026-12-12\"," +
                    "\"CANCELLED\",\"2026-11-27T06:00:00Z\"\r\n"

        assertEquals(expected, csv)
    }

    @Test(expected = IllegalArgumentException::class)
    fun confirmedReservationCannotGenerateConfirmation() {
        ReservationCsv.generateCancellation(
            cancelledReservation.copy(
                status = ReservationStatus.CONFIRMED
            ),
            "Pine Lake"
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectedReservationCannotGenerateConfirmation() {
        ReservationCsv.generateCancellation(
            cancelledReservation.copy(
                status = ReservationStatus.REJECTED
            ),
            "Pine Lake"
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun missingCancellationTimeIsRejected() {
        ReservationCsv.generateCancellation(
            cancelledReservation.copy(statusChangedAt = null),
            "Pine Lake"
        )
    }

    @Test
    fun campsiteNameWithSpecialCharactersIsEscaped() {
        val csv = ReservationCsv.generateCancellation(
            cancelledReservation,
            "Pine Lake, \"North\""
        )

        assertTrue(
            csv.contains("\"Pine Lake, \"\"North\"\"\"")
        )
    }

    // ------------------------------------------------------------------
    // Confirmation download and history (moved from CancellationConfirmationScreenTest)
    // ------------------------------------------------------------------

    private val reservation = Reservation(
        id = "res-1",
        campsiteId = "site-1",
        entrantId = "entrant-1",
        checkInDate = LocalDate.now().plusDays(5),
        checkOutDate = LocalDate.now().plusDays(7),
        guestCount = 2,
        status = ReservationStatus.CANCELLED,
        statusChangedAt = Instant.parse("2026-11-27T06:00:00Z")
    )

    @Test
    fun cancelledReservationOffersConfirmationDownload() {
        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = reservation,
                campsiteName = "Pine Lake",
                allowCsvExport = true,
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText(
            "Download Cancellation Confirmation"
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun cancelledReservationShowsWhenItWasCancelled() {
        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = reservation,
                campsiteName = "Pine Lake",
                allowCsvExport = true,
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Cancelled on: 2026-11-27T06:00:00Z")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Status: CANCELLED").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun confirmedReservationDoesNotOfferConfirmation() {
        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = reservation.copy(
                    status = ReservationStatus.CONFIRMED
                ),
                campsiteName = "Pine Lake",
                allowCsvExport = true,
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText(
            "Download Cancellation Confirmation"
        ).assertDoesNotExist()
    }

    @Test
    fun missingCancellationTimePreventsDownload() {
        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = reservation.copy(
                    statusChangedAt = null
                ),
                campsiteName = "Pine Lake",
                allowCsvExport = true,
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText(
            "Download Cancellation Confirmation"
        ).assertDoesNotExist()
    }

    @Test
    fun cancelledReservationCanBeOpened() {
        var selectedId = ""

        composeRule.setContent {
            PastReservationsScreen(
                entrantId = "entrant-1",
                reservations = listOf(reservation),
                campsiteNames = mapOf("site-1" to "Pine Lake"),
                showCancelled = true,
                onReservationClick = {
                    selectedId = it
                },
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("My Cancelled Reservations")
            .assertIsDisplayed()

        composeRule.onNodeWithText("Pine Lake")
            .performClick()

        composeRule.runOnIdle {
            assertEquals("res-1", selectedId)
        }
    }

    @Test
    fun otherEntrantsCancelledReservationsAreExcluded() {
        composeRule.setContent {
            PastReservationsScreen(
                entrantId = "entrant-2",
                reservations = listOf(reservation),
                campsiteNames = mapOf("site-1" to "Pine Lake"),
                showCancelled = true,
                onReservationClick = {},
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText(
            "You have no cancelled reservations."
        ).assertIsDisplayed()

        composeRule.onNodeWithText("Pine Lake")
            .assertDoesNotExist()
    }
}
