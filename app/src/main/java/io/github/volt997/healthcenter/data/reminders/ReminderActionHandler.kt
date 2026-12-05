package io.github.volt997.healthcenter.data.reminders

import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.local.toDomain
import java.time.Instant
import java.time.LocalDate

/** Testable implementation of the two reminder notification actions. */
internal class ReminderActionHandler(
    private val context: Context,
    private val app: HealthCenterApplication,
) {
    suspend fun handle(intent: Intent): Boolean {
        val action = intent.action
        if (action != ReminderActionReceiver.ACTION_TAKEN &&
            action != ReminderActionReceiver.ACTION_SNOOZE
        ) {
            return false
        }
        val medicationId = intent.getLongExtra(ReminderReceiver.EXTRA_MEDICATION_ID, -1L)
        val slotIndex = intent.getIntExtra(ReminderReceiver.EXTRA_SLOT_INDEX, -1)
        val dueDate = intent.getLongExtra(ReminderReceiver.EXTRA_DUE_DATE, Long.MIN_VALUE)
        val scheduledAt = intent.getLongExtra(ReminderReceiver.EXTRA_SCHEDULED_AT, 0L)
        if (medicationId <= 0L || slotIndex < 0 || dueDate == Long.MIN_VALUE) {
            return false
        }
        return when (action) {
            ReminderActionReceiver.ACTION_TAKEN -> recordTaken(
                medicationId = medicationId,
                slotIndex = slotIndex,
                dueDateEpochDay = dueDate,
            )

            ReminderActionReceiver.ACTION_SNOOZE -> {
                app.reminders.snooze(
                    medicationId = medicationId,
                    slotIndex = slotIndex,
                    dueDateEpochDay = dueDate,
                    scheduledAtMillis = scheduledAt,
                )
                ReminderNotifications.cancel(context, medicationId, slotIndex)
                true
            }

            else -> false
        }
    }

    private suspend fun recordTaken(
        medicationId: Long,
        slotIndex: Int,
        dueDateEpochDay: Long,
    ): Boolean {
        val database = app.databaseOrNull() ?: run {
            ReminderNotifications.cancel(context, medicationId, slotIndex)
            return false
        }
        val medication = database.medicationDao().medicationById(medicationId)
            ?.toDomain() ?: run {
            ReminderNotifications.cancel(context, medicationId, slotIndex)
            return false
        }
        val dueDate = LocalDate.ofEpochDay(dueDateEpochDay)
        val scheduled = slotIndex < medication.dosesOn(dueDate) &&
            (medication.period == io.github.volt997.healthcenter.domain.FrequencyPeriod.DAILY ||
                slotIndex == 0)
        if (!scheduled) {
            ReminderNotifications.cancel(context, medicationId, slotIndex)
            return false
        }
        app.medications.mark(
            medicationId = medicationId,
            dueDate = dueDateEpochDay,
            slotIndex = slotIndex,
            takenAt = Instant.now(),
        )
        // Dismiss immediately; a scheduler failure must not leave a reminder for a taken dose.
        ReminderNotifications.cancel(context, medicationId, slotIndex)
        app.reminders.cancelSnooze(medicationId, slotIndex)
        runCatching { app.reminders.reschedule(medicationId) }
            .onFailure { Log.e(TAG, "Could not reschedule after Taken", it) }
        runCatching {
            Toast.makeText(
                ReminderNotifications.localizedContext(context),
                R.string.reminder_taken_confirmation,
                Toast.LENGTH_SHORT,
            ).show()
        }
        return true
    }

    private companion object {
        const val TAG = "ReminderAction"
    }
}
