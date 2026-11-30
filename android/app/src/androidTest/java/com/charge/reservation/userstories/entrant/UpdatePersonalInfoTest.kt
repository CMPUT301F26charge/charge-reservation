// User story: US 01.07.03 (#20) - As an entrant, I want to update my personal information, such as
// name, email, and phone number, on my profile.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.UserProfile
import com.charge.reservation.profile.EditProfileScreen
import com.charge.reservation.repository.UserProfileRepository
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI tests for editing personal information (moved from EditProfileScreenTest),
 * plus the repository's validation, which rejects bad input before anything
 * is written to Firestore.
 */
@RunWith(AndroidJUnit4::class)
class UpdatePersonalInfoTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var savedName: String? = null
    private var savedEmail: String? = null
    private var savedPhone: String? = null

    private val testProfile = UserProfile(
        id = "test-user-123",
        name = "Original Name",
        email = "original@example.com",
        phoneNumber = "1234567890"
    )

    @Before
    fun setUp() {
        savedName = null
        savedEmail = null
        savedPhone = null

        composeRule.setContent {
            ChargeReservationTheme {
                EditProfileScreen(
                    profile = testProfile,
                    isSaving = false,
                    saveError = "",
                    onSave = { name, email, phone, _ ->
                        savedName = name
                        savedEmail = email
                        savedPhone = phone
                    }
                )
            }
        }
    }

    @Test
    fun existingProfileInformationIsDisplayed() {
        composeRule
            .onNodeWithText("Original Name")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule
            .onNodeWithText("original@example.com")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule
            .onNodeWithText("1234567890")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun blankNameIsRejected() {
        composeRule
            .onNodeWithText("Name")
            .performTextClearance()

        composeRule
            .onNodeWithText("Save Changes")
            .performScrollTo()
            .performClick()

        composeRule
            .onNodeWithText("Please enter your name.")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.runOnIdle {
            assertNull(savedName)
        }
    }

    @Test
    fun invalidEmailIsRejected() {
        composeRule
            .onNodeWithText("Email")
            .performTextClearance()

        composeRule
            .onNodeWithText("Email")
            .performTextInput("invalid-email")

        composeRule
            .onNodeWithText("Save Changes")
            .performScrollTo()
            .performClick()

        composeRule
            .onNodeWithText(
                "Please enter a valid email address."
            )
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.runOnIdle {
            assertNull(savedEmail)
        }
    }

    @Test
    fun validChangesAreSubmitted() {
        composeRule
            .onNodeWithText("Name")
            .performTextClearance()

        composeRule
            .onNodeWithText("Name")
            .performTextInput("Updated Name")

        composeRule
            .onNodeWithText("Email")
            .performTextClearance()

        composeRule
            .onNodeWithText("Email")
            .performTextInput("updated@example.com")

        composeRule
            .onNodeWithText("Phone number (optional)")
            .performTextClearance()

        composeRule
            .onNodeWithText("Phone number (optional)")
            .performTextInput("9876543210")

        composeRule
            .onNodeWithText("Save Changes")
            .performScrollTo()
            .performClick()

        composeRule.runOnIdle {
            assertEquals("Updated Name", savedName)
            assertEquals("updated@example.com", savedEmail)
            assertEquals("9876543210", savedPhone)
        }
    }

    // ------------------------------------------------------------------
    // Repository validation (rejected before any Firestore write)
    // ------------------------------------------------------------------

    private fun updateError(
        profile: UserProfile = testProfile,
        name: String = "Updated Name",
        email: String = "updated@example.com"
    ): String? {
        var error: String? = null
        var succeeded = false

        UserProfileRepository().updateProfile(
            profile = profile,
            name = name,
            email = email,
            phoneNumber = "",
            imageUri = null,
            onSuccess = { succeeded = true },
            onFailure = { error = it.message }
        )

        assertEquals(false, succeeded)
        return error
    }

    @Test
    fun repositoryRejectsBlankName() {
        assertEquals("Please enter your name.", updateError(name = "   "))
    }

    @Test
    fun repositoryRejectsBlankEmail() {
        assertEquals("Please enter your email address.", updateError(email = " "))
    }

    @Test
    fun repositoryRejectsInvalidEmail() {
        assertEquals("Please enter a valid email address.", updateError(email = "not-an-email"))
    }

    @Test
    fun repositoryRejectsMissingUserId() {
        assertEquals("User ID cannot be empty.", updateError(profile = testProfile.copy(id = "")))
    }
}
