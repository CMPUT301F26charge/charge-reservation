// User story: US 02.01.04 (#30) - As a campsite owner, I want to view details of my campsite.
package com.charge.reservation.userstories.owner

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
import com.charge.reservation.owner.OwnerCampsiteDetailsScreen
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests the owner's campsite details screen: saved listing information,
 * nightly availability, the photo, and the actions offered.
 */
@RunWith(AndroidJUnit4::class)
class OwnerCampsiteDetailsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val campsite = Campsite(
        id = "pine",
        ownerId = "owner-1",
        name = "Pine Lake",
        description = "Fire pit and picnic table",
        location = "Edmonton, Alberta",
        maxOccupancy = 4,
        pricePerNight = 25.0,
        tags = listOf("lakeside", "pets"),
        rules = "Quiet after 10 PM",
        cancellationPolicy = "Cancel 2 days before",
        latitude = 53.5,
        longitude = -113.5
    )

    private fun show(
        campsite: Campsite? = this.campsite,
        days: List<AvailabilityDay> = emptyList(),
        isLoadingAvailability: Boolean = false,
        availabilityError: String = "",
        lotteries: List<Lottery> = emptyList(),
        onEdit: () -> Unit = {},
        onRetryAvailability: () -> Unit = {}
    ) {
        composeRule.setContent {
            ChargeReservationTheme {
                OwnerCampsiteDetailsScreen(
                    campsite = campsite,
                    availabilityDays = days,
                    isLoadingAvailability = isLoadingAvailability,
                    availabilityError = availabilityError,
                    lotteries = lotteries,
                    isLoadingLotteries = false,
                    lotteriesError = "",
                    onRetryLotteries = {},
                    onRetryAvailability = onRetryAvailability,
                    onViewBookedDatesClick = {},
                    onViewEntrantsClick = {},
                    onEditCampsiteClick = onEdit,
                    onCreateLotteryClick = {},
                    onEditLotteryClick = {},
                    onShareLotteryClick = {},
                    onJoinSharedLotteryClick = {}
                )
            }
        }
    }

    @Test
    fun savedListingInformationIsShown() {
        show()

        composeRule.onNodeWithText("Campsite details").assertIsDisplayed()
        composeRule.onNodeWithText("Pine Lake").assertIsDisplayed()
        listOf(
            "No ratings yet",
            "Up to 4 guests",
            "Fire pit and picnic table",
            "Tags: lakeside, pets",
            "$25.00 per night",
            "Map coordinates: 53.5, -113.5",
            "Quiet after 10 PM",
            "Cancel 2 days before"
        ).forEach { line ->
            composeRule.onNodeWithText(line).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun averageRatingIsShown() {
        show(campsite = campsite.copy(averageRating = 4.5, ratingCount = 2))

        composeRule.onNodeWithText("★ 4.50 (2)").assertIsDisplayed()
    }

    @Test
    fun missingOptionalValuesShowFallbacks() {
        show(
            campsite = campsite.copy(
                maxOccupancy = null,
                description = "",
                tags = emptyList(),
                pricePerNight = null,
                latitude = null
            )
        )

        listOf(
            "Guest limit unavailable",
            "No description provided",
            "Tags: None",
            "Price unavailable",
            "Map coordinates unavailable"
        ).forEach { line ->
            composeRule.onNodeWithText(line).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun missingImageShowsNoUploadedPhoto() {
        show()

        composeRule.onNodeWithContentDescription("Photo of Pine Lake").assertDoesNotExist()
    }

    @Test
    fun nightlyAvailabilityIsShown() {
        val night = LocalDate.of(2027, 6, 5)
        show(days = listOf(AvailabilityDay("pine", night, 4, 1)))

        composeRule.onNodeWithText("2027-06-05").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("4 total · 1 booked · 3 remaining").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun noAvailabilityMessage() {
        show(days = emptyList())

        composeRule.onNodeWithText("No availability specified.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun editButtonOpensTheEditForm() {
        var edits = 0
        show(onEdit = { edits++ })

        composeRule.onNodeWithText("Edit campsite").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals(1, edits) }
    }

    @Test
    fun missingCampsiteShowsNotFound() {
        show(campsite = null)

        composeRule.onNodeWithText("Campsite not found.").assertIsDisplayed()
        composeRule.onNodeWithText("Edit campsite").assertDoesNotExist()
    }

    @Test
    fun loadingAvailabilityIsShown() {
        show(isLoadingAvailability = true)

        composeRule.onNodeWithText("Loading availability...").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun availabilityErrorCanBeRetried() {
        var retries = 0
        show(availabilityError = "Could not load availability.", onRetryAvailability = { retries++ })

        composeRule.onNodeWithText("Could not load availability.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Retry availability").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals(1, retries) }
    }
}
