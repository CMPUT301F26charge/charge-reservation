package com.charge.reservation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.UserProfile
import com.charge.reservation.profile.EditProfileScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests profile image management for #89.
 */
@RunWith(AndroidJUnit4::class)
class ProfileImageScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val profile = UserProfile(
        id = "test-user",
        name = "Test User",
        email = "test@example.com",
        profileImageUrl = "https://example.com/profile.jpg"
    )

    @Test
    fun defaultPictureIsDisplayed() {
        composeRule.setContent {
            EditProfileScreen(
                profile = profile.copy(profileImageUrl = null),
                isSaving = false,
                saveError = "",
                onRemoveImage = {},
                onSave = { _, _, _, _ -> }
            )
        }

        composeRule.onNodeWithContentDescription(
            "Default profile picture"
        ).assertIsDisplayed()

        composeRule.onNodeWithText("Remove Profile Picture")
            .assertDoesNotExist()
    }

    @Test
    fun imageSelectionIsAvailable() {
        composeRule.setContent {
            EditProfileScreen(
                profile = profile,
                isSaving = false,
                saveError = "",
                onSave = { _, _, _, _ -> }
            )
        }

        composeRule.onNodeWithText("Choose Profile Picture")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun imageRemovalRequiresConfirmation() {
        var removeCount = 0

        composeRule.setContent {
            EditProfileScreen(
                profile = profile,
                isSaving = false,
                saveError = "",
                onRemoveImage = { removeCount++ },
                onSave = { _, _, _, _ -> }
            )
        }

        composeRule.onNodeWithText("Remove Profile Picture")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithText("Remove Profile Picture?")
            .assertIsDisplayed()

        composeRule.onNodeWithText("Cancel")
            .performClick()

        composeRule.runOnIdle {
            assertEquals(0, removeCount)
        }
    }

    @Test
    fun confirmedRemovalCallsRepositoryCallback() {
        var removeCount = 0

        composeRule.setContent {
            EditProfileScreen(
                profile = profile,
                isSaving = false,
                saveError = "",
                onRemoveImage = { removeCount++ },
                onSave = { _, _, _, _ -> }
            )
        }

        composeRule.onNodeWithText("Remove Profile Picture")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithText("Remove")
            .performClick()

        composeRule.runOnIdle {
            assertEquals(1, removeCount)
        }
    }

    @Test
    fun removalErrorIsDisplayed() {
        composeRule.setContent {
            EditProfileScreen(
                profile = profile,
                isSaving = false,
                saveError = "Could not remove profile picture.",
                onRemoveImage = {},
                onSave = { _, _, _, _ -> }
            )
        }

        composeRule.onNodeWithText(
            "Could not remove profile picture."
        ).performScrollTo().assertIsDisplayed()
    }
}