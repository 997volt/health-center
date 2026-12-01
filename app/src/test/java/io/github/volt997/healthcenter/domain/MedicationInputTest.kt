package io.github.volt997.healthcenter.domain

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import org.junit.Test

class MedicationInputTest {
    private val createdAt = Instant.parse("2026-05-24T08:00:00Z")

    private fun validate(
        name: String = "Metformin",
        dosage: String = "500 mg",
        frequency: String = "Twice daily",
        notes: String = "",
        id: Long = 0L,
    ) = validateMedication(
        id = id,
        name = name,
        dosage = dosage,
        frequency = frequency,
        notes = notes,
        createdAt = createdAt,
    )

    @Test
    fun validFieldsTrimAndNullEmptyOptionalValues() {
        val result = validate(
            name = "  Metformin  ",
            dosage = "  ",
            frequency = "  twice daily  ",
            notes = "  with food  ",
        )

        assertThat(result.problems).isEmpty()
        assertThat(result.medication).isEqualTo(
            Medication(
                id = 0L,
                name = "Metformin",
                dosage = null,
                frequency = "twice daily",
                notes = "with food",
                createdAt = createdAt,
            ),
        )
    }

    @Test
    fun nameAndFrequencyAreRequired() {
        val result = validate(name = " ", frequency = " ")

        assertThat(result.medication).isNull()
        assertThat(result.problems).containsEntry(
            MedicationField.NAME,
            MedicationProblem.REQUIRED,
        )
        assertThat(result.problems).containsEntry(
            MedicationField.FREQUENCY,
            MedicationProblem.REQUIRED,
        )
    }

    @Test
    fun overlongFieldsAreRejected() {
        val result = validate(
            name = "n".repeat(MAX_MEDICATION_NAME_LENGTH + 1),
            dosage = "d".repeat(MAX_MEDICATION_DOSAGE_LENGTH + 1),
            frequency = "f".repeat(MAX_MEDICATION_FREQUENCY_LENGTH + 1),
            notes = "x".repeat(MAX_MEDICATION_NOTES_LENGTH + 1),
        )

        assertThat(result.medication).isNull()
        assertThat(result.problems).containsExactly(
            MedicationField.NAME, MedicationProblem.TOO_LONG,
            MedicationField.DOSAGE, MedicationProblem.TOO_LONG,
            MedicationField.FREQUENCY, MedicationProblem.TOO_LONG,
            MedicationField.NOTES, MedicationProblem.TOO_LONG,
        )
    }

    @Test
    fun editingKeepsTheIdAndCreationTime() {
        val result = validate(id = 42L, notes = "evening")

        assertThat(result.medication?.id).isEqualTo(42L)
        assertThat(result.medication?.createdAt).isEqualTo(createdAt)
        assertThat(result.problems).isEmpty()
    }
}
