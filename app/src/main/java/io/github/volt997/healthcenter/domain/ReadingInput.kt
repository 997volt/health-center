package io.github.volt997.healthcenter.domain

import java.time.Duration
import java.time.Instant

/** The fields a log form can point an error at. */
enum class ReadingField {
    SYSTOLIC,
    DIASTOLIC,
    PULSE,
    GLUCOSE,
    WEIGHT,
    BODY_FAT,
    RECORDED_AT,
    NOTE,
}

/** Why a field was refused. The UI turns these into sentences, so neither side owns copy. */
enum class ReadingProblem {
    MISSING,
    INVALID_NUMBER,
    OUT_OF_RANGE,
    SYSTOLIC_NOT_ABOVE_DIASTOLIC,
    TIME_IN_FUTURE,
    NOTE_TOO_LONG,
}

data class FieldProblem(
    val field: ReadingField,
    val problem: ReadingProblem,
)

data class ReadingValidation(
    val reading: HealthReading?,
    val problems: List<FieldProblem>,
) {
    val isValid: Boolean get() = reading != null

    fun problemFor(field: ReadingField): ReadingProblem? =
        problems.lastOrNull { it.field == field }?.problem
}

/**
 * The raw text of one log form, before any unit conversion or parsing.
 *
 * Keeping the form in the domain makes every rule testable on the JVM without Compose. The UI
 * only supplies the strings and the chosen unit system; it doesn't get to decide what saves.
 */
