// User story: US 03.08.01 (#58) - As an admin, I want to review logs of all notifications.
//
// Coverage note: AdminNotificationLogsRoute creates its own AdminManagementRepository, which checks
// the signed-in user is an admin and reads every notification from Firestore, so the log entries
// cannot be filled with test data. This file covers how admins reach the log, what it shows first,
// and the send states the log distinguishes.
package com.charge.reservation.userstories.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.admin.AdminMenuScreen
import com.charge.reservation.admin.AdminNotificationLogsRoute
import com.charge.reservation.model.NotificationSendStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tests the admin notification log. */
@RunWith(AndroidJUnit4::class)
class NotificationLogsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun adminMenuOpensNotificationLogs() {
        var opened = 0

        composeRule.setContent {
            AdminMenuScreen(
                onProfilesClick = {},
                onImagesClick = {},
                onNotificationLogsClick = { opened++ },
                onMessageLogsClick = {}
            )
        }

        composeRule.onNodeWithText("Notification logs").performClick()

        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun logIsTitledAndExplainsWhatIsRecorded() {
        composeRule.setContent {
            AdminNotificationLogsRoute()
        }

        composeRule.onNodeWithText("Notification logs").assertIsDisplayed()
        composeRule.onNodeWithText("One record per recipient. Read status is not collected.")
            .assertIsDisplayed()
    }

    @Test
    fun mutedAndFailedSendsAreDistinctFromSuccessfulOnes() {
        assertEquals(
            listOf("PENDING", "SENT", "FAILED", "SKIPPED"),
            NotificationSendStatus.entries.map { it.name }
        )
    }
}
