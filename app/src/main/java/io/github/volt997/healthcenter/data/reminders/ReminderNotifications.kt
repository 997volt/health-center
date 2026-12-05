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
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.volt997.healthcenter.MainActivity
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.HealthPreferences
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
        val localized = localizedContext(context)
        val channel = NotificationChannel(
            CHANNEL_ID,
            localized.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = localized.getString(R.string.reminder_channel_description)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    /** Applies the saved in-app language to the receiver/application context. */
    fun localizedContext(context: Context): Context {
        val systemLocales = context.resources.configuration.locales
        val systemLocale = if (systemLocales.isEmpty) Locale.getDefault() else systemLocales[0]
        val locale = HealthPreferences.readLanguage(context).effectiveLocale(systemLocale)
        val configuration = Configuration(context.resources.configuration).apply {
            setLocales(LocaleList(locale))
        }
        return context.createConfigurationContext(configuration)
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
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        val channel = manager.getNotificationChannel(CHANNEL_ID) ?: return false
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Opens this app's notification settings, or the reminder channel when it exists. */
    fun settingsIntent(context: Context): Intent {
        val channel = NotificationManagerCompat.from(context).getNotificationChannel(CHANNEL_ID)
        return if (channel != null) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID)
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    }

    @SuppressLint("MissingPermission") // canPost() checks POST_NOTIFICATIONS and the channel state.
    fun show(
        context: Context,
        medication: Medication,
        slotIndex: Int,
        dueDateEpochDay: Long,
        scheduledAtMillis: Long,
        snoozed: Boolean = false,
    ) {
        ensureChannel(context)
        if (!canPost(context)) return
        try {
            NotificationManagerCompat.from(context).notify(
                idFor(medication.id, slotIndex),
                createNotification(
                    context = context,
                    medication = medication,
                    slotIndex = slotIndex,
                    dueDateEpochDay = dueDateEpochDay,
                    scheduledAtMillis = scheduledAtMillis,
                    snoozed = snoozed,
                ),
            )
        } catch (_: SecurityException) {
            // The permission changed between the check and notify; the next alarm gets another chance.
        }
    }

    @SuppressLint("MissingPermission")
    fun showTakenConfirmation(
        context: Context,
        medication: Medication,
        slotIndex: Int,
        dueDateEpochDay: Long,
        takenAtMillis: Long,
    ) {
        ensureChannel(context)
        if (!canPost(context)) return
        try {
            NotificationManagerCompat.from(context).notify(
                idFor(medication.id, slotIndex),
                createTakenConfirmation(
                    context = context,
                    medication = medication,
                    slotIndex = slotIndex,
                    dueDateEpochDay = dueDateEpochDay,
                    takenAtMillis = takenAtMillis,
                ),
            )
        } catch (_: SecurityException) {
            // The permission changed between the check and notify.
        }
    }

    internal fun createNotification(
        context: Context,
        medication: Medication,
        slotIndex: Int,
        dueDateEpochDay: Long,
        scheduledAtMillis: Long,
        snoozed: Boolean = false,
    ): Notification {
        val localized = localizedContext(context)
        val locale = localized.resources.configuration.locales.let {
            if (it.isEmpty) Locale.getDefault() else it[0]
        }
        val time = Instant.ofEpochMilli(scheduledAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
        val dose = if (medication.period == io.github.volt997.healthcenter.domain.FrequencyPeriod.DAILY &&
            medication.times > 1
        ) {
            localized.getString(R.string.reminder_notification_dose, slotIndex + 1, medication.times)
        } else {
            null
        }
        val detail = listOfNotNull(
            if (snoozed) localized.getString(R.string.reminder_notification_snoozed) else null,
            medication.dosage,
            dose,
            time,
        ).joinToString(" · ")
        val privateBuilder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(medication.name)
            .setContentText(detail)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .addAction(
                R.drawable.ic_reminder_taken,
                localized.getString(R.string.reminder_action_taken),
                actionIntent(
                    context = context,
                    action = ReminderActionReceiver.ACTION_TAKEN,
                    medicationId = medication.id,
                    slotIndex = slotIndex,
                    dueDateEpochDay = dueDateEpochDay,
                    scheduledAtMillis = scheduledAtMillis,
                ),
            )
            .addAction(
                R.drawable.ic_reminder_snooze,
                localized.getString(R.string.reminder_action_snooze),
                actionIntent(
                    context = context,
                    action = ReminderActionReceiver.ACTION_SNOOZE,
                    medicationId = medication.id,
                    slotIndex = slotIndex,
                    dueDateEpochDay = dueDateEpochDay,
                    scheduledAtMillis = scheduledAtMillis,
                ),
            )
        val publicNotification = publicNotification(context, localized).build()
        privateBuilder.setPublicVersion(publicNotification)
        return privateBuilder.build()
    }

    internal fun createTakenConfirmation(
        context: Context,
        medication: Medication,
        slotIndex: Int,
        dueDateEpochDay: Long,
        takenAtMillis: Long,
    ): Notification {
        val localized = localizedContext(context)
        val locale = localized.resources.configuration.locales.let {
            if (it.isEmpty) Locale.getDefault() else it[0]
        }
        val takenTime = Instant.ofEpochMilli(takenAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
        val privateBuilder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(localized.getString(R.string.reminder_taken_confirmation))
            .setContentText("${medication.name} · $takenTime")
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .addAction(
                R.drawable.ic_reminder_undo,
                localized.getString(R.string.reminder_action_undo),
                actionIntent(
                    context = context,
                    action = ReminderActionReceiver.ACTION_UNDO_TAKEN,
                    medicationId = medication.id,
                    slotIndex = slotIndex,
                    dueDateEpochDay = dueDateEpochDay,
                    scheduledAtMillis = takenAtMillis,
                ),
            )
        privateBuilder.setPublicVersion(publicNotification(context, localized).build())
        return privateBuilder.build()
    }

    private fun publicNotification(
        context: Context,
        localized: Context,
    ): NotificationCompat.Builder = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(localized.getString(R.string.reminder_notification_title))
        .setContentText(localized.getString(R.string.reminder_notification_public))
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setAutoCancel(true)
        .setContentIntent(contentIntent(context))

    fun cancel(context: Context, medicationId: Long, slotIndex: Int) {
        NotificationManagerCompat.from(context).cancel(idFor(medicationId, slotIndex))
    }

    fun idFor(medicationId: Long, slotIndex: Int): Int =
        medicationId.hashCode() * 31 + slotIndex

    private fun actionIntent(
        context: Context,
        action: String,
        medicationId: Long,
        slotIndex: Int,
        dueDateEpochDay: Long,
        scheduledAtMillis: Long,
    ): PendingIntent {
        val intent = Intent(context, ReminderActionReceiver::class.java).apply {
            this.action = action
            data = "healthcenter://reminder-action/$action/$medicationId/$slotIndex".toUri()
            putExtra(ReminderReceiver.EXTRA_MEDICATION_ID, medicationId)
            putExtra(ReminderReceiver.EXTRA_SLOT_INDEX, slotIndex)
            putExtra(ReminderReceiver.EXTRA_DUE_DATE, dueDateEpochDay)
            putExtra(ReminderReceiver.EXTRA_SCHEDULED_AT, scheduledAtMillis)
        }
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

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
