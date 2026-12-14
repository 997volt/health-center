package io.github.volt997.healthcenter.data.reminders

import android.app.NotificationManager
import android.os.Looper
import android.provider.Settings
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import io.github.volt997.healthcenter.domain.Medication
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalTime
import org.robolectric.Shadows.shadowOf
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
    fun remindersHaveTakenAndSnoozeActionsButThePublicVersionDoesNot() {
        val medication = Medication(
            id = 8L,
            name = "Metformin",
            createdAt = Instant.parse("2026-01-01T00:00:00Z"),
            times = 2,
            period = FrequencyPeriod.DAILY,
        )

        val notification = ReminderNotifications.createNotification(
            context = context,
            medication = medication,
            slotIndex = 1,
            dueDateEpochDay = 20_000L,
            scheduledAtMillis = 1_000L,
        )

        assertThat(notification.actions.map { it.title.toString() })
            .containsExactly("Taken", "Snooze ~10 min")
            .inOrder()
        assertThat(notification.smallIcon.resId).isEqualTo(R.drawable.ic_notification)
        assertThat(notification.publicVersion.smallIcon.resId).isEqualTo(R.drawable.ic_notification)
        val taken = shadowOf(notification.actions.first().actionIntent).savedIntent
        assertThat(taken.component?.className)
            .isEqualTo(ReminderActionReceiver::class.java.name)
        assertThat(taken.action).isEqualTo(ReminderActionReceiver.ACTION_TAKEN)
        assertThat(taken.getIntExtra(ReminderReceiver.EXTRA_SLOT_INDEX, -1)).isEqualTo(1)
        assertThat(notification.publicVersion.actions).isNull()
    }

    @Test
    fun aSnoozedReminderAndATakenConfirmationHaveTheirOwnCopy() {
        val medication = Medication(
            id = 9L,
            name = "Metformin",
            createdAt = Instant.parse("2026-01-01T00:00:00Z"),
            times = 1,
        )

        val snoozed = ReminderNotifications.createNotification(
            context = context,
            medication = medication,
            slotIndex = 0,
            dueDateEpochDay = 20_000L,
            scheduledAtMillis = 1_000L,
            snoozed = true,
        )
        assertThat(snoozed.extras.getCharSequence("android.text").toString()).contains("Snoozed")
        assertThat(snoozed.smallIcon.resId).isEqualTo(R.drawable.ic_notification)

        val confirmation = ReminderNotifications.createTakenConfirmation(
            context = context,
            medication = medication,
            slotIndex = 0,
            dueDateEpochDay = 20_000L,
            takenAtMillis = 1_000L,
        )
        assertThat(confirmation.actions.map { it.title.toString() }).containsExactly("Undo")
        assertThat(confirmation.smallIcon.resId).isEqualTo(R.drawable.ic_notification)
        assertThat(confirmation.publicVersion.actions).isNull()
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
