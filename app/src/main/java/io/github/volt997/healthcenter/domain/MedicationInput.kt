package io.github.volt997.healthcenter.domain

import java.time.Instant
import java.time.LocalTime

const val MAX_MEDICATION_NAME_LENGTH = 80
const val MAX_MEDICATION_DOSAGE_LENGTH = 60
const val MAX_MEDICATION_NOTES_LENGTH = 200

enum class MedicationField {
    NAME,
    DOSAGE,
    TIMES,
    DAYS,
    NOTES,
    REMINDERS,
}

enum class MedicationProblem {
    REQUIRED,
    TOO_LONG,
    NOT_A_NUMBER,
    OUT_OF_RANGE,
    DAY_COUNT,
    REMINDER_COUNT,
    REMINDER_DUPLICATE,
}

data class MedicationValidation(
    val medication: Medication?,
    val problems: Map<MedicationField, MedicationProblem>,
)

/**
 * The single validation gate for medication fields.
 *
 * [times] is the raw text from the form; it must be a whole number from 1 to the period's
 * capacity. A weekly or monthly schedule also needs exactly that many valid, distinct days.
 * Optional fields become null instead of empty strings.
 */
fun validateMedication(
    id: Long,
    name: String,
    dosage: String,
    times: String,
    period: FrequencyPeriod,
    days: List<Int>,
    notes: String,
    createdAt: Instant,
    remindersEnabled: Boolean = false,
    reminderTimes: List<LocalTime> = emptyList(),
): MedicationValidation {
    val problems = linkedMapOf<MedicationField, MedicationProblem>()
    val cleanName = name.trim()
    val cleanDosage = dosage.trim().takeUnless { it.isEmpty() }
    val cleanNotes = notes.trim().takeUnless { it.isEmpty() }
    val parsedTimes = times.trim().toIntOrNull()

    when {
        cleanName.isEmpty() -> problems[MedicationField.NAME] = MedicationProblem.REQUIRED
        cleanName.length > MAX_MEDICATION_NAME_LENGTH ->
            problems[MedicationField.NAME] = MedicationProblem.TOO_LONG
    }
    if (cleanDosage != null && cleanDosage.length > MAX_MEDICATION_DOSAGE_LENGTH) {
        problems[MedicationField.DOSAGE] = MedicationProblem.TOO_LONG
    }
    when {
        times.isBlank() -> problems[MedicationField.TIMES] = MedicationProblem.REQUIRED
        parsedTimes == null -> problems[MedicationField.TIMES] = MedicationProblem.NOT_A_NUMBER
        parsedTimes !in 1..MedicationSchedule.maxTimes(period) ->
            problems[MedicationField.TIMES] = MedicationProblem.OUT_OF_RANGE
    }

    val validDays = if (period == FrequencyPeriod.DAILY) {
        emptyList()
    } else {
        days.distinct().filter { MedicationSchedule.isValidDay(period, it) }.sorted()
    }
    if (
        period != FrequencyPeriod.DAILY &&
        parsedTimes != null &&
        parsedTimes in 1..MedicationSchedule.maxTimes(period) &&
        validDays.size != parsedTimes
    ) {
        problems[MedicationField.DAYS] = MedicationProblem.DAY_COUNT
    }
    if (cleanNotes != null && cleanNotes.length > MAX_MEDICATION_NOTES_LENGTH) {
        problems[MedicationField.NOTES] = MedicationProblem.TOO_LONG
    }
    if (remindersEnabled && parsedTimes != null && parsedTimes in 1..MedicationSchedule.maxTimes(period)) {
        val expected = MedicationSchedule.reminderCount(period, parsedTimes)
        if (reminderTimes.size != expected) {
            problems[MedicationField.REMINDERS] = MedicationProblem.REMINDER_COUNT
        } else if (reminderTimes.distinct().size != reminderTimes.size) {
            problems[MedicationField.REMINDERS] = MedicationProblem.REMINDER_DUPLICATE
        }
    }

    val medication = if (problems.isEmpty()) {
        Medication(
            id = id,
            name = cleanName,
            dosage = cleanDosage,
            notes = cleanNotes,
            createdAt = createdAt,
            times = requireNotNull(parsedTimes),
            period = period,
            days = validDays,
            remindersEnabled = remindersEnabled,
            reminderTimes = if (remindersEnabled) reminderTimes else emptyList(),
        )
    } else {
        null
    }
    return MedicationValidation(medication = medication, problems = problems)
}
