package io.github.volt997.healthcenter.ui.editor

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.GlucoseUnit
import io.github.volt997.healthcenter.domain.HealthFormat
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.MealContext
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.domain.ReadingField
import io.github.volt997.healthcenter.domain.ReadingInput
import io.github.volt997.healthcenter.domain.ReadingProblem
import io.github.volt997.healthcenter.domain.ReadingValidation
import io.github.volt997.healthcenter.domain.UnitConversion
import io.github.volt997.healthcenter.domain.WeightUnit
import io.github.volt997.healthcenter.ui.components.AppCard
import io.github.volt997.healthcenter.ui.components.AppFilterChip
import io.github.volt997.healthcenter.ui.components.IconTile
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.components.TopBarTitle
import io.github.volt997.healthcenter.ui.format.accent
import io.github.volt997.healthcenter.ui.format.currentLocale
import io.github.volt997.healthcenter.ui.format.fullTimestamp
import io.github.volt997.healthcenter.ui.format.icon
import io.github.volt997.healthcenter.ui.format.label
import io.github.volt997.healthcenter.ui.format.sentenceLabel
import io.github.volt997.healthcenter.ui.theme.color
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime


/**
 * One form for both logging and correcting a reading.
 *
 * New and edit share every rule, so sharing the screen is what guarantees they cannot drift:
 * only the title, the metric selector (locked once the record exists), and the delete action
 * differ. The form never trusts its own text; [ReadingInput.validate] is the one gate before
 * the repository sees a reading.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReadingEditorScreen(
    initial: HealthReading?,
    initialMetric: MetricType,
    units: HealthUnits,
    isSaving: Boolean,
    saveError: String?,
    onBack: () -> Unit,
    onSave: (HealthReading) -> Unit,
    onDelete: (HealthReading) -> Unit,
    modifier: Modifier = Modifier,
) {
    val initialId = initial?.id
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var metricName by rememberSaveable(initialId) {
        mutableStateOf((initial?.metric ?: initialMetric).name)
    }
    val metric = MetricType.valueOf(metricName)

    var systolic by rememberSaveable(initialId) {
        mutableStateOf(initial?.systolic?.toString().orEmpty())
    }
    var diastolic by rememberSaveable(initialId) {
        mutableStateOf(initial?.diastolic?.toString().orEmpty())
    }
    var pulse by rememberSaveable(initialId) {
        mutableStateOf(initial?.pulse?.toString().orEmpty())
    }
    var glucose by rememberSaveable(initialId) {
        mutableStateOf(initial?.glucoseMgDl?.let { editableGlucose(it, units) }.orEmpty())
    }
    var weight by rememberSaveable(initialId) {
        mutableStateOf(initial?.weightKg?.let { editableWeight(it, units) }.orEmpty())
    }
    var bodyFat by rememberSaveable(initialId) {
        mutableStateOf(
            initial?.bodyFatPercent?.let { HealthFormat.editableNumber(it) }.orEmpty(),
        )
    }
    var mealContextName by rememberSaveable(initialId) {
        mutableStateOf(initial?.mealContext?.name)
    }
    var recordedAtMillis by rememberSaveable(initialId) {
        mutableLongStateOf(initial?.recordedAt?.toEpochMilli() ?: System.currentTimeMillis())
    }
    var note by rememberSaveable(initialId) {
        mutableStateOf(initial?.note.orEmpty())
    }
    var attempted by rememberSaveable(initialId) { mutableStateOf(false) }
    var dirty by rememberSaveable(initialId) { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var confirmingDiscard by remember { mutableStateOf(false) }

    val recordedAt = Instant.ofEpochMilli(recordedAtMillis)
    val now = Instant.now()
    val input = ReadingInput(
        id = initial?.id ?: 0L,
        metric = metric,
        recordedAt = recordedAt,
        systolic = systolic,
        diastolic = diastolic,
        pulse = pulse,
        glucose = glucose,
        mealContext = mealContextName?.let(MealContext::valueOf),
        weight = weight,
        bodyFat = bodyFat,
        note = note,
    )
    val validation = input.validate(units, now)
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
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.editor_discard_body)) },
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

    if (confirmingDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.editor_delete_title)) },
            text = { Text(stringResource(R.string.editor_delete_body)) },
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
                            if (initial == null) R.string.editor_new_title else R.string.editor_edit_title,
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
                            modifier = Modifier.testTag(TestTags.EDITOR_DELETE),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.editor_delete_description),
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
                    if (initial == null) R.string.editor_save_new else R.string.editor_save_edit,
                ),
                onSave = {
                    attempted = true
                    validation.reading?.let { reading ->
                        focusManager.clearFocus()
                        onSave(reading)
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag(TestTags.EDITOR_LIST),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "metric") {
                if (initial == null) {
                    MetricSelector(
                        selected = metric,
                        onSelect = {
                            metricName = it.name
                            attempted = false
                            dirty = true
                        },
                    )
                } else {
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(icon = metric.icon, accent = metric.accent)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = metric.label(),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = stringResource(R.string.editor_edit_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "fields") {
                AppCard {
                    ReadingFields(
                        metric = metric,
                        units = units,
                        systolic = systolic,
                        onSystolicChange = { systolic = it; attempted = false; dirty = true },
                        diastolic = diastolic,
                        onDiastolicChange = { diastolic = it; attempted = false; dirty = true },
                        pulse = pulse,
                        onPulseChange = { pulse = it; attempted = false; dirty = true },
                        glucose = glucose,
                        onGlucoseChange = { glucose = it; attempted = false; dirty = true },
                        weight = weight,
                        onWeightChange = { weight = it; attempted = false; dirty = true },
                        bodyFat = bodyFat,
                        onBodyFatChange = { bodyFat = it; attempted = false; dirty = true },
                        mealContext = mealContextName,
                        onMealContextChange = { mealContextName = it; dirty = true },
                        validation = shownValidation,
                    )
                }
            }

            item(key = "when") {
                val timeProblem = shownValidation?.problemFor(ReadingField.RECORDED_AT)
                WhenCard(
                    recordedAt = recordedAt,
                    error = timeProblem?.let { problemText(it, ReadingField.RECORDED_AT, units) },
                    enabled = !isSaving,
                    onChange = {
                        showDateTimePicker(context, recordedAt, zone = ZoneId.systemDefault()) {
                            recordedAtMillis = it.toEpochMilli()
                            attempted = false
                            dirty = true
                        }
                    },
                )
            }

            item(key = "note") {
                val noteProblem = shownValidation?.problemFor(ReadingField.NOTE)
                OutlinedTextField(
                    value = note,
                    onValueChange = { value ->
                        if (value.length <= ReadingInput.MAX_NOTE_LENGTH) {
                            note = value
                            dirty = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.EDITOR_FIELD_NOTE),
                    label = { Text(stringResource(R.string.editor_note)) },
                    isError = noteProblem != null,
                    supportingText = {
                        Text(
                            if (noteProblem != null) {
                                stringResource(R.string.error_note_too_long)
                            } else {
                                pluralStringResource(
                                    R.plurals.editor_note_hint,
                                    ReadingInput.MAX_NOTE_LENGTH,
                                    note.length,
                                    ReadingInput.MAX_NOTE_LENGTH,
                                )
                            },
                        )
                    },
                    enabled = !isSaving,
                    minLines = 2,
                    maxLines = 4,
                )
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
