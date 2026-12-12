package io.github.volt997.healthcenter.data.reminders

import android.content.Context
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.data.HealthPreferences
import java.time.LocalDate

/**
 * The receiver's body, split out so a Robolectric test can deliver one day without broadcasting.
 *
 * Delivery posts the summary for [LocalDate] when the setting is on, at least one dose is missing
 * and notifications can post; otherwise it clears the notification. The posted day is remembered
 * so a later dose write can refresh or cancel that exact notification.
 */
internal class DaySummaryDelivery(
    context: Context,
    private val app: HealthCenterApplication,
) {
    private val context = context.applicationContext

    suspend fun deliver(day: LocalDate): Boolean {
        if (!HealthPreferences.readDaySummarySettings(context).enabled) {
            cancel()
            return false
        }
        val summary = readDaySummary(app, day) ?: return false
        val previouslyPosted = HealthPreferences.readDaySummaryPostedDay(context)
        return if (!summary.isEmpty && DaySummaryNotifications.canPost(context)) {
            // A new day replaces the previous notification and should alert; a refresh of the
            // same day stays quiet.
            DaySummaryNotifications.show(
                context = context,
                summary = summary,
                alertAgain = previouslyPosted != day,
            )
            HealthPreferences.markDaySummaryPosted(context, day)
            true
        } else {
            cancel()
            false
        }
    }

    private fun cancel() {
        DaySummaryNotifications.cancel(context)
        HealthPreferences.clearDaySummaryPosted(context)
    }
}
