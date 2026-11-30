// User story: US 02.11.01 (#49) - As a campsite owner, I want entrants to confirm that they have read
// the campsite rules and policies before confirming their reservation.
package com.charge.reservation.userstories.owner

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.booking.RulesAcknowledgementScreen
import com.charge.reservation.model.Campsite
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests the rules acknowledgement step (first case moved from
 * RulesAcknowledgementScreenTest).
 */
@RunWith(AndroidJUnit4::class)
class RulesAcknowledgementTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val acknowledgement = "I have read and agree to the campsite rules and policies."

    /** Moved from RulesAcknowledgementScreenTest. */
    @Test
    fun confirmationRequiresAcknowledgement() {
        var confirmCount = 0

        val campsite = Campsite(
            id = "camp-001",
            name = "Pine Lake Campground",
            rules = "Quiet hours begin at 10 PM",
            cancellationPolicy = "Cancel 48 hours in advance"
        )

        rule.setContent {
            RulesAcknowledgementScreen(
                campsite = campsite,
                bookingId = "test-booking-001",
                onConfirmClick = {
                    confirmCount++
                },
                onBackClick = {}
            )
        }

        val confirmButton = rule.onNodeWithText(
            "Continue to Confirmation"
        )

        // Initially disabled.
        confirmButton.assertIsNotEnabled()

        // Rules and policies must be visible.
        rule.onNodeWithText(
            "Quiet hours begin at 10 PM"
        ).assertExists()

        rule.onNodeWithText(
            "Cancel 48 hours in advance"
        ).assertExists()

        // Check acknowledgement.
        rule.onNodeWithText(
            "I have read and agree to the campsite rules and policies."
        ).performClick()

        confirmButton.assertIsEnabled()
        confirmButton.performClick()

        rule.runOnIdle {
            assertEquals(1, confirmCount)
        }
    }

    @Test
    fun uncheckingTheAcknowledgementBlocksConfirmationAgain() {
        rule.setContent {
            RulesAcknowledgementScreen(
                campsite = Campsite(id = "camp-001", name = "Pine Lake", rules = "No fires"),
                bookingId = "booking-1",
                onConfirmClick = {},
                onBackClick = {}
            )
        }

        rule.onNodeWithText(acknowledgement).performClick()
        rule.onNodeWithText("Continue to Confirmation").assertIsEnabled()

        rule.onNodeWithText(acknowledgement).performClick()
        rule.onNodeWithText("Continue to Confirmation").assertIsNotEnabled()
    }

    @Test
    fun missingRulesAndPolicyShowFallbacks() {
        rule.setContent {
            RulesAcknowledgementScreen(
                campsite = Campsite(id = "camp-001", name = "Pine Lake"),
                bookingId = "booking-1",
                onConfirmClick = {},
                onBackClick = {}
            )
        }

        rule.onNodeWithText("No additional campsite rules provided.").assertExists()
        rule.onNodeWithText("No cancellation policy provided.").assertExists()
    }

    @Test
    fun backLeavesWithoutConfirming() {
        var backs = 0
        var confirms = 0

        rule.setContent {
            RulesAcknowledgementScreen(
                campsite = Campsite(id = "camp-001", name = "Pine Lake", rules = "No fires"),
                bookingId = "booking-1",
                onConfirmClick = { confirms++ },
                onBackClick = { backs++ }
            )
        }

        rule.onNodeWithText("Back").performClick()

        rule.runOnIdle {
            assertEquals(1, backs)
            assertEquals(0, confirms)
        }
    }
}
