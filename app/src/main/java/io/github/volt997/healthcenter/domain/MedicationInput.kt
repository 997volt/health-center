package io.github.volt997.healthcenter.domain

import java.time.Instant

const val MAX_MEDICATION_NAME_LENGTH = 80
const val MAX_MEDICATION_DOSAGE_LENGTH = 60
const val MAX_MEDICATION_FREQUENCY_LENGTH = 80
const val MAX_MEDICATION_NOTES_LENGTH = 200

enum class MedicationField {
    NAME,
    DOSAGE,
    FREQUENCY,
    NOTES,
}

enum class MedicationProblem {
    REQUIRED,
    TOO_LONG,
}

data class MedicationValidation(
    val medication: Medication?,
    val problems: Map<MedicationField, MedicationProblem>,
)

/**
 * The single validation gate for medication fields.
 *
 * The form caps input length, but pasted or restored text can still exceed it; this function is
 * what the repository trusts. Optional fields become null instead of empty strings.
 */
fun validateMedication(
    id: Long,
    name: String,
    dosage: String,
    frequency: String,
    notes: String,
    createdAt: Instant,
): MedicationValidation {
    val problems = linkedMapOf<MedicationField, MedicationProblem>()
    val cleanName = name.trim()
    val cleanDosage = dosage.trim().takeUnless { it.isEmpty() }
    val cleanFrequency = frequency.trim()
    val cleanNotes = notes.trim().takeUnless { it.isEmpty() }

    when {
        cleanName.isEmpty() -> problems[MedicationField.NAME] = MedicationProblem.REQUIRED
        cleanName.length > MAX_MEDICATION_NAME_LENGTH ->
            problems[MedicationField.NAME] = MedicationProblem.TOO_LONG
    }
    if (cleanDosage != null && cleanDosage.length > MAX_MEDICATION_DOSAGE_LENGTH) {
        problems[MedicationField.DOSAGE] = MedicationProblem.TOO_LONG
    }
    when {
        cleanFrequency.isEmpty() ->
            problems[MedicationField.FREQUENCY] = MedicationProblem.REQUIRED
        cleanFrequency.length > MAX_MEDICATION_FREQUENCY_LENGTH ->
            problems[MedicationField.FREQUENCY] = MedicationProblem.TOO_LONG
    }
    if (cleanNotes != null && cleanNotes.length > MAX_MEDICATION_NOTES_LENGTH) {
        problems[MedicationField.NOTES] = MedicationProblem.TOO_LONG
    }

    val medication = if (problems.isEmpty()) {
        Medication(
            id = id,
            name = cleanName,
            dosage = cleanDosage,
            frequency = cleanFrequency,
            notes = cleanNotes,
            createdAt = createdAt,
        )
    } else {
        null
    }
    return MedicationValidation(medication = medication, problems = problems)
}
