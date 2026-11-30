// User story: US 01.08.01 (#21) - As an entrant, I want to delete my profile.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.profile.ProfileMenuScreen
import com.charge.reservation.profile.ProfileSettingsScreen
import com.charge.reservation.repository.UserProfileRepository
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests deleting a profile from the Settings screen: the confirmation dialog,
 * cancelling without changes, progress and error states, and the
 * repository refusing a blank user ID.
 */
@RunWith(AndroidJUnit4::class)
class DeleteProfileTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun showMenu(
        isDeleting: Boolean = false,
        error: String = "",
        onDeleteConfirmed: () -> Unit = {}
    ) {
        composeRule.setContent {
            ChargeReservationTheme {
                ProfileSettingsScreen(
                    notificationEnabled = true,
                    isSavingNotificationPreference = false,
                    notificationSaveError = "",
                    onNotificationEnabledChange = {},
                    isDeletingProfile = isDeleting,
                    deleteProfileError = error,
                    onDeleteProfileConfirmed = onDeleteConfirmed
                )
            }
        }
    }

    @Test
    fun deleteOptionIsInSettingsFromTheProfileMenu() {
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
    fun deleteRequiresConfirmation() {
        var deletions = 0
        showMenu(onDeleteConfirmed = { deletions++ })

        composeRule.onNodeWithText("Delete profile").performClick()

        composeRule.onNodeWithText("Delete profile?").assertIsDisplayed()
        composeRule.onNodeWithText(
            "This permanently deletes your profile. This cannot be undone."
        ).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(0, deletions) }
    }

    @Test
    fun cancellingLeavesTheProfileUnchanged() {
        var deletions = 0
        showMenu(onDeleteConfirmed = { deletions++ })

        composeRule.onNodeWithText("Delete profile").performClick()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithText("Delete profile?").assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(0, deletions) }
    }

    @Test
    fun confirmingDeletesOnce() {
        var deletions = 0
        showMenu(onDeleteConfirmed = { deletions++ })

        composeRule.onNodeWithText("Delete profile").performClick()
        composeRule.onNodeWithText("Delete").performClick()

        composeRule.onNodeWithText("Delete profile?").assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(1, deletions) }
    }

    @Test
    fun deleteButtonIsReplacedByProgressWhileDeleting() {
        showMenu(isDeleting = true)

        composeRule.onNodeWithText("Delete profile").assertDoesNotExist()
    }

    @Test
    fun failedDeletionShowsTheError() {
        showMenu(error = "Could not delete your profile. Please try again.")

        composeRule.onNodeWithText("Could not delete your profile. Please try again.")
            .assertIsDisplayed()
    }

    @Test
    fun repositoryRejectsBlankUserId() {
        var error: String? = null
        var succeeded = false

        UserProfileRepository().deleteProfile(
            userId = " ",
            onSuccess = { succeeded = true },
            onFailure = { error = it.message }
        )

        assertFalse(succeeded)
        assertEquals("User ID cannot be blank.", error)
    }
}
