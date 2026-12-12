package io.github.volt997.healthcenter.data.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import io.github.volt997.healthcenter.data.HealthPreferences
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * One inexact daily alarm for the end-of-day summary, in the same style as dose reminders.
 *
 * A one-shot alarm re-schedules itself from the receiver. The data URI includes the target day,
 * so scheduling tomorrow's summary does not replace a still-pending alarm for today; an app start
 * just after the configured time cannot silently drop that day's summary. Cancellation covers
 * today through the next two days, which is every target the scheduler can have installed. The
 * alarm carries the day it is meant to summarise, so a delivery delayed past midnight still
 * reports the intended day.
 */
class DaySummaryScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)

    /** Schedules the next summary when the setting is on; cancels a stale alarm when it is off. */
    fun ensureScheduled() {
        if (!HealthPreferences.readDaySummarySettings(appContext).enabled) {
            cancel()
            return
        }
        schedule()
    }

    fun schedule() {
        val time = HealthPreferences.readDaySummarySettings(appContext).time
        val trigger = nextSummaryAt(ZonedDateTime.now(), time)
        alarmManager?.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            trigger.toInstant().toEpochMilli(),
            pendingIntent(trigger.toLocalDate()),
        )
    }

    fun cancel() {
        val today = LocalDate.now()
        // Today and tomorrow cover the normal cases; the extra day absorbs a time-zone shift that
        // happened after the last schedule.
        for (offset in 0L..2L) {
            val pending = pendingIntent(today.plusDays(offset))
            alarmManager?.cancel(pending)
            pending.cancel()
        }
    }

    private fun pendingIntent(day: LocalDate): PendingIntent {
        val intent = Intent(appContext, DaySummaryReceiver::class.java).apply {
            action = DaySummaryReceiver.ACTION_DAY_SUMMARY
            data = "healthcenter://day-summary/${day.toEpochDay()}".toUri()
            putExtra(DaySummaryReceiver.EXTRA_SUMMARY_DAY, day.toEpochDay())
        }
        return PendingIntent.getBroadcast(
            appContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    internal companion object {
        /** The next local [time] strictly after [now], so an exact hit rolls to tomorrow. */
        internal fun nextSummaryAt(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
            val candidate = now.toLocalDate().atTime(time).atZone(now.zone)
            return if (candidate.isAfter(now)) candidate else candidate.plusDays(1)
        }
    }
}
