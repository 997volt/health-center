package io.github.volt997.healthcenter.ui.medications

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationIntake
import io.github.volt997.healthcenter.ui.components.AppFilterChip
import io.github.volt997.healthcenter.ui.components.TestTags
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Records a dose that was due on an earlier day and, optionally, was taken later.
 *
 * The scheduled day is the dose's identity: choosing Monday and "Taken on Tuesday" records
 * Monday's dose with Tuesday's instant, so weekly/monthly progress still credits the period the
 * dose belonged to. The date defaults to the most recent missed scheduled day, and the Today
 * shortcut turns the common "missed Monday, taking it Tuesday" case into two taps.
 *
 * The scheduled date stops at today, the taken date stays between the scheduled date and today,
 * and the instant cannot be in the future. The ViewModel validates the same rules again.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PastDoseDialog(
    medication: Medication,
    intakes: List<MedicationIntake>,
    today: LocalDate,
    now: Instant,
    zone: ZoneId,
    locale: Locale,
    onDismiss: () -> Unit,
    onSave: (LocalDate, Int, Instant) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nowLocal = now.atZone(zone).toLocalTime().withSecond(0).withNano(0)
    fun takenSlots(date: LocalDate): Set<Int> = intakes
        .filter { it.dueDate == date.toEpochDay() }
        .mapTo(mutableSetOf()) { it.slotIndex }
    fun availableSlots(date: LocalDate): List<Int> =
        (0 until medication.dosesOn(date)).filter { it !in takenSlots(date) }
    fun defaultTime(date: LocalDate, slot: Int): LocalTime {
        val index = if (medication.period == FrequencyPeriod.DAILY) slot else 0
        val base = (medication.reminderTimes.getOrNull(index) ?: nowLocal)
            .withSecond(0)
            .withNano(0)
        return if (date == today && base.isAfter(nowLocal)) nowLocal else base
    }

    fun mostRecentMissedDay(): LocalDate {
        for (offset in 1..30) {
            val day = today.minusDays(offset.toLong())
            if (availableSlots(day).isNotEmpty()) return day
        }
        return today.minusDays(1)
    }

    val initialDate = remember(medication.id) { mostRecentMissedDay() }
    var scheduledDate by remember(medication.id) { mutableStateOf(initialDate) }
    var selectedSlot by remember(medication.id) {
        mutableIntStateOf(availableSlots(initialDate).firstOrNull() ?: 0)
    }
    var takenDate by remember(medication.id) { mutableStateOf(initialDate) }
    var selectedTime by remember(medication.id) {
        mutableStateOf(defaultTime(initialDate, selectedSlot))
    }
    var showScheduledDatePicker by remember { mutableStateOf(false) }
    var showTakenDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val dosesOnDate = medication.dosesOn(scheduledDate)
    val taken = takenSlots(scheduledDate)
    val slotScheduled = selectedSlot in 0 until dosesOnDate
    val slotTaken = selectedSlot in taken
    val takenInstant = takenDate.atTime(selectedTime).atZone(zone).toInstant()
    val future = takenInstant.isAfter(now)
    val beforeDue = takenDate.isBefore(scheduledDate)
    val late = takenDate.isAfter(scheduledDate)
    val canSave = slotScheduled && !slotTaken && !beforeDue && !future

    fun formatDate(date: LocalDate): String =
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

    fun chooseScheduledDate(date: LocalDate) {
        scheduledDate = date
        selectedSlot = availableSlots(date).firstOrNull() ?: 0
        takenDate = date
        selectedTime = defaultTime(date, selectedSlot)
        showScheduledDatePicker = false
    }

    fun chooseTakenDate(date: LocalDate) {
        takenDate = date
        if (date == today && selectedTime.isAfter(nowLocal)) selectedTime = nowLocal
        showTakenDatePicker = false
    }

    fun chooseToday() {
        takenDate = today
        selectedTime = nowLocal
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(stringResource(R.string.past_dose_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = medication.name,
                    style = MaterialTheme.typography.titleMedium,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.past_dose_date),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { showScheduledDatePicker = true },
                        modifier = Modifier.testTag(TestTags.PAST_DOSE_DATE),
                    ) {
                        Text(formatDate(scheduledDate))
                    }
                }

                if (dosesOnDate == 0) {
                    Text(
                        text = stringResource(R.string.past_dose_no_schedule),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (slot in 0 until dosesOnDate) {
                            AppFilterChip(
                                selected = slot == selectedSlot,
                                onClick = {
                                    selectedSlot = slot
                                    selectedTime = defaultTime(takenDate, slot)
                                },
                                label = stringResource(R.string.past_dose_slot, slot + 1),
                                enabled = slot !in taken,
                                testTag = TestTags.PAST_DOSE_SLOT_PREFIX + slot,
                            )
                        }
                    }
                    if (slotTaken || availableSlots(scheduledDate).isEmpty()) {
                        Text(
                            text = stringResource(R.string.past_dose_already),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.past_dose_taken_on),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (scheduledDate.isBefore(today)) {
                        TextButton(
                            onClick = ::chooseToday,
                            modifier = Modifier.testTag(TestTags.PAST_DOSE_TODAY),
                        ) {
                            Text(stringResource(R.string.past_dose_today))
                        }
                    }
                    TextButton(
                        onClick = { showTakenDatePicker = true },
                        modifier = Modifier.testTag(TestTags.PAST_DOSE_TAKEN_DATE),
                    ) {
                        Text(formatDate(takenDate))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.past_dose_time),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { showTimePicker = true },
                        enabled = dosesOnDate > 0,
                        modifier = Modifier.testTag(TestTags.PAST_DOSE_TIME),
                    ) {
                        Text(
                            text = selectedTime.format(
                                DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
                                    .withLocale(locale),
                            ),
                        )
                    }
                }

                if (late) {
                    Text(
                        text = stringResource(
                            R.string.past_dose_late_hint,
                            formatDate(scheduledDate),
                            formatDate(takenDate),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag(TestTags.PAST_DOSE_LATE_HINT),
                    )
                }

                if (future) {
                    Text(
                        text = stringResource(R.string.past_dose_future),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(scheduledDate, selectedSlot, takenInstant) },
                enabled = canSave,
                modifier = Modifier.testTag(TestTags.PAST_DOSE_SAVE),
            ) {
                Text(stringResource(R.string.past_dose_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )

    if (showScheduledDatePicker) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = scheduledDate.utcStartMillis(),
            selectableDates = PastDateSelectable(today),
        )
        DatePickerDialog(
            onDismissRequest = { showScheduledDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { chooseScheduledDate(it.utcDate()) }
                    },
                    enabled = dateState.selectedDateMillis != null,
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showScheduledDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = dateState, showModeToggle = false)
        }
    }

    if (showTakenDatePicker) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = takenDate.utcStartMillis(),
            selectableDates = TakenDateSelectable(scheduledDate, today),
        )
        DatePickerDialog(
            onDismissRequest = { showTakenDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { chooseTakenDate(it.utcDate()) }
                    },
                    enabled = dateState.selectedDateMillis != null,
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTakenDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = dateState, showModeToggle = false)
        }
    }

    if (showTimePicker) {
        val context = LocalContext.current
        val timeState = rememberTimePickerState(
            initialHour = selectedTime.hour,
            initialMinute = selectedTime.minute,
            is24Hour = DateFormat.is24HourFormat(context),
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.past_dose_time)) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        selectedTime = LocalTime.of(timeState.hour, timeState.minute)
                        showTimePicker = false
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

private class PastDateSelectable(private val today: LocalDate) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val date = utcTimeMillis.utcDate()
        return !date.isAfter(today) && !date.isBefore(today.minusYears(10))
    }

    override fun isSelectableYear(year: Int): Boolean =
        year in (today.year - 10)..today.year
}

private class TakenDateSelectable(
    private val start: LocalDate,
    private val end: LocalDate,
) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val date = utcTimeMillis.utcDate()
        return !date.isBefore(start) && !date.isAfter(end)
    }

    override fun isSelectableYear(year: Int): Boolean =
        year in start.year..end.year
}

private fun LocalDate.utcStartMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.utcDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
