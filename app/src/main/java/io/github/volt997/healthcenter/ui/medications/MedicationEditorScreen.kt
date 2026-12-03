package io.github.volt997.healthcenter.ui.medications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import io.github.volt997.healthcenter.domain.MAX_MEDICATION_DOSAGE_LENGTH
import io.github.volt997.healthcenter.domain.MAX_MEDICATION_NAME_LENGTH
import io.github.volt997.healthcenter.domain.MAX_MEDICATION_NOTES_LENGTH
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationField
import io.github.volt997.healthcenter.domain.MedicationProblem
import io.github.volt997.healthcenter.domain.MedicationSchedule
import io.github.volt997.healthcenter.domain.MedicationValidation
import io.github.volt997.healthcenter.domain.validateMedication
import io.github.volt997.healthcenter.ui.components.AppCard
import io.github.volt997.healthcenter.ui.components.AppFilterChip
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.components.TopBarTitle
import io.github.volt997.healthcenter.ui.editor.SaveBar
import io.github.volt997.healthcenter.ui.format.currentLocale
import java.time.Instant

/**
 * One form for a new medication and for editing an existing one.
 *
 * The schedule is a number and a period. Weekly and monthly schedules also assign the days; the
 * app spreads them evenly first and the user can change any of them. A medication that already
 * has recorded doses can only be archived, never deleted.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MedicationEditorScreen(
    initial: Medication?,
    isSaving: Boolean,
    saveError: String?,
    doseCount: Int,
    onBack: () -> Unit,
    onSave: (Medication) -> Unit,
    onArchive: (Medication) -> Unit,
    onDelete: (Medication) -> Unit,
    modifier: Modifier = Modifier,
) {
    val initialId = initial?.id
    val focusManager = LocalFocusManager.current
    val locale = currentLocale()
    var name by rememberSaveable(initialId) { mutableStateOf(initial?.name.orEmpty()) }
    var dosage by rememberSaveable(initialId) { mutableStateOf(initial?.dosage.orEmpty()) }
    var notes by rememberSaveable(initialId) { mutableStateOf(initial?.notes.orEmpty()) }
    var times by rememberSaveable(initialId) {
        mutableStateOf((initial?.times ?: 1).toString())
    }
    var periodName by rememberSaveable(initialId) {
        mutableStateOf((initial?.period ?: FrequencyPeriod.DAILY).name)
    }
    var daysCsv by rememberSaveable(initialId) {
        mutableStateOf(initial?.days?.joinToString(",").orEmpty())
    }
    var createdAtMillis by rememberSaveable(initialId) {
        mutableLongStateOf(initial?.createdAt?.toEpochMilli() ?: System.currentTimeMillis())
    }
    var attempted by rememberSaveable(initialId) { mutableStateOf(false) }
    var dirty by rememberSaveable(initialId) { mutableStateOf(false) }
    var confirmingAction by remember { mutableStateOf(false) }
    var confirmingDiscard by remember { mutableStateOf(false) }

    val period = FrequencyPeriod.entries.firstOrNull { it.name == periodName }
        ?: FrequencyPeriod.DAILY
    val days = parseDays(daysCsv)
    val createdAt = Instant.ofEpochMilli(createdAtMillis)
    val validation = validateMedication(
        id = initial?.id ?: 0L,
        name = name,
        dosage = dosage,
        times = times,
        period = period,
        days = days,
        notes = notes,
        createdAt = createdAt,
    )
    val shownValidation = if (attempted) validation else null

    fun applySchedule(nextTimes: String, nextPeriod: FrequencyPeriod, currentDays: List<Int>) {
        val count = nextTimes.trim().toIntOrNull()
        daysCsv = if (count == null || nextPeriod == FrequencyPeriod.DAILY) {
            ""
        } else {
            MedicationSchedule.normalizeDays(nextPeriod, count, currentDays).joinToString(",")
        }
    }

    fun toggleDay(day: Int) {
        if (period == FrequencyPeriod.DAILY) return
        val selected = parseDays(daysCsv).toMutableList()
        if (day in selected) {
            if (selected.size <= 1) return
            selected.remove(day)
        } else {
            selected.add(day)
        }
        val sorted = selected.distinct().sorted()
        daysCsv = sorted.joinToString(",")
        times = sorted.size.toString()
        attempted = false
        dirty = true
    }

    fun closeEditor() {
        focusManager.clearFocus()
        onBack()
    }

    fun requestClose() {
        if (dirty) {
            confirmingDiscard = true
        } else {
            closeEditor()
        }
    }

    BackHandler(enabled = !isSaving, onBack = ::requestClose)

    if (confirmingDiscard) {
        AlertDialog(
            onDismissRequest = { confirmingDiscard = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.medication_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDiscard = false
                        closeEditor()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.editor_discard_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDiscard = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (confirmingAction && initial != null) {
        val archiving = doseCount > 0
        AlertDialog(
            onDismissRequest = { confirmingAction = false },
            title = {
                Text(
                    stringResource(
                        if (archiving) {
                            R.string.medication_archive_title
                        } else {
                            R.string.medication_delete_title
                        },
                    ),
                )
            },
            text = {
                Column {
                    Text(
                        if (archiving) {
                            pluralStringResource(
                                R.plurals.medication_archive_body,
                                doseCount,
                                doseCount,
                            )
                        } else {
                            stringResource(R.string.medication_delete_body)
                        },
                    )
                    if (dirty) {
                        Text(
                            text = stringResource(R.string.medication_unsaved_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingAction = false
                        if (archiving) onArchive(initial) else onDelete(initial)
                    },
                ) {
                    Text(
                        text = stringResource(
                            if (archiving) R.string.action_archive else R.string.action_delete,
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingAction = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    TopBarTitle(
                        text = stringResource(
                            if (initial == null) {
                                R.string.medication_new_title
                            } else {
                                R.string.medication_edit_title
                            },
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = ::requestClose, enabled = !isSaving) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back),
                        )
                    }
                },
                actions = {
                    if (initial != null) {
                        val archiving = doseCount > 0
                        IconButton(
                            onClick = { confirmingAction = true },
                            enabled = !isSaving,
                            modifier = Modifier.testTag(TestTags.MEDS_EDITOR_DELETE),
                        ) {
                            Icon(
                                imageVector = if (archiving) {
                                    Icons.Filled.Archive
                                } else {
                                    Icons.Filled.Delete
                                },
                                contentDescription = stringResource(
                                    if (archiving) {
                                        R.string.medication_archive_description
                                    } else {
                                        R.string.medication_delete_description
                                    },
                                ),
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            SaveBar(
                isSaving = isSaving,
                saveError = saveError,
                label = stringResource(
                    if (initial == null) {
                        R.string.medication_save_new
                    } else {
                        R.string.medication_save_edit
                    },
                ),
                onSave = {
                    attempted = true
                    validation.medication?.let { medication ->
                        focusManager.clearFocus()
                        onSave(medication)
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag(TestTags.MEDS_EDITOR_LIST),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "fields") {
                AppCard {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { value ->
                            if (value.length <= MAX_MEDICATION_NAME_LENGTH) {
                                name = value
                                attempted = false
                                dirty = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(TestTags.MEDS_EDITOR_NAME),
                        label = { Text(stringResource(R.string.medication_name)) },
                        singleLine = true,
                        isError = shownValidation?.problems?.get(MedicationField.NAME) != null,
                        supportingText = problemText(
                            shownValidation,
                            MedicationField.NAME,
                            period,
                            times,
                        )?.let { message -> { Text(message) } },
                        enabled = !isSaving,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = dosage,
                        onValueChange = { value ->
                            if (value.length <= MAX_MEDICATION_DOSAGE_LENGTH) {
                                dosage = value
                                attempted = false
                                dirty = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(TestTags.MEDS_EDITOR_DOSAGE),
                        label = { Text(stringResource(R.string.medication_dosage)) },
                        singleLine = true,
                        isError = shownValidation?.problems?.get(MedicationField.DOSAGE) != null,
                        supportingText = problemText(
                            shownValidation,
                            MedicationField.DOSAGE,
                            period,
                            times,
                        )?.let { message -> { Text(message) } },
                        enabled = !isSaving,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.medication_frequency),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = times,
                            onValueChange = { value ->
                                if (value.length <= 3 && value.all { it.isDigit() }) {
                                    times = value
                                    applySchedule(value, period, days)
                                    attempted = false
                                    dirty = true
                                }
                            },
                            modifier = Modifier
                                .width(96.dp)
                                .testTag(TestTags.MEDS_EDITOR_TIMES),
                            label = { Text(stringResource(R.string.medication_times)) },
                            singleLine = true,
                            isError = shownValidation?.problems?.get(MedicationField.TIMES) != null,
                            enabled = !isSaving,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next,
                            ),
                        )
                        FrequencyPeriod.entries.forEach { option ->
                            AppFilterChip(
                                selected = period == option,
                                onClick = {
                                    periodName = option.name
                                    applySchedule(times, option, days)
                                    attempted = false
                                    dirty = true
                                },
                                label = stringResource(
                                    when (option) {
                                        FrequencyPeriod.DAILY -> R.string.medication_period_daily
                                        FrequencyPeriod.WEEKLY -> R.string.medication_period_weekly
                                        FrequencyPeriod.MONTHLY -> R.string.medication_period_monthly
                                    },
                                ),
                                testTag = TestTags.MEDS_EDITOR_PERIOD_PREFIX + option.name,
                                enabled = !isSaving,
                            )
                        }
                    }
                    problemText(shownValidation, MedicationField.TIMES, period, times)?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    if (period != FrequencyPeriod.DAILY) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(
                                if (period == FrequencyPeriod.WEEKLY) {
                                    R.string.medication_days_weekly
                                } else {
                                    R.string.medication_days_monthly
                                },
                            ),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val options = if (period == FrequencyPeriod.WEEKLY) {
                                (1..7).toList()
                            } else {
                                (1..28).toList()
                            }
                            options.forEach { day ->
                                AppFilterChip(
                                    selected = day in days,
                                    onClick = { toggleDay(day) },
                                    label = dayLabel(day, period, locale),
                                    testTag = TestTags.MEDS_EDITOR_DAY_PREFIX + day,
                                    enabled = !isSaving,
                                )
                            }
                        }
                        problemText(shownValidation, MedicationField.DAYS, period, times)?.let { message ->
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { value ->
                            if (value.length <= MAX_MEDICATION_NOTES_LENGTH) {
                                notes = value
                                attempted = false
                                dirty = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(TestTags.MEDS_EDITOR_NOTES),
                        label = { Text(stringResource(R.string.medication_notes)) },
                        isError = shownValidation?.problems?.get(MedicationField.NOTES) != null,
                        supportingText = {
                            Text(
                                problemText(shownValidation, MedicationField.NOTES, period, times)
                                    ?: pluralStringResource(
                                        R.plurals.editor_note_hint,
                                        MAX_MEDICATION_NOTES_LENGTH,
                                        notes.length,
                                        MAX_MEDICATION_NOTES_LENGTH,
                                    ),
                            )
                        },
                        enabled = !isSaving,
                        minLines = 2,
                        maxLines = 4,
                    )
                }
            }

            if (attempted && validation.problems.isNotEmpty()) {
                item(key = "errors") {
                    Text(
                        text = stringResource(R.string.editor_check_fields),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun problemText(
    validation: MedicationValidation?,
    field: MedicationField,
    period: FrequencyPeriod,
    requestedTimes: String,
): String? {
    val problem = validation?.problems?.get(field) ?: return null
    return when (field) {
        MedicationField.NAME -> when (problem) {
            MedicationProblem.REQUIRED -> stringResource(R.string.medication_error_name_required)
            MedicationProblem.TOO_LONG -> stringResource(R.string.medication_error_name_too_long)
            else -> null
        }

        MedicationField.DOSAGE -> when (problem) {
            MedicationProblem.TOO_LONG ->
                stringResource(R.string.medication_error_dosage_too_long)

            else -> null
        }

        MedicationField.TIMES -> when (problem) {
            MedicationProblem.REQUIRED ->
                stringResource(R.string.medication_error_times_required)

            MedicationProblem.NOT_A_NUMBER ->
                stringResource(R.string.medication_error_times_number)

            MedicationProblem.OUT_OF_RANGE -> stringResource(
                R.string.medication_error_times_range,
                MedicationSchedule.maxTimes(period),
            )

            else -> null
        }

        MedicationField.DAYS -> when (problem) {
            MedicationProblem.DAY_COUNT -> {
                val count = requestedTimes.trim().toIntOrNull() ?: 1
                pluralStringResource(R.plurals.medication_error_days, count, count)
            }

            else -> null
        }

        MedicationField.REMINDERS -> when (problem) {
            MedicationProblem.REMINDER_COUNT ->
                stringResource(R.string.medication_error_reminder_count)

            MedicationProblem.REMINDER_DUPLICATE ->
                stringResource(R.string.medication_error_reminder_duplicate)

            else -> null
        }

        MedicationField.NOTES -> when (problem) {
            MedicationProblem.TOO_LONG -> stringResource(R.string.error_note_too_long)
            else -> null
        }
    }
}

private fun parseDays(csv: String): List<Int> =
    csv.split(',').mapNotNull { it.trim().toIntOrNull() }.distinct().sorted()
