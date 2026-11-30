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
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime


@Composable
internal fun WhenCard(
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
internal fun SaveBar(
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

internal fun editableGlucose(mgDl: Double, units: HealthUnits): String =
    when (units.glucose) {
        GlucoseUnit.MG_DL -> HealthFormat.editableNumber(mgDl)
        GlucoseUnit.MMOL_L ->
            HealthFormat.editableNumber(UnitConversion.glucoseFromMgDl(mgDl, units.glucose))
    }

internal fun editableWeight(kg: Double, units: HealthUnits): String =
    when (units.weight) {
        WeightUnit.KG -> HealthFormat.editableNumber(kg)
        WeightUnit.LB -> HealthFormat.editableNumber(UnitConversion.weightFromKg(kg, units.weight))
    }

internal fun showDateTimePicker(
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
    datePicker.datePicker.minDate = MIN_RECORDED_AT_MILLIS
    datePicker.show()
}

private val MIN_RECORDED_AT_MILLIS: Long = LocalDate.of(1900, 1, 1)
    .atStartOfDay(ZoneId.systemDefault())
    .toInstant()
    .toEpochMilli()
