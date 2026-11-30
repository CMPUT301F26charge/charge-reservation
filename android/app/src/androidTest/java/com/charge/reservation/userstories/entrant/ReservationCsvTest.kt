// User story: US 01.05.02 (#15) - As an entrant, I want to receive my reservation by notification
// or downloadable CSV.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.reservation.ReservationCsv
import com.charge.reservation.reservation.ReservationDetailsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests reservation CSV generation and the download button on the
 * reservation details screen. Combines the former ReservationCsvTest
 * (unit test) and ReservationCsvScreenTest.
 */
@RunWith(AndroidJUnit4::class)
class ReservationCsvTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val reservation = Reservation(
        id = "res-1",
        campsiteId = "site-1",
        entrantId = "entrant-1",
        checkInDate = LocalDate.of(2026, 11, 10),
        checkOutDate = LocalDate.of(2026, 11, 12)
    )

    // ------------------------------------------------------------------
    // CSV content (moved from the ReservationCsvTest unit test)
    // ------------------------------------------------------------------

    @Test
    fun csvContainsReservationDetails() {
        val result = ReservationCsv.generate(
            reservation, "Pine Lake"
        )

        val expected =
            "Reservation ID,Campsite,Check-in,Check-out,Status\r\n" +
                    "\"res-1\",\"Pine Lake\",\"2026-11-10\"," +
                    "\"2026-11-12\",\"CONFIRMED\"\r\n"

        assertEquals(expected, result)
    }

    @Test
    fun csvContainsCurrentStatus() {
        val cancelled = reservation.copy(
            status = ReservationStatus.CANCELLED
        )

        val result = ReservationCsv.generate(
            cancelled, "Pine Lake"
        )

        assertTrue(result.contains("\"CANCELLED\""))
    }

    @Test
    fun campsiteNameWithSpecialCharactersIsEscaped() {
        val result = ReservationCsv.generate(
            reservation, "Pine Lake, \"Alberta\""
        )

        assertTrue(
            result.contains("\"Pine Lake, \"\"Alberta\"\"\"")
        )
    }

    @Test
    fun missingDatesAreHandled() {
        val result = ReservationCsv.generate(
            reservation.copy(
                checkInDate = null,
                checkOutDate = null
            ),
            "Pine Lake"
        )

        assertTrue(result.contains("\"Pine Lake\",\"\",\"\""))
    }

    // ------------------------------------------------------------------
    // Download button (moved from ReservationCsvScreenTest)
    // ------------------------------------------------------------------

    /** Checks that the download button is available when export is allowed. */
    @Test
    fun downloadButtonIsDisplayed() {
        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = reservation.copy(guestCount = 4),
                campsiteName = "Pine Lake",
                allowCsvExport = true,
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Download CSV")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHasClickAction()
    }

    /** Checks that the download button is hidden when export is disabled. */
    @Test
    fun downloadButtonIsHiddenWhenDisabled() {
        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = reservation.copy(guestCount = 4),
                campsiteName = "Pine Lake",
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Download CSV")
            .assertDoesNotExist()
    }

    /** Checks that a missing reservation cannot be exported. */
    @Test
    fun missingReservationCannotBeExported() {
        composeRule.setContent {
            ReservationDetailsScreen(
                reservation = null,
                campsiteName = "Unknown campsite",
                allowCsvExport = true,
                onBackClick = {}
            )
        }

        composeRule.onNodeWithText("Reservation not found.")
            .assertIsDisplayed()

        composeRule.onNodeWithText("Download CSV")
            .assertDoesNotExist()
    }
}
