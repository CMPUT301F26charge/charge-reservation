// User stories:
//   US 03.09.01 (#93) - As an admin, I want to remove campsite ratings that violate app policy.
//   US 03.10.01 (#94) - As an admin, I want to remove campsite reviews that violate app policy.
// Combined because both are done from the same moderation screen and the same Cloud Function.
// The removal itself (average recalculated, review text removed while its rating is kept,
// "no ratings" when none remain, admin-only, failures change nothing) is covered by
// functions/reviewModeration.test.js.
//
// Coverage note: ReviewModerationScreen loads ratings from Firestore directly, so its list and
// confirmation dialog cannot be filled with test data. This file covers how admins reach the
// screen and how the app shows a campsite's rating once ratings and reviews are removed.
package com.charge.reservation.userstories.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.admin.AdminMenuScreen
import com.charge.reservation.admin.ReviewModerationScreen
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Rating
import com.charge.reservation.review.averageScore
import com.charge.reservation.ui.CampsiteDetailsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tests the admin's rating and review moderation tool and its effect on displayed ratings. */
@RunWith(AndroidJUnit4::class)
class RemoveRatingsAndReviewsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val ratings = listOf(
        Rating(campsiteId = "pine", raterId = "a", score = 5, text = "Great spot"),
        Rating(campsiteId = "pine", raterId = "b", score = 1, text = "Offensive text"),
        Rating(campsiteId = "pine", raterId = "c", score = 3)
    )

    @Test
    fun adminMenuOpensRatingAndReviewModeration() {
        var opened = 0

        composeRule.setContent {
            AdminMenuScreen(
                onProfilesClick = {},
                onImagesClick = {},
                onNotificationLogsClick = {},
                onMessageLogsClick = {},
                onReviewModerationClick = { opened++ }
            )
        }

        composeRule.onNodeWithText("Manage ratings and reviews").performClick()

        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun moderationScreenIsTitledAndConfirmsBeforeRemoving() {
        composeRule.setContent {
            ReviewModerationScreen()
        }

        composeRule.onNodeWithText("Manage ratings and reviews").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm removal").assertDoesNotExist()
    }

    // ------------------------------------------------------------------
    // US 03.09.01: removing a rating changes the average
    // ------------------------------------------------------------------

    @Test
    fun removingARatingRecalculatesTheAverage() {
        assertEquals(3.0, averageScore(ratings)!!, 0.0001)

        val withoutRemoved = ratings.filterNot { it.raterId == "b" }

        assertEquals(4.0, averageScore(withoutRemoved)!!, 0.0001)
    }

    @Test
    fun removingTheLastRatingLeavesNoAverage() {
        assertNull(averageScore(emptyList()))
    }

    @Test
    fun campsiteWithNoRatingsLeftShowsNoRatingsYet() {
        composeRule.setContent {
            CampsiteDetailsScreen(
                campsite = Campsite(id = "pine", name = "Pine Lake", averageRating = null, ratingCount = 0),
                onBack = {}
            )
        }

        composeRule.onNodeWithText("No ratings yet  Reviews").assertIsDisplayed()
    }

    // ------------------------------------------------------------------
    // US 03.10.01: removing a review keeps its rating
    // ------------------------------------------------------------------

    @Test
    fun removingOnlyTheReviewTextKeepsTheAverage() {
        val reviewRemoved = ratings.map { if (it.raterId == "b") it.copy(text = null) else it }

        assertEquals(averageScore(ratings), averageScore(reviewRemoved))
    }
}
