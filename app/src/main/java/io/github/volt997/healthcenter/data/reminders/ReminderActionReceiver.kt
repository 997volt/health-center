package io.github.volt997.healthcenter.data.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.data.local.toDomain
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles the two notification actions:
 *
 * - Taken records the dose immediately (the actual tap instant, on the notification's due day).
 * - Snooze schedules one one-off reminder ten minutes later without touching the regular alarm.
 *
 * The receiver is explicit and not exported, and both actions use immutable PendingIntents.
 */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ACTION_TAKEN && action != ACTION_SNOOZE) return
        val pendingResult = goAsync()
        val app = context.applicationContext as? HealthCenterApplication
        if (app == null) {
            pendingResult.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val medicationId = intent.getLongExtra(ReminderReceiver.EXTRA_MEDICATION_ID, -1L)
                val slotIndex = intent.getIntExtra(ReminderReceiver.EXTRA_SLOT_INDEX, -1)
                val dueDate = intent.getLongExtra(ReminderReceiver.EXTRA_DUE_DATE, Long.MIN_VALUE)
                val scheduledAt = intent.getLongExtra(ReminderReceiver.EXTRA_SCHEDULED_AT, 0L)
                if (medicationId <= 0L || slotIndex < 0 || dueDate == Long.MIN_VALUE) {
                    return@launch
                }
                when (action) {
                    ACTION_TAKEN -> recordTaken(context, app, medicationId, slotIndex, dueDate)
                    ACTION_SNOOZE -> {
                        app.reminders.snooze(
                            medicationId = medicationId,
                            slotIndex = slotIndex,
                            dueDateEpochDay = dueDate,
                            scheduledAtMillis = scheduledAt,
                        )
                        ReminderNotifications.cancel(context, medicationId, slotIndex)
                    }
                }
            } catch (error: Exception) {
                Log.e(TAG, "Could not handle a reminder action", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun recordTaken(
        context: Context,
        app: HealthCenterApplication,
        medicationId: Long,
        slotIndex: Int,
        dueDateEpochDay: Long,
    ) {
        val database = app.databaseOrNull() ?: run {
            ReminderNotifications.cancel(context, medicationId, slotIndex)
            return
        }
        val medication = database.medicationDao().medicationById(medicationId)
            ?.toDomain() ?: run {
            ReminderNotifications.cancel(context, medicationId, slotIndex)
            return
        }
        val dueDate = LocalDate.ofEpochDay(dueDateEpochDay)
        val scheduled = slotIndex < medication.dosesOn(dueDate) &&
            (medication.period == io.github.volt997.healthcenter.domain.FrequencyPeriod.DAILY ||
                slotIndex == 0)
        if (!scheduled) {
            ReminderNotifications.cancel(context, medicationId, slotIndex)
            return
        }
        app.medications.mark(
            medicationId = medicationId,
            dueDate = dueDateEpochDay,
            slotIndex = slotIndex,
            takenAt = Instant.now(),
        )
        // Dismiss the reminder and its snooze immediately, before touching the scheduler. A
        // scheduler failure must not leave a notification for a dose that is now recorded.
        ReminderNotifications.cancel(context, medicationId, slotIndex)
        app.reminders.cancelSnooze(medicationId, slotIndex)
        runCatching { app.reminders.reschedule(medicationId) }
            .onFailure { Log.e(TAG, "Could not reschedule after Taken", it) }
    }

    companion object {
        const val ACTION_TAKEN = "io.github.volt997.healthcenter.action.REMINDER_TAKEN"
        const val ACTION_SNOOZE = "io.github.volt997.healthcenter.action.REMINDER_SNOOZE"
        private const val TAG = "ReminderAction"
    }
}
