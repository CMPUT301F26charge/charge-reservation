// User story: US 02.02.01 (#31) - As a campsite owner, I want the system to generate a unique QR code
// that links to the campsite details.
package com.charge.reservation.userstories.owner

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.model.Campsite
import com.charge.reservation.qr.CampsiteQrButton
import com.charge.reservation.qr.CampsiteQrCode
import com.charge.reservation.ui.theme.ChargeReservationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests the generated QR payload (case moved from the CampsiteQrCodeTest unit
 * test) and the owner's "Show QR code" button (moved from CampsiteQrButtonTest).
 */
@RunWith(AndroidJUnit4::class)
class GenerateCampsiteQrTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Moved from CampsiteQrCodeTest. */
    @Test
    fun listingEditsKeepTheSameCodeAndDifferentListingsGetDifferentCodes() {
        val campsite = Campsite(id = "pine-lake", name = "Pine Lake")
        val renamed = campsite.copy(name = "North Pine Lake", description = "Lakeside site")
        val other = campsite.copy(id = "cedar-lake")

        val originalCode = CampsiteQrCode.encode(campsite.id)
        assertEquals(originalCode, CampsiteQrCode.encode(renamed.id))
        assertNotEquals(originalCode, CampsiteQrCode.encode(other.id))
    }

    @Test
    fun codeLinksBackToTheCampsite() {
        assertEquals("pine-lake", CampsiteQrCode.decode(CampsiteQrCode.encode("pine-lake")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankIdCannotGetACode() {
        CampsiteQrCode.encode(" ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun pathLikeIdCannotGetACode() {
        CampsiteQrCode.encode("campsites/pine-lake")
    }

    /** Moved from CampsiteQrButtonTest. */
    @Test
    fun showQrCodeDisplaysImageAndCloseDismissesIt() {
        composeRule.setContent {
            ChargeReservationTheme {
                CampsiteQrButton(Campsite(id = "pine-lake", name = "Pine Lake"))
            }
        }

        val imageDescription = "Promotional QR code for Pine Lake"
        composeRule.onNodeWithText("Show QR code").performClick()
        composeRule.onNodeWithContentDescription(imageDescription).assertExists()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithContentDescription(imageDescription).assertDoesNotExist()
    }
}
