// User story: US 01.04.03 (#13) - As an entrant, if I win the lottery, I want to decline the
// reservation when I change my mind or no remaining dates suit me.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.LotteryButtonState
import com.charge.reservation.lotteryButtonState
import com.charge.reservation.model.Lottery
import com.charge.reservation.model.LotteryParticipation
import com.charge.reservation.model.ParticipationStatus
import com.charge.reservation.notifications.lotterynotifications.CampsiteOption
import com.charge.reservation.notifications.lotterynotifications.LotteryWonNotificationScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/**
 * Tests declining a winning invitation from the lottery-won screen.
 * The decline cases were moved from LotteryScreenTest (LotteryNotificationScreensTest).
 */
@RunWith(AndroidJUnit4::class)
class DeclineInvitationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testLake = CampsiteOption(id = "c1", name = "Test Lake")

    private fun showWon(
        onDecline: () -> Unit = {},
        isDeclining: Boolean = false,
        declineError: Boolean = false
    ) {
        composeRule.setContent {
            LotteryWonNotificationScreen(
                lotteryName = "Test Lake Lottery",
                lotteryCode = "LOT-999",
                bookingDeadline = "Nov 1, 2026",
                campsites = listOf(testLake),
                onOpenInvitation = {},
                onDecline = onDecline,
                isDeclining = isDeclining,
                declineError = if (declineError) "Couldn't decline the invitation. Please try again." else null
            )
        }
    }

    @Test
    fun won_declineDialog_isHiddenUntilDeclineIsTapped() {
        showWon()

        composeRule.onNodeWithText("Decline this invitation?").assertDoesNotExist()
    }

    @Test
    fun won_declineButton_opensConfirmationDialog() {
        showWon()

        composeRule.onNodeWithText("Decline invitation").performClick()

        composeRule.onNodeWithText("Decline this invitation?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep invitation").assertIsDisplayed()
        composeRule.onNodeWithText("Decline").assertIsDisplayed()
    }

    @Test
    fun won_keepInvitation_closesDialogWithoutDeclining() {
        var declineCalls = 0
        showWon(onDecline = { declineCalls++ })

        composeRule.onNodeWithText("Decline invitation").performClick()
        composeRule.onNodeWithText("Keep invitation").performClick()

        composeRule.onNodeWithText("Decline this invitation?").assertDoesNotExist()
        assertEquals(0, declineCalls)
    }

    @Test
    fun won_confirmDecline_callsOnDeclineOnceAndClosesDialog() {
        var declineCalls = 0
        showWon(onDecline = { declineCalls++ })

        composeRule.onNodeWithText("Decline invitation").performClick()
        composeRule.onNodeWithText("Decline").performClick()

        composeRule.onNodeWithText("Decline this invitation?").assertDoesNotExist()
        assertEquals(1, declineCalls)
    }

    @Test
    fun won_whileDeclining_showsProgressLabel() {
        showWon(isDeclining = true)

        composeRule.onNodeWithText("Declining…").assertIsDisplayed()
        composeRule.onNodeWithText("Decline invitation").assertDoesNotExist()
    }

    @Test
    fun won_whileDeclining_tappingDoesNotOpenDialog() {
        showWon(isDeclining = true)

        composeRule.onNodeWithText("Declining…").performClick()

        composeRule.onNodeWithText("Decline this invitation?").assertDoesNotExist()
    }

    @Test
    fun won_declineError_isHiddenByDefault() {
        showWon(declineError = false)

        composeRule.onNodeWithText("Couldn't decline the invitation. Please try again.")
            .assertDoesNotExist()
    }

    @Test
    fun won_declineError_showsMessageWhenSet() {
        showWon(declineError = true)

        composeRule.onNodeWithText("Couldn't decline the invitation. Please try again.")
            .assertIsDisplayed()
    }

    @Test
    fun declinedInvitationCannotBeUsedToJoinAgain() {
        val now = Instant.now()
        val lottery = Lottery(
            id = "lottery-1",
            registrationStartAt = now.minusSeconds(60),
            registrationEndAt = now.plusSeconds(60)
        )
        val declined = LotteryParticipation(
            lotteryId = lottery.id,
            entrantId = "entrant-1",
            status = ParticipationStatus.DECLINED
        )

        assertEquals(LotteryButtonState.UNAVAILABLE, lotteryButtonState(lottery, declined, 0, now))
    }
}
