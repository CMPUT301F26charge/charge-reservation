package com.charge.reservation.entrant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.charge.reservation.model.AvailabilityDay
import com.charge.reservation.model.Campsite
import com.charge.reservation.repository.CampsiteRepository
import com.charge.reservation.qr.ScanCampsiteQrButton
import com.charge.reservation.ui.CampsiteCard
import com.charge.reservation.ui.rememberDefaultCampsitePhotoUrl
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Shows the searchable Explore list with photo cards and combined filters.
 * @param navController navigation controller for the entrant flow
 * @param onCampsiteClick called when an entrant selects a campsite
 * @param onCampsiteQrScanned opens the campsite ID read from a QR code.
 * Pass null when scanning is unavailable for the signed-in user.
 */
@Composable
fun ExploreCampsitesScreen(
    navController: NavController,
    onCampsiteClick: (Campsite) -> Unit,
    onCampsiteQrScanned: ((String) -> Unit)? = null
) {
    val repository = remember { CampsiteRepository() }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    var campsites by remember { mutableStateOf<List<Campsite>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf("") }

    var searchText by rememberSaveable { mutableStateOf("") }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var locationText by rememberSaveable { mutableStateOf("") }
    var checkInText by rememberSaveable { mutableStateOf("") }
    var checkOutText by rememberSaveable { mutableStateOf("") }
    var guestsText by rememberSaveable { mutableStateOf("") }
    var validationMessage by rememberSaveable { mutableStateOf("") }
    var scanError by rememberSaveable { mutableStateOf<String?>(null) }

    // Only valid filters are applied to the results.
    var activeLocation by rememberSaveable { mutableStateOf("") }
    var activeCheckIn by rememberSaveable { mutableStateOf("") }
    var activeCheckOut by rememberSaveable { mutableStateOf("") }
    var activeGuests by rememberSaveable { mutableStateOf("") }
    var filterVersion by remember { mutableIntStateOf(0) }

    var availabilityById by remember {
        mutableStateOf<Map<String, List<AvailabilityDay>>>(emptyMap())
    }
    var isLoadingAvailability by remember { mutableStateOf(false) }
    var availabilityError by remember { mutableStateOf("") }

    DisposableEffect(repository) {
        val listener = repository.listenToActiveCampsites(
            onSuccess = { result ->
                campsites = result
                isLoading = false
                errorMessage = ""
            },
            onFailure = {
                errorMessage = "Could not load campsites. Please try again."
                isLoading = false
            }
        )
        onDispose { listener.remove() }
    }

    val campsiteIds = campsites.map { it.id }

    // Availability is stored separately under each campsite in Firestore.
    // Only load it when both dates have been applied.
    DisposableEffect(activeCheckIn, activeCheckOut, activeGuests, campsiteIds, filterVersion) {
        if (activeCheckIn.isBlank() || activeCheckOut.isBlank() || campsiteIds.isEmpty()) {
            availabilityById = emptyMap()
            isLoadingAvailability = false
            availabilityError = ""
            onDispose { }
        } else {
            var active = true
            var remaining = campsiteIds.size
            val loaded = mutableMapOf<String, List<AvailabilityDay>>()

            availabilityById = emptyMap()
            availabilityError = ""
            isLoadingAvailability = true

            campsiteIds.forEach { campsiteId ->
                repository.getAvailability(
                    campsiteId = campsiteId,
                    onSuccess = { days ->
                        if (active) {
                            loaded[campsiteId] = days
                            remaining--
                            if (remaining == 0) {
                                availabilityById = loaded.toMap()
                                isLoadingAvailability = false
                            }
                        }
                    },
                    onFailure = {
                        if (active) {
                            availabilityError =
                                "Could not check available dates. Please check your internet connection and try again."
                            remaining--
                            if (remaining == 0) isLoadingAvailability = false
                        }
                    }
                )
            }
            onDispose { active = false }
        }
    }

    val filteredCampsites = filterCampsites(
        campsites,
        searchText,
        activeLocation,
        activeGuests.toIntOrNull(),
        activeCheckIn.takeIf { it.isNotBlank() }?.let(LocalDate::parse),
        activeCheckOut.takeIf { it.isNotBlank() }?.let(LocalDate::parse),
        availabilityById
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Explore campsites",
                style = typography.headlineSmall,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (onCampsiteQrScanned != null) {
                ScanCampsiteQrButton(
                    onScanError = { scanError = it },
                    onCampsiteIdScanned = onCampsiteQrScanned
                )
            }
        }

        if (onCampsiteQrScanned != null) {
            scanError?.let { message ->
                Text(message, style = typography.bodyMedium, color = colors.error)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            label = { Text("Search campsites") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surface,
                unfocusedContainerColor = colors.surface
            ),
            trailingIcon = {
                if (searchText.isNotEmpty()) {
                    TextButton(onClick = { searchText = "" }) { Text("Clear") }
                }
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = { showFilters = !showFilters }) {
                Text(if (showFilters) "Hide filters" else "Filters")
            }
            TextButton(onClick = {
                searchText = ""
                locationText = ""
                checkInText = ""
                checkOutText = ""
                guestsText = ""
                activeLocation = ""
                activeCheckIn = ""
                activeCheckOut = ""
                activeGuests = ""
                validationMessage = ""
                showFilters = false
            }) {
                Text("Clear filters")
            }
        }

        if (showFilters) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = locationText,
                    onValueChange = { locationText = it },
                    label = { Text("Location") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = checkInText,
                    onValueChange = { checkInText = it },
                    label = { Text("Check-in (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = checkOutText,
                    onValueChange = { checkOutText = it },
                    label = { Text("Check-out (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = guestsText,
                    onValueChange = { guestsText = it },
                    label = { Text("Number of guests") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(onClick = {
                    val guests = guestsText.trim().toIntOrNull()
                    val startText = checkInText.trim()
                    val endText = checkOutText.trim()
                    val start = runCatching { LocalDate.parse(startText) }.getOrNull()
                    val end = runCatching { LocalDate.parse(endText) }.getOrNull()

                    validationMessage = when {
                        guestsText.isNotBlank() && (guests == null || guests <= 0) ->
                            "Guest count must be a positive whole number."
                        startText.isBlank() != endText.isBlank() ->
                            "Enter both check-in and check-out dates."
                        startText.isNotBlank() && (start == null || end == null) ->
                            "Enter valid dates in YYYY-MM-DD format."
                        start != null && end != null && !end.isAfter(start) ->
                            "Check-out must be after check-in."
                        else -> ""
                    }

                    if (validationMessage.isEmpty()) {
                        activeLocation = locationText.trim()
                        activeCheckIn = start?.toString().orEmpty()
                        activeCheckOut = end?.toString().orEmpty()
                        activeGuests = guests?.toString().orEmpty()
                        filterVersion++
                        showFilters = false
                    }
                }) {
                    Text("Apply filters")
                }
            }
        }

        if (validationMessage.isNotEmpty()) {
            Text(validationMessage, style = typography.bodyMedium, color = colors.error)
        }

        Spacer(modifier = Modifier.height(8.dp))

        when {
            isLoading -> CircularProgressIndicator()
            errorMessage.isNotEmpty() -> Text(errorMessage, color = colors.error)
            campsites.isEmpty() -> Text("No campsites available.", color = colors.onSurfaceVariant)
            isLoadingAvailability -> CircularProgressIndicator()
            availabilityError.isNotEmpty() -> Text(availabilityError, color = colors.error)
            filteredCampsites.isEmpty() -> Text(
                "No campsites match your search or filters.",
                color = colors.onSurfaceVariant
            )
            else -> {
                val defaultPhotoUrl = rememberDefaultCampsitePhotoUrl()

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(filteredCampsites, key = { it.id }) { campsite ->
                        CampsiteCard(
                            campsite = campsite,
                            defaultPhotoUrl = defaultPhotoUrl,
                            onClick = { onCampsiteClick(campsite) }
                        )
                    }
                }
            }
        }
    }
}
