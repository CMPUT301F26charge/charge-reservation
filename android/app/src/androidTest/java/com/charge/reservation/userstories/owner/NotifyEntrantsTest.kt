// User story: US 02.10.01 (#47) - As a campsite owner, I want to send notifications to entrants who
// have joined the waitlist for my campsite lottery.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Notification
import com.charge.reservation.model.NotificationType
import com.charge.reservation.model.ParticipationStatus
import com.charge.reservation.notifications.CreateNotificationScreen
import com.charge.reservation.notifications.EntrantGroup
import com.charge.reservation.notifications.MAX_NOTIFICATION_LENGTH
import com.charge.reservation.notifications.NotificationAudience
import com.charge.reservation.notifications.NotificationsScreen
import com.charge.reservation.notifications.OwnerNotificationException
import com.charge.reservation.notifications.OwnerNotificationRepository
import com.charge.reservation.notifications.ownerNotificationMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests which entrants an owner's notification reaches, message validation
 * before sending, and how the entrant sees the notification (owner cases
 * moved from NotificationScreenTest).
 */
@RunWith(AndroidJUnit4::class)
class NotifyEntrantsTest {

    @get:Rule
    val composeRule = createComposeRule()

    // ------------------------------------------------------------------
    // Recipient groups
    // ------------------------------------------------------------------

    @Test
    fun allEntrantsExcludesWithdrawnAndCancelledEntries() {
        val all = EntrantGroup.ALL.statuses

        assertTrue(ParticipationStatus.WAITING in all)
        assertTrue(ParticipationStatus.INVITED in all)
        assertFalse(ParticipationStatus.WITHDRAWN in all)
        assertFalse(ParticipationStatus.CANCELLED in all)
    }

    @Test
    fun waitingGroupIsOnlyEntrantsStillOnTheWaitlist() {
        assertEquals(setOf(ParticipationStatus.WAITING), EntrantGroup.WAITING.statuses)
    }

    @Test
    fun winnerAndNotSelectedGroups() {
        assertEquals(
            setOf(ParticipationStatus.INVITED, ParticipationStatus.USED),
            EntrantGroup.WINNERS.statuses
        )
        assertEquals(setOf(ParticipationStatus.NOT_SELECTED), EntrantGroup.NOT_SELECTED.statuses)
    }

    @Test
    fun groupsHaveReadableLabels() {
        assertEquals("All entrants", EntrantGroup.ALL.label)
        assertEquals("Waiting for the draw", EntrantGroup.WAITING.label)
    }

    // ------------------------------------------------------------------
    // Message validation (rejected before looking up recipients or writing)
    // ------------------------------------------------------------------

    private fun sendError(content: String): String? = runBlocking {
        try {
            OwnerNotificationRepository().send(
                ownerId = "owner-1",
                campsiteId = "pine",
                audience = NotificationAudience.LotteryEntrants("lottery-1", EntrantGroup.WAITING),
                content = content
            )
            null
        } catch (exception: OwnerNotificationException) {
            exception.message
        }
    }

    @Test
    fun blankMessageIsNotSent() {
        assertEquals("Please write a message.", sendError("   "))
    }

    @Test
    fun overlyLongMessageIsNotSent() {
        assertEquals(
            "Messages can be at most $MAX_NOTIFICATION_LENGTH characters.",
            sendError("a".repeat(MAX_NOTIFICATION_LENGTH + 1))
        )
    }

    @Test
    fun ownerSeesTheReasonASendFailed() {
        val wrapped = RuntimeException("batch failed", OwnerNotificationException("No one matches these recipients yet."))

        assertEquals("No one matches these recipients yet.", wrapped.ownerNotificationMessage("fallback"))
        assertEquals("fallback", RuntimeException().ownerNotificationMessage("fallback"))
    }

    @Test
    fun ownerWithoutCampsitesIsAskedToRegisterOne() {
        composeRule.setContent {
            CreateNotificationScreen(ownerId = "owner-1", campsites = emptyList(), onNotificationSent = {})
        }

        composeRule.onNodeWithText("Register a campsite before sending notifications.").assertIsDisplayed()
    }

    // ------------------------------------------------------------------
    // What the entrant receives (moved from NotificationScreenTest)
    // ------------------------------------------------------------------

    private val ownerNotification = Notification(
        id = "n2",
        recipientId = "u1",
        type = NotificationType.OWNER_CUSTOM,
        content = "Reminder: Review campsite arrival rules"
    )

    @Test
    fun ownerNotification_showsOwnerTitle() {
        composeRule.setContent {
            NotificationsScreen(notifications = listOf(ownerNotification), onOpenLottery = {}, navController = rememberNavController())
        }

        composeRule.onNodeWithText("From campsite owner").assertIsDisplayed()
        composeRule.onNodeWithText("Reminder: Review campsite arrival rules").assertIsDisplayed()
    }

    @Test
    fun tappingOwnerNotification_doesNotOpenLottery() {
        var openedId: String? = null
        composeRule.setContent {
            NotificationsScreen(
                notifications = listOf(ownerNotification),
                onOpenLottery = { openedId = it },
                navController = rememberNavController()
            )
        }

        composeRule.onNodeWithText("From campsite owner").performClick()

        assertNull(openedId)
    }
}
