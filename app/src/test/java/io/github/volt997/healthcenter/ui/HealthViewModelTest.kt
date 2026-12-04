package io.github.volt997.healthcenter.ui

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.data.local.MedicationEntity
import io.github.volt997.healthcenter.domain.AppLanguage
import io.github.volt997.healthcenter.domain.Medication
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
}
