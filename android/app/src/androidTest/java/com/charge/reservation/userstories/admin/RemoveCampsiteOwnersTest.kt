// User story: US 03.07.01 (#57) - As an admin, I want to remove campsite owners that violate app policy.
// The removal itself (owner role removed, listings and lotteries made unavailable, future
// reservations cancelled with a reason, entrant access kept, admin-only) is a Cloud Function and
// is covered by functions/ownerPrivileges.test.js.
//
// Coverage note: OwnerPrivilegeScreen loads owners from Firestore directly, so its list and the
// confirmation dialog cannot be filled with test data. This file covers how admins reach the
// screen, what it shows first, and what a former owner keeps.
package com.charge.reservation.userstories.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.admin.AdminMenuScreen
import com.charge.reservation.admin.OwnerPrivilegeScreen
import com.charge.reservation.ui.AppBottomBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tests the admin's owner-removal tool and the navigation a removed owner keeps. */
@RunWith(AndroidJUnit4::class)
class RemoveCampsiteOwnersTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun adminMenuOpensOwnerPrivileges() {
        var opened = 0

        composeRule.setContent {
            AdminMenuScreen(
                onProfilesClick = {},
                onImagesClick = {},
                onNotificationLogsClick = {},
                onMessageLogsClick = {},
                onOwnerPrivilegesClick = { opened++ }
            )
        }

        composeRule.onNodeWithText("Manage owner privileges").performClick()

        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun ownerPrivilegeScreenExplainsWhatToDo() {
        var removedOwner: String? = null

        composeRule.setContent {
            OwnerPrivilegeScreen(onRemoveOwner = { ownerId, _, _ -> removedOwner = ownerId })
        }

        composeRule.onNodeWithText("Manage owner privileges").assertIsDisplayed()
        composeRule.onNodeWithText("Select an owner to remove their owner privileges.").assertIsDisplayed()
        // Nothing is removed until an owner is selected and the removal is confirmed.
        composeRule.onNodeWithText("Remove owner privileges?").assertDoesNotExist()
        composeRule.runOnIdle { assertNull(removedOwner) }
    }

    @Test
    fun removedOwnerKeepsEntrantNavigation() {
        // A former owner is left with only the entrant role.
        composeRule.setContent {
            AppBottomBar(activeRole = "Entrant", selectedRoute = "home", onNavigate = {})
        }

        listOf("Explore", "Lotteries", "Bookings", "Profile").forEach {
            composeRule.onNodeWithText(it).assertIsDisplayed()
        }
        composeRule.onNodeWithText("Campsites").assertDoesNotExist()
    }
}
