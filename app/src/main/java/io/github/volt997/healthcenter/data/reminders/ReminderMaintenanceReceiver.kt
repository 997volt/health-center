package io.github.volt997.healthcenter.data.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.volt997.healthcenter.HealthCenterApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Rebuilds every alarm after a reboot or a wall-clock/time-zone change. */
class ReminderMaintenanceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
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
                app.reminders.rescheduleAll()
            } catch (error: Exception) {
                Log.e(TAG, "Could not reschedule reminders", error)
            }
            try {
                DaySummaryScheduler(app).ensureScheduled()
            } catch (error: Exception) {
                Log.e(TAG, "Could not reschedule the end-of-day summary", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "ReminderMaintenance"
    }
}
