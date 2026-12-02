package io.github.volt997.healthcenter.ui.trends

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.GlucoseUnit
import io.github.volt997.healthcenter.domain.HealthFormat
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.domain.UnitConversion
import io.github.volt997.healthcenter.ui.HealthUiState
import io.github.volt997.healthcenter.ui.components.AppCard
import io.github.volt997.healthcenter.ui.components.AppFilterChip
import io.github.volt997.healthcenter.ui.components.CenteredMessage
import io.github.volt997.healthcenter.ui.components.ReadingRow
import io.github.volt997.healthcenter.ui.components.ChartPoint
import io.github.volt997.healthcenter.ui.components.ChartSeries
import io.github.volt997.healthcenter.ui.components.PrimaryActionButton
import io.github.volt997.healthcenter.ui.components.SectionHeader
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.components.TrendChart
import io.github.volt997.healthcenter.ui.format.accent
import io.github.volt997.healthcenter.ui.format.LocalNow
import io.github.volt997.healthcenter.ui.format.currentLocale
import io.github.volt997.healthcenter.ui.format.displayValue
import io.github.volt997.healthcenter.ui.format.headline
import io.github.volt997.healthcenter.ui.format.label
import io.github.volt997.healthcenter.ui.format.sentenceLabel
import io.github.volt997.healthcenter.ui.format.shortTimestamp
import io.github.volt997.healthcenter.ui.theme.EyebrowStyle
import io.github.volt997.healthcenter.ui.theme.MetricValueStyle
import io.github.volt997.healthcenter.ui.theme.Sky
import io.github.volt997.healthcenter.ui.theme.color
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class TrendRange(val days: Long, @StringRes val labelRes: Int) {
    WEEK(7, R.string.trend_period_7),
    MONTH(30, R.string.trend_period_30),
    QUARTER(90, R.string.trend_period_90),
}

/**
 * One metric over a chosen window.
 *
 * The screen describes; it doesn't grade. Blood pressure gets two chart series, glucose gets
 * its actual low–high span rather than an average across meal contexts, and the body metrics
 * get a signed change over the window. The history tab remains the full record.
 */
