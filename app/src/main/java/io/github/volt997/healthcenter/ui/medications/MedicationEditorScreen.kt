package io.github.volt997.healthcenter.ui.medications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import io.github.volt997.healthcenter.domain.MAX_MEDICATION_DOSAGE_LENGTH
import io.github.volt997.healthcenter.domain.MAX_MEDICATION_FREQUENCY_LENGTH
import io.github.volt997.healthcenter.domain.MAX_MEDICATION_NAME_LENGTH
import io.github.volt997.healthcenter.domain.MAX_MEDICATION_NOTES_LENGTH
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationField
import io.github.volt997.healthcenter.domain.MedicationProblem
import io.github.volt997.healthcenter.domain.MedicationValidation
import io.github.volt997.healthcenter.domain.validateMedication
import io.github.volt997.healthcenter.ui.components.AppCard
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.components.TopBarTitle
import io.github.volt997.healthcenter.ui.editor.SaveBar
import java.time.Instant

/**
 * One form for a new medication and for editing an existing one.
 *
 * The name and frequency are required; dose and notes are optional. Deleting a medication also
 * deletes its daily intake marks, so the delete dialog says so explicitly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicationEditorScreen(
    initial: Medication?,
    isSaving: Boolean,
    saveError: String?,
    onBack: () -> Unit,
    onSave: (Medication) -> Unit,
    onDelete: (Medication) -> Unit,
    modifier: Modifier = Modifier,
) {
    val initialId = initial?.id
    val focusManager = LocalFocusManager.current
    var name by rememberSaveable(initialId) { mutableStateOf(initial?.name.orEmpty()) }
    var dosage by rememberSaveable(initialId) { mutableStateOf(initial?.dosage.orEmpty()) }
    var frequency by rememberSaveable(initialId) {
        mutableStateOf(initial?.frequency.orEmpty())
    }
    var notes by rememberSaveable(initialId) { mutableStateOf(initial?.notes.orEmpty()) }
    var createdAtMillis by rememberSaveable(initialId) {
        mutableLongStateOf(initial?.createdAt?.toEpochMilli() ?: System.currentTimeMillis())
    }
    var attempted by rememberSaveable(initialId) { mutableStateOf(false) }
    var dirty by rememberSaveable(initialId) { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var confirmingDiscard by remember { mutableStateOf(false) }

    val createdAt = Instant.ofEpochMilli(createdAtMillis)
    val validation = validateMedication(
        id = initial?.id ?: 0L,
        name = name,
        dosage = dosage,
        frequency = frequency,
        notes = notes,
        createdAt = createdAt,
    )
    val shownValidation = if (attempted) validation else null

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
            title = { Text(stringResource(R.string.medication_discard_title)) },
            text = { Text(stringResource(R.string.medication_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDiscard = false
                        closeEditor()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.medication_discard_confirm),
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

    if (confirmingDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.medication_delete_title)) },
            text = { Text(stringResource(R.string.medication_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDelete = false
                        onDelete(initial)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) {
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
                        IconButton(
                            onClick = { confirmingDelete = true },
                            enabled = !isSaving,
                            modifier = Modifier.testTag(TestTags.MEDS_EDITOR_DELETE),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(
                                    R.string.medication_delete_description,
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
                    val nameError = problemText(shownValidation, MedicationField.NAME)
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
                        isError = nameError != null,
                        supportingText = nameError?.let { error -> { Text(error) } },
                        enabled = !isSaving,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )

                    Spacer(Modifier.height(10.dp))
                    val dosageError = problemText(shownValidation, MedicationField.DOSAGE)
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
                        isError = dosageError != null,
                        supportingText = dosageError?.let { error -> { Text(error) } },
                        enabled = !isSaving,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )

                    Spacer(Modifier.height(10.dp))
                    val frequencyError = problemText(shownValidation, MedicationField.FREQUENCY)
                    OutlinedTextField(
                        value = frequency,
                        onValueChange = { value ->
                            if (value.length <= MAX_MEDICATION_FREQUENCY_LENGTH) {
                                frequency = value
                                attempted = false
                                dirty = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(TestTags.MEDS_EDITOR_FREQUENCY),
                        label = { Text(stringResource(R.string.medication_frequency)) },
                        singleLine = true,
                        isError = frequencyError != null,
                        supportingText = {
                            Text(
                                frequencyError
                                    ?: stringResource(R.string.medication_frequency_hint),
                            )
                        },
                        enabled = !isSaving,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                        ),
                    )

                    Spacer(Modifier.height(10.dp))
                    val notesError = problemText(shownValidation, MedicationField.NOTES)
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
                        isError = notesError != null,
                        supportingText = {
                            Text(
                                notesError ?: pluralStringResource(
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
): String? {
    val problem = validation?.problems?.get(field) ?: return null
    return when (field) {
        MedicationField.NAME -> when (problem) {
            MedicationProblem.REQUIRED -> stringResource(R.string.medication_error_name_required)
            MedicationProblem.TOO_LONG -> stringResource(R.string.medication_error_name_too_long)
        }

        MedicationField.DOSAGE -> when (problem) {
            MedicationProblem.REQUIRED -> null
            MedicationProblem.TOO_LONG -> stringResource(R.string.medication_error_dosage_too_long)
        }

        MedicationField.FREQUENCY -> when (problem) {
            MedicationProblem.REQUIRED ->
                stringResource(R.string.medication_error_frequency_required)
            MedicationProblem.TOO_LONG ->
                stringResource(R.string.medication_error_frequency_too_long)
        }

        MedicationField.NOTES -> when (problem) {
            MedicationProblem.REQUIRED -> null
            MedicationProblem.TOO_LONG -> stringResource(R.string.error_note_too_long)
        }
    }
}
