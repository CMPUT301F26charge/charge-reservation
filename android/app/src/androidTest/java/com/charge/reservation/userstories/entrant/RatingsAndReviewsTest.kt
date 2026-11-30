// User stories:
//   US 01.13.01 (#26) - As an entrant, I want to give a rating for a campsite.
//   US 01.13.02 (#90) - As an entrant, I want to post a review for a campsite.
// Combined because a rating and a written review are posted together from the same form and
// saved as one Rating record.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Rating
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.repository.MAX_REVIEW_LENGTH
import com.charge.reservation.repository.ReviewEligibility
import com.charge.reservation.repository.ReviewException
import com.charge.reservation.repository.ReviewRepository
import com.charge.reservation.repository.hasCompletedStay
import com.charge.reservation.repository.reviewMessage
import com.charge.reservation.review.CreateReviewScreen
import com.charge.reservation.review.averageScore
import com.charge.reservation.review.formatRating
import com.charge.reservation.review.starText
import com.charge.reservation.ui.CampsiteDetailsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests who may rate and review a campsite, how the average is calculated
 * and shown, the review form, and validation that happens before anything
 * is saved.
 */
@RunWith(AndroidJUnit4::class)
class RatingsAndReviewsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 11, 26)

    private fun stay(
        checkOut: LocalDate,
        status: ReservationStatus = ReservationStatus.CONFIRMED,
        campsiteId: String = "pine",
        entrantId: String = "entrant-1"
    ) = Reservation(
        id = "res-$checkOut-$status",
        campsiteId = campsiteId,
        entrantId = entrantId,
        checkInDate = checkOut.minusDays(2),
        checkOutDate = checkOut,
        status = status
    )

    // ------------------------------------------------------------------
    // Eligibility: only entrants with a completed stay
    // ------------------------------------------------------------------

    @Test
    fun completedStayAllowsAReview() {
        assertTrue(hasCompletedStay(listOf(stay(today.minusDays(1))), "pine", "entrant-1", today))
    }

    @Test
    fun checkoutTodayCountsAsCompleted() {
        assertTrue(hasCompletedStay(listOf(stay(today)), "pine", "entrant-1", today))
    }

    @Test
    fun upcomingOrCancelledStaysDoNotAllowAReview() {
        val stays = listOf(
            stay(today.plusDays(3)),
            stay(today.minusDays(3), status = ReservationStatus.CANCELLED),
            stay(today.minusDays(3), status = ReservationStatus.REJECTED)
        )

        assertFalse(hasCompletedStay(stays, "pine", "entrant-1", today))
    }

    @Test
    fun staysAtOtherCampsitesOrByOtherEntrantsDoNotCount() {
        val stays = listOf(
            stay(today.minusDays(3), campsiteId = "river"),
            stay(today.minusDays(3), entrantId = "entrant-2")
        )

        assertFalse(hasCompletedStay(stays, "pine", "entrant-1", today))
    }

    @Test
    fun ineligibleUsersGetAnExplanation() {
        assertEquals("", ReviewEligibility.CAN_REVIEW.message)
        assertEquals(
            "You can review this campsite after you complete a stay here.",
            ReviewEligibility.NO_COMPLETED_STAY.message
        )
        assertEquals(
            "You have already reviewed this campsite.",
            ReviewEligibility.ALREADY_REVIEWED.message
        )
        assertEquals("You can't review your own campsite.", ReviewEligibility.OWN_CAMPSITE.message)
    }

    // ------------------------------------------------------------------
    // US 01.13.01: average rating
    // ------------------------------------------------------------------

    @Test
    fun averageUsesEveryScoredReview() {
        val reviews = listOf(
            Rating(campsiteId = "pine", raterId = "a", score = 5),
            Rating(campsiteId = "pine", raterId = "b", score = 4, text = "Nice"),
            Rating(campsiteId = "pine", raterId = "c", score = null)
        )

        assertEquals(4.5, averageScore(reviews)!!, 0.0001)
    }

    @Test
    fun noRatingsHasNoAverage() {
        assertNull(averageScore(emptyList()))
    }

    @Test
    fun averageIsShownToTwoDecimalPlaces() {
        assertEquals("4.26", formatRating(4.256))
        assertEquals("3.00", formatRating(3.0))
    }

    @Test
    fun starsAreFilledToTheScoreOutOfFive() {
        assertEquals("★★★☆☆", starText(3))
        assertEquals("☆☆☆☆☆", starText(0))
        assertEquals("★★★★★", starText(9))
    }

    @Test
    fun unratedCampsiteSaysNoRatingsYet() {
        composeRule.setContent {
            CampsiteDetailsScreen(campsite = Campsite(id = "pine", name = "Pine Lake"), onBack = {})
        }

        composeRule.onNodeWithText("No ratings yet  Reviews").assertIsDisplayed()
    }

    // ------------------------------------------------------------------
    // Review form
    // ------------------------------------------------------------------

    @Test
    fun postingIsDisabledUntilAStarIsChosen() {
        composeRule.setContent {
            CreateReviewScreen(campsiteId = "pine", userId = "entrant-1", onReviewPosted = {})
        }

        composeRule.onNodeWithText("Tap a star to rate").assertIsDisplayed()
        composeRule.onNodeWithText("Post review").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun choosingAStarShowsTheScoreAndEnablesPosting() {
        composeRule.setContent {
            CreateReviewScreen(campsiteId = "pine", userId = "entrant-1", onReviewPosted = {})
        }

        composeRule.onNodeWithContentDescription("4 stars").performClick()

        composeRule.onNodeWithText("4 out of 5 stars").assertIsDisplayed()
        composeRule.onNodeWithText("Post review").performScrollTo().assertIsEnabled()
    }

    @Test
    fun writtenReviewIsOptionalAndCounted() {
        composeRule.setContent {
            CreateReviewScreen(campsiteId = "pine", userId = "entrant-1", onReviewPosted = {})
        }

        composeRule.onNodeWithText("0 / $MAX_REVIEW_LENGTH").assertIsDisplayed()
        composeRule.onNodeWithText("Review (optional)").performTextInput("Great")
        composeRule.onNodeWithText("5 / $MAX_REVIEW_LENGTH").assertIsDisplayed()
    }

    // ------------------------------------------------------------------
    // Validation before saving
    // ------------------------------------------------------------------

    private fun createReviewError(
        campsiteId: String = "pine",
        score: Int = 4,
        text: String = ""
    ): String? {
        var error: String? = null
        var posted = false

        ReviewRepository().createReview(
            campsiteId = campsiteId,
            userId = "entrant-1",
            score = score,
            text = text,
            onSuccess = { posted = true },
            onFailure = { error = it.message }
        )

        assertFalse(posted)
        return error
    }

    @Test
    fun ratingMustBeOneToFiveStars() {
        assertEquals("Please choose a rating from 1 to 5 stars.", createReviewError(score = 0))
        assertEquals("Please choose a rating from 1 to 5 stars.", createReviewError(score = 6))
    }

    @Test
    fun reviewTextCannotBeTooLong() {
        assertEquals(
            "Reviews can be at most $MAX_REVIEW_LENGTH characters.",
            createReviewError(text = "a".repeat(MAX_REVIEW_LENGTH + 1))
        )
    }

    @Test
    fun missingCampsiteCannotBeReviewed() {
        assertEquals("This campsite can't be reviewed.", createReviewError(campsiteId = ""))
    }

    @Test
    fun reviewErrorsAreFoundInsideWrappedExceptions() {
        val wrapped = RuntimeException("transaction failed", ReviewException("You have already reviewed this campsite."))

        assertEquals("You have already reviewed this campsite.", wrapped.reviewMessage("fallback"))
        assertEquals("fallback", RuntimeException("other").reviewMessage("fallback"))
    }
}
