// User stories:
//   US 02.01.01 (#27) - As a campsite owner, I want to register my campsite with the app.
//   US 02.01.02 (#28) - As a campsite owner, I want to provide campsite details including name,
//                       location, description (amenities), maximum occupancy, map location,
//                       optional image, and tags.
// Combined because registration and the listing details are one form and one save.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.AvailabilityDay
import com.charge.reservation.model.Campsite
import com.charge.reservation.owner.CreateCampsiteScreen
import com.charge.reservation.repository.CampsiteRepository
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests the campsite registration form (first case moved from
 * CreateCampsiteScreenTest) and the repository validation that runs before
 * a listing is saved.
 */
@RunWith(AndroidJUnit4::class)
class RegisterCampsiteTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Moved from CreateCampsiteScreenTest. */
    @Test
    fun validDetails_submitsTrimmedValuesWithSuppliedIds() {
        var submittedCampsite: Campsite? = null

        composeRule.setContent {
            ChargeReservationTheme {
                CreateCampsiteScreen(
                    ownerId = "test-owner",
                    campsiteId = "test-campsite",
                    isSaving = false,
                    errorMessage = "",
                    onCreateCampsite = { campsite, _, _ ->
                        submittedCampsite = campsite
                    }
                )
            }
        }

        composeRule.onNodeWithText("Campsite name")
            .performScrollTo()
            .performTextInput("  Test Campsite  ")

        composeRule.onNodeWithText("Description")
            .performScrollTo()
            .performTextInput("  Test Description.  ")

        // "Location" is also a section title, so match the text field itself.
        composeRule.onNode(hasText("Location") and hasSetTextAction())
            .performScrollTo()
            .performTextInput("  Edmonton, Alberta  ")

        composeRule.onNodeWithText("Latitude")
            .performScrollTo()
            .performTextInput("  12.3  ")

        composeRule.onNodeWithText("Longitude")
            .performScrollTo()
            .performTextInput("  -123.4  ")

        composeRule.onNodeWithText("Maximum occupancy")
            .performScrollTo()
            .performTextInput("  4  ")

        composeRule.onNodeWithText("Price per night")
            .performScrollTo()
            .performTextInput("  25.50  ")

        // Add the first tag.
        composeRule.onNodeWithText("Tag")
            .performScrollTo()
            .performTextInput("  test tag 1  ")

        composeRule.onNodeWithText("Add tag")
            .performScrollTo()
            .performClick()

        // Add a temporary tag and remove it.
        composeRule.onNodeWithText("Tag")
            .performScrollTo()
            .performTextInput("temp")

        composeRule.onNodeWithText("Add tag")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithText("temp")
            .performScrollTo()
            .performClick()

        // Leave the tag 2 in the field and submit without click add tag.
        composeRule.onNodeWithText("Tag")
            .performScrollTo()
            .performTextInput("  test tag 2  ")

        composeRule.onNodeWithText("Rules")
            .performScrollTo()
            .performTextInput("  Keep the site clean.  ")

        composeRule.onNodeWithText("Cancellation policy")
            .performScrollTo()
            .performTextInput("  Cancel before check-in.  ")

        composeRule.onNodeWithText("Create Campsite")
            .performScrollTo()
            .performClick()

        composeRule.runOnIdle {
            val campsite = submittedCampsite

            assertEquals("test-campsite", campsite?.id)
            assertEquals("test-owner", campsite?.ownerId)
            assertEquals("Test Campsite", campsite?.name)
            assertEquals("Test Description.", campsite?.description)
            assertEquals("Edmonton, Alberta", campsite?.location)
            assertEquals(
                12.3,
                campsite?.latitude ?: Double.NaN,
                0.000001
            )
            assertEquals(
                -123.4,
                campsite?.longitude ?: Double.NaN,
                0.000001
            )
            assertEquals(4, campsite?.maxOccupancy)
            assertEquals(
                25.5,
                campsite?.pricePerNight ?: -1.0,
                0.001
            )
            assertEquals(
                listOf("test tag 1", "test tag 2"),
                campsite?.tags
            )
            assertEquals("Keep the site clean.", campsite?.rules)
            assertEquals(
                "Cancel before check-in.",
                campsite?.cancellationPolicy
            )
        }
    }

    @Test
    fun registrationFormShowsEveryListingField() {
        composeRule.setContent {
            ChargeReservationTheme {
                CreateCampsiteScreen(
                    ownerId = "test-owner",
                    campsiteId = "test-campsite",
                    isSaving = false,
                    errorMessage = "",
                    onCreateCampsite = { _, _, _ -> }
                )
            }
        }

        composeRule.onNodeWithText("Register a campsite").assertIsDisplayed()
        listOf(
            "Campsite name", "Description", "Choose image", "Latitude",
            "Longitude", "Maximum occupancy", "Price per night", "Add available nights",
            "Tag", "Rules", "Cancellation policy", "Create Campsite"
        ).forEach { label ->
            composeRule.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        }
        composeRule.onNode(hasText("Location") and hasSetTextAction()).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun imageIsOptional() {
        var submittedImage: String? = "not called"

        composeRule.setContent {
            ChargeReservationTheme {
                CreateCampsiteScreen(
                    ownerId = "test-owner",
                    campsiteId = "test-campsite",
                    isSaving = false,
                    errorMessage = "",
                    onCreateCampsite = { _, _, image -> submittedImage = image }
                )
            }
        }

        composeRule.onNodeWithText("Create Campsite").performScrollTo().performClick()

        composeRule.runOnIdle { assertNull(submittedImage) }
    }

    @Test
    fun duplicateTagsAreAddedOnce() {
        var submittedCampsite: Campsite? = null

        composeRule.setContent {
            ChargeReservationTheme {
                CreateCampsiteScreen(
                    ownerId = "test-owner",
                    campsiteId = "test-campsite",
                    isSaving = false,
                    errorMessage = "",
                    onCreateCampsite = { campsite, _, _ -> submittedCampsite = campsite }
                )
            }
        }

        repeat(2) {
            composeRule.onNodeWithText("Tag").performScrollTo().performTextInput("lakeside")
            composeRule.onNodeWithText("Add tag").performScrollTo().performClick()
        }
        composeRule.onNodeWithText("Create Campsite").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals(listOf("lakeside"), submittedCampsite?.tags) }
    }

    @Test
    fun saveErrorIsShownAndFormIsLockedWhileSaving() {
        composeRule.setContent {
            ChargeReservationTheme {
                CreateCampsiteScreen(
                    ownerId = "test-owner",
                    campsiteId = "test-campsite",
                    isSaving = true,
                    errorMessage = "Could not save the campsite. Please try again.",
                    onCreateCampsite = { _, _, _ -> }
                )
            }
        }

        composeRule.onNodeWithText("Could not save the campsite. Please try again.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Saving...").performScrollTo().assertIsNotEnabled()
    }

    // ------------------------------------------------------------------
    // Repository validation (rejected before any Firestore write)
    // ------------------------------------------------------------------

    private val night = LocalDate.of(2027, 6, 5)

    private val validCampsite = Campsite(
        id = "test-campsite",
        ownerId = "test-owner",
        name = "Pine Lake",
        description = "Fire pit and picnic table",
        location = "Edmonton, Alberta",
        latitude = 53.5,
        longitude = -113.5,
        maxOccupancy = 4,
        pricePerNight = 25.0,
        rules = "Keep the site clean.",
        cancellationPolicy = "Cancel before check-in."
    )

    private val validNights = listOf(AvailabilityDay("test-campsite", night, 4, 0))

    private fun createError(
        campsite: Campsite = validCampsite,
        nights: List<AvailabilityDay> = validNights
    ): String? {
        var error: String? = null
        var saved = false

        CampsiteRepository().createCampsite(
            campsite = campsite,
            availabilityDays = nights,
            imageUri = null,
            onSuccess = { saved = true },
            onFailure = { error = it.message }
        )

        assertFalse(saved)
        return error
    }

    @Test
    fun requiredTextFieldsMustNotBeBlank() {
        assertEquals("Please enter the campsite name.", createError(validCampsite.copy(name = " ")))
        assertEquals(
            "Please enter the campsite description.",
            createError(validCampsite.copy(description = ""))
        )
        assertEquals(
            "Please enter the campsite location.",
            createError(validCampsite.copy(location = ""))
        )
        assertEquals("Please enter the campsite rules.", createError(validCampsite.copy(rules = "")))
        assertEquals(
            "Please enter the cancellation policy.",
            createError(validCampsite.copy(cancellationPolicy = ""))
        )
    }

    @Test
    fun mapCoordinatesMustBeInRange() {
        assertEquals(
            "Please enter a latitude between -90 and 90.",
            createError(validCampsite.copy(latitude = 91.0))
        )
        assertEquals(
            "Please enter a latitude between -90 and 90.",
            createError(validCampsite.copy(latitude = null))
        )
        assertEquals(
            "Please enter a longitude between -180 and 180.",
            createError(validCampsite.copy(longitude = -181.0))
        )
    }

    @Test
    fun maximumOccupancyMustBePositive() {
        assertEquals(
            "Please enter a positive whole number for maximum occupancy.",
            createError(validCampsite.copy(maxOccupancy = 0))
        )
        assertEquals(
            "Please enter a positive whole number for maximum occupancy.",
            createError(validCampsite.copy(maxOccupancy = null))
        )
    }

    @Test
    fun priceMustBeZeroOrMore() {
        assertEquals(
            "Please enter a valid price of 0 or more.",
            createError(validCampsite.copy(pricePerNight = -1.0))
        )
    }

    @Test
    fun listingMustBeLinkedToAnOwnerAndId() {
        assertEquals("Owner ID must not be blank.", createError(validCampsite.copy(ownerId = "")))
        assertEquals("Campsite ID must not be blank.", createError(validCampsite.copy(id = "")))
    }

    @Test
    fun atLeastOneAvailableNightIsRequired() {
        assertEquals("Please select at least one available night.", createError(nights = emptyList()))
    }

    @Test
    fun eachNightMustBeUniqueAndWithinCapacity() {
        assertEquals(
            "Each available night must appear only once.",
            createError(nights = validNights + validNights)
        )
        assertEquals(
            "Each night's capacity must be a whole number from 0 to 4.",
            createError(nights = listOf(AvailabilityDay("test-campsite", night, 5, 0)))
        )
        assertEquals(
            "Availability contains an invalid date or campsite ID.",
            createError(nights = listOf(AvailabilityDay("another-campsite", night, 2, 0)))
        )
    }
}
