// User stories:
//   US 01.03.01 (#9)  - As an entrant, I want to receive a notification when I win the campsite lottery.
//   US 01.03.02 (#10) - As an entrant, I want to receive a notification when I lose the campsite lottery.
// Combined because both results are shown by the same notification list and lottery result screens.
// The server side of these stories (who gets which alert, and opted-out entrants being skipped)
// is covered by functions/lotteryDraw.test.js.
package com.charge.reservation.userstories.entrant

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Notification
import com.charge.reservation.model.NotificationType
import com.charge.reservation.notifications.NotificationsScreen
import com.charge.reservation.notifications.lotterynotifications.CampsiteOption
import com.charge.reservation.notifications.lotterynotifications.LotteryLostNotificationScreen
import com.charge.reservation.notifications.lotterynotifications.LotteryStatusMessageScreen
import com.charge.reservation.notifications.lotterynotifications.LotteryWonNotificationScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests the in-app lottery result notifications and the win, loss and
 * status screens they open. Most cases were moved from LotteryScreenTest
 * (LotteryNotificationScreensTest) and NotificationScreenTest.
 */
@RunWith(AndroidJUnit4::class)
class LotteryResultNotificationsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val tabLabels = listOf("Explore", "Entries", "Bookings", "Profile")

    private fun show(content: @Composable (NavHostController) -> Unit) {
        composeRule.setContent {
            val navController = rememberNavController()
            content(navController)
        }
    }

    // ------------------------------------------------------------------
    // Notification list
    // ------------------------------------------------------------------

    private val lotteryNotification = Notification(
        id = "n1",
        recipientId = "u1",
        type = NotificationType.SYSTEM,
        content = "Pine Lake: You were selected!\nOpen your invitation to book dates",
        lotteryId = "lottery-1"
    )

    private val ownerNotification = Notification(
        id = "n2",
        recipientId = "u1",
        type = NotificationType.OWNER_CUSTOM,
        content = "Reminder: Review campsite arrival rules"
    )

    private val plainNotification = Notification(
        id = "n3",
        recipientId = "u1",
        type = NotificationType.SYSTEM,
        content = "Your reservation was updated"
    )

    @Test
    fun emptyList_showsEmptyMessage() {
        composeRule.setContent {
            NotificationsScreen(notifications = emptyList(), onOpenLottery = {}, navController = rememberNavController())
        }

        composeRule.onNodeWithText("No notifications yet").assertIsDisplayed()
    }

    @Test
    fun notificationContent_isShownOneLinePerLineBreak() {
        composeRule.setContent {
            NotificationsScreen(notifications = listOf(lotteryNotification), onOpenLottery = {}, navController = rememberNavController())
        }

        composeRule.onNodeWithText("Pine Lake: You were selected!").assertIsDisplayed()
        composeRule.onNodeWithText("Open your invitation to book dates").assertIsDisplayed()
    }

    @Test
    fun lotteryNotification_showsLotteryTitle() {
        composeRule.setContent {
            NotificationsScreen(notifications = listOf(lotteryNotification), onOpenLottery = {}, navController = rememberNavController())
        }

        composeRule.onNodeWithText("Lottery update").assertIsDisplayed()
    }

    @Test
    fun plainNotification_showsGenericTitle() {
        composeRule.setContent {
            NotificationsScreen(notifications = listOf(plainNotification), onOpenLottery = {}, navController = rememberNavController())
        }

        composeRule.onNodeWithText("Notification").assertIsDisplayed()
    }

    @Test
    fun viewLotteryButton_appearsOnlyOnLotteryNotifications() {
        composeRule.setContent {
            NotificationsScreen(
                notifications = listOf(lotteryNotification, ownerNotification, plainNotification),
                onOpenLottery = {},
                navController = rememberNavController()
            )
        }

        composeRule.onAllNodesWithText("View lottery →").assertCountEquals(1)
    }

    @Test
    fun viewLotteryButton_callsCallbackWithLotteryId() {
        var openedId: String? = null
        composeRule.setContent {
            NotificationsScreen(
                notifications = listOf(lotteryNotification),
                onOpenLottery = { openedId = it },
                navController = rememberNavController()
            )
        }

        composeRule.onNodeWithText("View lottery →").performClick()

        assertEquals("lottery-1", openedId)
    }

    // ------------------------------------------------------------------
    // US 01.03.01: winning result screen
    // ------------------------------------------------------------------

    private val testLake = CampsiteOption(id = "c1", name = "Test Lake")

    private fun showWon(
        onOpenInvitation: (String?) -> Unit = {}
    ) = show { _ ->
        LotteryWonNotificationScreen(
            lotteryName = "Test Lake Lottery",
            lotteryCode = "LOT-999",
            bookingDeadline = "Nov 1, 2026",
            campsites = listOf(testLake),
            onOpenInvitation = onOpenInvitation,
            onDecline = {},
            isDeclining = false,
            declineError = null
        )
    }

    @Test
    fun won_showsTitle() {
        showWon()

        composeRule.onNodeWithText("Lottery Won").assertIsDisplayed()
    }

    @Test
    fun won_showsOutcomeAndLotteryDetails() {
        showWon()

        composeRule.onNodeWithText("You won the lottery!").assertIsDisplayed()
        composeRule.onNodeWithText("Test Lake Lottery • LOT-999").assertIsDisplayed()
        composeRule.onNodeWithText("You were selected to book available dates.").assertIsDisplayed()
    }

    @Test
    fun won_showsBookingInvitationWithDeadline() {
        showWon()

        composeRule.onNodeWithText("Booking invitation").assertIsDisplayed()
        composeRule.onNodeWithText("Campsite: Test Lake").assertIsDisplayed()
        composeRule.onNodeWithText("Book by: Nov 1, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Tap to see available dates and book your stay.").assertIsDisplayed()
    }

    @Test
    fun won_showsOpenAndDeclineButtons() {
        showWon()

        composeRule.onNodeWithText("Open invitation & book").assertIsDisplayed().assertHasClickAction()
        composeRule.onNodeWithText("Decline invitation").assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun won_singleCampsite_openButtonPassesThatCampsite() {
        var opened: String? = "not called"
        showWon(onOpenInvitation = { opened = it })

        composeRule.onNodeWithText("Open invitation & book").performClick()

        assertEquals("c1", opened)
        composeRule.onNodeWithText("Choose a campsite").assertDoesNotExist()
    }

    @Test
    fun won_bookingInvitationCard_isClickable() {
        showWon()

        composeRule.onNodeWithText("Booking invitation").assertHasClickAction()
    }

    @Test
    fun won_hasNoOwnBackArrowOrBottomTabs() {
        showWon()

        // The app's Scaffold provides the back arrow and bottom tabs, so the screen draws neither.
        composeRule.onNodeWithText("‹").assertDoesNotExist()
        tabLabels.forEach { label ->
            composeRule.onNodeWithText(label).assertDoesNotExist()
        }
    }

    // ------------------------------------------------------------------
    // US 01.03.02: losing result screen
    // ------------------------------------------------------------------

    private fun showLost(onBack: () -> Unit = {}) = show { _ ->
        LotteryLostNotificationScreen(
            lotteryName = "Test Ridge Lottery",
            lotteryCode = "LOT-123",
            onBack = onBack
        )
    }

    @Test
    fun lost_showsTitle() {
        showLost()

        composeRule.onNodeWithText("Lottery Result").assertIsDisplayed()
    }

    @Test
    fun lost_showsOutcomeAndLotteryDetails() {
        showLost()

        composeRule.onNodeWithText("Not selected this time").assertIsDisplayed()
        composeRule.onNodeWithText("Test Ridge Lottery • LOT-123").assertIsDisplayed()
        composeRule.onNodeWithText("You were not drawn for this lottery.").assertIsDisplayed()
    }

    @Test
    fun lost_showsResultDetailsCard() {
        showLost()

        composeRule.onNodeWithText("Result details").assertIsDisplayed()
        composeRule.onNodeWithText("Your entry ended with this draw.").assertIsDisplayed()
        composeRule.onNodeWithText("Explore other open campsite lotteries.").assertIsDisplayed()
    }

    @Test
    fun lost_backButton_callsOnBack() {
        var backCalls = 0
        showLost(onBack = { backCalls++ })

        composeRule.onNodeWithText("Back to notifications").assertIsDisplayed().performClick()

        assertEquals(1, backCalls)
    }

    @Test
    fun lost_hasNoDeclineOrOpenInvitationButtons() {
        showLost()

        composeRule.onNodeWithText("Decline invitation").assertDoesNotExist()
        composeRule.onNodeWithText("Open invitation & book").assertDoesNotExist()
    }

    @Test
    fun lost_hasNoOwnBackArrowOrBottomTabs() {
        showLost()

        // The app's Scaffold provides the back arrow and bottom tabs, so the screen draws neither.
        composeRule.onNodeWithText("‹").assertDoesNotExist()
        tabLabels.forEach { label ->
            composeRule.onNodeWithText(label).assertDoesNotExist()
        }
    }

    // ------------------------------------------------------------------
    // Status messages shown before or instead of a result
    // ------------------------------------------------------------------

    @Test
    fun status_showsTitleHeadingAndMessage() {
        show { _ ->
            LotteryStatusMessageScreen(
                onBack = {},
                heading = "Invitation expired",
                message = "The booking deadline for this lottery has passed."
            )
        }

        composeRule.onNodeWithText("Lottery Notification").assertIsDisplayed()
        composeRule.onNodeWithText("Invitation expired").assertIsDisplayed()
        composeRule.onNodeWithText("The booking deadline for this lottery has passed.").assertIsDisplayed()
    }

    @Test
    fun status_showsLotteryLine_whenNameAndCodeProvided() {
        show { _ ->
            LotteryStatusMessageScreen(
                onBack = {},
                heading = "Invitation used",
                message = "You already booked a reservation with this invitation.",
                lotteryName = "Test Lake Lottery",
                lotteryCode = "LOT-999"
            )
        }

        composeRule.onNodeWithText("Test Lake Lottery • LOT-999").assertIsDisplayed()
    }

    @Test
    fun status_hidesLotteryLine_whenNameOrCodeMissing() {
        show { _ ->
            LotteryStatusMessageScreen(
                onBack = {},
                heading = "Lottery not found",
                message = "This lottery or your entry could not be found."
            )
        }

        composeRule.onNodeWithText("•", substring = true).assertDoesNotExist()
    }

    @Test
    fun status_showsBackButton_andNoWonOrLostButtons() {
        show { _ ->
            LotteryStatusMessageScreen(
                onBack = {},
                heading = "Awaiting the draw",
                message = "Not announced yet."
            )
        }

        composeRule.onNodeWithText("Back to notifications").assertIsDisplayed().assertHasClickAction()
        composeRule.onNodeWithText("Decline invitation").assertDoesNotExist()
        composeRule.onNodeWithText("Open invitation & book").assertDoesNotExist()
    }

    @Test
    fun status_hasNoOwnBackArrowOrBottomTabs() {
        show { _ ->
            LotteryStatusMessageScreen(
                onBack = {},
                heading = "Awaiting the draw",
                message = "Not announced yet."
            )
        }

        // The app's Scaffold provides the back arrow and bottom tabs, so the screen draws neither.
        composeRule.onNodeWithText("‹").assertDoesNotExist()
        tabLabels.forEach { label ->
            composeRule.onNodeWithText(label).assertDoesNotExist()
        }
    }
}
