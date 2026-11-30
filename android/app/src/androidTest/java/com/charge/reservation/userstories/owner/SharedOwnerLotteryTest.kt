// User story: US 02.04.08 (#92) - As a campsite owner, I want to be able to list multiple campsites
// with other campsite owners in a lottery for a certain period.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.lottery.CreateLotteryScreen
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.owner.JoinSharedLotteryScreen
import com.charge.reservation.owner.OwnerCampsiteDetailsScreen
import com.charge.reservation.owner.ShareLotteryInvitationScreen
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
 * Tests sharing one lottery between owners: the creator invites another
 * owner, the other owner adds one of their campsites with a code, the
 * creator's form counts contributed campsites, and only the creator manages
 * the shared settings.
 *
 * Redeeming or generating a real code needs a signed-in Firebase user and is
 * not covered here.
 */
@RunWith(AndroidJUnit4::class)
class SharedOwnerLotteryTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val pine = Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake")

    private val shared = Lottery(
        id = "lottery-1",
        ownerId = "owner-1",
        campsiteIds = listOf("pine"),
        registrationStartAt = Instant.parse("2027-06-02T01:30:25Z"),
        registrationEndAt = Instant.parse("2027-06-04T01:30:00Z"),
        bookingDeadline = Instant.parse("2027-06-05T02:45:30Z"),
        bookingStartDate = LocalDate.of(2027, 6, 5),
        bookingEndDate = LocalDate.of(2027, 6, 7),
        timeZone = ZoneId.of("America/Edmonton"),
        winnerCount = 2,
        contributedCampsiteIds = listOf("other-1", "other-2")
    )

    private fun showForm(lottery: Lottery) {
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
    fun creatorSeesHowManyCampsitesOtherOwnersAdded() {
        showForm(shared)

        composeRule.onNodeWithText("Campsites contributed by other owners: 2").assertIsDisplayed()
        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsEnabled()
    }

    @Test
    fun contributedCampsitesCountTowardTheLimit() {
        showForm(shared.copy(contributedCampsiteIds = (1..9).map { "other-$it" }))

        composeRule.onNodeWithText("Select up to 9 campsites, including contributions.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
    }

    private fun showOwnerDetails(
        lottery: Lottery,
        onShare: (String) -> Unit = {},
        onJoinShared: () -> Unit = {}
    ) {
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
                    onEditLotteryClick = {},
                    onShareLotteryClick = onShare,
                    onJoinSharedLotteryClick = onJoinShared
                )
            }
        }
    }

    @Test
    fun creatorCanInviteAnotherOwner() {
        var sharedId: String? = null
        showOwnerDetails(shared, onShare = { sharedId = it })

        composeRule.onNodeWithText("Invite another owner").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals("lottery-1", sharedId) }
    }

    @Test
    fun ownerCanStartJoiningASharedLottery() {
        var joins = 0
        showOwnerDetails(shared, onJoinShared = { joins++ })

        composeRule.onNodeWithText("Join shared lottery").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals(1, joins) }
    }

    @Test
    fun contributingOwnerCannotManageTheSharedSettings() {
        showOwnerDetails(shared.copy(ownerId = "creator-owner"))

        composeRule.onNodeWithText("Shared lottery managed by its creator").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Edit lottery").assertDoesNotExist()
        composeRule.onNodeWithText("Invite another owner").assertDoesNotExist()
    }

    @Test
    fun inviteScreenOffersToGenerateACode() {
        composeRule.setContent {
            ChargeReservationTheme {
                ShareLotteryInvitationScreen(lotteryId = "lottery-1", repository = LotteryRepository())
            }
        }

        composeRule.onNodeWithText("Invite another owner").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Share the code with one owner. They can use it to add one active campsite."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Generate code").assertIsEnabled()
    }

    @Test
    fun joiningNeedsAnInvitationCode() {
        composeRule.setContent {
            ChargeReservationTheme {
                JoinSharedLotteryScreen(
                    campsite = Campsite(id = "river", ownerId = "owner-2", name = "River Camp"),
                    repository = LotteryRepository(),
                    onJoined = {}
                )
            }
        }

        composeRule.onNodeWithText("Join shared lottery").assertIsDisplayed()
        composeRule.onNodeWithText("Campsite to add: River Camp").assertIsDisplayed()
        composeRule.onNodeWithText("Add campsite").assertIsNotEnabled()

        // "Invitation code" is also a section title, so match the text field itself.
        composeRule.onNode(hasText("Invitation code") and hasSetTextAction()).performTextInput("ABCDEFGHIJ0123456789")

        composeRule.onNodeWithText("Add campsite").assertIsEnabled()
    }
}
