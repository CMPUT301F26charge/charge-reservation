// Collects the campsite, schedule, and entrant limits for a new or existing lottery.
package com.charge.reservation.lottery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.charge.reservation.model.Campsite
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.Duration
import androidx.compose.material3.Button
import com.charge.reservation.model.Lottery
import com.charge.reservation.model.MAX_LOTTERY_CAMPSITES
import com.charge.reservation.ui.CampsiteDetailSection

/**
 * Collects shared lottery settings for publishing or editing an owner's lottery.
 *
 * Both modes use the same date, campsite, and count validation. Editing starts
 * with the saved settings and uses the lottery's saved time zone. A blank
 * waitlist limit means unlimited entries. The form keeps values on save failure.
 *
 * @param campsite the active campsite that opens the form and starts selected on creation.
 * @param availableCampsites the owner's campsite list used for the picker.
 * @param lotteryId the stable document ID for this lottery.
 * @param isSaving whether a save is in progress. Disables submission while true.
 * @param errorMessage the save error to display, or an empty string if none.
 * @param savedLottery the settings and existing contributions, or null for creation.
 * @param onCreateLottery receives the validated lottery to publish or update.
 * The caller saves it and handles the result.
 */
@Composable
fun CreateLotteryScreen(
    campsite: Campsite,
    availableCampsites: List<Campsite>,
    lotteryId: String,
    isSaving: Boolean,
    errorMessage: String,
    savedLottery: Lottery? = null,
    onCreateLottery: (Lottery) -> Unit
) {
    val isEditing = savedLottery != null
    val selectableCampsites = availableCampsites
        .filter { it.ownerId == campsite.ownerId && !it.removed && it.id.isNotBlank() }
        .distinctBy { it.id }

    var checkedCampsiteIds by rememberSaveable(lotteryId) {
        mutableStateOf(ArrayList(savedLottery?.campsiteIds ?: listOf(campsite.id)))
    }
    val selectedCampsiteIds = checkedCampsiteIds.filter { id ->
        selectableCampsites.any { it.id == id }
    }
    val contributedCampsiteCount = savedLottery?.contributedCampsiteIds?.size ?: 0

    val timeZoneId = rememberSaveable(lotteryId) {
        savedLottery?.timeZone?.id ?: ZoneId.systemDefault().id
    }
    val timeZone = ZoneId.of(timeZoneId)
    val savedOpening = savedLottery?.registrationStartAt?.atZone(timeZone)
    val savedClosing = savedLottery?.registrationEndAt?.atZone(timeZone)
    val savedDeadline = savedLottery?.bookingDeadline?.atZone(timeZone)

    var winnerCountInput by rememberSaveable(lotteryId) {
        mutableStateOf(savedLottery?.winnerCount?.toString().orEmpty())
    }

    var waitlistCapacityInput by rememberSaveable(lotteryId) {
        mutableStateOf(savedLottery?.waitlistCapacity?.toString().orEmpty())
    }

    var registrationStartDateMillis by rememberSaveable(lotteryId) {
        mutableStateOf(savedOpening?.toLocalDate()?.toPickerMillis())
    }

    var registrationEndDateMillis by rememberSaveable(lotteryId) {
        mutableStateOf(savedClosing?.toLocalDate()?.toPickerMillis())
    }

    var registrationStartMinutes by rememberSaveable(lotteryId) {
        mutableStateOf(savedOpening?.minutesOfDay())
    }

    var registrationEndMinutes by rememberSaveable(lotteryId) {
        mutableStateOf(savedClosing?.minutesOfDay())
    }

    var bookingStartDateMillis by rememberSaveable(lotteryId) {
        mutableStateOf(savedLottery?.bookingStartDate?.toPickerMillis())
    }

    var bookingEndDateMillis by rememberSaveable(lotteryId) {
        mutableStateOf(savedLottery?.bookingEndDate?.toPickerMillis())
    }

    var bookingDeadlineDateMillis by rememberSaveable(lotteryId) {
        mutableStateOf(savedDeadline?.toLocalDate()?.toPickerMillis())
    }

    var bookingDeadlineMinutes by rememberSaveable(lotteryId) {
        mutableStateOf(savedDeadline?.minutesOfDay())
    }

    val oneDayMillis = Duration.ofDays(1).toMillis()

    val colors = MaterialTheme.colorScheme

    val registrationOpensAt = lotteryDateTimeInstant(
        registrationStartDateMillis,
        registrationStartMinutes,
        timeZone,
        savedOpening
    )
    val registrationClosesAt = lotteryDateTimeInstant(
        registrationEndDateMillis,
        registrationEndMinutes,
        timeZone,
        savedClosing
    )

    val deadlineAt = lotteryDateTimeInstant(
        bookingDeadlineDateMillis,
        bookingDeadlineMinutes,
        timeZone,
        savedDeadline
    )

    val bookingBeginsAt = lotteryDateTimeInstant(
        bookingStartDateMillis,
        0,
        timeZone
    )

    val deadlineError = when {
        deadlineAt != null && registrationClosesAt != null &&
                !deadlineAt.isAfter(registrationClosesAt) ->
            "Deadline must be after registration closes."

        deadlineAt != null && bookingBeginsAt != null &&
                !deadlineAt.isBefore(bookingBeginsAt) ->
            "Deadline must be before the booking period begins."

        else -> null
    }

    val winnerCount = winnerCountInput.toIntOrNull()
    val invalidWinnerCount = winnerCountInput.isNotEmpty() &&
            (winnerCount == null || winnerCount <= 0)

    val capacityText = waitlistCapacityInput.trim()
    val waitlistCapacity = capacityText.toIntOrNull()
    val capacityError = if (
        capacityText.isNotEmpty() && (waitlistCapacity == null || waitlistCapacity <= 0)
    ) {
        "Enter a whole number greater than zero."
    } else {
        null
    }

    val bookingStart = bookingStartDateMillis
    val bookingEnd = bookingEndDateMillis

    val formError = when {
        selectedCampsiteIds.isEmpty() ->
            "Select at least one campsite."

        selectedCampsiteIds.size + contributedCampsiteCount > MAX_LOTTERY_CAMPSITES ->
            "Select up to $MAX_LOTTERY_CAMPSITES campsites, including contributions."

        registrationOpensAt == null ->
            "Select the registration opening date and time."

        registrationClosesAt == null ->
            "Select the registration closing date and time."

        !registrationClosesAt.isAfter(registrationOpensAt) ->
            "Registration must close after it opens."

        bookingStart == null ->
            "Select the earliest check-in date."

        bookingEnd == null ->
            "Select the latest checkout date."

        bookingEnd <= bookingStart ->
            "Checkout must be after check-in."

        deadlineAt == null ->
            "Select the booking deadline date and time."

        deadlineError != null ->
            deadlineError

        winnerCount == null || winnerCount <= 0 ->
            "Enter a whole number of winners greater than zero."

        capacityError != null -> capacityError

        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceColorAtElevation(2.dp))
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = if (isEditing) "Edit lottery" else "Create lottery",
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface
        )

        CampsiteDetailSection("Campsites") {
            if (contributedCampsiteCount > 0) {
                Text("Campsites contributed by other owners: $contributedCampsiteCount")
            }

            for (site in selectableCampsites) {
                val isSelected = site.id in selectedCampsiteIds

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(
                            value = isSelected,
                            enabled = !isSaving,
                            role = Role.Checkbox,
                            onValueChange = { checked ->
                                checkedCampsiteIds = ArrayList(
                                    if (checked) checkedCampsiteIds + site.id
                                    else checkedCampsiteIds - site.id
                                )
                            }
                        ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = null,
                        enabled = !isSaving
                    )
                    Text(site.name)
                }
            }
        }

        CampsiteDetailSection("Registration") {
            Text("Time zone: $timeZoneId")

            LotteryDateField(
                label = "Registration opens",
                selectedDateMillis = registrationStartDateMillis,
                onDateSelected = { newStart ->
                    registrationStartDateMillis = newStart

                    val endDate = registrationEndDateMillis
                    if (endDate != null && endDate < newStart) {
                        registrationEndDateMillis = null
                    }
                }
            )

            LotteryTimeField(
                label = "Opening time",
                selectedMinutes = registrationStartMinutes,
                onTimeSelected = { registrationStartMinutes = it }
            )

            LotteryDateField(
                label = "Registration closes",
                selectedDateMillis = registrationEndDateMillis,
                minDateMillis = registrationStartDateMillis,
                onDateSelected = { newEnd ->
                    registrationEndDateMillis = newEnd

                    val bookingStart = bookingStartDateMillis
                    if (bookingStart != null && bookingStart <= newEnd) {
                        bookingStartDateMillis = null
                        bookingEndDateMillis = null
                    }
                }
            )

            LotteryTimeField(
                label = "Closing time",
                selectedMinutes = registrationEndMinutes,
                onTimeSelected = { registrationEndMinutes = it }
            )

            if (
                registrationOpensAt != null && registrationClosesAt != null &&
                !registrationClosesAt.isAfter(registrationOpensAt)
            ) {
                Text(
                    text = "Closing time must be after opening time.",
                    color = colors.error
                )
            }
        }

        CampsiteDetailSection("Booking deadline") {
            Text("Winners must confirm their reservation by this deadline.")

            LotteryDateField(
                label = "Deadline date",
                selectedDateMillis = bookingDeadlineDateMillis,
                minDateMillis = registrationEndDateMillis,
                onDateSelected = { bookingDeadlineDateMillis = it }
            )

            LotteryTimeField(
                label = "Deadline time",
                selectedMinutes = bookingDeadlineMinutes,
                onTimeSelected = { bookingDeadlineMinutes = it }
            )

            if (deadlineError != null) {
                Text(
                    text = deadlineError,
                    color = colors.error
                )
            }
        }

        CampsiteDetailSection("Booking period") {
            LotteryDateField(
                label = "Earliest check-in",
                selectedDateMillis = bookingStartDateMillis,
                minDateMillis = registrationEndDateMillis?.let {
                    it + oneDayMillis
                },
                onDateSelected = { newStart ->
                    bookingStartDateMillis = newStart

                    val endDate = bookingEndDateMillis
                    if (endDate != null && endDate <= newStart) {
                        bookingEndDateMillis = null
                    }
                }
            )

            LotteryDateField(
                label = "Latest checkout",
                selectedDateMillis = bookingEndDateMillis,
                minDateMillis = bookingStartDateMillis?.let {
                    it + oneDayMillis
                },
                onDateSelected = { bookingEndDateMillis = it }
            )
        }

        CampsiteDetailSection("Entrant limits") {
            OutlinedTextField(
                value = winnerCountInput,
                onValueChange = { winnerCountInput = it },
                label = { Text("Number of winners") },
                isError = invalidWinnerCount,
                supportingText = {
                    if (invalidWinnerCount) {
                        Text("Enter a whole number greater than zero.")
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = waitlistCapacityInput,
                onValueChange = { waitlistCapacityInput = it },
                label = { Text("Waitlist limit (optional)") },
                supportingText = { Text(capacityError ?: "Leave blank for no limit.") },
                isError = capacityError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (formError != null) {
            Text(formError, color = colors.onSurfaceVariant)
        }

        if (errorMessage.isNotEmpty()) {
            Text(
                text = errorMessage,
                color = colors.error
            )
        }

        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = formError == null && !isSaving,
            onClick = {
                if (formError == null && !isSaving) {
                    onCreateLottery(
                        Lottery(
                            id = lotteryId,
                            ownerId = campsite.ownerId,
                            campsiteIds = selectedCampsiteIds,
                            registrationStartAt = registrationOpensAt,
                            registrationEndAt = registrationClosesAt,
                            bookingDeadline = deadlineAt,
                            bookingStartDate = Instant.ofEpochMilli(
                                requireNotNull(bookingStart)
                            ).atZone(ZoneOffset.UTC).toLocalDate(),
                            bookingEndDate = Instant.ofEpochMilli(
                                requireNotNull(bookingEnd)
                            ).atZone(ZoneOffset.UTC).toLocalDate(),
                            timeZone = timeZone,
                            waitlistCapacity = waitlistCapacity,
                            winnerCount = winnerCount
                        )
                    )
                }
            }
        ) {
            Text(
                when {
                    isSaving && isEditing -> "Saving..."
                    isSaving -> "Publishing..."
                    isEditing -> "Save changes"
                    else -> "Publish lottery"
                }
            )
        }
    }
}

/** Compose date pickers encode a calendar date as UTC midnight. */
private fun LocalDate.toPickerMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun ZonedDateTime.minutesOfDay(): Int = hour * 60 + minute

/** Keeps saved precision and the offset during a repeated local hour if unchanged. */
private fun lotteryDateTimeInstant(
    dateMillis: Long?,
    minutes: Int?,
    timeZone: ZoneId,
    original: ZonedDateTime? = null
): Instant? {
    if (dateMillis == null || minutes == null) {
        return null
    }

    val date = Instant.ofEpochMilli(dateMillis)
        .atZone(ZoneOffset.UTC)
        .toLocalDate()

    if (original != null && original.toLocalDate() == date && original.minutesOfDay() == minutes) {
        return original.toInstant()
    }

    return date.atTime(minutes / 60, minutes % 60)
        .atZone(timeZone)
        .toInstant()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LotteryDateField(
    label: String,
    selectedDateMillis: Long?,
    minDateMillis: Long? = null,
    onDateSelected: (Long) -> Unit
) {
    var showPicker by rememberSaveable {
        mutableStateOf(false)
    }

    val dateText = selectedDateMillis?.let {
        Instant.ofEpochMilli(it)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
            .toString()
    } ?: "Select date"

    OutlinedButton(
        onClick = { showPicker = true },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("$label: $dateText")
    }

    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDateMillis?.takeIf {
                minDateMillis == null || it >= minDateMillis
            },
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return minDateMillis == null ||
                            utcTimeMillis >= minDateMillis
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedDateMillis != null,
                    onClick = {
                        val selected = pickerState.selectedDateMillis

                        if (selected != null) {
                            onDateSelected(selected)
                            showPicker = false
                        }
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(
                state = pickerState,
                showModeToggle = false
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LotteryTimeField(
    label: String,
    selectedMinutes: Int?,
    onTimeSelected: (Int) -> Unit
) {
    var showPicker by rememberSaveable {
        mutableStateOf(false)
    }

    val timeText = selectedMinutes?.let {
        LocalTime.of(it / 60, it % 60).toString()
    } ?: "Select time"

    OutlinedButton(
        onClick = { showPicker = true },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("$label: $timeText")
    }

    if (showPicker) {
        val initialMinutes = selectedMinutes ?: 9 * 60
        val pickerState = rememberTimePickerState(
            initialHour = initialMinutes / 60,
            initialMinute = initialMinutes % 60,
            is24Hour = true
        )

        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text(label, style = MaterialTheme.typography.titleLarge) },
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surface,
            text = {
                Column(
                    modifier = Modifier.verticalScroll(
                        rememberScrollState()
                    )
                ) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onTimeSelected(
                            pickerState.hour * 60 + pickerState.minute
                        )
                        showPicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
