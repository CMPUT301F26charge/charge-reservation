// Displays reservation information and the downloads or cancellation actions available to the viewer.
package com.charge.reservation.reservation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.charge.reservation.R
import com.charge.reservation.model.Reservation
import com.charge.reservation.model.ReservationStatus
import com.charge.reservation.ui.CampsiteDetailSection
import java.io.IOException

/**
 * Groups the selected reservation's stay, reference information, and available actions.
 * Shows the reason and time for a cancellation or rejection when recorded.
 *
 * @param reservation The selected reservation, or null if unavailable.
 * @param campsiteName The campsite name to display.
 * @param allowCsvExport Whether to offer the applicable CSV downloads.
 * @param entrantId The entrant ID used to check cancellation eligibility.
 * @param onCancelReservation Optional action that receives the reservation ID
 * and callbacks for success and failure.
 * @param onBackClick Returns to the reservation list.
 */
@Composable
fun ReservationDetailsScreen(
    reservation: Reservation?,
    campsiteName: String,
    allowCsvExport: Boolean = false,
    entrantId: String = "",
    onCancelReservation: ((String, () -> Unit, (Exception) -> Unit) -> Unit)? = null,
    onMessageOwnerClick: ((String) -> Unit)? = null,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    var exportMessage by rememberSaveable(reservation?.id) {
        mutableStateOf<String?>(null)
    }

    var pendingCsv by rememberSaveable(reservation?.id) {
        mutableStateOf<String?>(null)
    }

    var showConfirmation by remember(reservation?.id) {
        mutableStateOf(false)
    }

    var cancelling by remember(reservation?.id) {
        mutableStateOf(false)
    }

    var cancellationSuccessful by remember(reservation?.id) {
        mutableStateOf(false)
    }

    var cancellationMessage by remember(reservation?.id) {
        mutableStateOf<String?>(null)
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = pendingCsv
                    ?: throw IOException("Missing reservation data.")

                val stream = context.contentResolver.openOutputStream(uri)
                    ?: throw IOException("Unable to open file.")

                stream.bufferedWriter(Charsets.UTF_8).use {
                    it.write(csv)
                }

                exportMessage = "Reservation CSV saved successfully."

            } catch (exception: Exception) {
                exportMessage = "Unable to save reservation CSV."
            }
        }

        pendingCsv = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ReservationScreenHeader("Reservation Details", onBackClick)

        if (reservation == null) {
            Text("Reservation not found.", color = colors.onSurfaceVariant)
            return@Column
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(campsiteName, style = typography.headlineSmall, color = colors.onSurface)
            val statusColor = if (reservation.status == ReservationStatus.CONFIRMED) {
                colors.primary
            } else {
                colors.error
            }
            Text(
                text = "Status: ${reservation.status}",
                style = typography.labelLarge,
                color = statusColor
            )
        }

        CampsiteDetailSection("Stay") {
            Text("Check-in: ${reservation.checkInDate ?: "Not specified"}")
            Text("Check-out: ${reservation.checkOutDate ?: "Not specified"}")
            Text("Guests: ${reservation.guestCount ?: "Not specified"}")
        }

        CampsiteDetailSection("Reservation info") {
            Text("Reservation ID: ${reservation.id}")
            Text("Campsite ID: ${reservation.campsiteId}")
            Text("Lottery ID: ${reservation.lotteryId}")
            Text("Reserved on: ${reservation.createdAt ?: "Not specified"}")
        }

        if (onMessageOwnerClick != null &&
            reservation.status == ReservationStatus.CONFIRMED
        ) {
            CampsiteDetailSection("Contact campsite owner") {
                Text("Have a question about this reservation?")
                OutlinedButton(
                    onClick = { onMessageOwnerClick(reservation.id) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Message campsite owner")
                }
            }
        }

        val isRejected = reservation.status == ReservationStatus.REJECTED
        if ((isRejected || reservation.status == ReservationStatus.CANCELLED) &&
            (reservation.statusChangedAt != null || reservation.statusChangeReason != null)
        ) {
            CampsiteDetailSection(if (isRejected) "Rejection" else "Cancellation") {
                reservation.statusChangedAt?.let { changedAt ->
                    val label = if (isRejected) "Rejected on" else "Cancelled on"
                    Text("$label: $changedAt")
                }
                reservation.statusChangeReason?.let { reason ->
                    Text("Reason: $reason")
                }
            }
        }

        if (allowCsvExport) {
            CampsiteDetailSection("Downloads") {
                OutlinedButton(
                    onClick = {
                        exportMessage = null

                        pendingCsv = ReservationCsv.generate(
                            reservation, campsiteName
                        )

                        try {
                            csvLauncher.launch(
                                "reservation-${reservation.id}.csv"
                            )
                        } catch (exception: Exception) {
                            pendingCsv = null
                            exportMessage = "Unable to open file picker."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download CSV")
                }

                if (reservation.status == ReservationStatus.CANCELLED &&
                    reservation.statusChangedAt != null
                ) {
                    OutlinedButton(
                        onClick = {
                            exportMessage = null

                            try {
                                pendingCsv = ReservationCsv.generateCancellation(
                                    reservation, campsiteName
                                )

                                csvLauncher.launch(
                                    "cancellation-${reservation.id}.csv"
                                )
                            } catch (exception: Exception) {
                                pendingCsv = null
                                exportMessage =
                                    "Unable to download cancellation confirmation."
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Download Cancellation Confirmation")
                    }
                }

                exportMessage?.let {
                    Text(it)
                }
            }
        }

        // Reservation cancellation
        if (onCancelReservation != null &&
            ReservationCancellation.canCancel(reservation, entrantId) &&
            !cancellationSuccessful
        ) {
            CampsiteDetailSection("Manage reservation") {
                OutlinedButton(
                    onClick = { showConfirmation = true },
                    enabled = !cancelling,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error)
                ) {
                    Text(
                        if (cancelling) "Cancelling..."
                        else "Cancel Reservation"
                    )
                }
            }

            if (showConfirmation) {
                AlertDialog(
                    onDismissRequest = {
                        showConfirmation = false
                    },
                    title = { Text("Cancel Reservation?") },
                    shape = MaterialTheme.shapes.large,
                    containerColor = colors.surface,
                    text = {
                        Text(
                            "Are you sure you want to cancel this reservation? " +
                                    "This action cannot be undone."
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showConfirmation = false
                                cancelling = true
                                cancellationMessage = null

                                onCancelReservation(
                                    reservation.id,
                                    {
                                        cancelling = false
                                        cancellationSuccessful = true
                                        cancellationMessage =
                                            "Reservation cancelled successfully."
                                    },
                                    {
                                        cancelling = false
                                        cancellationMessage =
                                            "Unable to cancel reservation."
                                    }
                                )
                            }
                        ) {
                            Text("Confirm Cancellation", color = colors.error)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                showConfirmation = false
                            }
                        ) {
                            Text("Keep Reservation")
                        }
                    }
                )
            }
        }

        cancellationMessage?.let {
            Text(it, color = if (cancellationSuccessful) colors.primary else colors.error)
        }
    }
}

/**
 * Shows a reservation screen title and its inline back action.
 * @param title the heading shown next to the back button.
 * @param onBackClick returns to the previous reservation screen.
 */
@Composable
internal fun ReservationScreenHeader(
    title: String,
    onBackClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onBackClick) {
            Icon(
                painter = painterResource(R.drawable.ic_nav_back),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text("Back")
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
