package io.github.volt997.healthcenter.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.ui.format.accent
import io.github.volt997.healthcenter.ui.format.headline
import io.github.volt997.healthcenter.ui.format.icon
import io.github.volt997.healthcenter.ui.format.label
import io.github.volt997.healthcenter.ui.format.sentenceLabel
import io.github.volt997.healthcenter.ui.format.supportingLine

/**
 * One reading as a row, shared by Today, History and Trends.
 *
 * The note is shown here rather than only inside the edit form: a note the user cannot see
 * without opening the editor is a note they will forget they wrote.
 */
@Composable
fun ReadingRow(
    reading: HealthReading,
    units: HealthUnits,
    onClick: (HealthReading) -> Unit,
    modifier: Modifier = Modifier,
    showMetricName: Boolean = true,
    testTag: String? = null,
) {
    val prefix = if (showMetricName) "${reading.metric.label()} · " else ""
    AppRow(
        headline = reading.headline(units),
        supporting = prefix + reading.supportingLine(),
        note = reading.note,
        modifier = modifier,
        leading = {
            IconTile(
                icon = reading.metric.icon,
                accent = reading.metric.accent,
                size = 40.dp,
            )
        },
        trailing = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        onClick = { onClick(reading) },
        onClickLabel = stringResource(R.string.today_edit_reading, reading.metric.sentenceLabel()),
        testTag = testTag,
    )
}
