// User story: US 02.01.03 (#29) - As a campsite owner, I want to update details about my campsite.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Campsite
import com.charge.reservation.owner.EditCampsiteScreen
import com.charge.reservation.qr.CampsiteQrCode
import com.charge.reservation.repository.CampsiteRepository
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests the campsite edit form (first case moved from CreateCampsiteScreenTest)
 * and the repository validation for edits.
 */
@RunWith(AndroidJUnit4::class)
class UpdateCampsiteTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val original = Campsite(
        id = "existing-site",
        ownerId = "existing-owner",
        name = "Pine Grove",
        description = "A wooded campsite.",
        location = "Edmonton, Alberta",
        maxOccupancy = 4,
        pricePerNight = 25.0
    )

    /** Moved from CreateCampsiteScreenTest. */
    @Test
    fun editDetails_prefillsListingAndSubmitsOnlyEditedFields() {
        val original = Campsite(
            id = "existing-site",
            ownerId = "existing-owner",
            name = "Pine Grove",
            description = "A wooded campsite.",
            location = "Edmonton, Alberta",
            maxOccupancy = 4,
            pricePerNight = 25.0
        )
        var updatedCampsite: Campsite? = null
        var editedFields = emptySet<String>()

        composeRule.setContent {
            ChargeReservationTheme {
                EditCampsiteScreen(original, isSaving = false, errorMessage = "") { listing, fields, _ ->
                    updatedCampsite = listing
                    editedFields = fields
                }
            }
        }

        composeRule.onNodeWithText("A wooded campsite.").assertExists()
        composeRule.onNodeWithText("Add available nights").assertDoesNotExist()

        composeRule.onNodeWithText("Campsite name")
            .performScrollTo()
            .performTextReplacement("  Pine Grove North  ")
        composeRule.onNodeWithText("Save changes")
            .performScrollTo()
            .performClick()

        composeRule.runOnIdle {
            assertEquals(original.copy(name = "Pine Grove North"), updatedCampsite)
            assertEquals(setOf("name"), editedFields)
        }
    }

    @Test
    fun editFormIsTitledAndPrefilled() {
        composeRule.setContent {
            ChargeReservationTheme {
                EditCampsiteScreen(original, isSaving = false, errorMessage = "") { _, _, _ -> }
            }
        }

        composeRule.onNodeWithText("Edit campsite").assertIsDisplayed()
        composeRule.onNodeWithText("Pine Grove").assertExists()
        composeRule.onNodeWithText("Edmonton, Alberta").assertExists()
        composeRule.onNodeWithText("4").assertExists()
    }

    @Test
    fun editKeepsTheCampsiteIdAndOwner() {
        var updated: Campsite? = null

        composeRule.setContent {
            ChargeReservationTheme {
                EditCampsiteScreen(original, isSaving = false, errorMessage = "") { listing, _, _ ->
                    updated = listing
                }
            }
        }

        composeRule.onNodeWithText("Maximum occupancy").performScrollTo().performTextReplacement("6")
        composeRule.onNodeWithText("Save changes").performScrollTo().performClick()

        composeRule.runOnIdle {
            assertEquals("existing-site", updated?.id)
            assertEquals("existing-owner", updated?.ownerId)
            assertEquals(6, updated?.maxOccupancy)
        }
    }

    @Test
    fun addingATagMarksTagsAsEdited() {
        var editedFields = emptySet<String>()

        composeRule.setContent {
            ChargeReservationTheme {
                EditCampsiteScreen(original, isSaving = false, errorMessage = "") { _, fields, _ ->
                    editedFields = fields
                }
            }
        }

        composeRule.onNodeWithText("Tag").performScrollTo().performTextInput("lakeside")
        composeRule.onNodeWithText("Add tag").performScrollTo().performClick()
        composeRule.onNodeWithText("Save changes").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals(setOf("tags"), editedFields) }
    }

    @Test
    fun failedSaveKeepsTheEditsOnScreen() {
        composeRule.setContent {
            ChargeReservationTheme {
                EditCampsiteScreen(
                    original,
                    isSaving = false,
                    errorMessage = "Please enter the campsite name."
                ) { _, _, _ -> }
            }
        }

        composeRule.onNodeWithText("Please enter the campsite name.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pine Grove").assertExists()
    }

    @Test
    fun editedListingKeepsTheSameQrCode() {
        val edited = original.copy(name = "Pine Grove North", description = "Updated")

        assertEquals(CampsiteQrCode.encode(original.id), CampsiteQrCode.encode(edited.id))
    }

    // ------------------------------------------------------------------
    // Repository validation for edits
    // ------------------------------------------------------------------

    private fun update(campsite: Campsite, fields: Set<String>): Pair<Boolean, String?> {
        var succeeded = false
        var error: String? = null

        CampsiteRepository().updateCampsite(
            campsite = campsite,
            editedFields = fields,
            imageUri = null,
            onSuccess = { succeeded = true },
            onFailure = { error = it.message }
        )

        return succeeded to error
    }

    @Test
    fun invalidEditIsRejected() {
        val (succeeded, error) = update(original.copy(name = ""), setOf("name"))

        assertFalse(succeeded)
        assertEquals("Please enter the campsite name.", error)
    }

    @Test
    fun onlyEditedFieldsAreValidated() {
        // The original listing has no rules, but rules were not edited, so they are not checked.
        val (_, error) = update(original.copy(maxOccupancy = 0), setOf("maxOccupancy"))

        assertEquals("Please enter a positive whole number for maximum occupancy.", error)
    }

    @Test
    fun unknownFieldsAreRejected() {
        val (succeeded, error) = update(original, setOf("ownerId"))

        assertFalse(succeeded)
        assertEquals("This update contains an invalid campsite field.", error)
    }

    @Test
    fun savingWithoutChangesSucceedsWithoutWriting() {
        val (succeeded, error) = update(original, emptySet())

        assertTrue(succeeded)
        assertEquals(null, error)
    }
}
