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
 * A refresh never posts a new summary; it only updates or cancels the one the alarm posted. The
 * posted day is not necessarily today: a late dose for yesterday can clear yesterday's summary
 * even while today still has its own missing doses. A notification the user tapped or dismissed is
 * treated as gone and is not re-posted, because the alarm is the only thing allowed to start a
 * summary.
 */
object DaySummaryRefresher {
    suspend fun refresh(
        context: Context,
        app: HealthCenterApplication,
        today: LocalDate = LocalDate.now(),
    ) {
        if (!HealthPreferences.readDaySummarySettings(context).enabled) {
            // A failed disable path must not leave a stale summary behind.
            if (HealthPreferences.readDaySummaryPostedDay(context) != null) cancel(context)
            return
        }

        val postedDay = HealthPreferences.readDaySummaryPostedDay(context)
        if (postedDay != null) {
            val postedSummary = readDaySummary(app, postedDay) ?: return
            if (postedSummary.isEmpty || !DaySummaryNotifications.canPost(context)) {
                cancel(context)
                return
            }
            // The plan clears a still-visible summary for an earlier day once today is complete.
            if (postedDay != today) {
                val todaySummary = readDaySummary(app, today) ?: return
                if (todaySummary.isEmpty) {
                    cancel(context)
                    return
                }
            }
            // A tapped (auto-cancelled) or swiped notification leaves the preference behind. Do
            // not resurrect it; the next alarm is responsible for a new summary.
            if (!DaySummaryNotifications.isShowing(context)) {
                HealthPreferences.clearDaySummaryPosted(context)
                return
            }
            DaySummaryNotifications.show(context, postedSummary)
            return
        }

        val todaySummary = readDaySummary(app, today) ?: return
        if (todaySummary.isEmpty) cancel(context)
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
