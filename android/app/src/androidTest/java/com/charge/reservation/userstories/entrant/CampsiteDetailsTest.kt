// User story: US 01.01.05 (#5) - As an entrant, I want to see details of a campsite.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.AvailabilityDay
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.ui.CampsiteDetailsScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests the entrant's campsite details screen: facilities, price, rules,
 * cancellation policy, availability, lottery information, map location,
 * and the promotional image placeholder.
 */
@RunWith(AndroidJUnit4::class)
class CampsiteDetailsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val campsite = Campsite(
        id = "1",
        name = "Pine Lake",
        location = "Edmonton",
        description = "Fire pit, picnic table, outhouse",
        tags = listOf("lakeside", "pets"),
        maxOccupancy = 4,
        pricePerNight = 35.0,
        rules = "No fires allowed",
        cancellationPolicy = "Cancel 24 hours early",
        latitude = 53.5,
        longitude = -113.5
    )

    /** Moved from CampsiteFeaturesTest: the details screen displays price and campsite policies. */
    @Test
    fun campsiteDetails() {
        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = Campsite("1", name = "Pine Lake", location = "Edmonton",
                    maxOccupancy = 4, pricePerNight = 35.0,
                    rules = "No fires allowed", cancellationPolicy = "Cancel 24 hours early"),
                onBack = {}
            )
        }
        composeRule.onNodeWithText("Pine Lake").assertIsDisplayed()
        composeRule.onNodeWithText("$35.00 per night").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No fires allowed").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cancel 24 hours early").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun facilitiesOccupancyAndTagsAreShown() {
        composeRule.setContent {
            CampsiteDetailsScreen(campsite = campsite, onBack = {})
        }

        composeRule.onNodeWithText("Fire pit, picnic table, outhouse")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Up to 4 guests").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Tags: lakeside, pets").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun missingImageShowsNoUploadedPhoto() {
        composeRule.setContent {
            CampsiteDetailsScreen(campsite = campsite, onBack = {})
        }

        // Without an upload the shared default photo (or an icon) is shown, not the campsite's own photo.
        composeRule.onNodeWithContentDescription("Photo of Pine Lake").assertDoesNotExist()
    }

    @Test
    fun mapLocationLinkIsShown() {
        composeRule.setContent {
            CampsiteDetailsScreen(campsite = campsite, onBack = {})
        }

        composeRule.onNodeWithText("View map location").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun onlyFutureNightsWithSpaceAreListed() {
        val today = LocalDate.now()
        val days = listOf(
            AvailabilityDay("1", today.plusDays(3), 4, 1),
            AvailabilityDay("1", today.plusDays(4), 4, 4),   // full
            AvailabilityDay("1", today.minusDays(2), 4, 0)   // in the past
        )

        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = campsite,
                onBack = {},
                availabilityDays = days,
                isLoadingAvailability = false
            )
        }

        composeRule.onNodeWithText("${today.plusDays(3)}: 3 guest spaces available")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("${today.plusDays(4)}: 0 guest spaces available")
            .assertDoesNotExist()
        composeRule.onNodeWithText("${today.minusDays(2)}: 4 guest spaces available")
            .assertDoesNotExist()
    }

    @Test
    fun noAvailableNightsMessage() {
        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = campsite,
                onBack = {},
                availabilityDays = emptyList(),
                isLoadingAvailability = false
            )
        }

        composeRule.onNodeWithText("No available nights.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun missingPriceRulesAndPolicyShowFallbacks() {
        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = Campsite(id = "2", name = "Bare Site"),
                onBack = {}
            )
        }

        composeRule.onNodeWithText("Price unavailable").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No rules provided").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No cancellation policy provided")
            .performScrollTo().assertIsDisplayed()
    }

    @Test
    fun lotteryInformationIsShown() {
        val lottery = Lottery(
            id = "lottery-1",
            campsiteIds = listOf("1"),
            winnerCount = 2,
            waitlistCapacity = 10
        )

        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = campsite,
                onBack = {},
                lottery = lottery,
                waitlistCount = 3
            )
        }

        composeRule.onNodeWithText("Number of winners: 2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Waitlist: 3 / 10").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun campsiteWithoutLotteryShowsMessage() {
        composeRule.setContent {
            CampsiteDetailsScreen(campsite = campsite, onBack = {})
        }

        composeRule.onNodeWithText("No lottery available for this campsite.")
            .performScrollTo().assertIsDisplayed()
    }

    @Test
    fun averageRatingOpensReviews() {
        var reviewClicks = 0

        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = campsite.copy(averageRating = 4.25, ratingCount = 4),
                onBack = {},
                onRatingClick = { reviewClicks++ }
            )
        }

        composeRule.onNodeWithText("★ 4.25 (4)  Reviews").performClick()

        composeRule.runOnIdle { assertEquals(1, reviewClicks) }
    }

    @Test
    fun backButtonReturnsToBrowsing() {
        var backClicks = 0

        composeRule.setContent {
            CampsiteDetailsScreen(campsite = campsite, onBack = { backClicks++ })
        }

        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.runOnIdle { assertEquals(1, backClicks) }
    }
}
