// User story: US 02.04.02 (#34) - As a campsite owner, I want to be able to list multiple campsites
// in a lottery for a certain period.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.lottery.CreateLotteryScreen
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
 * Tests selecting two or more of the owner's campsites for one lottery
 * (first case moved from LotteryCampsiteSelectionTest). All selected
 * campsites share the lottery's settings, and each appears only once.
 */
@RunWith(AndroidJUnit4::class)
class MultiCampsiteLotteryTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val pine = Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake")
    private val river = Campsite(id = "river", ownerId = "owner-1", name = "River Camp")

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

    /** Moved from LotteryCampsiteSelectionTest. */
    @Test
    fun ownerCanSelectTwoDistinctActiveCampsites() {
        val pine = Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake")
        val river = Campsite(id = "river", ownerId = "owner-1", name = "River Camp")
        val removed = Campsite(
            id = "removed", ownerId = "owner-1", name = "Old Camp", removed = true
        )
        val otherOwner = Campsite(id = "other", ownerId = "owner-2", name = "Other Camp")

        composeRule.setContent {
            ChargeReservationTheme {
                CreateLotteryScreen(
                    campsite = pine,
                    availableCampsites = listOf(pine, river, river, removed, otherOwner),
                    lotteryId = "test-lottery",
                    isSaving = false,
                    errorMessage = "",
                    onCreateLottery = {}
                )
            }
        }

        composeRule.onNodeWithText("Pine Lake").assertIsOn()
        composeRule.onAllNodesWithText("River Camp").assertCountEquals(1)
        composeRule.onNodeWithText("Old Camp").assertDoesNotExist()
        composeRule.onNodeWithText("Other Camp").assertDoesNotExist()

        val riverOption = composeRule.onNodeWithText("River Camp")
        riverOption.assertIsOff()
        riverOption.performClick()
        riverOption.assertIsOn()
        composeRule.onNodeWithText("Pine Lake").assertIsOn()

        riverOption.performClick()
        riverOption.assertIsOff()
    }

    @Test
    fun bothSelectedCampsitesShareOneLottery() {
        var submitted: Lottery? = null

        composeRule.setContent {
            ChargeReservationTheme {
                CreateLotteryScreen(
                    campsite = pine,
                    availableCampsites = listOf(pine, river),
                    lotteryId = saved.id,
                    isSaving = false,
                    errorMessage = "",
                    savedLottery = saved,
                    onCreateLottery = { submitted = it }
                )
            }
        }

        composeRule.onNodeWithText("River Camp").performClick()
        composeRule.onNodeWithText("Save changes").performScrollTo().performClick()

        composeRule.runOnIdle {
            assertEquals(listOf("pine", "river"), submitted?.campsiteIds)
            assertEquals(saved.registrationEndAt, submitted?.registrationEndAt)
            assertEquals(saved.bookingStartDate, submitted?.bookingStartDate)
            assertEquals(saved.winnerCount, submitted?.winnerCount)
        }
    }

    @Test
    fun atLeastOneCampsiteMustBeSelected() {
        composeRule.setContent {
            ChargeReservationTheme {
                CreateLotteryScreen(
                    campsite = pine,
                    availableCampsites = listOf(pine, river),
                    lotteryId = saved.id,
                    isSaving = false,
                    errorMessage = "",
                    savedLottery = saved,
                    onCreateLottery = {}
                )
            }
        }

        composeRule.onNodeWithText("Pine Lake").performClick()

        composeRule.onNodeWithText("Select at least one campsite.").performScrollTo().assertExists()
        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun repositoryRejectsTheSameCampsiteTwice() {
        var error: String? = null

        LotteryRepository().createLottery(
            lottery = saved.copy(campsiteIds = listOf("pine", "pine")),
            onSuccess = {},
            onFailure = { error = it.message }
        )

        assertEquals("Select each campsite only once.", error)
    }

    @Test
    fun repositoryRejectsMoreThanNineCampsites() {
        var error: String? = null

        LotteryRepository().createLottery(
            lottery = saved.copy(campsiteIds = (1..10).map { "site-$it" }),
            onSuccess = {},
            onFailure = { error = it.message }
        )

        assertEquals("Select between 1 and 9 campsites.", error)
    }
}
