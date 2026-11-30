// User story: US 01.10.01 (#23) - As an entrant, I want to opt out of receiving notifications.
// The server side (no lottery alert is created for an opted-out entrant) is covered by
// functions/lotteryDraw.test.js.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.UserProfile
import com.charge.reservation.profile.ProfileMenuScreen
import com.charge.reservation.profile.ProfileSettingsScreen
import com.charge.reservation.repository.UserProfileRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests the notification toggle on the Settings screen and how it is reached
 * from the profile menu.
 */
@RunWith(AndroidJUnit4::class)
class NotificationOptOutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val switchDescription = "Lottery and owner notifications"

    private fun showSettings(
        enabled: Boolean,
        isSaving: Boolean = false,
        error: String = "",
        onChange: ((Boolean) -> Unit)? = {}
    ) {
        composeRule.setContent {
            ProfileSettingsScreen(
                notificationEnabled = enabled,
                isSavingNotificationPreference = isSaving,
                notificationSaveError = error,
                onNotificationEnabledChange = onChange,
                isDeletingProfile = false,
                deleteProfileError = "",
                onDeleteProfileConfirmed = {}
            )
        }
    }

    @Test
    fun newProfilesHaveNotificationsOnByDefault() {
        assertTrue(UserProfile().notificationEnabled)
    }

    @Test
    fun switchReflectsTheSavedPreference() {
        showSettings(enabled = true)

        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(switchDescription).assertIsOn()
    }

    @Test
    fun turningNotificationsOffRequestsOptOut() {
        var requested: Boolean? = null
        showSettings(enabled = true, onChange = { requested = it })

        composeRule.onNodeWithContentDescription(switchDescription).performClick()

        composeRule.runOnIdle { assertEquals(false, requested) }
    }

    @Test
    fun turningNotificationsBackOnRequestsOptIn() {
        var requested: Boolean? = null
        showSettings(enabled = false, onChange = { requested = it })

        composeRule.onNodeWithContentDescription(switchDescription).assertIsOff().performClick()

        composeRule.runOnIdle { assertEquals(true, requested) }
    }

    @Test
    fun switchIsDisabledWhileSaving() {
        showSettings(enabled = true, isSaving = true)

        composeRule.onNodeWithText("Saving preference…").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(switchDescription).assertIsNotEnabled()
    }

    @Test
    fun failedSaveShowsTheError() {
        showSettings(enabled = true, error = "Could not save your preference.")

        composeRule.onNodeWithText("Could not save your preference.").assertIsDisplayed()
    }

    @Test
    fun lotteryResultsStayVisibleInApp() {
        showSettings(enabled = false)

        composeRule.onNodeWithText("You can view lottery results in My lotteries.").assertIsDisplayed()
    }

    @Test
    fun toggleIsHiddenWhenTheProfileCannotChangeIt() {
        showSettings(enabled = true, onChange = null)

        composeRule.onNodeWithContentDescription(switchDescription).assertDoesNotExist()
    }

    @Test
    fun settingsAreReachableFromTheProfileMenu() {
        var opened = 0

        composeRule.setContent {
            ProfileMenuScreen(
                onPersonalInfoClick = {},
                onNotificationsClick = {},
                onSettingsClick = { opened++ },
                onPoliciesClick = {},
                onMessagesClick = {}
            )
        }

        composeRule.onNodeWithText("Settings").performClick()

        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun repositoryRejectsBlankUserId() {
        var error: String? = null

        UserProfileRepository().updateNotificationPreference(
            userId = "",
            enabled = false,
            onSuccess = {},
            onFailure = { error = it.message }
        )

        assertEquals("User ID cannot be blank.", error)
    }
}
