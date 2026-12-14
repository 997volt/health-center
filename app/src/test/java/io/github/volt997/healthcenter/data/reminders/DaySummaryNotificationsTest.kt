package io.github.volt997.healthcenter.data.reminders

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.MainActivity
import io.github.volt997.healthcenter.R
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.DaySummary
import io.github.volt997.healthcenter.domain.MissingDose
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DaySummaryNotificationsTest {
    private val application: Application = ApplicationProvider.getApplicationContext()
    private val context: Context = application
    private val manager = application.getSystemService(NotificationManager::class.java)

    private val summary = DaySummary(
        date = LocalDate.of(2026, 12, 7),
        medications = listOf(
            MissingDose(1L, "Metformin", missing = 2, scheduled = 2),
            MissingDose(2L, "Vitamin D", missing = 1, scheduled = 1),
        ),
    )

    @Before
    fun setUp() {
        HealthPreferences(context).setLanguage(AppLanguage.SYSTEM)
        HealthPreferences.clearDaySummaryPosted(context)
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        manager.deleteNotificationChannel(DaySummaryNotifications.CHANNEL_ID)
        DaySummaryNotifications.ensureChannel(context)
        DaySummaryNotifications.cancel(context)
    }

    @After
    fun tearDown() {
        HealthPreferences(context).setLanguage(AppLanguage.SYSTEM)
        HealthPreferences.clearDaySummaryPosted(context)
        DaySummaryNotifications.cancel(context)
        manager.deleteNotificationChannel(DaySummaryNotifications.CHANNEL_ID)
    }

    @Test
    fun theChannelUsesTheSavedAppLanguage() {
        HealthPreferences(context).setLanguage(AppLanguage.POLISH)

        DaySummaryNotifications.ensureChannel(context)

        assertThat(manager.getNotificationChannel(DaySummaryNotifications.CHANNEL_ID)?.name)
            .isEqualTo("Podsumowanie dnia")
    }

    @Test
    fun theNotificationStatesTheDoseCountAndNamesEachMedication() {
        val notification = DaySummaryNotifications.createNotification(context, summary, now = summary.date)

        assertThat(notification.extras.getCharSequence("android.title").toString())
            .isEqualTo("3 doses not recorded")
        assertThat(notification.smallIcon.resId).isEqualTo(R.drawable.ic_notification)
        assertThat(notification.extras.getCharSequence("android.text").toString())
            .isEqualTo("Metformin, Vitamin D")
        val bigText = notification.extras.getCharSequence("android.bigText").toString()
        assertThat(bigText).contains("Monday, 7 December")
        assertThat(bigText).contains("Metformin — 2 doses")
        assertThat(bigText).contains("Vitamin D — 1 dose")
        assertThat(bigText).contains("Tap to open Meds.")
    }

    @Test
    fun thePublicVersionNeverNamesAMedication() {
        val notification = DaySummaryNotifications.createNotification(context, summary, now = summary.date)

        val public = requireNotNull(notification.publicVersion)
        assertThat(public.smallIcon.resId).isEqualTo(R.drawable.ic_notification)
        assertThat(public.extras.getCharSequence("android.title").toString())
            .isEqualTo("Dose summary")
        assertThat(public.extras.getCharSequence("android.text").toString())
            .isEqualTo("Open Health Center to review your medications.")
        assertThat(public.extras.getCharSequence("android.text").toString())
            .doesNotContain("Metformin")
    }

    @Test
    fun tappingOpensTheMedsTab() {
        val notification = DaySummaryNotifications.createNotification(context, summary, now = summary.date)

        val intent = shadowOf(notification.contentIntent).savedIntent

        assertThat(intent.component?.className).isEqualTo(MainActivity::class.java.name)
        assertThat(intent.getBooleanExtra(MainActivity.EXTRA_OPEN_MEDS, false)).isTrue()
        assertThat(intent.action)
            .isEqualTo("io.github.volt997.healthcenter.action.OPEN_MEDS_SUMMARY")
    }

    @Test
    fun aLongListCollapsesToThreeNamesAndACount() {
        val many = summary.copy(
            medications = (1..5).map { index ->
                MissingDose(index.toLong(), "Medication $index", missing = 1, scheduled = 1)
            },
        )

        val notification = DaySummaryNotifications.createNotification(context, many, now = many.date)

        assertThat(notification.extras.getCharSequence("android.text").toString())
            .isEqualTo("Medication 1, Medication 2, Medication 3 and 2 more")
        assertThat(notification.extras.getCharSequence("android.bigText").toString())
            .contains("Medication 5 — 1 dose")
    }

    @Test
    fun aSingleDoseUsesTheSingularTitleAndLine() {
        val one = summary.copy(
            medications = listOf(MissingDose(1L, "Metformin", missing = 1, scheduled = 1)),
        )

        val notification = DaySummaryNotifications.createNotification(
            context,
            one,
            now = one.date,
        )

        assertThat(notification.extras.getCharSequence("android.title").toString())
            .isEqualTo("1 dose not recorded")
        assertThat(notification.extras.getCharSequence("android.bigText").toString())
            .contains("Metformin — 1 dose")
    }

    @Test
    fun aSummaryDeliveredOnAnotherDayNamesTheDayInTheCollapsedText() {
        val notification = DaySummaryNotifications.createNotification(
            context,
            summary,
            now = summary.date.plusDays(1),
        )

        val content = notification.extras.getCharSequence("android.text").toString()
        val expectedDay = summary.date.format(
            DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US),
        )
        assertThat(content).startsWith(expectedDay)
        assertThat(content).contains("Metformin")
    }

    @Test
    fun theAlertFlagIsOnlySetForASameDayRefresh() {
        val quiet = DaySummaryNotifications.createNotification(
            context,
            summary,
            now = summary.date,
            alertAgain = false,
        )
        val fresh = DaySummaryNotifications.createNotification(
            context,
            summary,
            now = summary.date,
            alertAgain = true,
        )

        assertThat(quiet.flags and Notification.FLAG_ONLY_ALERT_ONCE)
            .isNotEqualTo(0)
        assertThat(fresh.flags and Notification.FLAG_ONLY_ALERT_ONCE)
            .isEqualTo(0)
    }

    @Test
    fun polishContentUsesPolishPlurals() {
        HealthPreferences(context).setLanguage(AppLanguage.POLISH)
        val polish = summary.copy(
            medications = listOf(
                MissingDose(1L, "Metformina", missing = 2, scheduled = 2),
                MissingDose(2L, "Witamina D", missing = 1, scheduled = 1),
            ),
        )

        val notification = DaySummaryNotifications.createNotification(
            context,
            polish,
            now = polish.date,
        )

        assertThat(notification.extras.getCharSequence("android.title").toString())
            .isEqualTo("3 niezapisane dawki")
        val bigText = notification.extras.getCharSequence("android.bigText").toString()
        assertThat(bigText).contains("Metformina — 2 dawki")
        assertThat(bigText).contains("Witamina D — 1 dawka")
    }

    @Test
    fun polishNamesUseTheDisplayLanguageOrder() {
        HealthPreferences(context).setLanguage(AppLanguage.POLISH)
        val polish = summary.copy(
            medications = listOf(
                MissingDose(1L, "Zyrtec", missing = 1, scheduled = 1),
                MissingDose(2L, "Łosoś", missing = 1, scheduled = 1),
            ),
        )

        val notification = DaySummaryNotifications.createNotification(
            context,
            polish,
            now = polish.date,
        )

        val bigText = notification.extras.getCharSequence("android.bigText").toString()
        assertThat(bigText.indexOf("Łosoś")).isLessThan(bigText.indexOf("Zyrtec"))
    }

    @Test
    fun moreThanSixMedicationsAreCapped() {
        val eight = summary.copy(
            medications = (1..8).map { index ->
                MissingDose(index.toLong(), "Medication $index", missing = 1, scheduled = 1)
            },
        )

        val notification = DaySummaryNotifications.createNotification(
            context,
            eight,
            now = eight.date,
        )

        val bigText = notification.extras.getCharSequence("android.bigText").toString()
        assertThat(bigText).contains("Medication 6 — 1 dose")
        assertThat(bigText).doesNotContain("Medication 7")
        assertThat(bigText).contains("and 2 more")
        assertThat(notification.extras.getCharSequence("android.text").toString())
            .isEqualTo("Medication 1, Medication 2, Medication 3 and 5 more")
    }

    @Test
    fun settingsOpenTheSummaryChannelWhenItExists() {
        val intent = DaySummaryNotifications.settingsIntent(context)

        assertThat(intent.action)
            .isEqualTo(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        assertThat(intent.getStringExtra(android.provider.Settings.EXTRA_CHANNEL_ID))
            .isEqualTo(DaySummaryNotifications.CHANNEL_ID)
    }

    @Test
    fun postingIsRefusedWithoutTheNotificationPermission() {
        shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        assertThat(DaySummaryNotifications.canPost(context)).isFalse()
        DaySummaryNotifications.show(context, summary)
        assertThat(shadowOf(manager).getNotification(DaySummaryNotifications.NOTIFICATION_ID))
            .isNull()
    }
}
