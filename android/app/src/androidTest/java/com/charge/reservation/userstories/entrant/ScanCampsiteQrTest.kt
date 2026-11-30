// User story: US 01.12.01 (#25) - As an entrant, I want to view campsite details by scanning the
// promotional QR code.
package com.charge.reservation.userstories.entrant

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.charge.reservation.qr.CampsiteQrCode
import com.charge.reservation.qr.ScanCampsiteQrButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests reading campsite IDs from scanned codes (cases moved from the
 * CampsiteQrCodeTest unit test) and the scan button on the explore screen.
 * Opening the camera itself is not covered here.
 */
@RunWith(AndroidJUnit4::class)
class ScanCampsiteQrTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** Moved from CampsiteQrCodeTest. */
    @Test
    fun encodedCodeResolvesToTheOriginalCampsite() {
        val id = "lac-à-lours%01"
        val payload = CampsiteQrCode.encode(id)

        assertEquals(id, CampsiteQrCode.decode(payload))
    }

    /** Moved from CampsiteQrCodeTest. */
    @Test
    fun unrelatedAndMalformedCodesAreRejected() {
        assertNull(CampsiteQrCode.decode("https://example.com"))
        assertNull(CampsiteQrCode.decode("charge-reservation:campsite:"))
        assertNull(CampsiteQrCode.decode("charge-reservation:campsite:../other"))
        assertNull(CampsiteQrCode.decode("charge-reservation:campsite:__reserved__"))
        assertNull(CampsiteQrCode.decode("charge-reservation:campsite:" + "é".repeat(751)))
    }

    @Test
    fun scannedCodeOpensTheMatchingCampsite() {
        assertEquals("pine-lake", CampsiteQrCode.decode("charge-reservation:campsite:pine-lake"))
    }

    @Test
    fun dotIdsAreRejected() {
        assertNull(CampsiteQrCode.decode("charge-reservation:campsite:."))
        assertNull(CampsiteQrCode.decode("charge-reservation:campsite:.."))
    }

    @Test
    fun scanButtonIsShown() {
        composeRule.setContent {
            ScanCampsiteQrButton(onScanError = {}, onCampsiteIdScanned = {})
        }

        composeRule.onNodeWithContentDescription("Scan campsite QR code")
            .assertIsDisplayed()
            .assertHasClickAction()
    }
}
