// User story: US 01.04.02 (#12) - As an entrant, if I win a lottery with multiple campsites, I want to
// choose one of the campsites and the dates I want to reserve.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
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
import com.charge.reservation.notifications.lotterynotifications.CampsiteOption
import com.charge.reservation.notifications.lotterynotifications.LotteryWonNotificationScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Tests choosing one eligible campsite from a multi-campsite lottery
 * invitation, from both the lottery-won screen and the booking page.
 */
@RunWith(AndroidJUnit4::class)
class MultiCampsiteWinnerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val start = LocalDate.of(2027, 6, 5)
    private val pine = Campsite(id = "pine", name = "Pine Lake", maxOccupancy = 4)
    private val river = Campsite(id = "river", name = "River Camp", maxOccupancy = 8)

    private val details = InvitationDetails(
        lottery = Lottery(id = "lottery-1", campsiteIds = listOf("pine", "river")),
        participationDocId = "lottery-1_entrant-1",
        participation = LotteryParticipation(
            lotteryId = "lottery-1",
            entrantId = "entrant-1",
            status = ParticipationStatus.INVITED
        ),
        campsites = listOf(pine, river)
    )

    private val state = BookingUiState(
        loading = false,
        details = details,
        selectedCampsiteId = "pine",
        nights = listOf(NightOption("n0", start, capacity = 4, booked = 0))
    )

    /** Moved from LotteryScreenTest: tapping one of several campsites passes its ID. */
    @Test
    fun won_multipleCampsites_tappingCampsitePassesItsId() {
        val testLake = CampsiteOption(id = "c1", name = "Test Lake")
        val testRidge = CampsiteOption(id = "c2", name = "Test Ridge")
        var opened: String? = "not called"

        composeRule.setContent {
            LotteryWonNotificationScreen(
                lotteryName = "Test Lake Lottery",
                lotteryCode = "LOT-999",
                bookingDeadline = "Nov 1, 2026",
                campsites = listOf(testLake, testRidge),
                onOpenInvitation = { opened = it },
                onDecline = {},
                isDeclining = false,
                declineError = null
            )
        }

        composeRule.onNodeWithText("Test Ridge").performClick()

        assertEquals("c2", opened)
    }

    @Test
    fun bookingPageOffersEveryEligibleCampsite() {
        composeRule.setContent {
            InvitationBookingContent(
                state = state,
                onBack = {},
                onDone = {},
                onRetry = {},
                onSelectCampsite = {},
                onGuestCountChange = {},
                onNightTapped = {},
                onClearSelection = {},
                onBook = {},
                onMessageShown = {}
            )
        }

        composeRule.onNodeWithText("Choose a campsite").assertIsDisplayed()
        composeRule.onNodeWithText("Your invitation can be used at any one of these campsites.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Pine Lake").assertIsDisplayed()
        composeRule.onNodeWithText("River Camp").assertIsDisplayed()
    }

    @Test
    fun choosingAnotherCampsiteRequestsIt() {
        var selected: String? = null

        composeRule.setContent {
            InvitationBookingContent(
                state = state,
                onBack = {},
                onDone = {},
                onRetry = {},
                onSelectCampsite = { selected = it },
                onGuestCountChange = {},
                onNightTapped = {},
                onClearSelection = {},
                onBook = {},
                onMessageShown = {}
            )
        }

        composeRule.onNodeWithText("River Camp").performClick()

        composeRule.runOnIdle { assertEquals("river", selected) }
    }

    @Test
    fun selectedCampsiteControlsTheGuestLimit() {
        assertEquals(pine, state.selectedCampsite)
        assertEquals(4, state.maxGuests)

        val onRiver = state.copy(selectedCampsiteId = "river")
        assertEquals(river, onRiver.selectedCampsite)
        assertEquals(8, onRiver.maxGuests)
    }

    @Test
    fun campsiteOutsideTheLotteryCannotBeSelected() {
        val outside = state.copy(selectedCampsiteId = "other-campsite")

        assertNull(outside.selectedCampsite)
    }
}
