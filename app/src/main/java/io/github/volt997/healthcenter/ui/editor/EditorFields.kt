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


@Composable
internal fun MetricSelector(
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
internal fun ReadingFields(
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
private fun errorFor(
    validation: ReadingValidation?,
    field: ReadingField,
    units: HealthUnits,
): String? = validation
    ?.problemFor(field)
    ?.let { problemText(it, field, units) }

@Composable
internal fun problemText(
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

private const val SELECTED_METRIC_WASH = 0.20f
