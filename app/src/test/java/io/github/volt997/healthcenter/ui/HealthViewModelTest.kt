package io.github.volt997.healthcenter.ui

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
