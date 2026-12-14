package io.github.volt997.healthcenter.data.automaticbackup

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.MainActivity
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.reminders.ReminderNotifications
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import io.github.volt997.healthcenter.domain.Medication
import java.time.Instant
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BackupFailureNotifierTest {
    private val application: Application = ApplicationProvider.getApplicationContext()
    private val context: Context = application
    private val notifier = BackupFailureNotifier(context)
    private val manager = application.getSystemService(NotificationManager::class.java)

    @Before
    fun allowNotifications() {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifier.ensureChannel()
        notifier.cancel()
    }

    @Test
    fun repeatedFailuresUseALowPriorityChannelAndOpenSettings() {
        notifier.notifyFailure("The backup folder is unavailable.")

        val channel = manager.getNotificationChannel(BackupFailureNotifier.CHANNEL_ID)
        assertThat(channel.importance).isEqualTo(NotificationManager.IMPORTANCE_LOW)
        val notification = shadowOf(manager).getNotification(BackupFailureNotifier.NOTIFICATION_ID)
        assertThat(notification).isNotNull()
        assertThat(notification.smallIcon.resId).isEqualTo(R.drawable.ic_notification)
        assertThat(requireNotNull(notification.publicVersion).smallIcon.resId)
            .isEqualTo(R.drawable.ic_notification)
        assertThat(notification!!.extras.getCharSequence("android.text").toString())
            .contains("backup folder")
        val intent = shadowOf(notification.contentIntent).savedIntent
        assertThat(intent.component?.className).isEqualTo(MainActivity::class.java.name)
        assertThat(intent.getBooleanExtra(MainActivity.EXTRA_OPEN_SETTINGS, false)).isTrue()
    }

    @Test
    fun theFailureDeepLinkDoesNotOverwriteTheReminderDeepLink() {
        val reminder = ReminderNotifications.createNotification(
            context = context,
            medication = Medication(
                id = 1L,
                name = "Metformin",
                createdAt = Instant.parse("2026-01-01T00:00:00Z"),
                times = 1,
                period = FrequencyPeriod.DAILY,
            ),
            slotIndex = 0,
            dueDateEpochDay = 20_000L,
            scheduledAtMillis = 1_000L,
        )

        notifier.notifyFailure("failed")

        val reminderIntent = shadowOf(reminder.contentIntent).savedIntent
        assertThat(reminderIntent.getBooleanExtra(MainActivity.EXTRA_OPEN_MEDS, false)).isTrue()
        val failure = shadowOf(manager).getNotification(BackupFailureNotifier.NOTIFICATION_ID)!!
        val failureIntent = shadowOf(failure.contentIntent).savedIntent
        assertThat(failureIntent.action).isEqualTo(BackupFailureNotifier.ACTION_OPEN_SETTINGS)
        assertThat(failureIntent.getBooleanExtra(MainActivity.EXTRA_OPEN_SETTINGS, false)).isTrue()
    }

    @Test
    fun noNotificationIsPostedWithoutPermission() {
        shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifier.notifyFailure("failed")

        assertThat(shadowOf(manager).getNotification(BackupFailureNotifier.NOTIFICATION_ID))
            .isNull()
    }

    @Test
    fun cancelRemovesTheNotification() {
        notifier.notifyFailure("failed")
        notifier.cancel()

        assertThat(shadowOf(manager).getNotification(BackupFailureNotifier.NOTIFICATION_ID))
            .isNull()
    }
}
