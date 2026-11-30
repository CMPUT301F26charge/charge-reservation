// User stories:
//   US 03.05.01 (#55) - As an admin, I want to browse profiles.
//   US 03.02.01 (#52) - As an admin, I want to remove profiles.
// Combined because profiles are browsed and removed from the same admin screen
// (AdminProfilesRoute). The server side of a removal (lotteries of removed owners are never
// drawn) is covered by functions/removedLotteryDraw.test.js.
//
// Coverage note: AdminProfilesRoute creates its own AdminManagementRepository, which checks the
// signed-in user is an admin and reads every profile from Firestore, so the list, the details
// dialog, and the removal confirmation cannot be filled with test data. This file covers how admins
// reach the screen, what it shows first, and what a removed profile can no longer do.
package com.charge.reservation.userstories.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.LotteryButtonState
import com.charge.reservation.admin.AdminMenuScreen
import com.charge.reservation.admin.AdminProfilesRoute
import com.charge.reservation.lotteryButtonState
import com.charge.reservation.model.Lottery
import com.charge.reservation.model.LotteryParticipation
import com.charge.reservation.model.ParticipationStatus
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.reservation.ActiveReservationFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

/** Tests the admin profile browser and the effects of a profile removal. */
@RunWith(AndroidJUnit4::class)
class AdminProfilesTest {

    @get:Rule
    val composeRule = createComposeRule()

    // ------------------------------------------------------------------
    // US 03.05.01: browse profiles
    // ------------------------------------------------------------------

    @Test
    fun adminMenuOpensBrowseProfiles() {
        var opened = 0

        composeRule.setContent {
            AdminMenuScreen(
                onProfilesClick = { opened++ },
                onImagesClick = {},
                onNotificationLogsClick = {},
                onMessageLogsClick = {}
            )
        }

        composeRule.onNodeWithText("Browse profiles").performClick()

        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun profileBrowserIsTitledAndDoesNotRemoveAnythingOnOpen() {
        composeRule.setContent {
            AdminProfilesRoute()
        }

        composeRule.onNodeWithText("Browse profiles").assertIsDisplayed()
        // Removal needs a profile to be selected and the removal to be confirmed.
        composeRule.onNodeWithText("Remove profile?").assertDoesNotExist()
    }

    // ------------------------------------------------------------------
    // US 03.02.01: remove profiles
    // ------------------------------------------------------------------

    @Test
    fun cancelledLotteryEntryCannotRejoin() {
        val now = Instant.now()
        val open = Lottery(
            id = "lottery-1",
            registrationStartAt = now.minusSeconds(60),
            registrationEndAt = now.plusSeconds(3600)
        )
        val cancelled = LotteryParticipation(
            lotteryId = open.id,
            entrantId = "entrant-1",
            status = ParticipationStatus.CANCELLED
        )

        assertEquals(LotteryButtonState.UNAVAILABLE, lotteryButtonState(open, cancelled, 0, now))
    }

    @Test
    fun cancelledFutureReservationsLeaveTheActiveList() {
        val today = LocalDate.of(2026, 11, 30)
        val cancelledByRemoval = Reservation(
            id = "res-1",
            entrantId = "entrant-1",
            checkInDate = today.plusDays(3),
            checkOutDate = today.plusDays(5),
            status = ReservationStatus.CANCELLED,
            statusChangeReason = "Profile removed by an administrator"
        )

        assertTrue(ActiveReservationFilter.filter(listOf(cancelledByRemoval), "entrant-1", today).isEmpty())
    }
}
