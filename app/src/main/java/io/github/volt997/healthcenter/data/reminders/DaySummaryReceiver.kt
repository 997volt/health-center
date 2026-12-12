package io.github.volt997.healthcenter.data.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.data.HealthPreferences
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Delivers the end-of-day summary for the day named in the alarm and schedules the next one.
 *
 * Scheduling happens in `finally`: a failed database read or notification must not stop tomorrow's
 * alarm from being installed.
 */
class DaySummaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DAY_SUMMARY) return
        val pendingResult = goAsync()
        val app = context.applicationContext as? HealthCenterApplication
        if (app == null) {
            pendingResult.finish()
            return
        }
        val appContext = context.applicationContext
        val targetDay = LocalDate.ofEpochDay(
            intent.getLongExtra(EXTRA_SUMMARY_DAY, LocalDate.now().toEpochDay()),
        )
        CoroutineScope(Dispatchers.IO).launch {
            try {
                DaySummaryDelivery(appContext, app).deliver(targetDay)
            } catch (error: Exception) {
                Log.e(TAG, "Could not deliver the end-of-day summary", error)
            } finally {
                try {
                    if (HealthPreferences.readDaySummarySettings(appContext).enabled) {
                        DaySummaryScheduler(appContext).schedule()
                    }
                } catch (error: Exception) {
                    Log.e(TAG, "Could not schedule the next end-of-day summary", error)
                }
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_DAY_SUMMARY =
            "io.github.volt997.healthcenter.action.DAY_SUMMARY"
        const val EXTRA_SUMMARY_DAY = "summary_day"
        private const val TAG = "DaySummaryReceiver"
    }
}
