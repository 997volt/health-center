package io.github.volt997.healthcenter.domain

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalTime
import org.junit.Test

class MedicationInputTest {
    private val createdAt = Instant.parse("2026-05-24T08:00:00Z")
    private val created = Medication(
        name = "Metformin",
        dosage = "500 mg",
        notes = null,
        createdAt = createdAt,
        times = 2,
        period = FrequencyPeriod.DAILY,
    )

    private fun validate(
        name: String = "Metformin",
        dosage: String = "500 mg",
        times: String = "2",
        period: FrequencyPeriod = FrequencyPeriod.DAILY,
        days: List<Int> = emptyList(),
        notes: String = "",
        id: Long = 0L,
        remindersEnabled: Boolean = false,
        reminderTimes: List<LocalTime> = emptyList(),
    ) = validateMedication(
        id = id,
        name = name,
        dosage = dosage,
        times = times,
        period = period,
        days = days,
        notes = notes,
        createdAt = createdAt,
        remindersEnabled = remindersEnabled,
        reminderTimes = reminderTimes,
    )

    @Test
    fun validFieldsTrimAndNullEmptyOptionalValues() {
        val result = validate(
            name = "  Metformin  ",
            dosage = "  ",
            notes = "  with food  ",
        )

        assertThat(result.problems).isEmpty()
        assertThat(result.medication).isEqualTo(
            created.copy(name = "Metformin", dosage = null, notes = "with food"),
        )
    }

    @Test
    fun timesMustBeAWholeNumberInRange() {
        assertThat(validate(times = "").problems[MedicationField.TIMES])
            .isEqualTo(MedicationProblem.REQUIRED)
        assertThat(validate(times = "two").problems[MedicationField.TIMES])
            .isEqualTo(MedicationProblem.NOT_A_NUMBER)
        assertThat(validate(times = "0").problems[MedicationField.TIMES])
            .isEqualTo(MedicationProblem.OUT_OF_RANGE)
        assertThat(validate(times = "13").problems[MedicationField.TIMES])
            .isEqualTo(MedicationProblem.OUT_OF_RANGE)
    }

    @Test
    fun nameIsRequiredAndLengthsAreCapped() {
        assertThat(validate(name = " ").problems[MedicationField.NAME])
            .isEqualTo(MedicationProblem.REQUIRED)
        assertThat(validate(notes = "x".repeat(MAX_MEDICATION_NOTES_LENGTH + 1))
            .problems[MedicationField.NOTES]).isEqualTo(MedicationProblem.TOO_LONG)
    }

    @Test
    fun weeklySchedulesNeedOneValidDayPerDose() {
        val wrong = validate(period = FrequencyPeriod.WEEKLY, times = "2", days = listOf(1))
        assertThat(wrong.problems[MedicationField.DAYS])
            .isEqualTo(MedicationProblem.DAY_COUNT)

        val duplicate = validate(
            period = FrequencyPeriod.WEEKLY,
            times = "2",
            days = listOf(1, 1),
        )
        assertThat(duplicate.problems[MedicationField.DAYS])
            .isEqualTo(MedicationProblem.DAY_COUNT)

        val valid = validate(period = FrequencyPeriod.WEEKLY, times = "2", days = listOf(4, 1))
        assertThat(valid.problems).isEmpty()
        assertThat(valid.medication?.days).containsExactly(1, 4).inOrder()
    }

    @Test
    fun monthlyDaysAboveTwentyEightAreRejected() {
        val result = validate(
            period = FrequencyPeriod.MONTHLY,
            times = "1",
            days = listOf(29),
        )

        assertThat(result.problems[MedicationField.DAYS])
            .isEqualTo(MedicationProblem.DAY_COUNT)
    }

    @Test
    fun remindersNeedOneDistinctTimePerDose() {
        val wrongCount = validate(
            remindersEnabled = true,
            reminderTimes = listOf(LocalTime.of(8, 0)),
        )
        assertThat(wrongCount.problems[MedicationField.REMINDERS])
            .isEqualTo(MedicationProblem.REMINDER_COUNT)

        val duplicate = validate(
            remindersEnabled = true,
            reminderTimes = listOf(LocalTime.of(8, 0), LocalTime.of(8, 0)),
        )
        assertThat(duplicate.problems[MedicationField.REMINDERS])
            .isEqualTo(MedicationProblem.REMINDER_DUPLICATE)

        val valid = validate(
            remindersEnabled = true,
            reminderTimes = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
        )
        assertThat(valid.problems).isEmpty()
        assertThat(valid.medication?.remindersEnabled).isTrue()
        assertThat(valid.medication?.reminderTimes)
            .containsExactly(LocalTime.of(8, 0), LocalTime.of(20, 0)).inOrder()
    }

    @Test
    fun weeklyRemindersNeedExactlyOneTimeAndDisabledRemindersAreDropped() {
        val weekly = validate(
            period = FrequencyPeriod.WEEKLY,
            times = "2",
            days = listOf(1, 4),
            remindersEnabled = true,
            reminderTimes = listOf(LocalTime.of(9, 0)),
        )
        assertThat(weekly.problems).isEmpty()
        assertThat(weekly.medication?.reminderTimes).containsExactly(LocalTime.of(9, 0))

        val disabled = validate(
            remindersEnabled = false,
            reminderTimes = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
        )
        assertThat(disabled.medication?.remindersEnabled).isFalse()
        assertThat(disabled.medication?.reminderTimes).isEmpty()
    }

    @Test
    fun editingKeepsTheIdAndCreationTime() {
        val result = validate(id = 42L, notes = "evening")

        assertThat(result.medication?.id).isEqualTo(42L)
        assertThat(result.medication?.createdAt).isEqualTo(createdAt)
    }
}
