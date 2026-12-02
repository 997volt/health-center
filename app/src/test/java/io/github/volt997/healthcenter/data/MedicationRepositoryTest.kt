package io.github.volt997.healthcenter.data

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.data.local.HealthDatabase
import io.github.volt997.healthcenter.domain.FrequencyPeriod
import io.github.volt997.healthcenter.domain.Medication
import io.github.volt997.healthcenter.domain.MedicationCsv
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MedicationRepositoryTest {
    private lateinit var database: HealthDatabase
    private lateinit var repository: MedicationRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            HealthDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
        repository = MedicationRepository(database.medicationDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun savedMedication(
        name: String = "Metformin",
        times: Int = 1,
        period: FrequencyPeriod = FrequencyPeriod.DAILY,
        days: List<Int> = emptyList(),
    ): Medication {
        repository.save(
            Medication(
                name = name,
                dosage = "500 mg",
                notes = null,
                createdAt = Instant.parse("2026-05-24T08:00:00Z"),
                times = times,
                period = period,
                days = days,
            ),
        )
        return repository.medications.first().first { it.name == name }
    }

    @Test
    fun saveInsertsThenUpdatesTheSameMedication() = runTest {
        val saved = savedMedication()

        repository.save(saved.copy(name = "Metformin SR", notes = "with food"))

        val updated = repository.medications.first().single()
        assertThat(updated.id).isEqualTo(saved.id)
        assertThat(updated.name).isEqualTo("Metformin SR")
        assertThat(updated.notes).isEqualTo("with food")
    }

    @Test
    fun markingOneDoseLeavesTheOthersOpen() = runTest {
        val medication = savedMedication(times = 3)
        val day = 20_000L

        assertThat(repository.mark(medication.id, day, 0, Instant.ofEpochMilli(1_000))).isTrue()
        assertThat(repository.mark(medication.id, day, 1, Instant.ofEpochMilli(2_000))).isTrue()
        assertThat(repository.mark(medication.id, day, 1, Instant.ofEpochMilli(3_000))).isFalse()

        val marks = repository.intakes.first()
        assertThat(marks.map { it.slotIndex }).containsExactly(0, 1)
    }

    @Test
    fun unmarkingRemovesOnlyThatDose() = runTest {
        val medication = savedMedication(times = 2)
        repository.mark(medication.id, 20_000L, 0, Instant.ofEpochMilli(1_000))
        repository.mark(medication.id, 20_000L, 1, Instant.ofEpochMilli(2_000))

        assertThat(repository.unmark(medication.id, 20_000L, 0)).isTrue()

        assertThat(repository.intakes.first().map { it.slotIndex }).containsExactly(1)
    }

    @Test
    fun changingTheTimeKeepsTheSameDose() = runTest {
        val medication = savedMedication(times = 2)
        repository.mark(medication.id, 20_000L, 1, Instant.ofEpochMilli(1_000))

        assertThat(
            repository.changeTime(medication.id, 20_000L, 1, Instant.ofEpochMilli(9_000)),
        ).isTrue()

        val mark = repository.intakes.first().single()
        assertThat(mark.slotIndex).isEqualTo(1)
        assertThat(mark.takenAt).isEqualTo(Instant.ofEpochMilli(9_000))
    }

    @Test
    fun archivingKeepsEveryDoseAndRestoreClearsTheArchive() = runTest {
        val medication = savedMedication(times = 2)
        repository.mark(medication.id, 20_000L, 0, Instant.ofEpochMilli(1_000))
        repository.mark(medication.id, 20_001L, 0, Instant.ofEpochMilli(2_000))

        repository.archive(medication.id)
        val archived = repository.medications.first().single()
        assertThat(archived.isArchived).isTrue()
        assertThat(repository.intakes.first()).hasSize(2)

        repository.restore(medication.id)
        assertThat(repository.medications.first().single().isArchived).isFalse()
        assertThat(repository.intakes.first()).hasSize(2)
    }

    @Test
    fun deleteIsRefusedWhenDosesExist() = runTest {
        val medication = savedMedication()
        repository.mark(medication.id, 20_000L, 0, Instant.ofEpochMilli(1_000))

        val error = runCatching { repository.delete(medication.id) }.exceptionOrNull()

        assertThat(error).isInstanceOf(IllegalStateException::class.java)
        assertThat(repository.medications.first()).hasSize(1)
    }

    @Test
    fun deleteRemovesAMedicationWithNoDoses() = runTest {
        val medication = savedMedication()

        repository.delete(medication.id)

        assertThat(repository.medications.first()).isEmpty()
    }

    @Test
    fun exportCarriesTheScheduleAndEveryDoseTime() = runTest {
        val medication = savedMedication(
            times = 2,
            period = FrequencyPeriod.WEEKLY,
            days = listOf(1, 4),
        )
        repository.mark(medication.id, 20_000L, 0, Instant.ofEpochMilli(1_000))

        val export = repository.exportSnapshot()

        val exported = export.medications.single()
        assertThat(exported.times).isEqualTo(2)
        assertThat(exported.period).isEqualTo(FrequencyPeriod.WEEKLY)
        assertThat(exported.days).containsExactly(1, 4).inOrder()
        assertThat(export.intakes).hasSize(1)
        assertThat(export.intakes.single().dueDate).isEqualTo(20_000L)
        assertThat(export.intakes.single().slotIndex).isEqualTo(0)
        assertThat(export.intakes.single().takenAt).isEqualTo(Instant.ofEpochMilli(1_000))
    }

    @Test
    fun importMergesByNameAndDoseSlot() = runTest {
        val medication = savedMedication(times = 2, period = FrequencyPeriod.DAILY)
        repository.mark(medication.id, 20_000L, 0, Instant.ofEpochMilli(1_000))
        val decoded = MedicationCsv.Decoded(
            medications = listOf(
                Medication(
                    name = "Metformin",
                    dosage = "500 mg",
                    createdAt = Instant.ofEpochMilli(1_000),
                    times = 2,
                    period = FrequencyPeriod.DAILY,
                ),
            ),
            marks = listOf(
                MedicationCsv.Mark("Metformin", 20_000L, 0, Instant.ofEpochMilli(3_000)),
                MedicationCsv.Mark("Metformin", 20_000L, 1, Instant.ofEpochMilli(4_000)),
                MedicationCsv.Mark("Missing", 20_001L, 0, Instant.ofEpochMilli(5_000)),
            ),
            skipped = 1,
        )

        val counts = repository.import(decoded)

        assertThat(counts.medications).isEqualTo(0)
        assertThat(counts.marks).isEqualTo(1)
        // One row was already counted as skipped by the decoder, and "Missing" is skipped here.
        assertThat(counts.skipped).isEqualTo(2)
        assertThat(repository.medications.first()).hasSize(1)
        assertThat(repository.intakes.first().map { it.slotIndex }).containsExactly(0, 1)
    }
}
