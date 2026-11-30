// User story: US 01.04.01 (#11) - As an entrant, if I win the lottery, I want to see available dates
// that I can reserve the campsite for.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.booking.BookingUiState
import com.charge.reservation.booking.InvitationBookingContent
import com.charge.reservation.booking.InvitationDetails
import com.charge.reservation.booking.NightOption
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.model.LotteryParticipation
import com.charge.reservation.model.ParticipationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tests the winner's booking page: available nights within the booking period,
 * selecting a range, guest capacity per night, the rules step, and the
 * stateless booking UI built from [BookingUiState].
 */
@RunWith(AndroidJUnit4::class)
class AvailableDatesBookingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val start = LocalDate.of(2027, 6, 5)

    private val pine = Campsite(
        id = "pine",
        name = "Pine Lake",
        maxOccupancy = 4,
        pricePerNight = 30.0,
        rules = "Quiet hours begin at 10 PM",
        cancellationPolicy = "Cancel 48 hours in advance"
    )

    private val lottery = Lottery(
        id = "lottery-1",
        campsiteIds = listOf("pine"),
        bookingDeadline = Instant.parse("2027-06-01T02:00:00Z"),
        bookingStartDate = start,
        bookingEndDate = start.plusDays(3),
        timeZone = ZoneId.of("America/Edmonton")
    )

    private val details = InvitationDetails(
        lottery = lottery,
        participationDocId = "lottery-1_entrant-1",
        participation = LotteryParticipation(
            lotteryId = "lottery-1",
            entrantId = "entrant-1",
            status = ParticipationStatus.INVITED
        ),
        campsites = listOf(pine)
    )

    private val nights = listOf(
        NightOption("n0", start, capacity = 4, booked = 0),
        NightOption("n1", start.plusDays(1), capacity = 4, booked = 3),
        NightOption("n2", start.plusDays(2), capacity = 4, booked = 4)
    )

    private val state = BookingUiState(
        loading = false,
        details = details,
        selectedCampsiteId = "pine",
        nights = nights,
        guestCount = 2
    )

    private fun show(
        state: BookingUiState,
        onNightTapped: (LocalDate) -> Unit = {},
        onGuestCountChange: (Int) -> Unit = {},
        onBook: () -> Unit = {},
        onRetry: () -> Unit = {}
    ) {
        composeRule.setContent {
            InvitationBookingContent(
                state = state,
                onBack = {},
                onDone = {},
                onRetry = onRetry,
                onSelectCampsite = {},
                onGuestCountChange = onGuestCountChange,
                onNightTapped = onNightTapped,
                onClearSelection = {},
                onBook = onBook,
                onMessageShown = {}
            )
        }
    }

    // ------------------------------------------------------------------
    // Booking state logic
    // ------------------------------------------------------------------

    @Test
    fun remainingSpacesNeverGoBelowZero() {
        assertEquals(4, nights[0].remaining)
        assertEquals(1, nights[1].remaining)
        assertEquals(0, NightOption("x", start, capacity = 2, booked = 5).remaining)
    }

    @Test
    fun nightIsBookableOnlyWhenItHasRoomForTheWholeParty() {
        assertTrue(state.isBookable(nights[0]))
        assertFalse(state.isBookable(nights[1]))
        assertFalse(state.isBookable(nights[2]))
        assertTrue(state.copy(guestCount = 1).isBookable(nights[1]))
    }

    @Test
    fun firstNightAloneIsAOneNightStay() {
        val selected = state.copy(rangeStart = start)

        assertEquals(listOf(nights[0]), selected.selectedNights)
        assertEquals(start, selected.checkIn)
        assertEquals(start.plusDays(1), selected.checkOut)
    }

    @Test
    fun rangeIncludesEveryNightAndChecksOutTheNextMorning() {
        val selected = state.copy(guestCount = 1, rangeStart = start, rangeEnd = start.plusDays(1))

        assertEquals(listOf(nights[0], nights[1]), selected.selectedNights)
        assertEquals(start, selected.checkIn)
        assertEquals(start.plusDays(2), selected.checkOut)
        assertEquals(60.0, selected.estimatedTotal!!, 0.001)
    }

    @Test
    fun noSelectionHasNoDatesOrTotal() {
        assertTrue(state.selectedNights.isEmpty())
        assertNull(state.checkIn)
        assertNull(state.checkOut)
    }

    @Test
    fun guestLimitComesFromTheCampsite() {
        assertEquals(4, state.maxGuests)
        assertEquals(
            BookingUiState.DEFAULT_MAX_GUESTS,
            state.copy(details = details.copy(campsites = listOf(pine.copy(maxOccupancy = null)))).maxGuests
        )
    }

    @Test
    fun formIsHiddenWhileLoadingOrAfterAFatalError() {
        assertTrue(state.showForm)
        assertFalse(state.copy(loading = true).showForm)
        assertFalse(state.copy(fatalError = "This invitation has expired.").showForm)
    }

    // ------------------------------------------------------------------
    // Booking page UI
    // ------------------------------------------------------------------

    @Test
    fun availableAndUnavailableNightsAreShown() {
        show(state)

        composeRule.onNodeWithText("Your invitation").assertIsDisplayed()
        composeRule.onNodeWithText("Pine Lake").assertIsDisplayed()
        composeRule.onNodeWithText("Book by", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("4 spots left").assertIsDisplayed()
        // One night is too full for two guests and one is fully booked.
        composeRule.onAllNodesWithText("Unavailable").assertCountEquals(2)
    }

    @Test
    fun tappingAnAvailableNightSelectsIt() {
        var tapped: LocalDate? = null
        show(state, onNightTapped = { tapped = it })

        composeRule.onNodeWithText("4 spots left").performClick()

        composeRule.runOnIdle { assertEquals(start, tapped) }
    }

    @Test
    fun bookingIsDisabledUntilNightsAreSelected() {
        show(state)

        composeRule.onNodeWithText("Select your nights to continue.").assertIsDisplayed()
        composeRule.onNodeWithText("Book these nights").assertIsNotEnabled()
    }

    @Test
    fun selectedRangeShowsItsSummary() {
        show(state.copy(guestCount = 1, rangeStart = start, rangeEnd = start.plusDays(1)))

        composeRule.onNodeWithText("2 nights, 1 guest", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Book these nights").assertIsEnabled()
    }

    @Test
    fun bookingRequiresTheRulesToBeAcknowledgedFirst() {
        var bookCalls = 0
        show(state.copy(rangeStart = start), onBook = { bookCalls++ })

        composeRule.onNodeWithText("Book these nights").performClick()

        composeRule.onNodeWithText("Quiet hours begin at 10 PM").assertExists()
        composeRule.onNodeWithText("Continue to Confirmation").assertIsNotEnabled()
        composeRule.runOnIdle { assertEquals(0, bookCalls) }

        composeRule.onNodeWithText(
            "I have read and agree to the campsite rules and policies."
        ).performClick()
        composeRule.onNodeWithText("Continue to Confirmation").performClick()

        composeRule.runOnIdle { assertEquals(1, bookCalls) }
    }

    @Test
    fun addingAGuestRequestsTheNewCount() {
        var requested: Int? = null
        show(state, onGuestCountChange = { requested = it })

        composeRule.onNodeWithContentDescription("More guests").performClick()

        composeRule.runOnIdle { assertEquals(3, requested) }
    }

    @Test
    fun campsiteWithoutOpenNightsShowsMessage() {
        show(state.copy(nights = emptyList()))

        composeRule.onNodeWithText("This campsite has no nights open for your invitation.")
            .assertIsDisplayed()
    }

    @Test
    fun unusableInvitationShowsErrorWithRetry() {
        var retries = 0
        show(
            BookingUiState(loading = false, fatalError = "This invitation has expired."),
            onRetry = { retries++ }
        )

        composeRule.onNodeWithText("This invitation has expired.").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()

        composeRule.runOnIdle { assertEquals(1, retries) }
    }
}
