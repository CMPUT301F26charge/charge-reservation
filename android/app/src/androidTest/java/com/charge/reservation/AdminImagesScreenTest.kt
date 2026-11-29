package com.charge.reservation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.admin.AdminImagesScreen
import com.charge.reservation.model.AdminImage
import com.charge.reservation.model.AdminImageType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests administrator image browsing and removal
 * for user stories #56 and #53.
 */
@RunWith(AndroidJUnit4::class)
class AdminImagesScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val profileImage = AdminImage(
        documentId = "user-1",
        name = "Test User",
        url = "",
        type = AdminImageType.PROFILE
    )

    private val campsiteImage = AdminImage(
        documentId = "campsite-1",
        name = "Test Campsite",
        url = "",
        type = AdminImageType.CAMPSITE
    )

    @Test
    fun displaysProfileAndCampsiteImages() {
        composeRule.setContent {
            AdminImagesScreen(
                images = listOf(profileImage, campsiteImage),
                selectedImage = null,
                loading = false,
                removing = false,
                loadError = "",
                message = "",
                onRetry = {},
                onSelectImage = {},
                onRemoveImage = {}
            )
        }

        composeRule.onNodeWithText("Profile Image")
            .assertIsDisplayed()

        composeRule.onNodeWithText("Campsite Image")
            .assertExists()
    }

    @Test
    fun selectingImageCallsCallback() {
        var selected: AdminImage? = null

        composeRule.setContent {
            AdminImagesScreen(
                images = listOf(profileImage),
                selectedImage = null,
                loading = false,
                removing = false,
                loadError = "",
                message = "",
                onRetry = {},
                onSelectImage = { selected = it },
                onRemoveImage = {}
            )
        }

        composeRule.onNodeWithText("Test User")
            .performClick()

        composeRule.runOnIdle {
            assertEquals(profileImage, selected)
        }
    }

    @Test
    fun confirmedRemovalCallsCallback() {
        var removed: AdminImage? = null

        composeRule.setContent {
            AdminImagesScreen(
                images = emptyList(),
                selectedImage = profileImage,
                loading = false,
                removing = false,
                loadError = "",
                message = "",
                onRetry = {},
                onSelectImage = {},
                onRemoveImage = { removed = it }
            )
        }

        composeRule.onNodeWithText("Remove Image")
            .performClick()

        composeRule.runOnIdle {
            assertEquals(profileImage, removed)
        }
    }

    @Test
    fun cancellingDoesNotRemoveImage() {
        var removed: AdminImage? = null

        composeRule.setContent {
            AdminImagesScreen(
                images = emptyList(),
                selectedImage = profileImage,
                loading = false,
                removing = false,
                loadError = "",
                message = "",
                onRetry = {},
                onSelectImage = {},
                onRemoveImage = { removed = it }
            )
        }

        composeRule.onNodeWithText("Cancel")
            .performClick()

        composeRule.runOnIdle {
            assertNull(removed)
        }
    }

    @Test
    fun missingImageDisplaysPlaceholder() {
        composeRule.setContent {
            AdminImagesScreen(
                images = listOf(profileImage),
                selectedImage = null,
                loading = false,
                removing = false,
                loadError = "",
                message = "",
                onRetry = {},
                onSelectImage = {},
                onRemoveImage = {}
            )
        }

        composeRule.onNodeWithText("Image unavailable")
            .assertIsDisplayed()
    }

    @Test
    fun failedRemovalDisplaysError() {
        composeRule.setContent {
            AdminImagesScreen(
                images = emptyList(),
                selectedImage = campsiteImage,
                loading = false,
                removing = false,
                loadError = "",
                message = "Remove failed. Please try again.",
                onRetry = {},
                onSelectImage = {},
                onRemoveImage = {}
            )
        }

        composeRule.onNodeWithText(
            "Remove failed. Please try again."
        ).assertIsDisplayed()
    }

    @Test
    fun removalButtonDisabledDuringRemoval() {
        composeRule.setContent {
            AdminImagesScreen(
                images = emptyList(),
                selectedImage = profileImage,
                loading = false,
                removing = true,
                loadError = "",
                message = "",
                onRetry = {},
                onSelectImage = {},
                onRemoveImage = {}
            )
        }

        composeRule.onNodeWithText("Removing...")
            .assertIsNotEnabled()
    }

    @Test
    fun emptyListDisplaysMessage() {
        composeRule.setContent {
            AdminImagesScreen(
                images = emptyList(),
                selectedImage = null,
                loading = false,
                removing = false,
                loadError = "",
                message = "",
                onRetry = {},
                onSelectImage = {},
                onRemoveImage = {}
            )
        }

        composeRule.onNodeWithText("No uploaded images found.")
            .assertIsDisplayed()
    }
}