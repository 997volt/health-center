package io.github.volt997.healthcenter.domain

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import org.junit.Test

class ReadingInputTest {
    private val now: Instant = Instant.parse("2026-05-24T12:00:00Z")
    private val units = HealthUnits()

    @Test
    fun validBloodPressureBuildsAReading() {
        val result = ReadingInput(
            metric = MetricType.BLOOD_PRESSURE,
            recordedAt = now,
            systolic = "118",
            diastolic = "76",
            pulse = "72",
            note = "  after a walk  ",
        ).validate(units, now)

        assertThat(result.isValid).isTrue()
        val reading = result.reading!!
        assertThat(reading.systolic).isEqualTo(118)
        assertThat(reading.diastolic).isEqualTo(76)
        assertThat(reading.pulse).isEqualTo(72)
        assertThat(reading.note).isEqualTo("after a walk")
    }

    @Test
    fun missingBloodPressureValuesNameTheirFields() {
        val result = ReadingInput(
            metric = MetricType.BLOOD_PRESSURE,
            recordedAt = now,
        ).validate(units, now)

        assertThat(result.isValid).isFalse()
        assertThat(result.problemFor(ReadingField.SYSTOLIC)).isEqualTo(ReadingProblem.MISSING)
        assertThat(result.problemFor(ReadingField.DIASTOLIC)).isEqualTo(ReadingProblem.MISSING)
    }

    @Test
    fun systolicMustBeHigherThanDiastolic() {
        val result = ReadingInput(
            metric = MetricType.BLOOD_PRESSURE,
            recordedAt = now,
            systolic = "70",
            diastolic = "90",
        ).validate(units, now)

        assertThat(result.problemFor(ReadingField.DIASTOLIC))
            .isEqualTo(ReadingProblem.SYSTOLIC_NOT_ABOVE_DIASTOLIC)
    }

    @Test
    fun outOfRangeBloodPressureIsRefused() {
        val result = ReadingInput(
            metric = MetricType.BLOOD_PRESSURE,
            recordedAt = now,
            systolic = "400",
            diastolic = "20",
        ).validate(units, now)

        assertThat(result.problemFor(ReadingField.SYSTOLIC)).isEqualTo(ReadingProblem.OUT_OF_RANGE)
        assertThat(result.problemFor(ReadingField.DIASTOLIC)).isEqualTo(ReadingProblem.OUT_OF_RANGE)
    }

    @Test
    fun pulseIsOptionalButCheckedWhenPresent() {
        val withoutPulse = ReadingInput(
            metric = MetricType.BLOOD_PRESSURE,
            recordedAt = now,
            systolic = "120",
            diastolic = "80",
        ).validate(units, now)
        assertThat(withoutPulse.isValid).isTrue()
        assertThat(withoutPulse.reading!!.pulse).isNull()

        val badPulse = ReadingInput(
            metric = MetricType.BLOOD_PRESSURE,
            recordedAt = now,
            systolic = "120",
            diastolic = "80",
            pulse = "300",
        ).validate(units, now)
        assertThat(badPulse.problemFor(ReadingField.PULSE)).isEqualTo(ReadingProblem.OUT_OF_RANGE)
    }

    @Test
    fun glucoseTypedInMmolIsStoredInMgDl() {
        val result = ReadingInput(
            metric = MetricType.BLOOD_GLUCOSE,
            recordedAt = now,
            glucose = "5,5",
            mealContext = MealContext.FASTING,
        ).validate(units.copy(glucose = GlucoseUnit.MMOL_L), now)

        assertThat(result.isValid).isTrue()
        val reading = result.reading!!
        assertThat(reading.glucoseMgDl!!).isWithin(0.01).of(99.1)
        assertThat(reading.mealContext).isEqualTo(MealContext.FASTING)
    }

    @Test
    fun weightTypedInPoundsIsStoredInKilograms() {
        val result = ReadingInput(
            metric = MetricType.WEIGHT,
            recordedAt = now,
            weight = "160",
        ).validate(units.copy(weight = WeightUnit.LB), now)

        assertThat(result.isValid).isTrue()
        assertThat(result.reading!!.weightKg!!).isWithin(0.01).of(72.57)
    }

    @Test
    fun bodyFatIsBounded() {
        assertThat(
            ReadingInput(
                metric = MetricType.BODY_FAT,
                recordedAt = now,
                bodyFat = "2.9",
            ).validate(units, now).problemFor(ReadingField.BODY_FAT),
        ).isEqualTo(ReadingProblem.OUT_OF_RANGE)
    }

    @Test
    fun aFutureReadingIsRefused() {
        val result = ReadingInput(
            metric = MetricType.BLOOD_PRESSURE,
            recordedAt = now.plus(Duration.ofHours(1)),
            systolic = "118",
            diastolic = "76",
        ).validate(units, now)

        assertThat(result.problemFor(ReadingField.RECORDED_AT))
            .isEqualTo(ReadingProblem.TIME_IN_FUTURE)
    }

    @Test
    fun anOutOfRangeNumberDoesNotAlsoProduceARelationComplaint() {
        val result = ReadingInput(
            metric = MetricType.BLOOD_PRESSURE,
            recordedAt = now,
            systolic = "20",
            diastolic = "90",
        ).validate(units, now)

        assertThat(result.problemFor(ReadingField.SYSTOLIC))
            .isEqualTo(ReadingProblem.OUT_OF_RANGE)
        // The relation check must not fire when one of the values is already unusable; the
        // range message is the one the user can act on.
        assertThat(result.problemFor(ReadingField.DIASTOLIC)).isNull()
    }

    @Test
    fun aNoteAtTheLimitIsAccepted() {
        val result = ReadingInput(
            metric = MetricType.BODY_FAT,
            recordedAt = now,
            bodyFat = "20",
            note = "a".repeat(ReadingInput.MAX_NOTE_LENGTH),
        ).validate(units, now)

        assertThat(result.isValid).isTrue()
    }

    @Test
    fun aNoteOverTheLimitIsRefused() {
        val result = ReadingInput(
            metric = MetricType.BODY_FAT,
            recordedAt = now,
            bodyFat = "20",
            note = "a".repeat(ReadingInput.MAX_NOTE_LENGTH + 1),
        ).validate(units, now)

        assertThat(result.isValid).isFalse()
        assertThat(result.problemFor(ReadingField.NOTE))
            .isEqualTo(ReadingProblem.NOTE_TOO_LONG)
    }

    @Test
    fun decimalInputRejectsJavaAndScientificNotation() {
        for (malformed in listOf("1e2", "0x1p3", "1.5f", "Infinity", "NaN")) {
            val result = ReadingInput(
                metric = MetricType.BLOOD_GLUCOSE,
                recordedAt = now,
                glucose = malformed,
            ).validate(units, now)

            assertThat(result.problemFor(ReadingField.GLUCOSE))
                .isEqualTo(ReadingProblem.INVALID_NUMBER)
        }
    }

    @Test
    fun anEmptyBloodPressureFormDoesNotThrow() {
        // The editor validates on every keystroke. A reading object with a missing half must not
        // be constructed, because its invariant forbids it.
        val result = ReadingInput(
            metric = MetricType.BLOOD_PRESSURE,
            recordedAt = now,
            systolic = "118",
        ).validate(units, now)

        assertThat(result.isValid).isFalse()
        assertThat(result.problemFor(ReadingField.DIASTOLIC))
            .isEqualTo(ReadingProblem.MISSING)
    }
}
