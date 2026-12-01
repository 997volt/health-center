package io.github.volt997.healthcenter.data

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.data.local.HealthDatabase
import io.github.volt997.healthcenter.data.local.MedicationEntity
import io.github.volt997.healthcenter.data.local.MedicationIntakeEntity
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

    private fun medication(name: String = "Metformin") = Medication(
        name = name,
        dosage = "500 mg",
        frequency = "Twice daily",
        createdAt = Instant.parse("2026-05-24T08:00:00Z"),
    )

    @Test
    fun saveInsertsThenUpdatesTheSameMedication() = runTest {
        repository.save(medication())
        val saved = repository.medications.first().single()

        repository.save(saved.copy(name = "Metformin SR", notes = "with food"))

        val updated = repository.medications.first().single()
        assertThat(updated.id).isEqualTo(saved.id)
        assertThat(updated.name).isEqualTo("Metformin SR")
        assertThat(updated.notes).isEqualTo("with food")
    }

    @Test
    fun togglingADayMarksItThenClearsIt() = runTest {
        val id = database.medicationDao().insertMedication(
            MedicationEntity(
                name = "Metformin",
                frequency = "Twice daily",
                createdAt = 1_000L,
            ),
        )

        repository.toggleTaken(id, epochDay = 20_000L, takenAt = 2_000L)
        assertThat(repository.takenDays.first()[id]).containsExactly(20_000L)

        repository.toggleTaken(id, epochDay = 20_000L, takenAt = 3_000L)
        assertThat(repository.takenDays.first()[id].orEmpty()).isEmpty()
    }

    @Test
    fun aSecondIntakeOnTheSameDayIsRejected() = runTest {
        val id = database.medicationDao().insertMedication(
            MedicationEntity(
                name = "Metformin",
                frequency = "Twice daily",
                createdAt = 1_000L,
            ),
        )
        val dao = database.medicationDao()

        val first = dao.insertIntake(
            MedicationIntakeEntity(medicationId = id, epochDay = 20_000L, takenAt = 2_000L),
        )
        val second = dao.insertIntake(
            MedicationIntakeEntity(medicationId = id, epochDay = 20_000L, takenAt = 3_000L),
        )

        assertThat(first).isNotEqualTo(-1L)
        assertThat(second).isEqualTo(-1L)
        assertThat(repository.takenDays.first()[id]).containsExactly(20_000L)
    }

    @Test
    fun clearingRemovesEveryMedicationAndItsMarks() = runTest {
        val dao = database.medicationDao()
        val first = dao.insertMedication(
            MedicationEntity(name = "Metformin", frequency = "Twice daily", createdAt = 1_000L),
        )
        val second = dao.insertMedication(
            MedicationEntity(name = "Vitamin D", frequency = "Once daily", createdAt = 2_000L),
        )
        repository.toggleTaken(first, epochDay = 20_000L)
        repository.toggleTaken(second, epochDay = 20_001L)

        repository.clear()

        assertThat(repository.medications.first()).isEmpty()
        assertThat(repository.takenDays.first()).isEmpty()
    }

    @Test
    fun exportSnapshotCarriesTheTimeEachDayWasMarked() = runTest {
        val id = database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", frequency = "Twice daily", createdAt = 1_000L),
        )
        repository.toggleTaken(id, epochDay = 20_000L, takenAt = 1_700_000_000_000L)

        val export = repository.exportSnapshot()

        assertThat(export.medications.single().name).isEqualTo("Metformin")
        assertThat(export.marks).containsExactly(
            MedicationCsv.Mark(
                medicationName = "Metformin",
                epochDay = 20_000L,
                takenAt = Instant.ofEpochMilli(1_700_000_000_000L),
            ),
        )
    }

    @Test
    fun importMergesByNameAndKeepsExistingMarks() = runTest {
        val id = database.medicationDao().insertMedication(
            MedicationEntity(name = "Metformin", frequency = "Twice daily", createdAt = 1_000L),
        )
        repository.toggleTaken(id, epochDay = 20_000L, takenAt = 2_000L)
        val decoded = MedicationCsv.Decoded(
            medications = listOf(
                Medication(
                    name = "Metformin",
                    dosage = "500 mg",
                    frequency = "Twice daily",
                    createdAt = Instant.ofEpochMilli(1_000L),
                ),
            ),
            marks = listOf(
                MedicationCsv.Mark("Metformin", 20_000L, Instant.ofEpochMilli(3_000L)),
                MedicationCsv.Mark("Metformin", 20_001L, Instant.ofEpochMilli(4_000L)),
                MedicationCsv.Mark("Missing", 20_002L, Instant.ofEpochMilli(5_000L)),
            ),
            skipped = 1,
        )

        val counts = repository.import(decoded)

        assertThat(counts.medications).isEqualTo(0)
        assertThat(counts.marks).isEqualTo(1)
        assertThat(counts.skipped).isEqualTo(1)
        assertThat(repository.medications.first()).hasSize(1)
        assertThat(repository.takenDays.first()[id]).containsExactly(20_000L, 20_001L)
    }

    @Test
    fun importingAnExportIntoAnEmptyDatabaseRestoresIt() = runTest {
        val id = database.medicationDao().insertMedication(
            MedicationEntity(
                name = "Vitamin D",
                dosage = "1000 IU",
                frequency = "Once daily",
                createdAt = 1_000L,
            ),
        )
        repository.toggleTaken(id, epochDay = 20_000L, takenAt = 2_000L)
        val export = repository.exportSnapshot()
        repository.clear()

        val counts = repository.import(
            MedicationCsv.Decoded(
                medications = export.medications,
                marks = export.marks,
                skipped = 0,
            ),
        )

        assertThat(counts.medications).isEqualTo(1)
        assertThat(counts.marks).isEqualTo(1)
        assertThat(repository.medications.first().single().name).isEqualTo("Vitamin D")
        assertThat(repository.takenDays.first().values.single()).containsExactly(20_000L)
    }

    @Test
    fun deletingAMedicationCascadesItsIntakeMarks() = runTest {
        val id = database.medicationDao().insertMedication(
            MedicationEntity(
                name = "Metformin",
                frequency = "Twice daily",
                createdAt = 1_000L,
            ),
        )
        repository.toggleTaken(id, epochDay = 20_000L)

        repository.delete(id)

        assertThat(repository.medications.first()).isEmpty()
        assertThat(repository.takenDays.first()[id]).isNull()
    }
}
