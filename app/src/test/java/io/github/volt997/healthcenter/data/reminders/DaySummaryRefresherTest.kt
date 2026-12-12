package io.github.volt997.healthcenter.data.reminders

import android.Manifest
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
class DaySummaryRefresherTest {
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

    private suspend fun insertMedication(times: Int): Long =
        application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = times),
        )

    private suspend fun insertDose(
        medicationId: Long,
        slotIndex: Int,
        dueDate: LocalDate = day,
    ) {
        application.database.medicationDao().insertIntake(
            MedicationIntakeEntity(
                medicationId = medicationId,
                dueDate = dueDate.toEpochDay(),
                slotIndex = slotIndex,
                takenAt = 1_000L,
            ),
        )
    }

    @Test
    fun aRefreshUpdatesAPostedSummary() = runBlocking {
        val medicationId = insertMedication(times = 2)
        DaySummaryDelivery(context, application).deliver(day)
        assertThat(
            shadowOf(manager).getNotification(DaySummaryNotifications.NOTIFICATION_ID),
        ).isNotNull()

        insertDose(medicationId, slotIndex = 0)
        DaySummaryRefresher.refresh(context, application, day)

        val notification = shadowOf(manager)
            .getNotification(DaySummaryNotifications.NOTIFICATION_ID)
        assertThat(notification).isNotNull()
        assertThat(notification!!.extras.getCharSequence("android.title").toString())
            .isEqualTo("1 dose not recorded")
    }

    @Test
    fun aRefreshDoesNotRepostADismissedSummary() = runBlocking {
        insertMedication(times = 1)
        DaySummaryDelivery(context, application).deliver(day)
        // A tap (auto-cancel) or a swipe removes the notification but not the posted-day marker.
        DaySummaryNotifications.cancel(context)

        DaySummaryRefresher.refresh(context, application, day)

        assertThat(
            shadowOf(manager).getNotification(DaySummaryNotifications.NOTIFICATION_ID),
        ).isNull()
        assertThat(HealthPreferences.readDaySummaryPostedDay(context)).isNull()
    }

    @Test
    fun aLateDoseClearsTheSummaryForItsDueDay() = runBlocking {
        val medicationId = insertMedication(times = 1)
        DaySummaryDelivery(context, application).deliver(day)
        // Monday's dose is recorded on Tuesday; Tuesday's own dose is still unrecorded.
        insertDose(medicationId, slotIndex = 0, dueDate = day)

        DaySummaryRefresher.refresh(context, application, day.plusDays(1))

        assertThat(
            shadowOf(manager).getNotification(DaySummaryNotifications.NOTIFICATION_ID),
        ).isNull()
        assertThat(HealthPreferences.readDaySummaryPostedDay(context)).isNull()
    }

    @Test
    fun aRefreshClearsAPostedSummaryAfterTheSettingIsDisabled() = runBlocking {
        insertMedication(times = 1)
        DaySummaryDelivery(context, application).deliver(day)
        HealthPreferences(context).setDaySummaryEnabled(false)

        DaySummaryRefresher.refresh(context, application, day)

        assertThat(
            shadowOf(manager).getNotification(DaySummaryNotifications.NOTIFICATION_ID),
        ).isNull()
        assertThat(HealthPreferences.readDaySummaryPostedDay(context)).isNull()
    }

    @Test
    fun aRefreshCancelsTheSummaryWhenEverythingIsRecorded() = runBlocking {
        val medicationId = insertMedication(times = 1)
        DaySummaryDelivery(context, application).deliver(day)

        insertDose(medicationId, slotIndex = 0)
        DaySummaryRefresher.refresh(context, application, day)

        assertThat(
            shadowOf(manager).getNotification(DaySummaryNotifications.NOTIFICATION_ID),
        ).isNull()
        assertThat(HealthPreferences.readDaySummaryPostedDay(context)).isNull()
    }

    @Test
    fun aRefreshNeverPostsASummaryBeforeTheAlarm() = runBlocking {
        insertMedication(times = 1)

        DaySummaryRefresher.refresh(context, application, day)

        assertThat(
            shadowOf(manager).getNotification(DaySummaryNotifications.NOTIFICATION_ID),
        ).isNull()
        assertThat(HealthPreferences.readDaySummaryPostedDay(context)).isNull()
    }

    @Test
    fun aRefreshClearsAStaleSummaryOnceTodayIsComplete() = runBlocking {
        val medicationId = insertMedication(times = 1)
        DaySummaryDelivery(context, application).deliver(day.minusDays(1))
        insertDose(medicationId, slotIndex = 0)

        DaySummaryRefresher.refresh(context, application, day)

        assertThat(
            shadowOf(manager).getNotification(DaySummaryNotifications.NOTIFICATION_ID),
        ).isNull()
        assertThat(HealthPreferences.readDaySummaryPostedDay(context)).isNull()
    }
}
