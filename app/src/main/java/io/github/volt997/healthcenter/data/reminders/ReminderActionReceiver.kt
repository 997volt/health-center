package io.github.volt997.healthcenter.data.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.volt997.healthcenter.HealthCenterApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles the two notification actions:
 *
 * - Taken records the dose immediately (the actual tap instant, on the notification's due day).
 * - Snooze schedules one one-off reminder roughly ten minutes later without touching the regular
 *   alarm.
 *
 * The receiver is explicit and not exported, and both actions use immutable PendingIntents.
 */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TAKEN &&
            intent.action != ACTION_SNOOZE &&
            intent.action != ACTION_UNDO_TAKEN
        ) {
            return
        }
        val pendingResult = goAsync()
        val app = context.applicationContext as? HealthCenterApplication
        if (app == null) {
            pendingResult.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderActionHandler(context, app).handle(intent)
            } catch (error: Exception) {
                Log.e(TAG, "Could not handle a reminder action", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TAKEN = "io.github.volt997.healthcenter.action.REMINDER_TAKEN"
        const val ACTION_SNOOZE = "io.github.volt997.healthcenter.action.REMINDER_SNOOZE"
        const val ACTION_UNDO_TAKEN = "io.github.volt997.healthcenter.action.REMINDER_UNDO_TAKEN"
        private const val TAG = "ReminderAction"
    }
}
