// User story: US 01.01.06 (#6) - As an entrant, I want to join an active lottery from the
// campsite details screen.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.LotteryButtonState
import com.charge.reservation.lotteryButtonState
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.ui.CampsiteDetailsScreen
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/**
 * Tests the join action on the campsite details screen, including shared
 * lotteries chosen through a linked campsite, and the greyed-out button with
 * an explanation when a lottery is full or closed.
 *
 * The Firebase write behind the button still needs a separate integration check.
 */
@RunWith(AndroidJUnit4::class)
class JoinLotteryFromDetailsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val now = Instant.now()
    private val campsite = Campsite(id = "1", name = "Pine Lake")

    private fun openLottery(capacity: Int? = null) = Lottery(
        id = "lottery-1",
        campsiteIds = listOf("1"),
        registrationStartAt = now.minusSeconds(60),
        registrationEndAt = now.plusSeconds(3600),
        waitlistCapacity = capacity
    )

    /** Moved from CampsiteFeaturesTest: an open lottery enables the details screen's join action. */
    @Test
    fun joinLotteryButton() {
        var clicked = false
        val now = Instant.now()
        val lottery = Lottery(
            id = "lottery-1", campsiteIds = listOf("1"),
            registrationStartAt = now.minusSeconds(60),
            registrationEndAt = now.plusSeconds(3600)
        )
        assertEquals(LotteryButtonState.JOIN, lotteryButtonState(lottery, null, 0, now))
        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = Campsite(id = "1", name = "Pine Lake"),
                onBack = {},
                lottery = lottery,
                lotteryButtonState = LotteryButtonState.JOIN,
                onLotteryAction = { clicked = true }
            )
        }
        composeRule.onNodeWithText("Join lottery").performScrollTo().performClick()
        composeRule.runOnIdle { assertTrue(clicked) }
    }

    /** Moved from LotteryCampsiteSelectionTest: a shared lottery can be chosen from a linked campsite. */
    @Test
    fun entrantCanChooseSharedLotteryAlongsideAnotherListing() {
        val campsite = Campsite(id = "pine", name = "Pine Lake")
        val single = Lottery(id = "single", campsiteIds = listOf("pine"))
        val shared = Lottery(id = "shared", campsiteIds = listOf("pine", "river"))
        var selectedId: String? = null

        composeRule.setContent {
            ChargeReservationTheme {
                CampsiteDetailsScreen(
                    campsite = campsite,
                    onBack = {},
                    lottery = single,
                    lotteryChoices = listOf(single, shared),
                    onSelectLottery = { selectedId = it }
                )
            }
        }

        composeRule.onNodeWithText("Choose lottery (LOT-SINGLE)").performScrollTo().performClick()
        composeRule.onNodeWithText("LOT-SHARED").performClick()
        composeRule.runOnIdle { assertEquals(shared.id, selectedId) }
    }

    @Test
    fun openLotteryShowsRegistrationOpenStatus() {
        val lottery = openLottery()

        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = campsite,
                onBack = {},
                lottery = lottery,
                lotteryButtonState = lotteryButtonState(lottery, null, 0, now),
                now = now
            )
        }

        composeRule.onNodeWithText("Status: Registration open").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Join lottery").performScrollTo().assertIsEnabled()
    }

    @Test
    fun fullLotteryIsGreyedOutWithExplanation() {
        val lottery = openLottery(capacity = 2)
        val state = lotteryButtonState(lottery, null, waitlistCount = 2, now = now)
        assertEquals(LotteryButtonState.UNAVAILABLE, state)

        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = campsite,
                onBack = {},
                lottery = lottery,
                waitlistCount = 2,
                lotteryButtonState = state,
                now = now
            )
        }

        composeRule.onNodeWithText("Status: Waitlist full").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No available lottery").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun closedLotteryIsGreyedOutWithExplanation() {
        val lottery = openLottery().copy(
            registrationStartAt = now.minusSeconds(7200),
            registrationEndAt = now.minusSeconds(3600)
        )
        val state = lotteryButtonState(lottery, null, 0, now)
        assertEquals(LotteryButtonState.UNAVAILABLE, state)

        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = campsite,
                onBack = {},
                lottery = lottery,
                lotteryButtonState = state,
                now = now
            )
        }

        composeRule.onNodeWithText("Status: Registration closed").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No available lottery").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun lotteryNotOpenYetShowsStatus() {
        val lottery = openLottery().copy(
            registrationStartAt = now.plusSeconds(3600),
            registrationEndAt = now.plusSeconds(7200)
        )

        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = campsite,
                onBack = {},
                lottery = lottery,
                lotteryButtonState = lotteryButtonState(lottery, null, 0, now),
                now = now
            )
        }

        composeRule.onNodeWithText("Status: Not open yet").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No available lottery").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun buttonIsDisabledWhileAJoinIsInProgress() {
        var clicks = 0

        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = campsite,
                onBack = {},
                lottery = openLottery(),
                lotteryButtonState = LotteryButtonState.JOIN,
                isLotteryActionWorking = true,
                onLotteryAction = { clicks++ },
                now = now
            )
        }

        // The label is replaced by a progress indicator, so repeat presses cannot happen.
        composeRule.onNodeWithText("Join lottery").assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(0, clicks) }
    }

    @Test
    fun failedJoinShowsTheError() {
        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = campsite,
                onBack = {},
                lottery = openLottery(),
                lotteryButtonState = LotteryButtonState.JOIN,
                lotteryActionError = "This lottery's waitlist is full.",
                now = now
            )
        }

        composeRule.onNodeWithText("This lottery's waitlist is full.")
            .performScrollTo().assertIsDisplayed()
    }
}
