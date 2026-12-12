package io.github.volt997.healthcenter.data.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import io.github.volt997.healthcenter.MainActivity
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.DaySummary
import io.github.volt997.healthcenter.domain.MissingDose
import java.text.Collator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The single end-of-day notification: one summary for every medication with unrecorded doses,
 * replacing yesterday's notification rather than stacking.
 *
 * The unlocked content names medications and counts; the public lock-screen version is generic, so
 * a locked phone never leaks a medication name. Tapping opens Meds through the same
 * `EXTRA_OPEN_MEDS` route the dose reminders use.
 */
object DaySummaryNotifications {
    const val CHANNEL_ID = "dose_summary"
    const val NOTIFICATION_ID = 0xDA11

    private const val MAX_MEDICATION_LINES = 6
    private const val MAX_COLLAPSED_NAMES = 3
    private const val ACTION_OPEN_MEDS =
        "io.github.volt997.healthcenter.action.OPEN_MEDS_SUMMARY"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val localized = ReminderNotifications.localizedContext(context)
        val channel = NotificationChannel(
            CHANNEL_ID,
            localized.getString(R.string.day_summary_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = localized.getString(R.string.day_summary_channel_description)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean {
        ensureChannel(context)
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        val channel = manager.getNotificationChannel(CHANNEL_ID) ?: return false
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Opens this app's notification settings, or the summary channel when it exists. */
    fun settingsIntent(context: Context): Intent {
        ensureChannel(context)
        val permissionGranted =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
        val channel = if (permissionGranted) {
            context.getSystemService(NotificationManager::class.java)
                ?.getNotificationChannel(CHANNEL_ID)
        } else {
            null
        }
        return if (channel != null) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID)
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    }

    /**
     * [alertAgain] is true for a new day's summary and false for a same-day refresh: a refresh
     * keeps `setOnlyAlertOnce` so it does not buzz twice, while a fresh day cancels the old
     * notification and posts one that can alert. [now] is the delivery day, used to make a
     * post-midnight summary say which day it covers.
     */
    @SuppressLint("MissingPermission") // canPost() checks POST_NOTIFICATIONS and the channel state.
    fun show(
        context: Context,
        summary: DaySummary,
        alertAgain: Boolean = false,
        now: LocalDate = LocalDate.now(),
    ) {
        ensureChannel(context)
        if (!canPost(context)) return
        try {
            val manager = NotificationManagerCompat.from(context)
            if (alertAgain) manager.cancel(NOTIFICATION_ID)
            manager.notify(
                NOTIFICATION_ID,
                createNotification(context, summary, now, alertAgain),
            )
        } catch (_: SecurityException) {
            // The permission changed between the check and notify; the next write retries.
        }
    }

    internal fun createNotification(
        context: Context,
        summary: DaySummary,
        now: LocalDate = LocalDate.now(),
        alertAgain: Boolean = false,
    ): Notification {
        val localized = ReminderNotifications.localizedContext(context)
        val locale = localized.resources.configuration.locales.let {
            if (it.isEmpty) Locale.getDefault() else it[0]
        }
        val collator = Collator.getInstance(locale)
        val medications = summary.medications.sortedWith(
            compareByDescending<MissingDose> { it.missing }
                .thenComparator { first, second ->
                    collator.compare(first.medicationName, second.medicationName)
                },
        )
        val title = localized.resources.getQuantityString(
            R.plurals.day_summary_title,
            summary.total,
            summary.total,
        )
        val dateLine = summary.date.format(
            DateTimeFormatter.ofPattern("EEEE, d MMMM", locale),
        )
        val lines = medications.take(MAX_MEDICATION_LINES).map { missed ->
            localized.resources.getQuantityString(
                R.plurals.day_summary_medication_line,
                missed.missing,
                missed.medicationName,
                missed.missing,
            )
        }.toMutableList()
        if (medications.size > MAX_MEDICATION_LINES) {
            val remaining = medications.size - MAX_MEDICATION_LINES
            lines += localized.resources.getQuantityString(
                R.plurals.day_summary_more,
                remaining,
                remaining,
            )
        }
        val bigText = (
            listOf(dateLine) +
                lines +
                localized.getString(R.string.day_summary_tap_hint)
            ).joinToString("\n")

        val collapsedNames = medications
            .take(MAX_COLLAPSED_NAMES)
            .joinToString(", ") { it.medicationName }
        val baseContentText = if (medications.size > MAX_COLLAPSED_NAMES) {
            val remaining = medications.size - MAX_COLLAPSED_NAMES
            collapsedNames + " " + localized.resources.getQuantityString(
                R.plurals.day_summary_more,
                remaining,
                remaining,
            )
        } else {
            collapsedNames
        }
        // A summary delivered after midnight must not read as if it were for the new day.
        val contentText = if (summary.date != now) {
            val shortDate = summary.date.format(
                DateTimeFormatter.ofPattern("EEE, d MMM", locale),
            )
            localized.getString(
                R.string.day_summary_dated_content,
                shortDate,
                baseContentText,
            )
        } else {
            baseContentText
        }

        val publicNotification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(localized.getString(R.string.day_summary_public_title))
            .setContentText(localized.getString(R.string.day_summary_public_text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .build()

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(!alertAgain)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .setPublicVersion(publicNotification)
            .build()
    }

    /** True while the summary notification with [NOTIFICATION_ID] is still in the shade. */
    fun isShowing(context: Context): Boolean =
        NotificationManagerCompat.from(context).activeNotifications
            .any { it.id == NOTIFICATION_ID }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    private fun contentIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_MEDS
            data = "healthcenter://day-summary/open".toUri()
            putExtra(MainActivity.EXTRA_OPEN_MEDS, true)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        return PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
