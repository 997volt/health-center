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

private enum class EditorFieldTag {
    SYSTOLIC,
    DIASTOLIC,
    PULSE,
    GLUCOSE,
    WEIGHT,
    BODY_FAT,
    NOTE,
}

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

@Composable
private fun MetricSelector(
    selected: MetricType,
    onSelect: (MetricType) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.editor_what_logging).uppercase(currentLocale()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 2.dp),
        )
        MetricSelectorRow(
            metric = MetricType.BLOOD_PRESSURE,
            other = MetricType.BLOOD_GLUCOSE,
            selected = selected,
            onSelect = onSelect,
        )
        MetricSelectorRow(
            metric = MetricType.WEIGHT,
            other = MetricType.BODY_FAT,
            selected = selected,
            onSelect = onSelect,
        )
    }
}

@Composable
private fun MetricSelectorRow(
    metric: MetricType,
    other: MetricType,
    selected: MetricType,
    onSelect: (MetricType) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MetricChoice(metric, selected == metric, { onSelect(metric) }, Modifier.weight(1f))
        MetricChoice(other, selected == other, { onSelect(other) }, Modifier.weight(1f))
    }
}

@Composable
private fun MetricChoice(
    metric: MetricType,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val accent = metric.accent
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClickLabel = stringResource(R.string.editor_choose_metric, metric.sentenceLabel()), onClick = onSelect)
            .testTag(TestTags.EDITOR_METRIC_PREFIX + metric.name),
        shape = shape,
        color = if (selected) {
            accent.color.copy(alpha = SELECTED_METRIC_WASH)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent.color else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(icon = metric.icon, accent = accent, size = 30.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = metric.label(),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ReadingFields(
    metric: MetricType,
    units: HealthUnits,
    systolic: String,
    onSystolicChange: (String) -> Unit,
    diastolic: String,
    onDiastolicChange: (String) -> Unit,
    pulse: String,
    onPulseChange: (String) -> Unit,
    glucose: String,
    onGlucoseChange: (String) -> Unit,
    weight: String,
    onWeightChange: (String) -> Unit,
    bodyFat: String,
    onBodyFatChange: (String) -> Unit,
    mealContext: String?,
    onMealContextChange: (String?) -> Unit,
    validation: ReadingValidation?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = metric.label(),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = when (metric) {
                    MetricType.BLOOD_PRESSURE -> stringResource(R.string.unit_bp_pair)
                    MetricType.BLOOD_GLUCOSE -> units.glucose.label
                    MetricType.WEIGHT -> units.weight.label
                    MetricType.BODY_FAT -> stringResource(R.string.unit_percent)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when (metric) {
            MetricType.BLOOD_PRESSURE -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricField(
                        label = stringResource(R.string.editor_systolic),
                        value = systolic,
                        onValueChange = onSystolicChange,
                        unit = stringResource(R.string.unit_mmhg),
                        error = errorFor(validation, ReadingField.SYSTOLIC, units),
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                        testTag = TestTags.EDITOR_FIELD_SYSTOLIC,
                        modifier = Modifier.weight(1f),
                    )
                    MetricField(
                        label = stringResource(R.string.editor_diastolic),
                        value = diastolic,
                        onValueChange = onDiastolicChange,
                        unit = stringResource(R.string.unit_mmhg),
                        error = errorFor(validation, ReadingField.DIASTOLIC, units),
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                        testTag = TestTags.EDITOR_FIELD_DIASTOLIC,
                        modifier = Modifier.weight(1f),
                    )
                }
                MetricField(
                    label = stringResource(R.string.editor_pulse),
                    value = pulse,
                    onValueChange = onPulseChange,
                    unit = stringResource(R.string.unit_bpm),
                    error = errorFor(validation, ReadingField.PULSE, units),
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                    testTag = TestTags.EDITOR_FIELD_PULSE,
                )
            }

            MetricType.BLOOD_GLUCOSE -> {
                MetricField(
                    label = stringResource(R.string.metric_blood_glucose),
                    value = glucose,
                    onValueChange = onGlucoseChange,
                    unit = units.glucose.label,
                    error = errorFor(validation, ReadingField.GLUCOSE, units),
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                    testTag = TestTags.EDITOR_FIELD_GLUCOSE,
                )
                Text(
                    text = stringResource(R.string.editor_meal_context),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    MealContext.entries.forEach { context ->
                        AppFilterChip(
                            selected = mealContext == context.name,
                            onClick = {
                                onMealContextChange(
                                    if (mealContext == context.name) null else context.name,
                                )
                            },
                            label = context.label(),
                        )
                    }
                }
            }

            MetricType.WEIGHT -> {
                MetricField(
                    label = stringResource(R.string.metric_weight),
                    value = weight,
                    onValueChange = onWeightChange,
                    unit = units.weight.label,
                    error = errorFor(validation, ReadingField.WEIGHT, units),
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                    testTag = TestTags.EDITOR_FIELD_WEIGHT,
                )
            }

            MetricType.BODY_FAT -> {
                MetricField(
                    label = stringResource(R.string.metric_body_fat),
                    value = bodyFat,
                    onValueChange = onBodyFatChange,
                    unit = stringResource(R.string.unit_percent),
                    error = errorFor(validation, ReadingField.BODY_FAT, units),
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                    testTag = TestTags.EDITOR_FIELD_BODY_FAT,
                )
            }
        }
    }
}

