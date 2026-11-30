package io.github.volt997.healthcenter.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.ui.HealthUiState
import io.github.volt997.healthcenter.ui.components.AppCard
import io.github.volt997.healthcenter.ui.components.AppTextButton
import io.github.volt997.healthcenter.ui.components.CenteredMessage
import io.github.volt997.healthcenter.ui.components.IconTile
import io.github.volt997.healthcenter.ui.components.PrimaryActionButton
import io.github.volt997.healthcenter.ui.components.ReadingRow
import io.github.volt997.healthcenter.ui.components.SectionHeader
import io.github.volt997.healthcenter.ui.components.TestTags
import io.github.volt997.healthcenter.ui.format.accent
import io.github.volt997.healthcenter.ui.format.LocalNow
import io.github.volt997.healthcenter.ui.format.currentLocale
import io.github.volt997.healthcenter.ui.format.displayValue
import io.github.volt997.healthcenter.ui.format.icon
import io.github.volt997.healthcenter.ui.format.label
import io.github.volt997.healthcenter.ui.format.sentenceLabel
import io.github.volt997.healthcenter.ui.format.shortTimestamp
import io.github.volt997.healthcenter.ui.theme.EyebrowStyle
import io.github.volt997.healthcenter.ui.theme.MetricValueStyle
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The first screen: the latest value for each metric, then the newest readings.
 *
 * It is intentionally a snapshot rather than an analysis screen. One number per metric and the
 * recent timeline answer "where am I now"; charts and filters have their own tabs.
 */
@Composable
fun TodayScreen(
    state: HealthUiState,
    onLog: () -> Unit,
    onOpenTrend: (MetricType) -> Unit,
    onOpenReading: (HealthReading) -> Unit,
    onOpenHistory: () -> Unit,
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

    val latestByMetric = state.readings
        .groupBy { it.metric }
        .mapValues { (_, rows) -> rows.first() }
    val now = LocalNow.current
    val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
    val locale = currentLocale()
    val date = stringResource(
        R.string.today_snapshot,
        DateTimeFormatter.ofPattern("EEEE, d MMMM", locale).format(today),
    ).uppercase(locale)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag(TestTags.TODAY_LIST),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "date") {
            Text(
                text = date,
                style = EyebrowStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
        }

        item(key = "log") {
            PrimaryActionButton(
                text = stringResource(R.string.action_log_reading),
                icon = Icons.Filled.Add,
                onClick = onLog,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.TODAY_LOG),
            )
        }

        item(key = "latest") {
            SectionHeader(
                text = stringResource(R.string.today_latest_readings),
                modifier = Modifier.padding(top = 8.dp, bottom = 0.dp),
            )
        }

        item(key = "bp_sugar") {
            MetricCardPair(
                left = MetricType.BLOOD_PRESSURE,
                right = MetricType.BLOOD_GLUCOSE,
                readings = latestByMetric,
                units = state.units,
                onOpenTrend = onOpenTrend,
            )
        }
        item(key = "weight_fat") {
            MetricCardPair(
                left = MetricType.WEIGHT,
                right = MetricType.BODY_FAT,
                readings = latestByMetric,
                units = state.units,
                onOpenTrend = onOpenTrend,
            )
        }

        item(key = "recent_header") {
            SectionHeader(text = stringResource(R.string.today_recent))
        }

        if (state.readings.isEmpty()) {
            item(key = "empty") {
                AppCard {
                    Text(
                        text = stringResource(R.string.empty_readings_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.empty_readings_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        } else {
            items(
                items = state.readings.take(4),
                key = { it.id },
            ) { reading ->
                ReadingRow(
                    reading = reading,
                    units = state.units,
                    onClick = onOpenReading,
                    testTag = TestTags.TODAY_RECENT,
                )
            }
            if (state.readings.size > 4) {
                item(key = "see_all") {
                    AppTextButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.today_see_all))
                    }
                }
            }
        }

        item(key = "privacy") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.today_privacy),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MetricCardPair(
    left: MetricType,
    right: MetricType,
    readings: Map<MetricType, HealthReading>,
    units: HealthUnits,
    onOpenTrend: (MetricType) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MetricSummaryCard(
            metric = left,
            reading = readings[left],
            units = units,
            onOpenTrend = onOpenTrend,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        MetricSummaryCard(
            metric = right,
            reading = readings[right],
            units = units,
            onOpenTrend = onOpenTrend,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun MetricSummaryCard(
    metric: MetricType,
    reading: HealthReading?,
    units: HealthUnits,
    onOpenTrend: (MetricType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shownUnit = reading?.displayValue(units)?.unit ?: when (metric) {
        MetricType.BLOOD_PRESSURE -> stringResource(R.string.unit_mmhg)
        MetricType.BLOOD_GLUCOSE -> units.glucose.label
        MetricType.WEIGHT -> units.weight.label
        MetricType.BODY_FAT -> stringResource(R.string.unit_percent)
    }
    val value = reading?.displayValue(units)?.value ?: "—"

    AppCard(
        modifier = modifier,
        onClick = { onOpenTrend(metric) },
        onClickLabel = stringResource(R.string.today_open_trend, metric.sentenceLabel()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(
                icon = metric.icon,
                accent = metric.accent,
                size = 38.dp,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = metric.label(),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = value,
            style = MetricValueStyle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = shownUnit,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = reading?.let { shortTimestamp(it.recordedAt) }
                ?: stringResource(R.string.today_not_logged),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
