package io.github.volt997.healthcenter.data.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.data.local.MedicationEntity
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SummaryReceiversTest {
    private val application: HealthCenterApplication = ApplicationProvider.getApplicationContext()
    private val context: Context = application
    private val manager = application.getSystemService(NotificationManager::class.java)
    private val alarmManager = application.getSystemService(AlarmManager::class.java)
    private val day = LocalDate.now()

    @Before
    fun setUp() {
        HealthPreferences(context).setDaySummaryEnabled(true)
        HealthPreferences.clearDaySummaryPosted(context)
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        DaySummaryNotifications.ensureChannel(context)
        DaySummaryNotifications.cancel(context)
        DaySummaryScheduler(context).cancel()
    }

    @After
    fun tearDown() {
        HealthPreferences(context).setDaySummaryEnabled(false)
        HealthPreferences.clearDaySummaryPosted(context)
        DaySummaryNotifications.cancel(context)
        DaySummaryScheduler(context).cancel()
        manager.deleteNotificationChannel(DaySummaryNotifications.CHANNEL_ID)
    }

    private fun await(condition: () -> Boolean) {
        repeat(200) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(10)
        }
        throw AssertionError("Timed out waiting for the summary receiver")
    }

    @Test
    fun aFiredAlarmDeliversTheSummaryAndSchedulesTheNextOne() = runBlocking {
        application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 1),
        )
        val intent = Intent(context, DaySummaryReceiver::class.java).apply {
            action = DaySummaryReceiver.ACTION_DAY_SUMMARY
            putExtra(DaySummaryReceiver.EXTRA_SUMMARY_DAY, day.toEpochDay())
        }

        // A real broadcast gives the receiver a PendingResult for goAsync().
        context.sendBroadcast(intent)

        await {
            shadowOf(manager)
                .getNotification(DaySummaryNotifications.NOTIFICATION_ID) != null &&
                shadowOf(alarmManager).scheduledAlarms.isNotEmpty()
        }
        assertThat(HealthPreferences.readDaySummaryPostedDay(context)).isEqualTo(day)
    }

    @Test
    fun aBootBroadcastReschedulesTheSummary() {
        DaySummaryScheduler(context).cancel()
        assertThat(shadowOf(alarmManager).scheduledAlarms).isEmpty()

        val intent = Intent(context, ReminderMaintenanceReceiver::class.java).apply {
            action = Intent.ACTION_BOOT_COMPLETED
        }
        context.sendBroadcast(intent)

        await { shadowOf(alarmManager).scheduledAlarms.isNotEmpty() }
    }
}
