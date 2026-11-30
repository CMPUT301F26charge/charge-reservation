// User story: US 02.04.01 (#33) - As a campsite owner, I want to list my campsite in a lottery for a
// certain period.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.lottery.CreateLotteryScreen
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.repository.LotteryRepository
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tests publishing a campsite in a lottery: the form starts incomplete, the
 * booking deadline must fall after registration closes, and the repository
 * blocks invalid settings before saving.
 *
 * Saved settings are used to prefill the form so the tests do not have to
 * drive the date and time pickers.
 */
@RunWith(AndroidJUnit4::class)
class CreateLotteryTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val pine = Campsite(id = "pine", ownerId = "owner-1", name = "Pine Lake")

    private val saved = Lottery(
        id = "lottery-1",
        ownerId = "owner-1",
        campsiteIds = listOf("pine"),
        registrationStartAt = Instant.parse("2027-06-02T01:30:25Z"),
        registrationEndAt = Instant.parse("2027-06-04T01:30:00Z"),
        bookingDeadline = Instant.parse("2027-06-05T02:45:30Z"),
        bookingStartDate = LocalDate.of(2027, 6, 5),
        bookingEndDate = LocalDate.of(2027, 6, 7),
        timeZone = ZoneId.of("America/Edmonton"),
        winnerCount = 2,
        waitlistCapacity = 12
    )

    private fun show(
        savedLottery: Lottery? = null,
        isSaving: Boolean = false,
        errorMessage: String = "",
        onSubmit: (Lottery) -> Unit = {}
    ) {
        composeRule.setContent {
            ChargeReservationTheme {
                CreateLotteryScreen(
                    campsite = pine,
                    availableCampsites = listOf(pine),
                    lotteryId = "lottery-1",
                    isSaving = isSaving,
                    errorMessage = errorMessage,
                    savedLottery = savedLottery,
                    onCreateLottery = onSubmit
                )
            }
        }
    }

    // ------------------------------------------------------------------
    // Lottery form
    // ------------------------------------------------------------------

    @Test
    fun newLotteryStartsWithTheCampsiteSelectedAndCannotBePublishedYet() {
        show()

        composeRule.onNodeWithText("Create lottery").assertIsDisplayed()
        composeRule.onNodeWithText("Pine Lake").assertIsOn()
        composeRule.onNodeWithText("Select the registration opening date and time.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Publish lottery").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun newLotteryShowsEveryRequiredSetting() {
        show()

        listOf(
            "Registration opens: Select date",
            "Opening time: Select time",
            "Registration closes: Select date",
            "Closing time: Select time",
            "Deadline date: Select date",
            "Deadline time: Select time",
            "Earliest check-in: Select date",
            "Latest checkout: Select date",
            "Number of winners"
        ).forEach { label ->
            composeRule.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun completeSettingsCanBeSaved() {
        var submitted: Lottery? = null
        show(savedLottery = saved, onSubmit = { submitted = it })

        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsEnabled().performClick()

        composeRule.runOnIdle { assertEquals(saved, submitted) }
    }

    @Test
    fun deadlineIsShownInTheLotteryTimeZone() {
        show(savedLottery = saved)

        composeRule.onNodeWithText("Time zone: America/Edmonton").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Deadline date: 2027-06-04").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Deadline time: 20:45").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun deadlineBeforeRegistrationClosesBlocksSaving() {
        show(savedLottery = saved.copy(bookingDeadline = Instant.parse("2027-06-03T00:00:00Z")))

        composeRule.onAllNodesWithText("Deadline must be after registration closes.")
            .onFirst().performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun saveErrorIsShownWithoutLosingTheSettings() {
        show(savedLottery = saved, errorMessage = "Could not save the lottery.")

        composeRule.onNodeWithText("Could not save the lottery.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pine Lake").assertIsOn()
    }

    @Test
    fun publishButtonIsDisabledWhilePublishing() {
        show(isSaving = true)

        composeRule.onNodeWithText("Publishing...").performScrollTo().assertIsNotEnabled()
    }

    // ------------------------------------------------------------------
    // Repository validation (rejected before any Firestore write)
    // ------------------------------------------------------------------

    private fun saveError(lottery: Lottery): String? {
        var error: String? = null
        var succeeded = false

        LotteryRepository().createLottery(
            lottery = lottery,
            onSuccess = { succeeded = true },
            onFailure = { error = it.message }
        )

        assertFalse(succeeded)
        return error
    }

    @Test
    fun missingDeadlineIsRejected() {
        assertEquals("Select the booking deadline.", saveError(saved.copy(bookingDeadline = null)))
    }

    @Test
    fun deadlineMustBeAfterRegistrationCloses() {
        assertEquals(
            "Deadline must be after registration closes.",
            saveError(saved.copy(bookingDeadline = saved.registrationEndAt))
        )
    }

    @Test
    fun lotteryNeedsAnOwnerACampsiteAndATimeZone() {
        assertEquals("Owner ID is missing.", saveError(saved.copy(ownerId = "")))
        assertEquals("Select between 1 and 9 campsites.", saveError(saved.copy(campsiteIds = emptyList())))
        assertEquals("A time zone is required.", saveError(saved.copy(timeZone = null)))
    }
}
