package io.github.volt997.healthcenter.data.reminders

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.data.HealthPreferences
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@Suppress("DEPRECATION") // Robolectric exposes ScheduledAlarm.operation/triggerAtTime as fields.
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DaySummarySchedulerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    @Before
    fun resetPreferences() {
        context.getSharedPreferences(HealthPreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @After
    fun restorePreferences() {
        DaySummaryScheduler(context).cancel()
        context.getSharedPreferences(HealthPreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun theNextSummaryIsLaterTodayWhenTheTimeHasNotPassed() {
        val now = ZonedDateTime.of(2026, 12, 7, 21, 0, 0, 0, ZoneId.of("Europe/Warsaw"))

        val next = DaySummaryScheduler.nextSummaryAt(now, LocalTime.of(22, 0))

        assertThat(next.toLocalDate()).isEqualTo(now.toLocalDate())
        assertThat(next.toLocalTime()).isEqualTo(LocalTime.of(22, 0))
    }

    @Test
    fun theNextSummaryRollsToTomorrowAtOrAfterTheConfiguredTime() {
        val zone = ZoneId.of("Europe/Warsaw")
        val exactly = ZonedDateTime.of(2026, 12, 7, 22, 0, 0, 0, zone)
        val later = ZonedDateTime.of(2026, 12, 7, 23, 30, 0, 0, zone)

        assertThat(DaySummaryScheduler.nextSummaryAt(exactly, LocalTime.of(22, 0)))
            .isEqualTo(ZonedDateTime.of(2026, 12, 8, 22, 0, 0, 0, zone))
        assertThat(DaySummaryScheduler.nextSummaryAt(later, LocalTime.of(22, 0)))
            .isEqualTo(ZonedDateTime.of(2026, 12, 8, 22, 0, 0, 0, zone))
    }

    @Test
    fun anEnabledSummaryRegistersOneAlarmForTheNextDay() {
        HealthPreferences(context).apply {
            setDaySummaryEnabled(true)
            setDaySummaryTime(LocalTime.of(22, 0))
        }

        DaySummaryScheduler(context).ensureScheduled()

        val alarm = shadowOf(alarmManager).scheduledAlarms.single()
        val intent = shadowOf(alarm.operation).savedIntent
        assertThat(intent.component?.className)
            .isEqualTo(DaySummaryReceiver::class.java.name)
        assertThat(intent.action).isEqualTo(DaySummaryReceiver.ACTION_DAY_SUMMARY)
        assertThat(alarm.triggerAtTime).isGreaterThan(System.currentTimeMillis())
        val day = intent.getLongExtra(DaySummaryReceiver.EXTRA_SUMMARY_DAY, Long.MIN_VALUE)
        val today = LocalDate.now()
        assertThat(day).isIn(listOf(today.toEpochDay(), today.plusDays(1).toEpochDay()))
        assertThat(intent.data?.toString()).endsWith(day.toString())
    }

    @Test
    fun aDisabledSummaryDoesNotLeaveAnAlarmBehind() {
        HealthPreferences(context).setDaySummaryEnabled(true)
        DaySummaryScheduler(context).ensureScheduled()
        assertThat(shadowOf(alarmManager).scheduledAlarms).hasSize(1)

        HealthPreferences(context).setDaySummaryEnabled(false)
        DaySummaryScheduler(context).ensureScheduled()

        assertThat(shadowOf(alarmManager).scheduledAlarms).isEmpty()
    }

    @Test
    fun cancelRemovesThePendingAlarm() {
        HealthPreferences(context).setDaySummaryEnabled(true)
        DaySummaryScheduler(context).ensureScheduled()

        DaySummaryScheduler(context).cancel()

        assertThat(shadowOf(alarmManager).scheduledAlarms).isEmpty()
    }

    @Test
    fun cancelAlsoRemovesAnAlarmInstalledForTomorrow() {
        HealthPreferences(context).apply {
            setDaySummaryEnabled(true)
            // Midnight is already past for every real-clock run except 00:00:00 exactly, where
            // the scheduler still rolls forward, so the alarm targets tomorrow.
            setDaySummaryTime(LocalTime.MIDNIGHT)
        }
        DaySummaryScheduler(context).ensureScheduled()
        assertThat(shadowOf(alarmManager).scheduledAlarms).hasSize(1)

        DaySummaryScheduler(context).cancel()

        assertThat(shadowOf(alarmManager).scheduledAlarms).isEmpty()
    }
}
