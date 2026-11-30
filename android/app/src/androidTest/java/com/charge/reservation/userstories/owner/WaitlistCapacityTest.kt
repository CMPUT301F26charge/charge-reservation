// User story: US 02.04.07 (#39) - As a campsite owner, I want to optionally set a capacity for my
// lottery waitlist.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.LotteryButtonState
import com.charge.reservation.lottery.CreateLotteryScreen
import com.charge.reservation.lotteryButtonState
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.repository.LotteryRepository
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tests the optional waitlist limit: blank means unlimited, only positive
 * whole numbers are accepted, and entrants cannot join once it is reached.
 */
@RunWith(AndroidJUnit4::class)
class WaitlistCapacityTest {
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

    private fun show(lottery: Lottery = saved) {
        composeRule.setContent {
            ChargeReservationTheme {
                CreateLotteryScreen(
                    campsite = pine,
                    availableCampsites = listOf(pine),
                    lotteryId = lottery.id,
                    isSaving = false,
                    errorMessage = "",
                    savedLottery = lottery,
                    onCreateLottery = { submitted = it }
                )
            }
        }
    }

    private fun enterLimit(value: String) {
        composeRule.onNodeWithText("Waitlist limit (optional)").performScrollTo().performTextReplacement(value)
    }

    @Test
    fun blankLimitMeansUnlimited() {
        show()

        composeRule.onNodeWithText("Leave blank for no limit.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Save changes").performScrollTo().performClick()

        composeRule.runOnIdle { assertNull(submitted?.waitlistCapacity) }
    }

    @Test
    fun positiveLimitIsSaved() {
        show()
        enterLimit("25")

        composeRule.onNodeWithText("Save changes").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals(25, submitted?.waitlistCapacity) }
    }

    @Test
    fun savedLimitIsPrefilled() {
        show(saved.copy(waitlistCapacity = 12))

        composeRule.onNodeWithText("12").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun zeroNegativeAndFractionalLimitsAreRejected() {
        show()

        for (value in listOf("0", "-3", "2.5")) {
            enterLimit(value)
            composeRule.onAllNodesWithText("Enter a whole number greater than zero.")
                .onFirst().assertExists()
            composeRule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
        }
    }

    @Test
    fun entrantsCannotJoinOnceTheLimitIsReached() {
        val limited = saved.copy(waitlistCapacity = 2)
        val now = saved.registrationStartAt!!.plusSeconds(60)

        assertEquals(LotteryButtonState.JOIN, lotteryButtonState(limited, null, 1, now))
        assertEquals(LotteryButtonState.UNAVAILABLE, lotteryButtonState(limited, null, 2, now))
        // Someone leaving frees a place again.
        assertEquals(LotteryButtonState.JOIN, lotteryButtonState(limited, null, 1, now))
    }

    @Test
    fun repositoryRejectsAZeroLimit() {
        var error: String? = null

        LotteryRepository().createLottery(
            saved.copy(waitlistCapacity = 0),
            onSuccess = {},
            onFailure = { error = it.message }
        )

        assertEquals("Waiting-list capacity must be greater than zero.", error)
    }
}
