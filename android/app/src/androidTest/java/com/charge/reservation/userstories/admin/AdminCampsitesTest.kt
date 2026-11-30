// User stories:
//   US 03.04.01 (#54) - As an admin, I want to browse campsites.
//   US 03.01.01 (#51) - As an admin, I want to remove registered campsites.
// Combined because campsites are browsed and removed from the same admin screen
// (AdminCampsitesRoute). The server side of a removal (removed lotteries are never drawn) is
// covered by functions/removedLotteryDraw.test.js.
//
// Coverage note: AdminCampsitesRoute creates its own AdminManagementRepository, which checks the
// signed-in user is an admin and reads every campsite from Firestore, so the list, the details
// dialog, and the removal confirmation cannot be filled with test data. This file covers how admins
// reach the screen, what it shows first, and where a removed campsite stops appearing.
package com.charge.reservation.userstories.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.admin.AdminCampsitesRoute
import com.charge.reservation.admin.AdminMenuScreen
import com.charge.reservation.lottery.CreateLotteryScreen
import com.charge.reservation.model.Campsite
import com.charge.reservation.owner.OwnerCampsiteFilter
import com.charge.reservation.ui.AppBottomBar
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tests the admin campsite browser and where a removed campsite stops appearing. */
@RunWith(AndroidJUnit4::class)
class AdminCampsitesTest {

    @get:Rule
    val composeRule = createComposeRule()

    // ------------------------------------------------------------------
    // US 03.04.01: browse campsites
    // ------------------------------------------------------------------

    @Test
    fun adminMenuOpensBrowseCampsites() {
        var opened = 0

        composeRule.setContent {
            AdminMenuScreen(
                onProfilesClick = {},
                onImagesClick = {},
                onNotificationLogsClick = {},
                onMessageLogsClick = {},
                onCampsitesClick = { opened++ }
            )
        }

        composeRule.onNodeWithText("Browse campsites").performClick()

        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun adminCampsitesTabOpensTheCampsiteBrowser() {
        var route: String? = null

        composeRule.setContent {
            AppBottomBar(activeRole = "Admin", selectedRoute = "home", onNavigate = { route = it })
        }

        composeRule.onNodeWithText("Campsites").performClick()

        composeRule.runOnIdle { assertEquals("adminCampsites", route) }
    }

    @Test
    fun campsiteBrowserIsTitledAndDoesNotRemoveAnythingOnOpen() {
        composeRule.setContent {
            AdminCampsitesRoute()
        }

        composeRule.onNodeWithText("Browse campsites").assertIsDisplayed()
        // Removal needs a campsite to be selected and the removal to be confirmed.
        composeRule.onNodeWithText("Remove campsite?").assertDoesNotExist()
    }

    // ------------------------------------------------------------------
    // US 03.01.01: remove registered campsites
    // ------------------------------------------------------------------

    @Test
    fun removedCampsiteLeavesItsOwnersList() {
        val campsites = listOf(
            Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake"),
            Campsite(id = "river", ownerId = "owner-1", name = "River Camp", removed = true)
        )

        assertEquals(listOf("pine"), OwnerCampsiteFilter.filter(campsites, "owner-1").map { it.id })
    }

    @Test
    fun removedCampsiteIsNotOfferedInLotteryChoices() {
        val pine = Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake")
        val removed = Campsite(id = "river", ownerId = "owner-1", name = "River Camp", removed = true)

        composeRule.setContent {
            ChargeReservationTheme {
                CreateLotteryScreen(
                    campsite = pine,
                    availableCampsites = listOf(pine, removed),
                    lotteryId = "lottery-1",
                    isSaving = false,
                    errorMessage = "",
                    onCreateLottery = {}
                )
            }
        }

        composeRule.onNodeWithText("River Camp").assertDoesNotExist()
    }
}
