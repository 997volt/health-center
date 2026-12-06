package io.github.volt997.healthcenter.data.automaticbackup

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import io.github.volt997.healthcenter.MainActivity
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.reminders.ReminderNotifications

/** Low-priority, update-in-place notification when automatic backups keep failing. */
class BackupFailureNotifier(context: Context) : AutomaticBackupFailureNotifier {
    private val appContext = context.applicationContext

    fun ensureChannel() {
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
        val localized = ReminderNotifications.localizedContext(appContext)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                localized.getString(R.string.automatic_backup_failure_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = localized.getString(
                    R.string.automatic_backup_failure_channel_description,
                )
                setShowBadge(false)
            },
        )
    }

    @SuppressLint("MissingPermission") // canPost() checks POST_NOTIFICATIONS and the channel state.
    override fun notifyFailure(message: String) {
        ensureChannel()
        if (!canNotify()) return
        val localized = ReminderNotifications.localizedContext(appContext)
        val public = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(localized.getString(R.string.automatic_backup_failure_title))
            .setContentText(localized.getString(R.string.automatic_backup_failure_text))
            .setAutoCancel(true)
            .setContentIntent(openSettingsIntent())
            .build()
        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(localized.getString(R.string.automatic_backup_failure_title))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openSettingsIntent())
            .setPublicVersion(public)
        NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, builder.build())
    }

    override fun cancel() {
        NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID)
    }

    fun canNotify(): Boolean {
        ensureChannel()
        if (
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val manager = NotificationManagerCompat.from(appContext)
        if (!manager.areNotificationsEnabled()) return false
        val channel = manager.getNotificationChannel(CHANNEL_ID) ?: return false
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Opens the failure channel when notifications are available, otherwise the app page. */
    fun settingsIntent(context: Context = appContext): Intent {
        val permissionGranted =
            android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU ||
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

    private fun openSettingsIntent(): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java)
            .setAction(ACTION_OPEN_SETTINGS)
            .setData("healthcenter://automatic-backup/failure".toUri())
            .putExtra(MainActivity.EXTRA_OPEN_SETTINGS, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_OPEN_SETTINGS =
            "io.github.volt997.healthcenter.action.OPEN_AUTOMATIC_BACKUP_SETTINGS"
        const val CHANNEL_ID = "automatic_backup_failures"
        const val NOTIFICATION_ID = 0xBA_C4
    }
}
