// User story: US 01.01.04 (#4) - As an entrant, I want to see campsite summary information
// including name, location, maximum occupancy, and rating.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Campsite
import com.charge.reservation.ui.CampsiteCard
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tests the campsite summary card shown in search results. */
@RunWith(AndroidJUnit4::class)
class CampsiteSummaryTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** Moved from CampsiteFeaturesTest: the summary card shows its information and can be selected. */
    @Test
    fun summaryCard() {
        var clicked = false
        composeRule.setContent {
            CampsiteCard(
                campsite = Campsite("1", name = "Pine Lake", location = "Edmonton",
                    maxOccupancy = 4, averageRating = 4.2),
                onClick = { clicked = true }
            )
        }
        composeRule.onNodeWithText("Edmonton • Maximum 4 guests").assertIsDisplayed()
        composeRule.onNodeWithText("Rating: ★ 4.2").assertIsDisplayed()
        composeRule.onNodeWithText("Pine Lake").performClick()
        composeRule.runOnIdle { assertTrue(clicked) }
    }

    @Test
    fun unratedCampsiteShowsNoRatingsYet() {
        composeRule.setContent {
            CampsiteCard(
                campsite = Campsite("2", name = "River Camp", location = "Calgary", maxOccupancy = 6),
                onClick = {}
            )
        }

        composeRule.onNodeWithText("River Camp").assertIsDisplayed()
        composeRule.onNodeWithText("Calgary • Maximum 6 guests").assertIsDisplayed()
        composeRule.onNodeWithText("No ratings yet").assertIsDisplayed()
    }

    @Test
    fun ratingIsRoundedToOneDecimalPlace() {
        composeRule.setContent {
            CampsiteCard(
                campsite = Campsite("3", name = "Aspen", location = "Jasper",
                    maxOccupancy = 2, averageRating = 3.666),
                onClick = {}
            )
        }

        composeRule.onNodeWithText("Rating: ★ 3.7").assertIsDisplayed()
    }

    @Test
    fun missingOccupancyIsShownAsUnknown() {
        composeRule.setContent {
            CampsiteCard(
                campsite = Campsite("4", name = "Unknown Size", location = "Banff"),
                onClick = {}
            )
        }

        composeRule.onNodeWithText("Banff • Maximum ? guests").assertIsDisplayed()
    }
}
