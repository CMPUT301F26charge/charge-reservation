// User story: US 01.02.02 (#8) - As an entrant, I want to leave the waiting list for a campsite lottery.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.LotteryButtonState
import com.charge.reservation.lotteryButtonState
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.model.LotteryParticipation
import com.charge.reservation.model.ParticipationStatus
import com.charge.reservation.ui.CampsiteDetailsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/**
 * Tests that a waiting entrant is offered "Leave lottery" until the draw,
 * and that winners are not offered a leave action (they decline instead).
 */
@RunWith(AndroidJUnit4::class)
class LeaveWaitingListTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val now = Instant.now()

    private val lottery = Lottery(
        id = "lottery-1",
        campsiteIds = listOf("1"),
        registrationStartAt = now.minusSeconds(3600),
        registrationEndAt = now.plusSeconds(3600)
    )

    private fun participation(status: ParticipationStatus) = LotteryParticipation(
        lotteryId = lottery.id,
        entrantId = "entrant-1",
        status = status
    )

    @Test
    fun waitingEntrantCanLeaveBeforeTheDraw() {
        assertEquals(
            LotteryButtonState.LEAVE,
            lotteryButtonState(lottery, participation(ParticipationStatus.WAITING), 1, now)
        )
        assertEquals("Leave lottery", LotteryButtonState.LEAVE.label)
        assertTrue(LotteryButtonState.LEAVE.enabled)
    }

    @Test
    fun waitingEntrantCanStillLeaveAfterRegistrationClosesButBeforeTheDraw() {
        val closed = lottery.copy(registrationEndAt = now.minusSeconds(1))
        assertEquals(
            LotteryButtonState.LEAVE,
            lotteryButtonState(closed, participation(ParticipationStatus.WAITING), 1, now)
        )
    }

    @Test
    fun cannotLeaveAfterTheDraw() {
        val drawn = lottery.copy(drawCompletedAt = now.minusSeconds(1))
        assertEquals(
            LotteryButtonState.UNAVAILABLE,
            lotteryButtonState(drawn, participation(ParticipationStatus.WAITING), 1, now)
        )
    }

    @Test
    fun winnerIsNotOfferedLeave() {
        assertEquals(
            LotteryButtonState.UNAVAILABLE,
            lotteryButtonState(lottery, participation(ParticipationStatus.INVITED), 0, now)
        )
    }

    @Test
    fun leavingAgainAfterWithdrawingOffersJoinInstead() {
        assertEquals(
            LotteryButtonState.JOIN,
            lotteryButtonState(lottery, participation(ParticipationStatus.WITHDRAWN), 0, now)
        )
    }

    @Test
    fun detailsScreenShowsLeaveButtonAndWaitlistMessage() {
        var leaveClicks = 0

        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = Campsite(id = "1", name = "Pine Lake"),
                onBack = {},
                lottery = lottery,
                waitlistCount = 1,
                lotteryButtonState = LotteryButtonState.LEAVE,
                onLotteryAction = { leaveClicks++ },
                now = now
            )
        }

        composeRule.onNodeWithText("You're on the waitlist.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Leave lottery").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals(1, leaveClicks) }
    }

    @Test
    fun waitlistCountIsShownOnTheDetailsScreen() {
        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = Campsite(id = "1", name = "Pine Lake"),
                onBack = {},
                lottery = lottery,
                waitlistCount = 0,
                lotteryButtonState = LotteryButtonState.JOIN,
                now = now
            )
        }

        composeRule.onNodeWithText("Waitlist: 0 (no limit)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("You're on the waitlist.").assertDoesNotExist()
    }
}
