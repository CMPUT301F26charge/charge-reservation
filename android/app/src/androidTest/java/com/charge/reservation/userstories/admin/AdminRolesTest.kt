// User story: US 03.11.01 (#59) - As an admin, I should be able to be a campsite owner and/or entrant
// with my admin profile.
//
// Coverage note: the role list itself is built inside AppNavigation, which starts Firestore
// listeners, so this file tests the navigation each role gets and that admin tools are only
// in the admin role's navigation.
package com.charge.reservation.userstories.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.admin.AdminMenuScreen
import com.charge.reservation.ui.AppBottomBar
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests the bottom navigation for the entrant, owner and admin roles, and
 * the admin menu's tools.
 */
@RunWith(AndroidJUnit4::class)
class AdminRolesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun showBar(role: String?, onNavigate: (String) -> Unit = {}) {
        composeRule.setContent {
            AppBottomBar(activeRole = role, selectedRoute = "home", onNavigate = onNavigate)
        }
    }

    @Test
    fun adminRoleHasAdminToolsAlongsideBrowsingAndBookings() {
        showBar("Admin")

        listOf("Explore", "Campsites", "Bookings", "Admin").forEach {
            composeRule.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test
    fun adminTabOpensTheAdminMenu() {
        var route: String? = null
        showBar("Admin", onNavigate = { route = it })

        composeRule.onNodeWithText("Admin").performClick()

        composeRule.runOnIdle { assertEquals("admin", route) }
    }

    @Test
    fun entrantRoleHasNoAdminTools() {
        showBar("Entrant")

        listOf("Explore", "Lotteries", "Bookings", "Profile").forEach {
            composeRule.onNodeWithText(it).assertIsDisplayed()
        }
        composeRule.onNodeWithText("Admin").assertDoesNotExist()
    }

    @Test
    fun ownerRoleHasCampsitesButNoAdminTools() {
        var route: String? = null
        showBar("Owner", onNavigate = { route = it })

        listOf("Explore", "Campsites", "Lotteries", "Bookings", "Profile").forEach {
            composeRule.onNodeWithText(it).assertIsDisplayed()
        }
        composeRule.onNodeWithText("Campsites").performClick()
        composeRule.onNodeWithText("Admin").assertDoesNotExist()

        composeRule.runOnIdle { assertEquals("ownerCampsites", route) }
    }

    @Test
    fun noRoleShowsNoNavigation() {
        showBar(null)

        composeRule.onNodeWithText("Explore").assertDoesNotExist()
    }

    @Test
    fun adminMenuListsTheAdminTools() {
        val opened = mutableListOf<String>()

        composeRule.setContent {
            AdminMenuScreen(
                onProfilesClick = { opened += "profiles" },
                onImagesClick = { opened += "images" },
                onNotificationLogsClick = { opened += "notificationLogs" },
                onMessageLogsClick = { opened += "messageLogs" },
                onOwnerPrivilegesClick = { opened += "ownerPrivileges" },
                onReviewModerationClick = { opened += "reviewModeration" }
            )
        }

        composeRule.onNodeWithText("Browse profiles").performClick()
        composeRule.onNodeWithText("Browse images").performClick()
        composeRule.onNodeWithText("Notification logs").performClick()
        composeRule.onNodeWithText("Message logs").performClick()
        composeRule.onNodeWithText("Manage owner privileges").performClick()
        composeRule.onNodeWithText("Manage ratings and reviews").performClick()

        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    "profiles", "images", "notificationLogs",
                    "messageLogs", "ownerPrivileges", "reviewModeration"
                ),
                opened
            )
        }
    }
}
