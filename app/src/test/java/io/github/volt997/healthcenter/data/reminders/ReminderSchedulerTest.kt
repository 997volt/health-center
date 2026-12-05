package io.github.volt997.healthcenter.data.reminders

import android.app.AlarmManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.data.local.HealthDatabase
import io.github.volt997.healthcenter.data.local.MedicationEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ReminderSchedulerTest {
    private lateinit var database: HealthDatabase
    private lateinit var scheduler: ReminderScheduler
    private lateinit var alarmManager: AlarmManager
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, HealthDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        scheduler = ReminderScheduler(context) { database }
        alarmManager = context.getSystemService(AlarmManager::class.java)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun reschedulingAnEnabledMedicationRegistersOneAlarmPerActiveSlot() = runBlocking {
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val first = now.toLocalTime().plusMinutes(5).withSecond(0).withNano(0)
        val second = now.toLocalTime().plusHours(1).withSecond(0).withNano(0)
        val id = database.medicationDao().insertMedication(
            MedicationEntity(
                name = "Metformin",
                createdAt = 1_000,
                times = 2,
                period = "DAILY",
                remindersEnabled = true,
                reminderTimes = "$first,$second",
            ),
        )

        scheduler.reschedule(id)

        assertThat(shadowOf(alarmManager).scheduledAlarms).hasSize(2)
    }

    @Test
    fun startupRescheduleKeepsAPendingSnooze() = runBlocking {
        val first = LocalTime.now().plusMinutes(5).withSecond(0).withNano(0)
        val id = database.medicationDao().insertMedication(
            MedicationEntity(
                name = "Metformin",
                createdAt = 1_000,
                times = 1,
                period = "DAILY",
                remindersEnabled = true,
                reminderTimes = "$first",
            ),
        )
        scheduler.reschedule(id)
        scheduler.snooze(
            medicationId = id,
            slotIndex = 0,
            dueDateEpochDay = LocalDate.now().toEpochDay(),
            scheduledAtMillis = System.currentTimeMillis(),
        )
        assertThat(shadowOf(alarmManager).scheduledAlarms).hasSize(2)

        scheduler.rescheduleAll()

        assertThat(shadowOf(alarmManager).scheduledAlarms).hasSize(2)
    }

    @Test
    fun cancelAllKnownClearsTheScheduledAlarms() = runBlocking {
        val first = LocalTime.now().plusMinutes(5).withSecond(0).withNano(0)
        val id = database.medicationDao().insertMedication(
            MedicationEntity(
                name = "Metformin",
                createdAt = 1_000,
                times = 1,
                period = "DAILY",
                remindersEnabled = true,
                reminderTimes = "$first",
            ),
        )
        scheduler.reschedule(id)
        assertThat(shadowOf(alarmManager).scheduledAlarms).hasSize(1)

        scheduler.cancelAllKnown()

        assertThat(shadowOf(alarmManager).scheduledAlarms).isEmpty()
    }

    @Test
    fun snoozeSchedulesOneOffAlarmAndCanBeCancelled() {
        scheduler.snooze(
            medicationId = 1L,
            slotIndex = 0,
            dueDateEpochDay = 20_000L,
            scheduledAtMillis = 10_000L,
        )

        assertThat(shadowOf(alarmManager).scheduledAlarms).hasSize(1)

        scheduler.cancelSnooze(1L, 0)

        assertThat(shadowOf(alarmManager).scheduledAlarms).isEmpty()
    }

    @Test
    fun aDisabledMedicationHasNoAlarms() = runBlocking {
        val id = database.medicationDao().insertMedication(
            MedicationEntity(
                name = "Metformin",
                createdAt = 1_000,
                times = 1,
                period = "DAILY",
                remindersEnabled = false,
                reminderTimes = "08:00",
            ),
        )

        scheduler.reschedule(id)

        assertThat(shadowOf(alarmManager).scheduledAlarms).isEmpty()
    }
}
