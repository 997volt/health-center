package io.github.volt997.healthcenter.data.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.data.local.MedicationEntity
import io.github.volt997.healthcenter.data.local.MedicationIntakeEntity
import io.github.volt997.healthcenter.domain.AppLanguage
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DaySummaryDeliveryTest {
    private val application: HealthCenterApplication = ApplicationProvider.getApplicationContext()
    private val context: Context = application
    private val manager = application.getSystemService(NotificationManager::class.java)
    private val day = LocalDate.of(2026, 12, 7)

    @Before
    fun setUp() {
        HealthPreferences(context).setLanguage(AppLanguage.SYSTEM)
        HealthPreferences(context).setDaySummaryEnabled(true)
        HealthPreferences.clearDaySummaryPosted(context)
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        DaySummaryNotifications.ensureChannel(context)
        DaySummaryNotifications.cancel(context)
    }

    @After
    fun tearDown() {
        HealthPreferences(context).setDaySummaryEnabled(false)
        HealthPreferences(context).setLanguage(AppLanguage.SYSTEM)
        HealthPreferences.clearDaySummaryPosted(context)
        DaySummaryNotifications.cancel(context)
        manager.deleteNotificationChannel(DaySummaryNotifications.CHANNEL_ID)
    }

    @Test
    fun deliveryPostsOneSummaryAndRemembersTheDay() = runBlocking {
        application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 2),
        )

        val posted = DaySummaryDelivery(context, application).deliver(day)

        assertThat(posted).isTrue()
        assertThat(HealthPreferences.readDaySummaryPostedDay(context)).isEqualTo(day)
        val notification = shadowOf(manager)
            .getNotification(DaySummaryNotifications.NOTIFICATION_ID)
        assertThat(notification).isNotNull()
        assertThat(notification!!.extras.getCharSequence("android.title").toString())
            .isEqualTo("2 doses not recorded")
    }

    @Test
    fun aNewDayIsPostedAsAFreshAlertAndASameDayRefreshStaysQuiet() = runBlocking {
        application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 1),
        )
        val delivery = DaySummaryDelivery(context, application)

        delivery.deliver(day)
        val first = shadowOf(manager)
            .getNotification(DaySummaryNotifications.NOTIFICATION_ID)!!
        assertThat(first.flags and Notification.FLAG_ONLY_ALERT_ONCE).isEqualTo(0)

        delivery.deliver(day)
        val sameDay = shadowOf(manager)
            .getNotification(DaySummaryNotifications.NOTIFICATION_ID)!!
        assertThat(sameDay.flags and Notification.FLAG_ONLY_ALERT_ONCE).isNotEqualTo(0)

        delivery.deliver(day.plusDays(1))
        val nextDay = shadowOf(manager)
            .getNotification(DaySummaryNotifications.NOTIFICATION_ID)!!
        assertThat(nextDay.flags and Notification.FLAG_ONLY_ALERT_ONCE).isEqualTo(0)
    }

    @Test
    fun deliveryCancelsTheSummaryWhenEverythingIsRecorded() = runBlocking {
        val medicationId = application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 1),
        )
        application.database.medicationDao().insertIntake(
            MedicationIntakeEntity(
                medicationId = medicationId,
                dueDate = day.toEpochDay(),
                slotIndex = 0,
                takenAt = 1_000L,
            ),
        )

        val posted = DaySummaryDelivery(context, application).deliver(day)

        assertThat(posted).isFalse()
        assertThat(HealthPreferences.readDaySummaryPostedDay(context)).isNull()
        assertThat(
            shadowOf(manager).getNotification(DaySummaryNotifications.NOTIFICATION_ID),
        ).isNull()
    }

    @Test
    fun deliveryDoesNothingWhenTheSettingIsOff() = runBlocking {
        application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 1),
        )
        HealthPreferences(context).setDaySummaryEnabled(false)

        val posted = DaySummaryDelivery(context, application).deliver(day)

        assertThat(posted).isFalse()
        assertThat(
            shadowOf(manager).getNotification(DaySummaryNotifications.NOTIFICATION_ID),
        ).isNull()
    }

    @Test
    fun deliveryDoesNotPostWithoutPermission() = runBlocking {
        application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 1),
        )
        shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val posted = DaySummaryDelivery(context, application).deliver(day)

        assertThat(posted).isFalse()
        assertThat(
            shadowOf(manager).getNotification(DaySummaryNotifications.NOTIFICATION_ID),
        ).isNull()
    }
}
