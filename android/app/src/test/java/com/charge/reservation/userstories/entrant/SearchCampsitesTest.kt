// User story: US 01.01.01 (#1) - As an entrant, I want to search for campsites.
package com.charge.reservation.userstories.entrant

import com.charge.reservation.entrant.filterCampsites
import com.charge.reservation.model.Campsite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests searching campsites by full or partial name, ignoring letter case
 * and surrounding spaces.
 */
class SearchCampsitesTest {

    private val sites = listOf(
        Campsite(id = "1", name = "Pine Lake"),
        Campsite(id = "2", name = "River Camp"),
        Campsite(id = "3", name = "Pine  Ridge")
    )

    private fun search(text: String): List<String> =
        filterCampsites(sites, text, "", null, null, null, emptyMap()).map { it.id }

    /** Moved from CampsiteFeaturesTest: finds a campsite by name, ignoring case and extra spaces. */
    @Test
    fun searchByName() {
        val sites = listOf(
            Campsite(id = "1", name = "Pine Lake"),
            Campsite(id = "2", name = "River Camp")
        )
        val result = filterCampsites(sites, "  pInE  ", "", null, null, null, emptyMap())
        assertEquals(listOf("1"), result.map { it.id })
    }

    @Test
    fun partialNameMatchesEveryCampsiteContainingIt() {
        assertEquals(listOf("1", "3"), search("pine"))
        assertEquals(listOf("2"), search("CAMP"))
    }

    @Test
    fun repeatedInnerSpacesAreTreatedAsOneSpace() {
        assertEquals(listOf("3"), search("pine ridge"))
        assertEquals(listOf("3"), search("Pine     Ridge"))
    }

    @Test
    fun blankSearchShowsAllCampsites() {
        assertEquals(listOf("1", "2", "3"), search("   "))
    }

    @Test
    fun noMatchReturnsEmptyList() {
        assertTrue(search("Glacier").isEmpty())
    }
}
