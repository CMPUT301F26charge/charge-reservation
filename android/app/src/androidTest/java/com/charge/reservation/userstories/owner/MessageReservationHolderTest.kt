// User story: US 02.12.01 (#50) - As a campsite owner, I want to message a user who is reserving
// my campsite.
// The server checks (only the campsite's owner, only an active confirmed reservation, and the
// reservation's local date) are covered by functions/reservationMessages.test.js.
//
// Coverage note: ReservationMessagingScreen and ReservationMessagesScreen read Firestore directly
// and sending goes through a Cloud Function, so the recipient list, sending, and the inbox
// contents cannot be filled with test data. This file covers how the owner and the entrant reach
// those screens and what the screens show before any data arrives.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.message.ReservationMessagesScreen
import com.charge.reservation.message.ReservationMessagingScreen
import com.charge.reservation.model.Campsite
import com.charge.reservation.owner.OwnerCampsiteDetailsScreen
import com.charge.reservation.profile.ProfileMenuScreen
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Tests the ways into owner-to-entrant messaging and the message screens' headings. */
@RunWith(AndroidJUnit4::class)
class MessageReservationHolderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun ownerCanStartAMessageFromCampsiteDetails() {
        var opened = 0

        composeRule.setContent {
            ChargeReservationTheme {
                OwnerCampsiteDetailsScreen(
                    campsite = Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake"),
                    availabilityDays = emptyList(),
                    isLoadingAvailability = false,
                    availabilityError = "",
                    lotteries = emptyList(),
                    isLoadingLotteries = false,
                    lotteriesError = "",
                    onRetryLotteries = {},
                    onRetryAvailability = {},
                    onViewBookedDatesClick = {},
                    onViewEntrantsClick = {},
                    onEditCampsiteClick = {},
                    onCreateLotteryClick = {},
                    onEditLotteryClick = {},
                    onShareLotteryClick = {},
                    onJoinSharedLotteryClick = {},
                    onMessageReservationClick = { opened++ }
                )
            }
        }

        composeRule.onNodeWithText("Message reservation holder").performScrollTo().performClick()

        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun messagingScreenIsTitled() {
        composeRule.setContent {
            ReservationMessagingScreen(campsiteId = "test-campsite-without-reservations")
        }

        composeRule.onNodeWithText("Message a reservation holder").assertIsDisplayed()
        // The form only appears once a reservation is selected.
        composeRule.onNodeWithText("Send message").assertDoesNotExist()
    }

    @Test
    fun entrantCanOpenTheirMessagesFromTheProfileMenu() {
        var opened = 0

        composeRule.setContent {
            ProfileMenuScreen(
                onPersonalInfoClick = {},
                onNotificationsClick = {},
                onSettingsClick = {},
                onPoliciesClick = {},
                onMessagesClick = { opened++ }
            )
        }

        composeRule.onNodeWithContentDescription("Messages").performClick()

        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun entrantInboxIsTitled() {
        composeRule.setContent {
            ReservationMessagesScreen(userId = "entrant-1")
        }

        composeRule.onNodeWithText("Messages").assertIsDisplayed()
    }

    @Test
    fun adminSeesTheMessagesAsALog() {
        composeRule.setContent {
            ReservationMessagesScreen(userId = "admin-1", admin = true)
        }

        composeRule.onNodeWithText("Message logs").assertIsDisplayed()
    }
}
