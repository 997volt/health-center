package io.github.volt997.healthcenter.ui

import android.app.AlarmManager
import android.net.Uri
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.data.BackupImportCounts
import io.github.volt997.healthcenter.data.BackupService
import io.github.volt997.healthcenter.data.HealthPreferences
import io.github.volt997.healthcenter.data.MedicationRepository
import io.github.volt997.healthcenter.data.local.HealthDatabase
import io.github.volt997.healthcenter.data.local.MedicationEntity
import io.github.volt997.healthcenter.data.local.MedicationIntakeEntity
import io.github.volt997.healthcenter.data.reminders.DaySummaryScheduler
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.BackupContainer
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationIntake
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Medication behaviour that lives in or next to the ViewModel: the double-write guard, the day a
 * dose belongs to, and the display-language ordering of the list.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HealthViewModelTest {
    private val application: HealthCenterApplication =
        ApplicationProvider.getApplicationContext()
    private val viewModel = HealthViewModel(application)

    @After
    fun disableDaySummary() {
        HealthPreferences(application).setDaySummaryEnabled(false)
        DaySummaryScheduler(application).cancel()
    }

    private suspend fun awaitIntake(
        medicationId: Long,
        predicate: (MedicationIntake) -> Boolean = { true },
    ): MedicationIntake {
        repeat(100) {
            shadowOf(Looper.getMainLooper()).idle()
            val intake = application.medications.intakes
                .first { rows -> rows.any { it.medicationId == medicationId } }
                .firstOrNull { it.medicationId == medicationId }
            if (intake != null && predicate(intake)) return intake
            Thread.sleep(10)
        }
        error("The dose was not written")
    }

    @Test
    fun aSecondWriteIsIgnoredWhileTheFirstIsInFlight() {
        assertThat(viewModel.claimMedicationWrite(7L)).isTrue()
        assertThat(viewModel.pendingMedicationIds.value).contains(7L)

        assertThat(viewModel.claimMedicationWrite(7L)).isFalse()

        viewModel.releaseMedicationWrite(7L)
        assertThat(viewModel.pendingMedicationIds.value).doesNotContain(7L)
        assertThat(viewModel.claimMedicationWrite(7L)).isTrue()
    }

    @Test
    fun aDoseBelongsToTheDayReadAtWriteTime() = runTest {
        val id = application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 3),
        )
        val medication = application.medications.medications.first { it.isNotEmpty() }
            .first { it.id == id }
        val tapInstant = Instant.parse("2026-05-25T00:01:00Z")
        viewModel.clock = Clock.fixed(tapInstant, ZoneId.of("UTC"))

        viewModel.markDose(medication, slotIndex = 2, takenAt = tapInstant)

        val expectedDay = LocalDate.now(viewModel.clock).toEpochDay()
        val intake = application.medications.intakes.first { it.isNotEmpty() }.single()
        assertThat(intake.dueDate).isEqualTo(expectedDay)
        assertThat(intake.slotIndex).isEqualTo(2)
        assertThat(intake.takenAt).isEqualTo(tapInstant)
    }

    @Test
    fun aPastDoseCanBeRecordedForItsActualDay() = runTest {
        val id = application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 2),
        )
        val medication = application.medications.medications.first { rows ->
            rows.any { it.id == id }
        }.first { it.id == id }
        viewModel.clock = Clock.fixed(
            Instant.parse("2026-05-25T10:00:00Z"),
            ZoneId.of("UTC"),
        )
        val yesterday = LocalDate.of(2026, 5, 24)
        val takenAt = yesterday.atTime(9, 0).atZone(ZoneId.of("UTC")).toInstant()
        var recorded = false

        viewModel.markPastDose(medication, yesterday, 1, takenAt) { recorded = true }

        application.medications.intakes.first { rows -> rows.any { it.medicationId == id } }
        repeat(50) {
            shadowOf(Looper.getMainLooper()).idle()
            if (recorded) return@repeat
            Thread.sleep(10)
        }
        val intake = application.medications.intakes.first { rows ->
            rows.any { it.medicationId == id }
        }.first { it.medicationId == id }
        assertThat(recorded).isTrue()
        assertThat(intake.dueDate).isEqualTo(yesterday.toEpochDay())
        assertThat(intake.slotIndex).isEqualTo(1)
        assertThat(intake.takenAt).isEqualTo(takenAt)
    }

    @Test
    fun aFutureDayCannotBeRecordedAsPast() = runTest {
        val id = application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 1),
        )
        val medication = application.medications.medications.first { rows ->
            rows.any { it.id == id }
        }.first { it.id == id }
        viewModel.clock = Clock.fixed(
            Instant.parse("2026-05-25T10:00:00Z"),
            ZoneId.of("UTC"),
        )

        viewModel.markPastDose(
            medication = medication,
            dueDate = LocalDate.of(2026, 5, 26),
            slotIndex = 0,
            takenAt = Instant.parse("2026-05-26T09:00:00Z"),
        )

        assertThat(application.medications.intakes.first { it.isEmpty() }).isEmpty()
        assertThat(viewModel.medicationActionFailed.value).isTrue()
        assertThat(viewModel.pendingMedicationIds.value).doesNotContain(id)
    }

    @Test
    fun aFutureTimeOnTodayCannotBeRecordedAsPast() = runTest {
        val id = application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 1),
        )
        val medication = application.medications.medications.first { rows ->
            rows.any { it.id == id }
        }.first { it.id == id }
        viewModel.clock = Clock.fixed(
            Instant.parse("2026-05-25T10:00:00Z"),
            ZoneId.of("UTC"),
        )

        viewModel.markPastDose(
            medication = medication,
            dueDate = LocalDate.of(2026, 5, 25),
            slotIndex = 0,
            takenAt = Instant.parse("2026-05-25T11:00:00Z"),
        )

        assertThat(application.medications.intakes.first { it.isEmpty() }).isEmpty()
        assertThat(viewModel.medicationActionFailed.value).isTrue()
        assertThat(viewModel.pendingMedicationIds.value).doesNotContain(id)
    }

    @Test
    fun aDoseTakenOnALaterDayKeepsItsScheduledDay() = runTest {
        val id = application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 1),
        )
        val medication = application.medications.medications.first { rows ->
            rows.any { it.id == id }
        }.first { it.id == id }
        viewModel.clock = Clock.fixed(
            Instant.parse("2026-05-26T10:00:00Z"),
            ZoneId.of("UTC"),
        )
        val dueDate = LocalDate.of(2026, 5, 25)
        val takenAt = Instant.parse("2026-05-26T09:00:00Z")

        viewModel.markPastDose(medication, dueDate, 0, takenAt)

        val intake = awaitIntake(id)
        assertThat(intake.dueDate).isEqualTo(dueDate.toEpochDay())
        assertThat(intake.takenAt).isEqualTo(takenAt)
    }

    @Test
    fun aDoseTakenBeforeItsScheduledDayIsRejected() = runTest {
        val id = application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 1),
        )
        val medication = application.medications.medications.first { rows ->
            rows.any { it.id == id }
        }.first { it.id == id }
        viewModel.clock = Clock.fixed(
            Instant.parse("2026-05-25T10:00:00Z"),
            ZoneId.of("UTC"),
        )

        viewModel.markPastDose(
            medication = medication,
            dueDate = LocalDate.of(2026, 5, 25),
            slotIndex = 0,
            takenAt = Instant.parse("2026-05-24T09:00:00Z"),
        )

        assertThat(application.medications.intakes.first { it.isEmpty() }).isEmpty()
        assertThat(viewModel.medicationActionFailed.value).isTrue()
        assertThat(viewModel.pendingMedicationIds.value).doesNotContain(id)
    }

    @Test
    fun changingALateDosesTimeKeepsItsTakenDay() = runTest {
        val id = application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 1),
        )
        val medication = application.medications.medications.first { rows ->
            rows.any { it.id == id }
        }.first { it.id == id }
        viewModel.clock = Clock.fixed(
            Instant.parse("2026-05-26T10:00:00Z"),
            ZoneId.of("UTC"),
        )
        val dueDate = LocalDate.of(2026, 5, 25)
        val originalTakenAt = Instant.parse("2026-05-26T09:00:00Z")
        application.database.medicationDao().insertIntake(
            MedicationIntakeEntity(
                medicationId = id,
                dueDate = dueDate.toEpochDay(),
                slotIndex = 0,
                takenAt = originalTakenAt.toEpochMilli(),
            ),
        )
        val intake = awaitIntake(id) { it.takenAt == originalTakenAt }
        val newTakenAt = Instant.parse("2026-05-26T08:30:00Z")

        viewModel.changeDoseTime(medication, intake, newTakenAt)

        val updated = awaitIntake(id) { it.takenAt == newTakenAt }
        assertThat(updated.dueDate).isEqualTo(dueDate.toEpochDay())
        assertThat(updated.takenAt).isEqualTo(newTakenAt)
    }

    @Test
    fun changingALateDosesTimeToBeforeItsDueDayIsRejected() = runTest {
        val id = application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 1),
        )
        val medication = application.medications.medications.first { rows ->
            rows.any { it.id == id }
        }.first { it.id == id }
        viewModel.clock = Clock.fixed(
            Instant.parse("2026-05-26T10:00:00Z"),
            ZoneId.of("UTC"),
        )
        val dueDate = LocalDate.of(2026, 5, 25)
        val originalTakenAt = Instant.parse("2026-05-26T09:00:00Z")
        application.database.medicationDao().insertIntake(
            MedicationIntakeEntity(
                medicationId = id,
                dueDate = dueDate.toEpochDay(),
                slotIndex = 0,
                takenAt = originalTakenAt.toEpochMilli(),
            ),
        )
        val intake = awaitIntake(id) { it.takenAt == originalTakenAt }

        viewModel.changeDoseTime(
            medication,
            intake,
            Instant.parse("2026-05-24T09:00:00Z"),
        )

        assertThat(viewModel.medicationActionFailed.value).isTrue()
        assertThat(viewModel.pendingMedicationIds.value).doesNotContain(id)
        assertThat(awaitIntake(id).takenAt).isEqualTo(originalTakenAt)
    }

    @Test
    fun changingAnEarlyRecordsTimeKeepsItsTakenDay() = runTest {
        val id = application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 1),
        )
        val medication = application.medications.medications.first { rows ->
            rows.any { it.id == id }
        }.first { it.id == id }
        viewModel.clock = Clock.fixed(
            Instant.parse("2026-05-26T10:00:00Z"),
            ZoneId.of("UTC"),
        )
        val dueDate = LocalDate.of(2026, 5, 25)
        // An import or a westward zone shift can leave a record that displays before its due day.
        val originalTakenAt = Instant.parse("2026-05-24T09:00:00Z")
        application.database.medicationDao().insertIntake(
            MedicationIntakeEntity(
                medicationId = id,
                dueDate = dueDate.toEpochDay(),
                slotIndex = 0,
                takenAt = originalTakenAt.toEpochMilli(),
            ),
        )
        val intake = awaitIntake(id) { it.takenAt == originalTakenAt }
        val newTakenAt = Instant.parse("2026-05-24T08:30:00Z")

        viewModel.changeDoseTime(medication, intake, newTakenAt)

        val updated = awaitIntake(id) { it.takenAt == newTakenAt }
        assertThat(updated.dueDate).isEqualTo(dueDate.toEpochDay())
        assertThat(updated.takenAt).isEqualTo(newTakenAt)
    }

    @Test
    fun importingABackupSchedulesItsReminder() = runTest {
        val source = Room.inMemoryDatabaseBuilder(application, HealthDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val reminderTime = LocalTime.now().plusHours(1)
            .format(DateTimeFormatter.ofPattern("HH:mm"))
        try {
            source.medicationDao().insertMedication(
                MedicationEntity(
                    name = "Imported-${System.nanoTime()}",
                    createdAt = 1_000L,
                    times = 1,
                    period = FrequencyPeriod.DAILY.name,
                    remindersEnabled = true,
                    reminderTimes = reminderTime,
                ),
            )
            val sourceService = BackupService(
                source,
                MedicationRepository(source.medicationDao()),
                "test",
            )
            val out = ByteArrayOutputStream()
            BackupContainer.write(out, sourceService.snapshot(), null)
            val file = File(application.cacheDir, "reminder-import-${System.nanoTime()}.hcb")
            file.writeBytes(out.toByteArray())
            try {
                val alarmManager = application.getSystemService(AlarmManager::class.java)
                val before = shadowOf(alarmManager).scheduledAlarms.size
                var imported: BackupImportCounts? = null
                var failed: Throwable? = null
                viewModel.importBackup(
                    uri = Uri.fromFile(file),
                    passphrase = null,
                    onImported = { imported = it },
                    onFailed = { failed = it },
                )
                repeat(100) {
                    shadowOf(Looper.getMainLooper()).idle()
                    if (imported != null || failed != null) return@repeat
                    Thread.sleep(10)
                }
                assertThat(failed).isNull()
                assertThat(imported?.medicationsWithReminders).isEqualTo(1)
                assertThat(shadowOf(alarmManager).scheduledAlarms.size)
                    .isGreaterThan(before)
            } finally {
                file.delete()
            }
        } finally {
            source.close()
        }
    }

    @Test
    fun aRemovedDoseCanBeRestoredWithItsTime() = runTest {
        val id = application.database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", createdAt = 1_000L, times = 2),
        )
        val medication = application.medications.medications.first { rows ->
            rows.any { it.id == id }
        }.first { it.id == id }
        application.medications.mark(id, 20_000L, 1, Instant.ofEpochMilli(5_000L))
        val intake = application.medications.intakes.first { rows ->
            rows.any { it.medicationId == id }
        }.first { it.medicationId == id }

        var removed: io.github.volt997.healthcenter.domain.MedicationIntake? = null
        viewModel.removeDose(medication, intake) { removed = it }
        application.medications.intakes.first { rows -> rows.none { it.medicationId == id } }
        // The write finishes on Room's executor; its continuation is queued for the main looper.
        repeat(50) {
            shadowOf(Looper.getMainLooper()).idle()
            if (removed != null) return@repeat
            Thread.sleep(10)
        }
        assertThat(removed).isNotNull()
        assertThat(viewModel.pendingMedicationIds.value).doesNotContain(id)

        viewModel.restoreRemovedDose(requireNotNull(removed))
        val restored = application.medications.intakes.first { rows ->
            rows.any { it.medicationId == id }
        }.first { it.medicationId == id }
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(restored.dueDate).isEqualTo(intake.dueDate)
        assertThat(restored.slotIndex).isEqualTo(1)
        assertThat(restored.takenAt).isEqualTo(intake.takenAt)
    }

    @Test
    fun medicationsAreOrderedByTheDisplayLanguage() {
        val medications = listOf("Zyrtec", "Mleko", "Żelazo", "Łosoś").mapIndexed { index, name ->
            Medication(
                id = index.toLong() + 1,
                name = name,
                createdAt = Instant.EPOCH,
            )
        }

        val ordered = orderMedications(medications, AppLanguage.POLISH, Locale.US)
            .map { it.name }

        // Polish order puts Ł between L and M and Ż after Z; ASCII NOCASE would not.
        assertThat(ordered).containsExactly("Łosoś", "Mleko", "Zyrtec", "Żelazo").inOrder()
    }

    @Test
    fun enablingTheDaySummarySchedulesItsAlarmAndDisablingCancelsIt() {
        val alarmManager = application.getSystemService(AlarmManager::class.java)

        viewModel.setDaySummaryEnabled(true)

        assertThat(HealthPreferences.readDaySummarySettings(application).enabled).isTrue()
        assertThat(shadowOf(alarmManager).scheduledAlarms).hasSize(1)

        viewModel.setDaySummaryEnabled(false)

        assertThat(HealthPreferences.readDaySummarySettings(application).enabled).isFalse()
        assertThat(shadowOf(alarmManager).scheduledAlarms).isEmpty()
    }

    @Test
    fun theDaySummaryTimeIsPersisted() {
        viewModel.setDaySummaryTime(LocalTime.of(20, 30))

        assertThat(HealthPreferences.readDaySummarySettings(application).time)
            .isEqualTo(LocalTime.of(20, 30))
    }
}
