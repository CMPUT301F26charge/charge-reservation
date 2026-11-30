// User story: US 02.04.04 (#36) - As a campsite owner, I want to set a booking period.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.lottery.CreateLotteryScreen
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.repository.LotteryRepository
import com.charge.reservation.ui.CampsiteDetailsScreen
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tests the booking period (earliest check-in and latest checkout): checkout
 * must follow check-in, the period must start after the booking deadline,
 * and entrants can see the period on the campsite page.
 */
@RunWith(AndroidJUnit4::class)
class BookingPeriodTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val pine = Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake")

    private val saved = Lottery(
        id = "lottery-1",
        ownerId = "owner-1",
        campsiteIds = listOf("pine"),
        registrationStartAt = Instant.parse("2027-06-02T01:30:25Z"),
        registrationEndAt = Instant.parse("2027-06-04T01:30:00Z"),
        bookingDeadline = Instant.parse("2027-06-05T02:45:30Z"),
        bookingStartDate = LocalDate.of(2027, 6, 5),
        bookingEndDate = LocalDate.of(2027, 6, 7),
        timeZone = ZoneId.of("America/Edmonton"),
        winnerCount = 2
    )

    private fun show(lottery: Lottery) {
        composeRule.setContent {
            ChargeReservationTheme {
                CreateLotteryScreen(
                    campsite = pine,
                    availableCampsites = listOf(pine),
                    lotteryId = lottery.id,
                    isSaving = false,
                    errorMessage = "",
                    savedLottery = lottery,
                    onCreateLottery = {}
                )
            }
        }
    }

    @Test
    fun savedBookingPeriodIsShown() {
        show(saved)

        composeRule.onNodeWithText("Earliest check-in: 2027-06-05").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Latest checkout: 2027-06-07").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun checkoutMustBeAfterCheckIn() {
        show(saved.copy(bookingEndDate = saved.bookingStartDate))

        composeRule.onNodeWithText("Checkout must be after check-in.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun bookingMustNotBeginBeforeTheDeadline() {
        // Check-in on June 4 (Edmonton) begins before the June 4, 8:45 PM deadline.
        show(saved.copy(bookingStartDate = LocalDate.of(2027, 6, 4)))

        composeRule.onAllNodesWithText("Deadline must be before the booking period begins.")
            .onFirst().performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun entrantsSeeTheBookingPeriod() {
        composeRule.setContent {
            CampsiteDetailsScreen(campsite = pine, onBack = {}, lottery = saved)
        }

        composeRule.onNodeWithText("Earliest check-in:", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Latest check-out:", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Earliest check-in: Not set").assertDoesNotExist()
    }

    @Test
    fun repositoryRejectsAnInvalidBookingPeriod() {
        fun error(lottery: Lottery): String? {
            var message: String? = null
            LotteryRepository().createLottery(lottery, onSuccess = {}, onFailure = { message = it.message })
            return message
        }

        assertEquals("Select the earliest check-in date.", error(saved.copy(bookingStartDate = null)))
        assertEquals("Select the latest checkout date.", error(saved.copy(bookingEndDate = null)))
        assertEquals("Checkout must be after check-in.", error(saved.copy(bookingEndDate = saved.bookingStartDate)))
        assertEquals(
            "Deadline must be before the booking period begins.",
            error(saved.copy(bookingStartDate = LocalDate.of(2027, 6, 4)))
        )
    }
}
