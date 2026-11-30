// User story: US 02.09.01 (#46) - As a campsite owner, I want to view a list of entrants who have
// joined the waitlist for my campsite lottery.
//
// Coverage note: OwnerLotteryEntrantsScreen creates its own LotteryParticipationRepository and
// listens to Firestore directly, so the entrant list cannot be rendered with test data. This
// file covers how the owner reaches that list. Injecting the repository would allow the list,
// its count, and the empty message to be tested.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.owner.OwnerCampsiteDetailsScreen
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tests opening a lottery's entrant list from the owner's campsite details. */
@RunWith(AndroidJUnit4::class)
class LotteryEntrantsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val pine = Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake")

    private fun show(lottery: Lottery, onViewEntrants: (String) -> Unit = {}) {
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
                    onViewEntrantsClick = onViewEntrants,
                    onEditCampsiteClick = {},
                    onCreateLotteryClick = {},
                    onEditLotteryClick = {},
                    onShareLotteryClick = {},
                    onJoinSharedLotteryClick = {}
                )
            }
        }
    }

    @Test
    fun ownerCanOpenTheirLotterysEntrants() {
        var opened: String? = null
        show(Lottery(id = "lottery-1", ownerId = "owner-1", campsiteIds = listOf("pine")),
            onViewEntrants = { opened = it })

        composeRule.onNodeWithText("View entrants").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals("lottery-1", opened) }
    }

    @Test
    fun entrantsStayVisibleAfterTheDraw() {
        var opened: String? = null
        show(
            Lottery(
                id = "lottery-2",
                ownerId = "owner-1",
                campsiteIds = listOf("pine"),
                drawCompletedAt = java.time.Instant.parse("2027-06-04T02:00:00Z")
            ),
            onViewEntrants = { opened = it }
        )

        composeRule.onNodeWithText("View entrants").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals("lottery-2", opened) }
    }

    @Test
    fun ownersCannotViewEntrantsOfAnotherOwnersLottery() {
        show(Lottery(id = "lottery-3", ownerId = "owner-2", campsiteIds = listOf("other", "pine")))

        composeRule.onNodeWithText("View entrants").assertDoesNotExist()
    }
}
