// User story: US 01.09.01 (#22) - As an entrant, I want to be identified by my device, so that I do
// not have to use a username and password.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.profile.CreateProfileScreen
import com.charge.reservation.repository.AuthRepository
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Tests that a new user starts profile setup without any username or password
 * (profile setup cases moved from CreateProfileScreenTest), and that the
 * device's Firebase identity stays the same between launches.
 */
@RunWith(AndroidJUnit4::class)
class DeviceIdentificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var submittedName: String? = null
    private var submittedEmail: String? = null
    private var submittedPhoneNumber: String? = null

    @Before
    fun setUp() {
        composeRule.setContent {
            ChargeReservationTheme {
                CreateProfileScreen(
                    onCreateProfile = { name, email, phoneNumber ->
                        submittedName = name
                        submittedEmail = email
                        submittedPhoneNumber = phoneNumber
                    }
                )
            }
        }
    }

    @Test
    fun profileSetupDoesNotAskForUsernameOrPassword() {
        composeRule.onNodeWithText("Name").assertIsDisplayed()
        composeRule.onNodeWithText("Email").assertIsDisplayed()
        composeRule.onNodeWithText("Username", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Password", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun blankName_showsErrorWithoutSubmitting() {
        composeRule.onNodeWithText("Create Profile").performClick()

        composeRule.onNodeWithText("Please enter your name.").assertIsDisplayed()

        composeRule.runOnIdle { assertNull(submittedName) }
    }

    @Test
    fun invalidEmail_showsErrorWithoutSubmitting() {
        composeRule.onNodeWithText("Name").performTextInput("Test Name")

        composeRule.onNodeWithText("Email").performTextInput("test email")

        composeRule.onNodeWithText("Create Profile").performClick()

        composeRule.onNodeWithText("Please enter a valid email address.").assertIsDisplayed()

        composeRule.runOnIdle { assertNull(submittedName) }
    }

    @Test
    fun validInformationWithSpaces_submitsTrimmedValues() {
        composeRule.onNodeWithText("Name").performTextInput("  Test Name  ")

        composeRule.onNodeWithText("Email").performTextInput("  test@testmail.com  ")

        composeRule.onNodeWithText("Phone number (optional)").performTextInput("  1234567890  ")

        composeRule.onNodeWithText("Create Profile").performClick()

        composeRule.runOnIdle {
            assertEquals("Test Name", submittedName)
            assertEquals("test@testmail.com", submittedEmail)
            assertEquals("1234567890", submittedPhoneNumber)
        }
    }

    /**
     * Integration check: needs a network connection the first time the device
     * signs in anonymously. Later calls reuse the saved Firebase user.
     */
    @Test
    fun sameInstallationKeepsTheSameIdentity() {
        val first = requestUserId()
        val second = requestUserId()

        assertNotNull(first)
        assertTrue(first!!.isNotBlank())
        assertEquals(first, second)
    }

    private fun requestUserId(): String? {
        val latch = CountDownLatch(1)
        var userId: String? = null
        var error: Exception? = null

        AuthRepository().getOrCreateUserId(
            onSuccess = {
                userId = it
                latch.countDown()
            },
            onFailure = {
                error = it
                latch.countDown()
            }
        )

        assertTrue("Sign-in timed out", latch.await(30, TimeUnit.SECONDS))
        assertNull("Sign-in failed: ${error?.message}", error)
        return userId
    }
}
