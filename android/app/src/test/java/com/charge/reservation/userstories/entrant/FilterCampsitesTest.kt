// User stories:
//   US 01.01.02 (#2) - As an entrant, I want to filter campsites by location, date, and number of guests.
//   US 01.01.03 (#3) - As an entrant, I want to see a list of campsites based on my filters.
// Combined because both stories are implemented by the same filterCampsites() function.
package com.charge.reservation.userstories.entrant

import com.charge.reservation.entrant.filterCampsites
import com.charge.reservation.model.AvailabilityDay
import com.charge.reservation.model.Campsite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Tests location, date and guest filters, how they combine, and the list of
 * campsites they produce.
 */
class FilterCampsitesTest {

    private val start = LocalDate.of(2027, 6, 10)

    private val sites = listOf(
        Campsite(id = "1", name = "Pine Lake", location = "Edmonton, AB", maxOccupancy = 5),
        Campsite(id = "2", name = "River Camp", location = "Calgary, AB", maxOccupancy = 5),
        Campsite(id = "3", name = "Aspen Grove", location = "Edmonton, AB", maxOccupancy = 2)
    )

    private fun day(id: String, offset: Long, capacity: Int, booked: Int = 0) =
        AvailabilityDay(id, start.plusDays(offset), capacity, booked)

    // ------------------------------------------------------------------
    // US 01.01.02: filter by location, date and number of guests
    // ------------------------------------------------------------------

    /** Moved from CampsiteFeaturesTest: combined location, guest and date filters all apply. */
    @Test
    fun combinedFilters() {
        val start = LocalDate.of(2027, 6, 10)
        val sites = listOf(
            Campsite(id = "1", name = "Pine Lake", location = "Edmonton", maxOccupancy = 5),
            Campsite(id = "2", name = "Pine Lake", location = "Calgary", maxOccupancy = 5),
            Campsite(id = "3", name = "Pine Lake", location = "Edmonton", maxOccupancy = 2)
        )
        val days = mapOf("1" to listOf(
            AvailabilityDay("1", start, 5, 1),
            AvailabilityDay("1", start.plusDays(1), 5, 1)
        ))
        val result = filterCampsites(sites, "pine", "edmonton", 4, start, start.plusDays(2), days)
        assertEquals(listOf("1"), result.map { it.id })
    }

    @Test
    fun locationFilterIsCaseInsensitiveAndPartial() {
        val result = filterCampsites(sites, "", "  edmonton ", null, null, null, emptyMap())
        assertEquals(listOf("1", "3"), result.map { it.id })
    }

    @Test
    fun guestFilterExcludesCampsitesThatAreTooSmall() {
        val result = filterCampsites(sites, "", "", 3, null, null, emptyMap())
        assertEquals(listOf("1", "2"), result.map { it.id })
    }

    @Test
    fun campsiteWithoutMaximumOccupancyDoesNotMatchAGuestFilter() {
        val unknownSize = listOf(Campsite(id = "4", name = "Mystery Site"))
        val result = filterCampsites(unknownSize, "", "", 1, null, null, emptyMap())
        assertTrue(result.isEmpty())
    }

    @Test
    fun everyRequestedNightMustHaveRoom() {
        val days = mapOf(
            "1" to listOf(day("1", 0, 5), day("1", 1, 5), day("1", 2, 5)),
            // Second night is fully booked.
            "2" to listOf(day("2", 0, 5), day("2", 1, 5, booked = 5), day("2", 2, 5))
        )
        val result = filterCampsites(sites, "", "", 2, start, start.plusDays(3), days)
        assertEquals(listOf("1"), result.map { it.id })
    }

    @Test
    fun checkoutNightIsNotRequiredToBeAvailable() {
        // Check-out on day 2 only needs nights 0 and 1.
        val days = mapOf("1" to listOf(day("1", 0, 5), day("1", 1, 5)))
        val result = filterCampsites(sites, "", "", null, start, start.plusDays(2), days)
        assertEquals(listOf("1"), result.map { it.id })
    }

    @Test
    fun dateFilterWithoutGuestCountNeedsAtLeastOneSpace() {
        val days = mapOf(
            "1" to listOf(day("1", 0, 5, booked = 5)),
            "2" to listOf(day("2", 0, 5, booked = 4))
        )
        val result = filterCampsites(sites, "", "", null, start, start.plusDays(1), days)
        assertEquals(listOf("2"), result.map { it.id })
    }

    @Test
    fun clearingFiltersRestoresTheFullList() {
        val filtered = filterCampsites(sites, "", "Calgary", 4, null, null, emptyMap())
        assertEquals(listOf("2"), filtered.map { it.id })

        val cleared = filterCampsites(sites, "", "", null, null, null, emptyMap())
        assertEquals(sites, cleared)
    }

    // ------------------------------------------------------------------
    // US 01.01.03: list of campsites based on filters
    // ------------------------------------------------------------------

    /** Moved from CampsiteFeaturesTest: only campsites matching the selected dates appear. */
    @Test
    fun unavailableDatesAreExcluded() {
        val start = LocalDate.of(2027, 6, 10)
        val sites = listOf(Campsite(id = "1", name = "Pine Lake", maxOccupancy = 4))
        val days = mapOf("1" to listOf(AvailabilityDay("1", start, 4, 0)))
        val result = filterCampsites(sites, "", "", 2, start, start.plusDays(2), days)
        assertTrue(result.isEmpty())
    }

    @Test
    fun listReflectsTheCurrentKeywordAndFiltersTogether() {
        val byKeyword = filterCampsites(sites, "a", "", null, null, null, emptyMap())
        assertEquals(listOf("1", "2", "3"), byKeyword.map { it.id })

        val narrowed = filterCampsites(sites, "a", "Edmonton", 4, null, null, emptyMap())
        assertEquals(listOf("1"), narrowed.map { it.id })
    }

    @Test
    fun listKeepsTheOriginalOrder() {
        val result = filterCampsites(sites.reversed(), "", "AB", null, null, null, emptyMap())
        assertEquals(listOf("3", "2", "1"), result.map { it.id })
    }

    @Test
    fun noMatchesProducesAnEmptyList() {
        val result = filterCampsites(sites, "Pine", "Calgary", null, null, null, emptyMap())
        assertTrue(result.isEmpty())
    }
}