@Composable
fun TrendsScreen(
    state: HealthUiState,
    selectedMetric: MetricType,
    onSelectMetric: (MetricType) -> Unit,
    onOpenReading: (HealthReading) -> Unit,
    onLog: (MetricType) -> Unit,
    modifier: Modifier = Modifier,
) {
    var rangeName by rememberSaveable { mutableStateOf(TrendRange.MONTH.name) }
    val range = TrendRange.valueOf(rangeName)
    val now = LocalNow.current
    val from = now.minus(range.days, ChronoUnit.DAYS)
    val locale = currentLocale()
    val readings = remember(state.readings, selectedMetric, range, now) {
        state.readings
            .filter { it.metric == selectedMetric }
            .filter { !it.recordedAt.isBefore(from) && !it.recordedAt.isAfter(now) }
            .sortedBy { it.recordedAt }
    }

    if (state.isLoading) {
        CenteredMessage(
            text = stringResource(R.string.loading_readings),
            modifier = modifier,
            showSpinner = true,
        )
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items = MetricType.entries, key = { it.name }) { metric ->
                AppFilterChip(
                    selected = selectedMetric == metric,
                    onClick = { onSelectMetric(metric) },
                    label = metric.label(),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrendRange.entries.forEach { option ->
                AppFilterChip(
                    selected = range == option,
                    onClick = { rangeName = option.name },
                    label = stringResource(option.labelRes),
                )
            }
        }

        if (readings.isEmpty()) {
            EmptyTrend(
                metric = selectedMetric,
                days = range.days,
                onLog = onLog,
                modifier = Modifier.weight(1f),
            )
        } else {
            val latest = readings.last()
            val latestValue = latest.displayValue(state.units)
            val series = chartSeries(readings, state.units)
            val stat = summaryStat(readings, state.units)
            val startLabel = DateTimeFormatter
                .ofPattern("d MMMM", locale)
                .format(from.atZone(ZoneId.systemDefault()))
            val endLabel = DateTimeFormatter
                .ofPattern("d MMMM", locale)
                .format(now.atZone(ZoneId.systemDefault()))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag(TestTags.TRENDS_LIST),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "summary") {
                    SummaryCard(
                        latest = latest,
                        latestValue = latestValue,
                        stat = stat,
                    )
                }

                item(key = "chart") {
                    AppCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.trends_title_label)
                                    .uppercase(locale),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = latest.displayValue(state.units).unit,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ChartLegend(series = series)
                        TrendChart(
                            series = series,
                            start = from,
                            end = now,
                            startLabel = startLabel,
                            endLabel = endLabel,
                            valueLabel = { axisLabel(it, selectedMetric, state.units) },
                            chartDescription = chartDescription(
                                metric = selectedMetric,
                                days = range.days,
                                count = readings.size,
                                latest = latest,
                                units = state.units,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(TestTags.TREND_CHART),
                        )
                        Text(
                            text = stat.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        if (readings.size == 1) {
                            Text(
                                text = stringResource(R.string.trends_one_point_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }

                if (selectedMetric == MetricType.BLOOD_PRESSURE) {
                    item(key = "pulse_chart") {
                        PulseChartCard(
                            readings = readings,
                            days = range.days,
                            from = from,
                            now = now,
                            startLabel = startLabel,
                            endLabel = endLabel,
                            locale = locale,
                        )
                    }
                }

                item(key = "recent_header") {
                    SectionHeader(text = stringResource(R.string.trends_recent))
                }
                items(items = readings.takeLast(3).reversed(), key = { it.id }) { reading ->
                    ReadingRow(
                        reading = reading,
                        units = state.units,
                        onClick = onOpenReading,
                        showMetricName = false,
                    )
                }
            }
        }
    }
}

private data class TrendStat(
    val label: String,
    val value: String,
    val detail: String,
    val count: Int,
)

@Composable
private fun SummaryCard(
    latest: HealthReading,
    latestValue: io.github.volt997.healthcenter.ui.format.ReadingValue,
    stat: TrendStat,
) {
    AppCard {
        Text(
            text = stringResource(R.string.trends_latest).uppercase(currentLocale()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.padding(top = 2.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = latestValue.value,
                style = MetricValueStyle.copy(fontSize = MetricValueStyle.fontSize * 1.2f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = latestValue.unit,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Text(
            text = shortTimestamp(latest.recordedAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            StatColumn(label = stat.label, value = stat.value, modifier = Modifier.weight(1f))
            StatColumn(
                label = stringResource(R.string.trends_readings_label),
                value = stat.count.toString(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Pulse gets its own chart rather than a third line on the blood-pressure chart: the scales
 * differ, and a pulse-less reading must be a gap, not a zero.
 */
@Composable
private fun PulseChartCard(
    readings: List<HealthReading>,
    days: Long,
    from: Instant,
    now: Instant,
    startLabel: String,
    endLabel: String,
    locale: Locale,
) {
    val pulses = readings.mapNotNull { reading ->
        reading.pulse?.let { pulse -> ChartPoint(reading.recordedAt, pulse.toDouble()) }
    }
    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.trends_pulse_title).uppercase(locale),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.unit_bpm),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (pulses.isEmpty()) {
            Text(
                text = stringResource(R.string.trends_pulse_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            return@AppCard
        }
        val lowest = pulses.minOf { it.value }.roundToInt()
        val highest = pulses.maxOf { it.value }.roundToInt()
        TrendChart(
            series = listOf(
                ChartSeries(
                    label = stringResource(R.string.trends_pulse_title),
                    color = MaterialTheme.colorScheme.secondary,
                    points = pulses,
                ),
            ),
            start = from,
            end = now,
            startLabel = startLabel,
            endLabel = endLabel,
            valueLabel = { it.roundToInt().toString() },
            chartDescription = pluralStringResource(
                R.plurals.trends_pulse_description,
                days.toInt(),
                days,
                lowest,
                highest,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .testTag(TestTags.TREND_PULSE_CHART),
        )
        Text(
            text = stringResource(R.string.trends_pulse_range, lowest, highest),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun ChartLegend(series: List<ChartSeries>) {
    if (series.size <= 1) return
    Row(
        modifier = Modifier.padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        series.forEach { line ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(
                    Modifier
                        .width(8.dp)
                        .height(8.dp)
                        .background(line.color, CircleShape),
                )
                Text(
                    text = line.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}


@Composable
private fun EmptyTrend(
    metric: MetricType,
    days: Long,
    onLog: (MetricType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        AppCard {
            Text(
                text = pluralStringResource(R.plurals.trends_empty_title, days.toInt(), metric.sentenceLabel(), days),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Start,
            )
            Text(
                text = stringResource(R.string.trends_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            PrimaryActionButton(
                text = stringResource(R.string.action_log_reading),
                icon = Icons.Filled.Add,
                onClick = { onLog(metric) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            )
        }
    }
}

private fun signed(change: Double, magnitude: Double, unit: String): String {
    val sign = when {
        change > 0.0001 -> "+"
        change < -0.0001 -> "−"
        else -> ""
    }
    return "$sign${HealthFormat.oneDecimal(magnitude)} $unit"
}

@Composable
private fun chartSeries(readings: List<HealthReading>, units: HealthUnits): List<ChartSeries> =
    when (readings.first().metric) {
        MetricType.BLOOD_PRESSURE -> listOf(
            ChartSeries(
                label = stringResource(R.string.trends_systolic),
                color = MetricType.BLOOD_PRESSURE.accent.color,
                points = readings.mapNotNull { reading ->
                    reading.systolic?.let { ChartPoint(reading.recordedAt, it.toDouble()) }
                },
            ),
            ChartSeries(
                label = stringResource(R.string.trends_diastolic),
                color = Sky,
                points = readings.mapNotNull { reading ->
                    reading.diastolic?.let { ChartPoint(reading.recordedAt, it.toDouble()) }
                },
            ),
        )

        MetricType.BLOOD_GLUCOSE -> listOf(
            ChartSeries(
                label = MetricType.BLOOD_GLUCOSE.label(),
                color = MetricType.BLOOD_GLUCOSE.accent.color,
                points = readings.mapNotNull { reading ->
                    reading.glucoseMgDl?.let {
                        ChartPoint(
                            reading.recordedAt,
                            UnitConversion.glucoseFromMgDl(it, units.glucose),
                        )
                    }
                },
            ),
        )

        MetricType.WEIGHT -> listOf(
            ChartSeries(
                label = MetricType.WEIGHT.label(),
                color = MetricType.WEIGHT.accent.color,
                points = readings.mapNotNull { reading ->
                    reading.weightKg?.let {
                        ChartPoint(
                            reading.recordedAt,
                            UnitConversion.weightFromKg(it, units.weight),
                        )
                    }
                },
            ),
        )

        MetricType.BODY_FAT -> listOf(
            ChartSeries(
                label = MetricType.BODY_FAT.label(),
                color = MetricType.BODY_FAT.accent.color,
                points = readings.mapNotNull { reading ->
                    reading.bodyFatPercent?.let { ChartPoint(reading.recordedAt, it) }
                },
            ),
        )
    }

@Composable
private fun summaryStat(readings: List<HealthReading>, units: HealthUnits): TrendStat {
    val latest = readings.last()
    val earliest = readings.first()
    val metric = latest.metric
    val count = readings.size
    val detail = if (count == 1) {
        stringResource(R.string.trends_single_detail)
    } else when (metric) {
        MetricType.BLOOD_PRESSURE -> {
            val systolic = readings.mapNotNull { it.systolic }
            val diastolic = readings.mapNotNull { it.diastolic }
            val base = stringResource(
                R.string.trends_bp_detail,
                "${systolic.minOrNull() ?: "—"}–${systolic.maxOrNull() ?: "—"}",
                "${diastolic.minOrNull() ?: "—"}–${diastolic.maxOrNull() ?: "—"}",
            )
            val pulses = readings.mapNotNull { it.pulse }
            if (pulses.isEmpty()) {
                base
            } else {
                base + " · " + stringResource(
                    R.string.trends_bp_pulse_detail,
                    pulses.minOrNull().toString(),
                    pulses.maxOrNull().toString(),
                )
            }
        }

        MetricType.BLOOD_GLUCOSE -> {
            val average = readings.mapNotNull { it.glucoseMgDl }.average()
            stringResource(
                R.string.trends_glucose_average_detail,
                HealthFormat.glucose(average, units.glucose),
                units.glucose.label,
            )
        }

        MetricType.WEIGHT -> stringResource(
            R.string.trends_weight_detail,
            HealthFormat.weight(earliest.weightKg ?: 0.0, units.weight),
            HealthFormat.weight(latest.weightKg ?: 0.0, units.weight),
            units.weight.label,
        )

        MetricType.BODY_FAT -> stringResource(
            R.string.trends_body_fat_detail,
            HealthFormat.bodyFat(earliest.bodyFatPercent ?: 0.0),
            HealthFormat.bodyFat(latest.bodyFatPercent ?: 0.0),
        )
    }

    val valueLabel = when (metric) {
        MetricType.BLOOD_PRESSURE -> {
            val sys = readings.mapNotNull { it.systolic }.average().roundToInt()
            val dia = readings.mapNotNull { it.diastolic }.average().roundToInt()
            "$sys/$dia"
        }

        MetricType.BLOOD_GLUCOSE -> {
            val values = readings.mapNotNull { it.glucoseMgDl }
            "${HealthFormat.glucose(values.minOrNull() ?: 0.0, units.glucose)}–" +
                "${HealthFormat.glucose(values.maxOrNull() ?: 0.0, units.glucose)} " +
                units.glucose.label
        }

        MetricType.WEIGHT -> if (count == 1) {
            "—"
        } else {
            val change = (latest.weightKg ?: 0.0) - (earliest.weightKg ?: 0.0)
            val shown = UnitConversion.weightFromKg(abs(change), units.weight)
            signed(change, shown, units.weight.label)
        }

        MetricType.BODY_FAT -> if (count == 1) {
            "—"
        } else {
            val change = (latest.bodyFatPercent ?: 0.0) - (earliest.bodyFatPercent ?: 0.0)
            signed(change, abs(change), "%")
        }
    }

    return TrendStat(
        label = stringResource(
            when (metric) {
                MetricType.BLOOD_PRESSURE -> R.string.trends_average
                MetricType.BLOOD_GLUCOSE -> R.string.trends_glucose_range_label
                MetricType.WEIGHT, MetricType.BODY_FAT -> R.string.trends_change
            },
        ),
        value = valueLabel,
        detail = detail,
        count = count,
    )
}

private fun axisLabel(value: Double, metric: MetricType, units: HealthUnits): String =
    when (metric) {
        MetricType.BLOOD_PRESSURE -> value.roundToInt().toString()
        MetricType.BLOOD_GLUCOSE -> when (units.glucose) {
            GlucoseUnit.MG_DL -> value.roundToInt().toString()
            GlucoseUnit.MMOL_L -> HealthFormat.oneDecimal(value)
        }
        MetricType.WEIGHT, MetricType.BODY_FAT -> HealthFormat.oneDecimal(value)
    }

@Composable
private fun chartDescription(
    metric: MetricType,
    days: Long,
    count: Int,
    latest: HealthReading,
    units: HealthUnits,
): String {
    val metricLabel = metric.label()
    val countText = pluralStringResource(R.plurals.trends_reading_count, count, count)
    val latestText = latest.headline(units)
    return pluralStringResource(
        R.plurals.trends_chart_description,
        days.toInt(),
        metricLabel,
        days,
        countText,
        latestText,
    )
}

