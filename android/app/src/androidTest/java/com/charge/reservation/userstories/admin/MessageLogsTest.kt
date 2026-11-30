// User story: US 03.12.01 (#60) - As an admin, I want to review logs of all messages from campsite
// owners to entrants who reserved their campsite.
//
// Coverage note: the log is ReservationMessagesScreen(admin = true), which reads every message from
// Firestore directly, so log entries cannot be filled with test data. This file covers how admins
// reach the log and what it shows first.
package com.charge.reservation.userstories.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.admin.AdminMenuScreen
import com.charge.reservation.message.ReservationMessagesScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tests the admin message log. */
@RunWith(AndroidJUnit4::class)
class MessageLogsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun adminMenuOpensMessageLogs() {
        var opened = 0

        composeRule.setContent {
            AdminMenuScreen(
                onProfilesClick = {},
                onImagesClick = {},
                onNotificationLogsClick = {},
                onMessageLogsClick = { opened++ }
            )
        }

        composeRule.onNodeWithText("Message logs").performClick()

        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun adminLogIsTitledDifferentlyFromAPersonalInbox() {
        composeRule.setContent {
            ReservationMessagesScreen(userId = "admin-1", admin = true)
        }

        composeRule.onNodeWithText("Message logs").assertIsDisplayed()
        composeRule.onNodeWithText("Messages").assertDoesNotExist()
    }
}
