// User story: US 02.04.06 (#38) - As a campsite owner, I want to update my campsite lottery listing.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.lottery.CreateLotteryScreen
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.owner.OwnerCampsiteDetailsScreen
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tests editing a saved lottery (first case moved from
 * LotteryCampsiteSelectionTest) and that editing is only offered before the draw.
 */
@RunWith(AndroidJUnit4::class)
class UpdateLotteryTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val pine = Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake")
    private val river = Campsite(id = "river", ownerId = "owner-1", name = "River Camp")

    private val saved = Lottery(
        id = "lottery-1",
        ownerId = pine.ownerId,
        campsiteIds = listOf(pine.id, river.id),
        registrationStartAt = Instant.parse("2027-06-02T01:30:25Z"),
        registrationEndAt = Instant.parse("2027-06-04T01:30:00Z"),
        bookingDeadline = Instant.parse("2027-06-05T02:45:30Z"),
        bookingStartDate = LocalDate.of(2027, 6, 5),
        bookingEndDate = LocalDate.of(2027, 6, 7),
        timeZone = ZoneId.of("America/Edmonton"),
        winnerCount = 2,
        waitlistCapacity = 12
    )

    /** Moved from LotteryCampsiteSelectionTest. */
    @Test
    fun editingLotteryPrefillsSavedSettingsAndSubmitsChangesWithTheSameId() {
        val pine = Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake")
        val river = Campsite(id = "river", ownerId = "owner-1", name = "River Camp")
        val saved = Lottery(
            id = "lottery-1",
            ownerId = pine.ownerId,
            campsiteIds = listOf(pine.id, river.id),
            registrationStartAt = Instant.parse("2027-06-02T01:30:25Z"),
            registrationEndAt = Instant.parse("2027-06-04T01:30:00Z"),
            bookingDeadline = Instant.parse("2027-06-05T02:45:30Z"),
            bookingStartDate = LocalDate.of(2027, 6, 5),
            bookingEndDate = LocalDate.of(2027, 6, 7),
            timeZone = ZoneId.of("America/Edmonton"),
            winnerCount = 2,
            waitlistCapacity = 12
        )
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

        composeRule.onNodeWithText("Edit lottery").assertExists()
        composeRule.onNodeWithText("Pine Lake").assertIsOn()
        composeRule.onNodeWithText("River Camp").assertIsOn().performClick()
        composeRule.onNodeWithText("Registration opens: 2027-06-01").assertExists()
        composeRule.onNodeWithText("Opening time: 19:30").assertExists()
        composeRule.onNodeWithText("Number of winners").performScrollTo().performTextReplacement("3")
        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsEnabled().performClick()

        composeRule.runOnIdle {
            assertEquals(saved.copy(campsiteIds = listOf(pine.id), winnerCount = 3), submitted)
        }
    }

    @Test
    fun editingTheWaitlistLimitKeepsEverythingElse() {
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

        composeRule.onNodeWithText("Waitlist limit (optional)").performScrollTo().performTextReplacement("20")
        composeRule.onNodeWithText("Save changes").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals(saved.copy(waitlistCapacity = 20), submitted) }
    }

    @Test
    fun saveButtonIsDisabledWhileSaving() {
        composeRule.setContent {
            ChargeReservationTheme {
                CreateLotteryScreen(
                    campsite = pine,
                    availableCampsites = listOf(pine, river),
                    lotteryId = saved.id,
                    isSaving = true,
                    errorMessage = "",
                    savedLottery = saved,
                    onCreateLottery = {}
                )
            }
        }

        composeRule.onNodeWithText("Saving...").performScrollTo().assertIsNotEnabled()
    }

    private fun showOwnerDetails(lottery: Lottery, onEdit: (String) -> Unit = {}) {
        composeRule.setContent {
            ChargeReservationTheme {
                OwnerCampsiteDetailsScreen(
                    campsite = pine,
                    availabilityDays = emptyList(),
                    isLoadingAvailability = false,
                    availabilityError = "",
                    lotteries = listOf(lottery),
                    isLoadingLotteries = false,
                    lotteriesError = "",
                    onRetryLotteries = {},
                    onRetryAvailability = {},
                    onViewBookedDatesClick = {},
                    onViewEntrantsClick = {},
                    onEditCampsiteClick = {},
                    onCreateLotteryClick = {},
                    onEditLotteryClick = onEdit,
                    onShareLotteryClick = {},
                    onJoinSharedLotteryClick = {}
                )
            }
        }
    }

    @Test
    fun undrawnLotteryCanBeOpenedForEditing() {
        var edited: String? = null
        showOwnerDetails(saved, onEdit = { edited = it })

        composeRule.onNodeWithText("Edit lottery").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals("lottery-1", edited) }
    }

    @Test
    fun drawnLotteryCannotBeEdited() {
        showOwnerDetails(saved.copy(drawCompletedAt = Instant.parse("2027-06-04T02:00:00Z")))

        composeRule.onNodeWithText("Edit lottery").assertDoesNotExist()
    }
}
