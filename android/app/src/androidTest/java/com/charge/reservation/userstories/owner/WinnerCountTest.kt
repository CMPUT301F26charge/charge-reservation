// User story: US 02.04.05 (#37) - As a campsite owner, I want to set the number of lottery winners.
// The draw selecting that many entrants (or everyone, if there are fewer) is covered by
// functions/lotteryDraw.test.js.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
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
 * Tests that the winner count must be a positive whole number, and that
 * entrants can see it on the campsite page.
 */
@RunWith(AndroidJUnit4::class)
class WinnerCountTest {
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

    private var submitted: Lottery? = null

    private fun showAndEnterWinners(value: String) {
        composeRule.setContent {
            ChargeReservationTheme {
                CreateLotteryScreen(
                    campsite = pine,
                    availableCampsites = listOf(pine),
                    lotteryId = saved.id,
                    isSaving = false,
                    errorMessage = "",
                    savedLottery = saved,
                    onCreateLottery = { submitted = it }
                )
            }
        }

        composeRule.onNodeWithText("Number of winners").performScrollTo().performTextReplacement(value)
    }

    @Test
    fun positiveWholeNumberIsSaved() {
        showAndEnterWinners("3")

        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsEnabled().performClick()

        composeRule.runOnIdle { assertEquals(3, submitted?.winnerCount) }
    }

    @Test
    fun zeroIsRejected() {
        showAndEnterWinners("0")

        composeRule.onAllNodesWithText("Enter a whole number greater than zero.")
            .onFirst().assertExists()
        composeRule.onNodeWithText("Enter a whole number of winners greater than zero.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun negativeAndFractionalValuesAreRejected() {
        showAndEnterWinners("-2")
        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithText("Number of winners").performScrollTo().performTextReplacement("1.5")
        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun blankIsRejected() {
        showAndEnterWinners("")

        composeRule.onNodeWithText("Enter a whole number of winners greater than zero.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun entrantsSeeTheNumberOfWinners() {
        composeRule.setContent {
            CampsiteDetailsScreen(campsite = pine, onBack = {}, lottery = saved)
        }

        composeRule.onNodeWithText("Number of winners: 2").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun repositoryRejectsMissingOrZeroWinners() {
        fun error(lottery: Lottery): String? {
            var message: String? = null
            LotteryRepository().createLottery(lottery, onSuccess = {}, onFailure = { message = it.message })
            return message
        }

        assertEquals("Enter the number of winners.", error(saved.copy(winnerCount = null)))
        assertEquals("Winner count must be greater than zero.", error(saved.copy(winnerCount = 0)))
    }
}
