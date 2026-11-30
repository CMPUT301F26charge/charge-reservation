// User story: US 01.11.01 (#24) - As an entrant, I want to see the app policy and guidelines.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.profile.PoliciesScreen
import com.charge.reservation.profile.ProfileMenuScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests that a clearly labelled menu item opens the policies, and that the
 * policy text is readable and scrollable.
 */
@RunWith(AndroidJUnit4::class)
class AppPoliciesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun policiesItemInProfileMenuOpensThePolicies() {
        var opened = 0

        composeRule.setContent {
            ProfileMenuScreen(
                onPersonalInfoClick = {},
                onNotificationsClick = {},
                onSettingsClick = {},
                onPoliciesClick = { opened++ },
                onMessagesClick = {}
            )
        }

        composeRule.onNodeWithText("Policies").performClick()

        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun policiesScreenShowsTitleAndIntroduction() {
        composeRule.setContent { PoliciesScreen() }

        composeRule.onNodeWithText("Policies and guidelines").assertIsDisplayed()
        composeRule.onNodeWithText("By using the app, you agree to follow these rules.")
            .assertIsDisplayed()
    }

    @Test
    fun everySectionCanBeScrolledTo() {
        composeRule.setContent { PoliciesScreen() }

        listOf(
            "Your profile",
            "Lotteries",
            "Reservations",
            "Campsite owners",
            "Ratings",
            "Messages and conduct",
            "Notifications",
            "Your information"
        ).forEach { heading ->
            composeRule.onNodeWithText(heading).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun policyPointsAreReadable() {
        composeRule.setContent { PoliciesScreen() }

        composeRule.onNodeWithText("An invitation can be used for one reservation only.")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
