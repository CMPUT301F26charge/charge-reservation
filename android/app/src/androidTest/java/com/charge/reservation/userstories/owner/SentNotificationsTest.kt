// User story: US 02.10.02 (#48) - As a campsite owner, I want to view a list of all notifications
// I have sent.
//
// Coverage note: SentNotificationsScreen reads from OwnerNotificationRepository.sentAnnouncements(),
// which listens to Firestore, and the repository is a final class, so the list cannot be fed test
// data. This file covers how owners reach the list. An interface or a fake repository would allow
// the list, its empty message, and the delivered/skipped counts to be tested.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.notifications.NotificationsScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tests the "Sent notifications" entry point on the owner's notification screen. */
@RunWith(AndroidJUnit4::class)
class SentNotificationsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun ownerCanOpenSentNotifications() {
        var opened = 0

        composeRule.setContent {
            NotificationsScreen(
                notifications = emptyList(),
                onOpenLottery = {},
                roleLabel = "Owner",
                navController = rememberNavController(),
                onSentNotificationsClick = { opened++ }
            )
        }

        composeRule.onNodeWithText("Sent notifications").performClick()

        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun sentNotificationsAreHiddenWhenNotOffered() {
        composeRule.setContent {
            NotificationsScreen(
                notifications = emptyList(),
                onOpenLottery = {},
                navController = rememberNavController()
            )
        }

        composeRule.onNodeWithText("Sent notifications").assertDoesNotExist()
    }
}
