package io.github.volt997.healthcenter.data.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import io.github.volt997.healthcenter.data.local.HealthDatabase
import io.github.volt997.healthcenter.data.local.toDomain
import io.github.volt997.healthcenter.domain.MedicationSchedule
import io.github.volt997.healthcenter.domain.ReminderSchedule
import java.time.ZonedDateTime

/**
 * Schedules one inexact-but-idle-allowed alarm per active reminder slot. Inexact alarms avoid
 * the exact-alarm permission and Play restriction; Android may deliver a reminder up to about an
 * hour late (longer in Doze), which the editor states.
 *
 * Each fired alarm reschedules the next occurrence for its slot. The alarm's data URI is stable
 * per medication + slot, so setting the next one replaces the previous one and cancellation is
 * deterministic.
 */
class ReminderScheduler(
    context: Context,
    private val database: () -> HealthDatabase?,
) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)
    private val knownLock = Any()
    private val knownMedicationIds = mutableSetOf<Long>()

    suspend fun rescheduleAll() {
        val db = database() ?: return
        val medications = db.medicationDao().allMedications()
        val intakes = db.medicationDao().allIntakes().groupBy { it.medicationId }
        medications.forEach { medication ->
            // Startup rescheduling must not discard a snooze the user just requested; only
            // explicit data changes and cancellation clear snoozes.
            schedule(
                medication = medication.toDomain(),
                taken = intakes[medication.id].orEmpty()
                    .mapTo(mutableSetOf()) { it.dueDate to it.slotIndex },
                cancelNotifications = true,
            )
        }
    }

    suspend fun reschedule(
        medicationId: Long,
        cancelNotifications: Boolean = true,
        cancelSnoozes: Boolean = true,
    ) {
        if (cancelSnoozes) cancelSnoozes(medicationId)
        val db = database() ?: return
        val medication = db.medicationDao().medicationById(medicationId) ?: run {
            cancel(medicationId)
            return
        }
        val taken = db.medicationDao().intakesForMedication(medicationId)
            .mapTo(mutableSetOf()) { it.dueDate to it.slotIndex }
        schedule(medication.toDomain(), taken, cancelNotifications)
    }

    /** Cancels both the alarms and the visible notification for a medication. */
    fun cancel(medicationId: Long) {
        cancelAlarms(medicationId)
        cancelSnoozes(medicationId)
        cancelNotifications(medicationId)
    }

    /** Schedules a single one-off reminder roughly ten minutes from now for this slot. */
    fun snooze(
        medicationId: Long,
        slotIndex: Int,
        dueDateEpochDay: Long,
        scheduledAtMillis: Long,
    ) {
        synchronized(knownLock) { knownMedicationIds += medicationId }
        val triggerAt = System.currentTimeMillis() + SNOOZE_DELAY_MILLIS
        alarmManager?.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            snoozePendingIntent(medicationId, slotIndex, dueDateEpochDay, scheduledAtMillis),
        )
    }

    fun cancelSnooze(medicationId: Long, slotIndex: Int) {
        val pending = snoozePendingIntent(medicationId, slotIndex, 0, 0)
        alarmManager?.cancel(pending)
        pending.cancel()
    }

    /**
     * Cancels every alarm this process knows about, used before the database is erased. The
     * scheduler is process-local, so alarms from an earlier process are covered by the normal
     * startup reschedule before a user can reach the erase action.
     */
    fun cancelAllKnown() {
        val ids = synchronized(knownLock) { knownMedicationIds.toList() }
        ids.forEach { cancel(it) }
        synchronized(knownLock) { knownMedicationIds.clear() }
    }

    private fun cancelAlarms(medicationId: Long) {
        for (slot in 0 until MedicationSchedule.MAX_DAILY_DOSES) {
            val pending = pendingIntent(medicationId, slot, 0, 0)
            alarmManager?.cancel(pending)
            pending.cancel()
        }
    }

    private fun cancelSnoozes(medicationId: Long) {
        for (slot in 0 until MedicationSchedule.MAX_DAILY_DOSES) {
            cancelSnooze(medicationId, slot)
        }
    }

    private fun cancelNotifications(medicationId: Long) {
        for (slot in 0 until MedicationSchedule.MAX_DAILY_DOSES) {
            ReminderNotifications.cancel(appContext, medicationId, slot)
        }
    }

    private fun schedule(
        medication: io.github.volt997.healthcenter.domain.Medication,
        taken: Set<Pair<Long, Int>>,
        cancelNotifications: Boolean,
    ) {
        synchronized(knownLock) { knownMedicationIds += medication.id }
        cancelAlarms(medication.id)
        if (cancelNotifications) cancelNotifications(medication.id)
        if (!medication.remindersEnabled || medication.isArchived) return
        val occurrences = ReminderSchedule.nextOccurrences(
            medication = medication,
            taken = taken,
            now = ZonedDateTime.now(),
        )
        occurrences.forEach { occurrence ->
            alarmManager?.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                occurrence.triggerAt.toEpochMilli(),
                pendingIntent(
                    medicationId = medication.id,
                    slotIndex = occurrence.slotIndex,
                    dueDateEpochDay = occurrence.dueDate.toEpochDay(),
                    scheduledAtMillis = occurrence.triggerAt.toEpochMilli(),
                ),
            )
        }
    }

    private fun snoozePendingIntent(
        medicationId: Long,
        slotIndex: Int,
        dueDateEpochDay: Long,
        scheduledAtMillis: Long,
    ): PendingIntent {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_DOSE_REMINDER
            data = "healthcenter://snooze/$medicationId/$slotIndex".toUri()
            putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
            putExtra(ReminderReceiver.EXTRA_SLOT_INDEX, slotIndex)
            putExtra(ReminderReceiver.EXTRA_DUE_DATE, dueDateEpochDay)
            putExtra(ReminderReceiver.EXTRA_SCHEDULED_AT, scheduledAtMillis)
            putExtra(ReminderReceiver.EXTRA_SNOOZE, true)
        }
        return PendingIntent.getBroadcast(
            appContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun pendingIntent(
        medicationId: Long,
        slotIndex: Int,
        dueDateEpochDay: Long,
        scheduledAtMillis: Long,
    ): PendingIntent {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_DOSE_REMINDER
            data = "healthcenter://reminder/$medicationId/$slotIndex".toUri()
            putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
            putExtra(ReminderReceiver.EXTRA_SLOT_INDEX, slotIndex)
            putExtra(ReminderReceiver.EXTRA_DUE_DATE, dueDateEpochDay)
            putExtra(ReminderReceiver.EXTRA_SCHEDULED_AT, scheduledAtMillis)
        }
        return PendingIntent.getBroadcast(
            appContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val SNOOZE_DELAY_MILLIS = 10 * 60 * 1000L
    }
}
