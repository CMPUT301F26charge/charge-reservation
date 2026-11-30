// Lists the owner's lotteries and provides the invitation and contribution forms.
package com.charge.reservation.owner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.charge.reservation.model.Campsite
import com.charge.reservation.model.Lottery
import com.charge.reservation.repository.LotteryRepository
import com.charge.reservation.ui.CampsiteDetailSection

/**
 * Shows created and shared lotteries in outlined cards with links to the owner's campsites.
 * Displays a retry action if the lottery list fails to load.
 *
 * @param ownerId the signed-in owner whose lotteries are loaded.
 * @param campsites the owner's active campsite listings.
 * @param repository loads the saved lotteries or reports an error.
 * @param onCampsiteClick opens the details of one of the owner's campsites.
 */
@Composable
fun OwnerLotteriesScreen(
    ownerId: String,
    campsites: List<Campsite>,
    repository: LotteryRepository,
    onCampsiteClick: (String) -> Unit
) {
    var lotteries by remember(ownerId) { mutableStateOf<List<Lottery>?>(null) }
    var error by remember(ownerId) { mutableStateOf("") }
    var attempt by remember(ownerId) { mutableStateOf(0) }

    DisposableEffect(ownerId, repository, attempt) {
        var active = true
        lotteries = null
        error = ""
        repository.getOwnerLotteries(
            ownerId,
            onSuccess = { if (active) lotteries = it },
            onFailure = { if (active) error = "Could not load your lotteries." }
        )
        onDispose { active = false }
    }

    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val savedLotteries = lotteries

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("My lotteries", style = typography.headlineSmall, color = colors.onSurface)

        when {
            error.isNotBlank() -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(error, color = colors.error)
                Button(onClick = { attempt++ }) { Text("Retry") }
            }

            savedLotteries == null -> CircularProgressIndicator()

            savedLotteries.isEmpty() -> Text(
                "You have no lotteries yet.",
                color = colors.onSurfaceVariant
            )

            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(savedLotteries, key = { it.id }) { lottery ->
                    val includedCampsites = campsites.filter { it.id in lottery.campsiteIds }

                    CampsiteDetailSection(title = "LOT-${lottery.id.take(6).uppercase()}") {
                        Text(
                            text = if (lottery.ownerId == ownerId) "Created by you" else "Shared with you",
                            style = typography.labelLarge
                        )

                        val checkIn = lottery.bookingStartDate?.toString() ?: "Not set"
                        val checkOut = lottery.bookingEndDate?.toString() ?: "Not set"
                        Text("Stay dates: $checkIn to $checkOut")

                        if (includedCampsites.isNotEmpty()) {
                            Text("Campsites", style = typography.titleSmall, color = colors.onSurface)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (campsite in includedCampsites) {
                                    OutlinedButton(onClick = { onCampsiteClick(campsite.id) }) {
                                        Text(campsite.name)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Generates a single-use code for the creator to share with another owner.
 *
 * @param lotteryId the undrawn lottery to share.
 * @param repository requests the code and reports a failed request.
 */
@Composable
fun ShareLotteryInvitationScreen(lotteryId: String, repository: LotteryRepository) {
    var code by rememberSaveable(lotteryId) { mutableStateOf("") }
    var busy by remember(lotteryId) { mutableStateOf(false) }
    var error by remember(lotteryId) { mutableStateOf("") }

    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Invite another owner", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)

        CampsiteDetailSection("Invitation code") {
            Text("Share the code with one owner. They can use it to add one active campsite.")
            if (code.isNotEmpty()) {
                SelectionContainer { Text(code, style = MaterialTheme.typography.titleLarge) }
            }
            if (error.isNotBlank()) Text(error, color = colors.error)
            Button(
                enabled = !busy,
                onClick = {
                    busy = true
                    error = ""
                    repository.createSharedLotteryInvitation(
                        lotteryId,
                        onSuccess = {
                            code = it
                            busy = false
                        },
                        onFailure = {
                            error = it.message ?: "Could not generate an invitation."
                            busy = false
                        }
                    )
                }
            ) {
                Text(
                    when {
                        busy -> "Generating..."
                        code.isNotEmpty() -> "Generate another code"
                        else -> "Generate code"
                    }
                )
            }
        }
    }
}

/**
 * Redeems a share code and contributes the campsite that opened this screen.
 *
 * @param campsite the signed-in owner's campsite to add to the lottery.
 * @param repository redeems the code or reports a failed request.
 * @param onJoined returns to the campsite after its contribution succeeds.
 */
@Composable
fun JoinSharedLotteryScreen(
    campsite: Campsite,
    repository: LotteryRepository,
    onJoined: () -> Unit
) {
    var code by rememberSaveable(campsite.id) { mutableStateOf("") }
    var busy by remember(campsite.id) { mutableStateOf(false) }
    var error by remember(campsite.id) { mutableStateOf("") }

    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Join shared lottery", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)

        CampsiteDetailSection("Campsite contribution") {
            Text("Campsite to add: ${campsite.name}")
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Invitation code") },
                enabled = !busy,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (error.isNotBlank()) Text(error, color = colors.error)
            Button(
                enabled = code.isNotBlank() && !busy,
                onClick = {
                    busy = true
                    error = ""
                    repository.acceptSharedLotteryInvitation(
                        code.trim(),
                        campsite.id,
                        onSuccess = {
                            busy = false
                            onJoined()
                        },
                        onFailure = {
                            error = it.message ?: "Could not join the shared lottery."
                            busy = false
                        }
                    )
                }
            ) {
                Text(if (busy) "Joining..." else "Add campsite")
            }
        }
    }
}
