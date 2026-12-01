package io.github.volt997.healthcenter.data

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import io.github.volt997.healthcenter.data.local.HealthDatabase
import io.github.volt997.healthcenter.data.local.MedicationEntity
import io.github.volt997.healthcenter.data.local.MedicationIntakeEntity
import io.github.volt997.healthcenter.domain.Medication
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
