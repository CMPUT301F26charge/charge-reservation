// User story: US 02.03.01 (#32) - As a campsite owner, I want to view a list of my campsites.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Campsite
import com.charge.reservation.owner.OwnerCampsiteFilter
import com.charge.reservation.owner.OwnerCampsiteListScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests the owner's campsite list: only their own active campsites are
 * shown, each can be opened, and an empty list shows a message.
 */
@RunWith(AndroidJUnit4::class)
class OwnerCampsiteListTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val campsites = listOf(
        Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake", location = "Edmonton", maxOccupancy = 4),
        Campsite(id = "river", ownerId = "owner-1", name = "River Camp", location = "Calgary"),
        Campsite(id = "old", ownerId = "owner-1", name = "Old Camp", removed = true),
        Campsite(id = "other", ownerId = "owner-2", name = "Other Camp")
    )

    private fun show(
        campsites: List<Campsite> = this.campsites,
        onCampsiteClick: (String) -> Unit = {},
        onRegister: () -> Unit = {}
    ) {
        composeRule.setContent {
            OwnerCampsiteListScreen(
                currentOwnerId = "owner-1",
                campsites = campsites,
                onCampsiteClick = onCampsiteClick,
                onRegisterCampsiteClick = onRegister
            )
        }
    }

    @Test
    fun filterKeepsOnlyTheOwnersActiveCampsites() {
        val result = OwnerCampsiteFilter.filter(campsites, "owner-1")

        assertEquals(listOf("pine", "river"), result.map { it.id })
    }

    @Test
    fun filterReturnsNothingForAnOwnerWithoutCampsites() {
        assertTrue(OwnerCampsiteFilter.filter(campsites, "owner-3").isEmpty())
    }

    @Test
    fun ownersCampsitesAreListed() {
        show()

        composeRule.onNodeWithText("My Campsites").assertIsDisplayed()
        composeRule.onNodeWithText("Pine Lake").assertIsDisplayed()
        composeRule.onNodeWithText("Edmonton • Maximum 4 guests").assertIsDisplayed()
        composeRule.onNodeWithText("River Camp").assertIsDisplayed()
        composeRule.onNodeWithText("Old Camp").assertDoesNotExist()
        composeRule.onNodeWithText("Other Camp").assertDoesNotExist()
    }

    @Test
    fun selectingACampsiteOpensIt() {
        var opened: String? = null
        show(onCampsiteClick = { opened = it })

        composeRule.onNodeWithText("River Camp").performClick()

        composeRule.runOnIdle { assertEquals("river", opened) }
    }

    @Test
    fun ownerWithoutCampsitesSeesAMessage() {
        show(campsites = listOf(campsites[2], campsites[3]))

        composeRule.onNodeWithText("No registered campsites yet.").assertIsDisplayed()
    }

    @Test
    fun registerButtonIsAvailable() {
        var registers = 0
        show(onRegister = { registers++ })

        composeRule.onNodeWithContentDescription("Register a campsite").performClick()

        composeRule.runOnIdle { assertEquals(1, registers) }
    }
}
