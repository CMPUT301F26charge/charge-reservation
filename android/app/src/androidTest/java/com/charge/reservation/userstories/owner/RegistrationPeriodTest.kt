// User story: US 02.04.03 (#35) - As a campsite owner, I want to set a registration period.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.LotteryButtonState
import com.charge.reservation.lottery.CreateLotteryScreen
import com.charge.reservation.lotteryButtonState
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.repository.LotteryRepository
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tests the registration opening and closing times: how they are shown in
 * the lottery's time zone, that closing must follow opening, and that
 * entrants can only join inside the saved window.
 */
@RunWith(AndroidJUnit4::class)
class RegistrationPeriodTest {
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
    fun savedPeriodIsShownInTheLotteryTimeZone() {
        show(saved)

        composeRule.onNodeWithText("Registration opens: 2027-06-01").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Opening time: 19:30").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Registration closes: 2027-06-03").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Closing time: 19:30").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun closingBeforeOpeningIsRejected() {
        show(saved.copy(registrationEndAt = Instant.parse("2027-06-01T01:30:00Z")))

        composeRule.onNodeWithText("Closing time must be after opening time.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Registration must close after it opens.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun entrantsCanOnlyJoinDuringTheSavedWindow() {
        val opens = saved.registrationStartAt!!
        val closes = saved.registrationEndAt!!

        assertEquals(LotteryButtonState.UNAVAILABLE, lotteryButtonState(saved, null, 0, opens.minusSeconds(1)))
        assertEquals(LotteryButtonState.JOIN, lotteryButtonState(saved, null, 0, opens))
        assertEquals(LotteryButtonState.JOIN, lotteryButtonState(saved, null, 0, closes.minusSeconds(1)))
        assertEquals(LotteryButtonState.UNAVAILABLE, lotteryButtonState(saved, null, 0, closes))
    }

    @Test
    fun repositoryRejectsAMissingOrBackwardsPeriod() {
        fun error(lottery: Lottery): String? {
            var message: String? = null
            LotteryRepository().createLottery(lottery, onSuccess = {}, onFailure = { message = it.message })
            return message
        }

        assertEquals(
            "Select the registration opening date and time.",
            error(saved.copy(registrationStartAt = null))
        )
        assertEquals(
            "Select the registration closing date and time.",
            error(saved.copy(registrationEndAt = null))
        )
        assertEquals(
            "Registration must close after it opens.",
            error(saved.copy(registrationEndAt = saved.registrationStartAt))
        )
    }
}
