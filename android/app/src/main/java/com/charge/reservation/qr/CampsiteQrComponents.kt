// Displays the owner's campsite QR code and handles the Explore QR scanner.
package com.charge.reservation.qr

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.charge.reservation.R
import com.charge.reservation.model.Campsite
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.client.android.Intents
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

/**
 * Shows an owner's promotional QR code on demand.
 * @param campsite the saved listing whose ID is encoded and whose name labels the dialog.
 */
@Composable
internal fun CampsiteQrButton(campsite: Campsite) {
    var isOpen by rememberSaveable(campsite.id) { mutableStateOf(false) }

    Button(onClick = { isOpen = true }) {
        Text("Show QR code")
    }

    if (isOpen) {
        val image = remember(campsite.id) {
            runCatching {
                BarcodeEncoder().encodeBitmap(
                    CampsiteQrCode.encode(campsite.id),
                    BarcodeFormat.QR_CODE,
                    512,
                    512,
                    mapOf(EncodeHintType.CHARACTER_SET to Charsets.UTF_8.name())
                ).asImageBitmap()
            }.getOrNull()
        }

        AlertDialog(
            onDismissRequest = { isOpen = false },
            title = { Text(campsite.name, style = MaterialTheme.typography.titleLarge) },
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surface,
            text = {
                if (image == null) {
                    Text(
                        "Could not generate this campsite's QR code.",
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Image(
                            bitmap = image,
                            contentDescription = "Promotional QR code for ${campsite.name}",
                            modifier = Modifier.size(240.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { isOpen = false }) {
                    Text("Close")
                }
            }
        )
    }
}

/**
 * Opens the QR scanner from the Explore header and checks the scanned code.
 * @param onScanError reports a scanner error or clears it with null when scanning starts.
 * @param onCampsiteIdScanned receives the campsite ID from a valid app QR code.
 */
@Composable
internal fun ScanCampsiteQrButton(
    onScanError: (String?) -> Unit,
    onCampsiteIdScanned: (String) -> Unit
) {
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        when {
            result.originalIntent?.getBooleanExtra(Intents.Scan.MISSING_CAMERA_PERMISSION, false) == true -> {
                onScanError("Allow camera access to scan a campsite QR code.")
            }
            contents != null -> {
                val campsiteId = CampsiteQrCode.decode(contents)
                if (campsiteId == null) {
                    onScanError("That QR code is not a Charge Reservation campsite code.")
                } else {
                    onCampsiteIdScanned(campsiteId)
                }
            }
        }
    }

    IconButton(
        onClick = {
            onScanError(null)
            scanner.launch(
                ScanOptions()
                    .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    .setPrompt("Scan a campsite QR code")
                    .setBeepEnabled(false)
                    .addExtra(Intents.Scan.SHOW_MISSING_CAMERA_PERMISSION_DIALOG, false)
            )
        }
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_qr_code_scanner),
            contentDescription = "Scan campsite QR code",
            tint = MaterialTheme.colorScheme.primary
        )
    }
}