data class ReadingInput(
    val id: Long = 0L,
    val metric: MetricType,
    val recordedAt: Instant,
    val systolic: String = "",
    val diastolic: String = "",
    val pulse: String = "",
    val glucose: String = "",
    val mealContext: MealContext? = null,
    val weight: String = "",
    val bodyFat: String = "",
    val note: String = "",
) {
    fun validate(units: HealthUnits, now: Instant = Instant.now()): ReadingValidation {
        val problems = mutableListOf<FieldProblem>()
        val trimmedNote = note.trim()
        val storedNote = trimmedNote.ifBlank { null }

        fun add(field: ReadingField, problem: ReadingProblem) {
            problems += FieldProblem(field, problem)
        }

        if (trimmedNote.length > MAX_NOTE_LENGTH) {
            add(ReadingField.NOTE, ReadingProblem.NOTE_TOO_LONG)
        }
        if (recordedAt.isAfter(now.plus(ALLOWED_TIME_SKEW))) {
            add(ReadingField.RECORDED_AT, ReadingProblem.TIME_IN_FUTURE)
        }

        val reading = when (metric) {
            MetricType.BLOOD_PRESSURE -> validateBloodPressure(problems, storedNote)
            MetricType.BLOOD_GLUCOSE -> validateGlucose(problems, storedNote, units)
            MetricType.WEIGHT -> validateWeight(problems, storedNote, units)
            MetricType.BODY_FAT -> validateBodyFat(problems, storedNote)
        }

        return ReadingValidation(
            reading = reading.takeIf { problems.isEmpty() },
            problems = problems,
        )
    }

    private fun validateBloodPressure(
        problems: MutableList<FieldProblem>,
        note: String?,
    ): HealthReading? {
        val systolicValue = wholeNumber(systolic, ReadingField.SYSTOLIC, problems)
        val diastolicValue = wholeNumber(diastolic, ReadingField.DIASTOLIC, problems)
        val pulseValue = optionalWholeNumber(
            text = pulse,
            field = ReadingField.PULSE,
            range = PULSE_RANGE,
            problems = problems,
        )

        val systolicInRange = systolicValue != null && systolicValue in SYSTOLIC_RANGE
        val diastolicInRange = diastolicValue != null && diastolicValue in DIASTOLIC_RANGE
        if (systolicValue != null && !systolicInRange) {
            problems += FieldProblem(ReadingField.SYSTOLIC, ReadingProblem.OUT_OF_RANGE)
        }
        if (diastolicValue != null && !diastolicInRange) {
            problems += FieldProblem(ReadingField.DIASTOLIC, ReadingProblem.OUT_OF_RANGE)
        }
        // Only judge the relation when both numbers are usable. Otherwise the range message is
        // the one that can actually be acted on, and the relation would be a second, misleading
        // complaint about a field the user has already been asked to change.
        if (systolicValue != null && diastolicValue != null &&
            systolicInRange && diastolicInRange && systolicValue <= diastolicValue
        ) {
            problems += FieldProblem(
                ReadingField.DIASTOLIC,
                ReadingProblem.SYSTOLIC_NOT_ABOVE_DIASTOLIC,
            )
        }

        if (systolicValue == null || diastolicValue == null) return null
        return HealthReading(
            id = id,
            metric = metric,
            recordedAt = recordedAt,
            systolic = systolicValue,
            diastolic = diastolicValue,
            pulse = pulseValue,
            note = note,
        )
    }

    private fun validateGlucose(
        problems: MutableList<FieldProblem>,
        note: String?,
        units: HealthUnits,
    ): HealthReading? {
        val value = decimalNumber(glucose, ReadingField.GLUCOSE, problems)
        if (value != null) {
            val mgDl = UnitConversion.glucoseToMgDl(value, units.glucose)
            if (mgDl !in GLUCOSE_MG_DL_RANGE) {
                problems += FieldProblem(ReadingField.GLUCOSE, ReadingProblem.OUT_OF_RANGE)
            } else {
                return HealthReading(
                    id = id,
                    metric = metric,
                    recordedAt = recordedAt,
                    glucoseMgDl = mgDl,
                    mealContext = mealContext,
                    note = note,
                )
            }
        }
        return null
    }

    private fun validateWeight(
        problems: MutableList<FieldProblem>,
        note: String?,
        units: HealthUnits,
    ): HealthReading? {
        val value = decimalNumber(weight, ReadingField.WEIGHT, problems)
        if (value != null) {
            val kg = UnitConversion.weightToKg(value, units.weight)
            if (kg !in WEIGHT_KG_RANGE) {
                problems += FieldProblem(ReadingField.WEIGHT, ReadingProblem.OUT_OF_RANGE)
            } else {
                return HealthReading(
                    id = id,
                    metric = metric,
                    recordedAt = recordedAt,
                    weightKg = kg,
                    note = note,
                )
            }
        }
        return null
    }

    private fun validateBodyFat(
        problems: MutableList<FieldProblem>,
        note: String?,
    ): HealthReading? {
        val value = decimalNumber(bodyFat, ReadingField.BODY_FAT, problems)
        if (value != null) {
            if (value !in BODY_FAT_RANGE) {
                problems += FieldProblem(ReadingField.BODY_FAT, ReadingProblem.OUT_OF_RANGE)
            } else {
                return HealthReading(
                    id = id,
                    metric = metric,
                    recordedAt = recordedAt,
                    bodyFatPercent = value,
                    note = note,
                )
            }
        }
        return null
    }

    private fun wholeNumber(
        text: String,
        field: ReadingField,
        problems: MutableList<FieldProblem>,
    ): Int? {
        if (text.isBlank()) {
            problems += FieldProblem(field, ReadingProblem.MISSING)
            return null
        }
        val value = text.trim().toIntOrNull()
        if (value == null) {
            problems += FieldProblem(field, ReadingProblem.INVALID_NUMBER)
        }
        return value
    }

    private fun optionalWholeNumber(
        text: String,
        field: ReadingField,
        range: IntRange,
        problems: MutableList<FieldProblem>,
    ): Int? {
        if (text.isBlank()) return null
        val value = text.trim().toIntOrNull()
        if (value == null) {
            problems += FieldProblem(field, ReadingProblem.INVALID_NUMBER)
            return null
        }
        if (value !in range) {
            problems += FieldProblem(field, ReadingProblem.OUT_OF_RANGE)
        }
        return value
    }

    private fun decimalNumber(
        text: String,
        field: ReadingField,
        problems: MutableList<FieldProblem>,
    ): Double? {
        if (text.isBlank()) {
            problems += FieldProblem(field, ReadingProblem.MISSING)
            return null
        }
        val normalized = text.trim().replace(',', '.')
        // toDoubleOrNull also accepts "1e3", "0x1p3" and "1.5f". A health measurement is a plain
        // decimal; accepting a language's exponent or a Java type suffix is a parsing accident,
        // not an input mode this form offers.
        if (!DECIMAL_PATTERN.matches(normalized)) {
            problems += FieldProblem(field, ReadingProblem.INVALID_NUMBER)
            return null
        }
        val value = normalized.toDoubleOrNull()
        if (value == null || !value.isFinite()) {
            problems += FieldProblem(field, ReadingProblem.INVALID_NUMBER)
            return null
        }
        return value
    }

    companion object {
        /** The longest note the editor offers and the domain accepts. */
        const val MAX_NOTE_LENGTH = 200

        private val DECIMAL_PATTERN = Regex("""^[+-]?(\d+(\.\d*)?|\.\d+)$""")
        private val SYSTOLIC_RANGE = 60..250
        private val DIASTOLIC_RANGE = 40..150
        private val PULSE_RANGE = 30..220
        private val GLUCOSE_MG_DL_RANGE = 20.0..600.0
        private val WEIGHT_KG_RANGE = 20.0..400.0
        private val BODY_FAT_RANGE = 3.0..70.0
        private val ALLOWED_TIME_SKEW: Duration = Duration.ofMinutes(1)
    }
}
