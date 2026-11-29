package io.github.volt997.healthcenter.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.ui.HealthUiState
import io.github.volt997.healthcenter.ui.components.AppFilterChip
import io.github.volt997.healthcenter.ui.components.AppRow
import io.github.volt997.healthcenter.ui.components.CenteredMessage
import io.github.volt997.healthcenter.ui.components.IconTile
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.format.accent
import io.github.volt997.healthcenter.ui.format.currentLocale
import io.github.volt997.healthcenter.ui.format.dayLabel
import io.github.volt997.healthcenter.ui.format.headline
import io.github.volt997.healthcenter.ui.format.icon
import io.github.volt997.healthcenter.ui.format.label
import io.github.volt997.healthcenter.ui.format.supportingLine
import io.github.volt997.healthcenter.ui.theme.EyebrowStyle
import java.time.Instant
import java.time.ZoneId

/**
 * The record: every reading, newest first, grouped by the local day it belongs to.
 *
 * The filter is a single choice rather than a search. Four metrics make a search field more
 * chrome than tool: choosing "Weight" already reduces the list to one series.
 */
@Composable
fun HistoryScreen(
    state: HealthUiState,
    selectedMetric: MetricType?,
    onSelectMetric: (MetricType?) -> Unit,
    onOpenReading: (HealthReading) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.isLoading) {
        CenteredMessage(
            text = stringResource(R.string.loading_readings),
            modifier = modifier,
            showSpinner = true,
        )
        return
    }

    val filtered = remember(state.readings, selectedMetric) {
        if (selectedMetric == null) {
            state.readings
        } else {
            state.readings.filter { it.metric == selectedMetric }
        }
    }
    val groups = remember(filtered) {
        filtered.groupBy { it.recordedAt.atZone(ZoneId.systemDefault()).toLocalDate() }
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "all") {
                AppFilterChip(
                    selected = selectedMetric == null,
                    onClick = { onSelectMetric(null) },
                    label = stringResource(R.string.history_filter_all),
                )
            }
            items(items = MetricType.entries, key = { it.name }) { metric ->
                AppFilterChip(
                    selected = selectedMetric == metric,
                    onClick = { onSelectMetric(metric) },
                    label = metric.label(),
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyHistory(
                hasAnyReadings = state.readings.isNotEmpty(),
                selectedMetric = selectedMetric,
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag(TestTags.HISTORY_LIST),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "summary") {
                    Text(
                        text = pluralStringResource(
                            R.plurals.history_reading_count,
                            filtered.size,
                            filtered.size,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }

                groups.forEach { (day, entries) ->
                    item(key = "day-$day") {
                        DayHeader(
                            instant = entries.first().recordedAt,
                            modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                        )
                    }
                    items(items = entries, key = { it.id }) { reading ->
                        HistoryRow(
                            reading = reading,
                            units = state.units,
                            onOpenReading = onOpenReading,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayHeader(instant: Instant, modifier: Modifier = Modifier) {
    Text(
        text = dayLabel(instant).uppercase(currentLocale()),
        style = EyebrowStyle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun HistoryRow(
    reading: HealthReading,
    units: HealthUnits,
    onOpenReading: (HealthReading) -> Unit,
) {
    AppRow(
        headline = reading.headline(units),
        supporting = "${reading.metric.label()} · ${reading.supportingLine()}",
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
        onClick = { onOpenReading(reading) },
        onClickLabel = stringResource(R.string.today_edit_reading, reading.metric.label()),
    )
}

@Composable
private fun EmptyHistory(
    hasAnyReadings: Boolean,
    selectedMetric: MetricType?,
    modifier: Modifier = Modifier,
) {
    val title = when {
        !hasAnyReadings -> stringResource(R.string.empty_readings_title)
        selectedMetric != null -> stringResource(R.string.history_empty_filter, selectedMetric.label())
        else -> stringResource(R.string.empty_readings_title)
    }
    val hint = when {
        !hasAnyReadings -> stringResource(R.string.empty_readings_hint)
        selectedMetric != null -> stringResource(R.string.history_empty_filter_hint)
        else -> stringResource(R.string.empty_readings_hint)
    }
    CenteredMessage(
        text = title,
        hint = hint,
        modifier = modifier,
    )
}
