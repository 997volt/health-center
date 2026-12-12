package io.github.volt997.healthcenter.data.reminders

import android.content.Context
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.data.local.toDomain
import io.github.volt997.healthcenter.domain.DaySummary
import io.github.volt997.healthcenter.domain.DaySummaryCalculator
import java.time.LocalDate
import java.time.ZoneId

/**
 * Keeps an already-posted summary honest after the user records more doses.
 *
 * The app never posts a summary early: a refresh only updates or cancels a summary that the alarm
 * posted for [LocalDate.now]. When no summary was posted today, a refresh cancels a stale one only
 * once today has no missing doses — otherwise yesterday's notification is left for the next alarm
 * to replace.
 */
object DaySummaryRefresher {
    suspend fun refresh(
        context: Context,
        app: HealthCenterApplication,
        today: LocalDate = LocalDate.now(),
    ) {
        if (!HealthPreferences.readDaySummarySettings(context).enabled) return
        val summary = readDaySummary(app, today) ?: return
        val postedToday = HealthPreferences.readDaySummaryPostedDay(context) == today
        when {
            postedToday && (summary.isEmpty || !DaySummaryNotifications.canPost(context)) ->
                cancel(context)

            postedToday -> DaySummaryNotifications.show(context, summary)
            summary.isEmpty -> cancel(context)
            else -> Unit
        }
    }

    private fun cancel(context: Context) {
        DaySummaryNotifications.cancel(context)
        HealthPreferences.clearDaySummaryPosted(context)
    }
}

/** Reads one day's medication record; null when the database is unavailable. */
internal suspend fun readDaySummary(
    app: HealthCenterApplication,
    date: LocalDate,
): DaySummary? {
    val database = app.databaseOrNull() ?: return null
    return DaySummaryCalculator.summarize(
        medications = database.medicationDao().allMedications().map { it.toDomain() },
        intakes = database.medicationDao().allIntakes().map { it.toDomain() },
        date = date,
        zone = ZoneId.systemDefault(),
    )
}
