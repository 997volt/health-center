package io.github.volt997.healthcenter.data.reminders

import android.app.NotificationManager
import android.provider.Settings
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.domain.AppLanguage
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ReminderNotificationsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Before
    fun cleanChannel() {
        manager.deleteNotificationChannel(ReminderNotifications.CHANNEL_ID)
    }

    @After
    fun restoreLanguage() {
        HealthPreferences(context).setLanguage(AppLanguage.SYSTEM)
        manager.deleteNotificationChannel(ReminderNotifications.CHANNEL_ID)
    }

    @Test
    fun theChannelUsesTheSavedAppLanguage() {
        HealthPreferences(context).setLanguage(AppLanguage.POLISH)

        ReminderNotifications.ensureChannel(context)

        assertThat(manager.getNotificationChannel(ReminderNotifications.CHANNEL_ID)?.name)
            .isEqualTo("Przypomnienia o dawkach")
    }

    @Test
    fun theSettingsIntentTargetsTheChannelWhenItExists() {
        ReminderNotifications.ensureChannel(context)

        val intent = ReminderNotifications.settingsIntent(context)

        assertThat(intent.action).isEqualTo(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        assertThat(intent.getStringExtra(Settings.EXTRA_CHANNEL_ID))
            .isEqualTo(ReminderNotifications.CHANNEL_ID)
    }

    @Test
    fun theSettingsIntentFallsBackToTheAppWhenTheChannelIsMissing() {
        manager.deleteNotificationChannel(ReminderNotifications.CHANNEL_ID)

        val intent = ReminderNotifications.settingsIntent(context)

        assertThat(intent.action).isEqualTo(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        assertThat(intent.getStringExtra(Settings.EXTRA_APP_PACKAGE)).isEqualTo(context.packageName)
    }

    @Test
    fun theChannelIsRecreatedInTheNewLanguage() {
        HealthPreferences(context).setLanguage(AppLanguage.POLISH)
        ReminderNotifications.ensureChannel(context)
        HealthPreferences(context).setLanguage(AppLanguage.ENGLISH)

        ReminderNotifications.ensureChannel(context)

        assertThat(manager.getNotificationChannel(ReminderNotifications.CHANNEL_ID)?.name)
            .isEqualTo("Dose reminders")
    }
}
