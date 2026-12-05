package io.github.volt997.healthcenter.data.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.data.local.toDomain
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Fires one scheduled dose reminder, then schedules that slot's next occurrence. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as? HealthCenterApplication
        if (app == null) {
            pendingResult.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val medicationId = intent.getLongExtra(EXTRA_MEDICATION_ID, -1L)
                val slotIndex = intent.getIntExtra(EXTRA_SLOT_INDEX, -1)
                val dueDate = intent.getLongExtra(EXTRA_DUE_DATE, Long.MIN_VALUE)
                val scheduledAt = intent.getLongExtra(EXTRA_SCHEDULED_AT, 0L)
                val snoozed = intent.getBooleanExtra(EXTRA_SNOOZE, false)
                if (medicationId <= 0L || slotIndex < 0 || dueDate == Long.MIN_VALUE) return@launch
                val database = app.databaseOrNull() ?: return@launch
                val medication = database.medicationDao().medicationById(medicationId)
                    ?.toDomain() ?: return@launch
                val due = LocalDate.ofEpochDay(dueDate)
                val isStillScheduled = slotIndex < medication.dosesOn(due) &&
                    (medication.period == io.github.volt997.healthcenter.domain.FrequencyPeriod.DAILY ||
                        slotIndex == 0)
                val taken = database.medicationDao()
                    .intakesForMedication(medicationId)
                    .any { it.dueDate == dueDate && it.slotIndex == slotIndex }
                // Reschedule the next alarm without cancelling this medication's visible
                // notifications. A scheduling failure must not suppress the reminder that
                // just fired; log it and still show the notification.
                runCatching {
                    app.reminders.reschedule(
                        medicationId = medicationId,
                        cancelNotifications = false,
                        cancelSnoozes = false,
                    )
                }.onFailure { error ->
                    Log.e(TAG, "Could not schedule the next dose reminder", error)
                }
                if (isStillScheduled && !taken && medication.remindersEnabled && !medication.isArchived) {
                    ReminderNotifications.show(
                        context = context,
                        medication = medication,
                        slotIndex = slotIndex,
                        dueDateEpochDay = dueDate,
                        scheduledAtMillis = scheduledAt,
                        snoozed = snoozed,
                    )
                }
            } catch (error: Exception) {
                Log.e(TAG, "Could not deliver or reschedule a dose reminder", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_DOSE_REMINDER = "io.github.volt997.healthcenter.action.DOSE_REMINDER"
        const val EXTRA_MEDICATION_ID = "medication_id"
        const val EXTRA_SLOT_INDEX = "slot_index"
        const val EXTRA_DUE_DATE = "due_date"
        const val EXTRA_SCHEDULED_AT = "scheduled_at"
        const val EXTRA_SNOOZE = "snoozed"
        private const val TAG = "ReminderReceiver"
    }
}
