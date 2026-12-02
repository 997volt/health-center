package io.github.volt997.healthcenter.ui.medications

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import io.github.volt997.healthcenter.domain.Medication
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/** "2 × weekly · Mon, Thu" in the display language. */
@Composable
internal fun scheduleLabel(medication: Medication, locale: Locale): String {
    val base = when (medication.period) {
        FrequencyPeriod.DAILY -> pluralStringResource(
            R.plurals.medication_schedule_daily,
            medication.times,
            medication.times,
        )

        FrequencyPeriod.WEEKLY -> pluralStringResource(
            R.plurals.medication_schedule_weekly,
            medication.times,
            medication.times,
        )

        FrequencyPeriod.MONTHLY -> pluralStringResource(
            R.plurals.medication_schedule_monthly,
            medication.times,
            medication.times,
        )
    }
    if (medication.period == FrequencyPeriod.DAILY) return base
    val days = medication.days.joinToString(", ") { day -> dayLabel(day, medication.period, locale) }
    return stringResource(R.string.medication_schedule_with_days, base, days)
}

internal fun dayLabel(day: Int, period: FrequencyPeriod, locale: Locale): String =
    if (period == FrequencyPeriod.WEEKLY) {
        DayOfWeek.of(day).getDisplayName(TextStyle.SHORT, locale)
    } else {
        day.toString()
    }

internal fun timeLabel(instant: Instant, zone: ZoneId, locale: Locale): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        .withLocale(locale)
        .format(instant.atZone(zone))
