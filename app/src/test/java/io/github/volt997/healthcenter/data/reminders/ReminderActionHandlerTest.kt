package io.github.volt997.healthcenter.data.reminders

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.data.local.MedicationEntity
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ReminderActionHandlerTest {
    private val app: HealthCenterApplication = ApplicationProvider.getApplicationContext()
    private val context: Context = app
    private val handler = ReminderActionHandler(context, app)

    @Test
    fun takenRecordsTheDoseOnTheNotificationsDueDay() = runBlocking {
        val id = app.database.medicationDao().insertMedication(
            MedicationEntity(name = "Action Taken ${System.nanoTime()}", createdAt = 1_000L, times = 1),
        )
        val dueDate = LocalDate.now().toEpochDay()

        val handled = handler.handle(takenIntent(id, slotIndex = 0, dueDate = dueDate))

        assertThat(handled).isTrue()
        val intake = app.database.medicationDao().intakesForMedication(id).single()
        assertThat(intake.dueDate).isEqualTo(dueDate)
        assertThat(intake.slotIndex).isEqualTo(0)
    }

    @Test
    fun snoozeSchedulesAOneOffAlarm() = runBlocking {
        val alarmManager = app.getSystemService(AlarmManager::class.java)
        val before = shadowOf(alarmManager).scheduledAlarms.size

        val handled = handler.handle(
            Intent(context, ReminderActionReceiver::class.java)
                .setAction(ReminderActionReceiver.ACTION_SNOOZE)
                .putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, 77L)
                .putExtra(ReminderReceiver.EXTRA_SLOT_INDEX, 0)
                .putExtra(ReminderReceiver.EXTRA_DUE_DATE, LocalDate.now().toEpochDay())
                .putExtra(ReminderReceiver.EXTRA_SCHEDULED_AT, System.currentTimeMillis()),
        )

        assertThat(handled).isTrue()
        assertThat(shadowOf(alarmManager).scheduledAlarms.size).isGreaterThan(before)
    }

    @Test
    fun undoRemovesTheRecordedDose() = runBlocking {
        val id = app.database.medicationDao().insertMedication(
            MedicationEntity(name = "Action Undo ${System.nanoTime()}", createdAt = 1_000L, times = 1),
        )
        val dueDate = LocalDate.now().toEpochDay()
        handler.handle(takenIntent(id, slotIndex = 0, dueDate = dueDate))
        assertThat(app.database.medicationDao().intakesForMedication(id)).hasSize(1)

        val handled = handler.handle(
            Intent(context, ReminderActionReceiver::class.java)
                .setAction(ReminderActionReceiver.ACTION_UNDO_TAKEN)
                .putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, id)
                .putExtra(ReminderReceiver.EXTRA_SLOT_INDEX, 0)
                .putExtra(ReminderReceiver.EXTRA_DUE_DATE, dueDate),
        )

        assertThat(handled).isTrue()
        assertThat(app.database.medicationDao().intakesForMedication(id)).isEmpty()
    }

    @Test
    fun anUnknownActionIsIgnored() = runBlocking {
        val handled = handler.handle(
            Intent(context, ReminderActionReceiver::class.java).setAction("unknown"),
        )

        assertThat(handled).isFalse()
    }

    private fun takenIntent(medicationId: Long, slotIndex: Int, dueDate: Long): Intent =
        Intent(context, ReminderActionReceiver::class.java)
            .setAction(ReminderActionReceiver.ACTION_TAKEN)
            .putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
            .putExtra(ReminderReceiver.EXTRA_SLOT_INDEX, slotIndex)
            .putExtra(ReminderReceiver.EXTRA_DUE_DATE, dueDate)
            .putExtra(ReminderReceiver.EXTRA_SCHEDULED_AT, System.currentTimeMillis())
}
