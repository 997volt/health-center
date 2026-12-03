package io.github.volt997.healthcenter.data.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.volt997.healthcenter.MainActivity
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.domain.Medication
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Local reminder notifications. The channel is created at application start; the notification
 * itself is private on the lock screen, with a generic public version so a medication name is not
 * exposed on a locked device.
 */
object ReminderNotifications {
    const val CHANNEL_ID = "dose_reminders"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.reminder_channel_description)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission") // canPost() checks POST_NOTIFICATIONS and the channel state.
    fun show(
        context: Context,
        medication: Medication,
        slotIndex: Int,
        dueDateEpochDay: Long,
        scheduledAtMillis: Long,
    ) {
        if (!canPost(context)) return
        val locale = context.resources.configuration.locales.let {
            if (it.isEmpty) Locale.getDefault() else it[0]
        }
        val time = Instant.ofEpochMilli(scheduledAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
        val dose = if (medication.period == io.github.volt997.healthcenter.domain.FrequencyPeriod.DAILY &&
            medication.times > 1
        ) {
            context.getString(R.string.reminder_notification_dose, slotIndex + 1, medication.times)
        } else {
            null
        }
        val detail = listOfNotNull(medication.dosage, dose, time).joinToString(" · ")
        val privateBuilder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(medication.name)
            .setContentText(detail)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
        val publicNotification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.reminder_notification_title))
            .setContentText(context.getString(R.string.reminder_notification_public))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .build()
        privateBuilder.setPublicVersion(publicNotification)
        try {
            NotificationManagerCompat.from(context)
                .notify(idFor(medication.id, slotIndex), privateBuilder.build())
        } catch (_: SecurityException) {
            // The permission changed between the check and notify; the next alarm gets another chance.
        }
    }

    fun cancel(context: Context, medicationId: Long, slotIndex: Int) {
        NotificationManagerCompat.from(context).cancel(idFor(medicationId, slotIndex))
    }

    fun idFor(medicationId: Long, slotIndex: Int): Int =
        medicationId.hashCode() * 31 + slotIndex

    private fun contentIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_MEDS, true)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
