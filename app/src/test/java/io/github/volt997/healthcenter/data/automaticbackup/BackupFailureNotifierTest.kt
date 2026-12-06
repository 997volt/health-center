package io.github.volt997.healthcenter.data.automaticbackup

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.MainActivity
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
        assertThat(notification!!.extras.getCharSequence("android.text").toString())
            .contains("backup folder")
        val intent = shadowOf(notification.contentIntent).savedIntent
        assertThat(intent.component?.className).isEqualTo(MainActivity::class.java.name)
        assertThat(intent.getBooleanExtra(MainActivity.EXTRA_OPEN_SETTINGS, false)).isTrue()
    }

    @Test
    fun cancelRemovesTheNotification() {
        notifier.notifyFailure("failed")
        notifier.cancel()

        assertThat(shadowOf(manager).getNotification(BackupFailureNotifier.NOTIFICATION_ID))
            .isNull()
    }
}
