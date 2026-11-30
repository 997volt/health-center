package io.github.volt997.healthcenter.ui.format

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.HealthFormat
import io.github.volt997.healthcenter.domain.HealthReading
import io.github.volt997.healthcenter.domain.HealthUnits
import io.github.volt997.healthcenter.domain.MealContext
import io.github.volt997.healthcenter.domain.MetricType
import io.github.volt997.healthcenter.ui.theme.TileAccent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.delay

/** The active locale as observable Compose state, not a stale `Locale.getDefault()`. */
@Composable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/**
 * The clock the relative labels are compared against.
 *
 * A screen left open across midnight should start saying "Today" about the new day. Providing
 * one ticking clock above the tabs keeps that consistent without every row owning a timer.
 */
val LocalNow = staticCompositionLocalOf { Instant.now() }

@Composable
fun rememberNow(updateEveryMillis: Long = 60_000L): Instant =
    produceState(initialValue = Instant.now()) {
        while (true) {
            delay(updateEveryMillis)
            value = Instant.now()
        }
    }.value

/** What one metric is called, coloured, and drawn as. */
@Composable
fun MetricType.label(): String = stringResource(
    when (this) {
        MetricType.BLOOD_PRESSURE -> R.string.metric_blood_pressure
        MetricType.BLOOD_GLUCOSE -> R.string.metric_blood_glucose
        MetricType.WEIGHT -> R.string.metric_weight
        MetricType.BODY_FAT -> R.string.metric_body_fat
    },
)

/**
 * The metric name for the middle of a sentence. The card title is capitalised; “No Blood
 * pressure readings” is not English, and Polish has the same problem.
 */
@Composable
fun MetricType.sentenceLabel(): String =
    label().replaceFirstChar { it.lowercase(currentLocale()) }

val MetricType.accent: TileAccent
    get() = when (this) {
        MetricType.BLOOD_PRESSURE -> TileAccent.Coral
        MetricType.BLOOD_GLUCOSE -> TileAccent.Amber
        MetricType.WEIGHT -> TileAccent.Sky
        MetricType.BODY_FAT -> TileAccent.Teal
    }

val MetricType.icon: ImageVector
    get() = when (this) {
        MetricType.BLOOD_PRESSURE -> Icons.Filled.MonitorHeart
        MetricType.BLOOD_GLUCOSE -> Icons.Filled.WaterDrop
        MetricType.WEIGHT -> Icons.Filled.Scale
        MetricType.BODY_FAT -> Icons.Filled.Percent
    }

/** The two parts of a reading's value: the number(s), and the unit after them. */
data class ReadingValue(val value: String, val unit: String)

// Unit symbols (mmHg, %, mg/dL, kg) are notation, not copy: they are the same in every
// language this app ships and are deliberately not translated.
fun HealthReading.displayValue(units: HealthUnits): ReadingValue = when (metric) {
    MetricType.BLOOD_PRESSURE -> ReadingValue(
        value = "${systolic ?: "—"}/${diastolic ?: "—"}",
        unit = "mmHg",
    )

    MetricType.BLOOD_GLUCOSE -> ReadingValue(
        value = glucoseMgDl?.let { HealthFormat.glucose(it, units.glucose) } ?: "—",
        unit = units.glucose.label,
    )

    MetricType.WEIGHT -> ReadingValue(
        value = weightKg?.let { HealthFormat.weight(it, units.weight) } ?: "—",
        unit = units.weight.label,
    )

    MetricType.BODY_FAT -> ReadingValue(
        value = bodyFatPercent?.let { HealthFormat.bodyFat(it) } ?: "—",
        unit = "%",
    )
}

fun HealthReading.headline(units: HealthUnits): String {
    val shown = displayValue(units)
    return "${shown.value} ${shown.unit}"
}

/** What a row says beneath the value: context first, then the time. */
@Composable
fun HealthReading.supportingLine(): String {
    val time = shortTimestamp(recordedAt)
    return when (metric) {
        MetricType.BLOOD_PRESSURE -> pulse?.let {
            stringResource(R.string.reading_pulse_time, it, time)
        } ?: time

        MetricType.BLOOD_GLUCOSE -> mealContext?.let {
            stringResource(R.string.reading_context_time, it.label(), time)
        } ?: time

        MetricType.WEIGHT, MetricType.BODY_FAT -> time
    }
}

@Composable
fun MealContext.label(): String = stringResource(
    when (this) {
        MealContext.FASTING -> R.string.meal_context_fasting
        MealContext.BEFORE_MEAL -> R.string.meal_context_before
        MealContext.AFTER_MEAL -> R.string.meal_context_after
        MealContext.RANDOM -> R.string.meal_context_random
    },
)

/** "Today · 8:12 AM", "Yesterday · 7:45 PM", or a date when older. */
@Composable
fun shortTimestamp(instant: Instant): String {
    val locale = currentLocale()
    val zone = ZoneId.systemDefault()
    val moment = instant.atZone(zone)
    val today = LocalNow.current.atZone(zone).toLocalDate()
    val time = DateTimeFormatter
        .ofLocalizedTime(FormatStyle.SHORT)
        .withLocale(locale)
        .format(moment)
    return when (moment.toLocalDate()) {
        today -> stringResource(R.string.time_today_at, time)
        today.minusDays(1) -> stringResource(R.string.time_yesterday_at, time)
        else -> stringResource(
            R.string.time_date_at,
            shortDateLabel(instant, locale, zone, LocalNow.current),
            time,
        )
    }
}

@Composable
fun fullTimestamp(instant: Instant): String =
    fullTimestampText(instant, currentLocale(), ZoneId.systemDefault())

/** The date-only part of an older row, in the grammatical case the locale uses in a date. */
fun shortDateLabel(
    instant: Instant,
    locale: Locale,
    zone: ZoneId,
    now: Instant,
): String {
    val moment = instant.atZone(zone)
    val sameYear = moment.year == now.atZone(zone).year
    val pattern = if (sameYear) "d MMMM" else "d MMMM yyyy"
    return DateTimeFormatter.ofPattern(pattern, locale).format(moment)
}

/**
 * A full timestamp for the editor.
 *
 * `LONG` rather than `MEDIUM` matters in Polish: the medium pattern uses the stand-alone month
 * ("24 maj"), while the long pattern uses the grammatical genitive ("24 maja").
 */
fun fullTimestampText(instant: Instant, locale: Locale, zone: ZoneId): String = DateTimeFormatter
    .ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT)
    .withLocale(locale)
    .format(instant.atZone(zone))

@Composable
fun dayLabel(instant: Instant): String {
    val locale = currentLocale()
    val zone = ZoneId.systemDefault()
    val day = instant.atZone(zone).toLocalDate()
    val today = LocalNow.current.atZone(zone).toLocalDate()
    return when (day) {
        today -> stringResource(R.string.time_today)
        today.minusDays(1) -> stringResource(R.string.time_yesterday)
        else -> DateTimeFormatter.ofPattern("d MMMM yyyy", locale).format(day)
    }
}