@Composable
private fun MetricField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    error: String?,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        label = { Text(label) },
        suffix = {
            Text(
                text = unit,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        supportingText = error?.let { message -> { Text(message) } },
        isError = error != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onDone = { focusManager.clearFocus() },
        ),
    )
}

@Composable
private fun WhenCard(
    recordedAt: Instant,
    error: String?,
    enabled: Boolean,
    onChange: () -> Unit,
) {
    AppCard(
        modifier = Modifier.testTag(TestTags.EDITOR_WHEN),
        onClick = if (enabled) onChange else null,
        onClickLabel = stringResource(R.string.editor_change_time),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.editor_when).uppercase(currentLocale()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = fullTimestamp(recordedAt),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 3.dp),
                )
                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.EditCalendar,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SaveBar(
    isSaving: Boolean,
    saveError: String?,
    label: String,
    onSave: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            saveError?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            Button(
                onClick = onSave,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag(TestTags.EDITOR_SAVE),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.editor_saving))
                } else {
                    Text(label)
                }
            }
        }
    }
}

@Composable
private fun errorFor(
    validation: ReadingValidation?,
    field: ReadingField,
    units: HealthUnits,
): String? = validation
    ?.problemFor(field)
    ?.let { problemText(it, field, units) }

@Composable
private fun problemText(
    problem: ReadingProblem,
    field: ReadingField,
    units: HealthUnits,
): String = when (problem) {
    ReadingProblem.MISSING -> stringResource(R.string.error_required)
    ReadingProblem.INVALID_NUMBER -> stringResource(R.string.error_invalid_number)
    ReadingProblem.SYSTOLIC_NOT_ABOVE_DIASTOLIC ->
        stringResource(R.string.error_systolic_not_above_diastolic)
    ReadingProblem.TIME_IN_FUTURE -> stringResource(R.string.error_time_in_future)
    ReadingProblem.NOTE_TOO_LONG -> stringResource(R.string.error_note_too_long)
    ReadingProblem.OUT_OF_RANGE -> when (field) {
        ReadingField.SYSTOLIC -> stringResource(R.string.error_systolic_range)
        ReadingField.DIASTOLIC -> stringResource(R.string.error_diastolic_range)
        ReadingField.PULSE -> stringResource(R.string.error_pulse_range)
        ReadingField.GLUCOSE -> when (units.glucose) {
            GlucoseUnit.MG_DL -> stringResource(R.string.error_glucose_range_mgdl)
            GlucoseUnit.MMOL_L -> stringResource(R.string.error_glucose_range_mmol)
        }
        ReadingField.WEIGHT -> when (units.weight) {
            WeightUnit.KG -> stringResource(R.string.error_weight_range_kg)
            WeightUnit.LB -> stringResource(R.string.error_weight_range_lb)
        }
        ReadingField.BODY_FAT -> stringResource(R.string.error_body_fat_range)
        ReadingField.RECORDED_AT -> stringResource(R.string.error_time_in_future)
        ReadingField.NOTE -> stringResource(R.string.error_note_too_long)
    }
}

private fun editableGlucose(mgDl: Double, units: HealthUnits): String =
    when (units.glucose) {
        GlucoseUnit.MG_DL -> HealthFormat.editableNumber(mgDl)
        GlucoseUnit.MMOL_L ->
            HealthFormat.editableNumber(UnitConversion.glucoseFromMgDl(mgDl, units.glucose))
    }

private fun editableWeight(kg: Double, units: HealthUnits): String =
    when (units.weight) {
        WeightUnit.KG -> HealthFormat.editableNumber(kg)
        WeightUnit.LB -> HealthFormat.editableNumber(UnitConversion.weightFromKg(kg, units.weight))
    }

private fun showDateTimePicker(
    context: Context,
    current: Instant,
    zone: ZoneId,
    onPicked: (Instant) -> Unit,
) {
    val zoned = current.atZone(zone)
    val datePicker = DatePickerDialog(
        context,
        { _, year, month, day ->
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    val picked = ZonedDateTime.of(
                        year,
                        month + 1,
                        day,
                        hour,
                        minute,
                        0,
                        0,
                        zone,
                    ).toInstant()
                    onPicked(picked)
                },
                zoned.hour,
                zoned.minute,
                DateFormat.is24HourFormat(context),
            ).show()
        },
        zoned.year,
        zoned.monthValue - 1,
        zoned.dayOfMonth,
    )
    datePicker.datePicker.maxDate = System.currentTimeMillis()
    datePicker.show()
}

private const val SELECTED_METRIC_WASH = 0.20f
