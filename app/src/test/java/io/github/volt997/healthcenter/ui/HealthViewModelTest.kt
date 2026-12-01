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
 * Medication behaviour that lives in or next to the ViewModel: the double-tap guard, the day a
 * tap belongs to, and the display-language ordering of the list.
 *
 * A screen left open across midnight used to pass the day it composed with; the day is now read
 * inside the ViewModel at write time, which is what [clock] pins here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HealthViewModelTest {
    private val application: HealthCenterApplication =
        ApplicationProvider.getApplicationContext()
    private val viewModel = HealthViewModel(application)

    @Test
    fun aSecondTapIsIgnoredWhileTheFirstWriteIsInFlight() {
        assertThat(viewModel.claimMedicationToggle(7L)).isTrue()
        assertThat(viewModel.pendingMedicationIds.value).contains(7L)

        assertThat(viewModel.claimMedicationToggle(7L)).isFalse()

        viewModel.releaseMedicationToggle(7L)
        assertThat(viewModel.pendingMedicationIds.value).doesNotContain(7L)
        assertThat(viewModel.claimMedicationToggle(7L)).isTrue()
    }

    @Test
    fun medicationsAreOrderedByTheDisplayLanguage() {
        val medications = listOf("Zyrtec", "Mleko", "Żelazo", "Łosoś").mapIndexed { index, name ->
            Medication(
                id = index.toLong() + 1,
                name = name,
                frequency = "Once daily",
                createdAt = Instant.EPOCH,
            )
        }

        val ordered = orderMedications(medications, AppLanguage.POLISH, Locale.US)
            .map { it.name }

        // Polish order puts Ł between L and M and Ż after Z; ASCII NOCASE would not.
        assertThat(ordered).containsExactly("Łosoś", "Mleko", "Zyrtec", "Żelazo").inOrder()
    }

    @Test
    fun togglingMarksTheDayReadAtWriteTime() = runTest {
        val id = application.database.medicationDao().insertMedication(
            MedicationEntity(
                name = "Metformin",
                frequency = "Twice daily",
                createdAt = 1_000L,
            ),
        )
        val tapInstant = Instant.parse("2026-05-25T00:01:00Z")
        viewModel.clock = Clock.fixed(tapInstant, ZoneId.of("UTC"))

        viewModel.toggleMedicationTaken(id)

        val expectedDay = LocalDate.now(viewModel.clock).toEpochDay()
        val days = application.medications.takenDays.first { it[id].orEmpty().isNotEmpty() }
        assertThat(days[id]).containsExactly(expectedDay)
    }
}
