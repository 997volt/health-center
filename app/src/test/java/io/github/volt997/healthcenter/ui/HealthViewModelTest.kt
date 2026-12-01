package io.github.volt997.healthcenter.ui

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.HealthCenterApplication
import io.github.volt997.healthcenter.data.local.MedicationEntity
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The medication write path: the double-tap guard and the day the tap belongs to.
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
