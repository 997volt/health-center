package io.github.volt997.healthcenter.domain

import com.google.common.truth.Truth.assertThat
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Test

class ReminderScheduleTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private val now = ZonedDateTime.of(2026, 12, 3, 9, 0, 0, 0, zone)

    private fun daily(
        times: Int = 2,
        reminderTimes: List<LocalTime> = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
        enabled: Boolean = true,
    ) = Medication(
        id = 7,
        name = "Metformin",
        createdAt = java.time.Instant.parse("2026-11-01T00:00:00Z"),
        times = times,
        period = FrequencyPeriod.DAILY,
        remindersEnabled = enabled,
        reminderTimes = reminderTimes,
    )

    @Test
    fun dailyRemindersUseEachSlotTimeAndSkipPastTimes() {
        val occurrences = ReminderSchedule.nextOccurrences(daily(), emptySet(), now)

        assertThat(occurrences).hasSize(2)
        assertThat(occurrences[0].slotIndex).isEqualTo(1)
        assertThat(occurrences[0].dueDate).isEqualTo(now.toLocalDate())
        assertThat(occurrences[0].time).isEqualTo(LocalTime.of(20, 0))
        assertThat(occurrences[1].slotIndex).isEqualTo(0)
        assertThat(occurrences[1].dueDate).isEqualTo(now.toLocalDate().plusDays(1))
    }

    @Test
    fun aTakenDoseIsSkippedForItsNextSlot() {
        val taken = setOf(now.toLocalDate().toEpochDay() to 1)

        val occurrences = ReminderSchedule.nextOccurrences(daily(), taken, now)

        // Both slots move to tomorrow: slot 0's time has passed and slot 1 is already taken.
        assertThat(occurrences.map { it.slotIndex }).containsExactly(0, 1).inOrder()
        assertThat(occurrences.map { it.dueDate })
            .containsExactly(now.toLocalDate().plusDays(1), now.toLocalDate().plusDays(1))
    }

    @Test
    fun aWeeklyScheduleRemindsOnItsNextAssignedDay() {
        val medication = Medication(
            id = 8,
            name = "Vitamin D",
            createdAt = java.time.Instant.parse("2026-11-01T00:00:00Z"),
            times = 2,
            period = FrequencyPeriod.WEEKLY,
            days = listOf(1, 4),
            remindersEnabled = true,
            reminderTimes = listOf(LocalTime.of(9, 30)),
        )

        val occurrences = ReminderSchedule.nextOccurrences(medication, emptySet(), now)

        assertThat(occurrences).hasSize(1)
        assertThat(occurrences.single().slotIndex).isEqualTo(0)
        assertThat(occurrences.single().dueDate.dayOfWeek.value).isEqualTo(4)
        assertThat(occurrences.single().time).isEqualTo(LocalTime.of(9, 30))
    }

    @Test
    fun disabledOrArchivedMedicationsHaveNoReminders() {
        assertThat(ReminderSchedule.nextOccurrences(daily(enabled = false), emptySet(), now)).isEmpty()
        assertThat(
            ReminderSchedule.nextOccurrences(
                daily().copy(archivedAt = java.time.Instant.parse("2026-12-01T00:00:00Z")),
                emptySet(),
                now,
            ),
        ).isEmpty()
    }

    @Test
    fun monthlySchedulesRemindOnTheirNextAssignedDay() {
        val medication = Medication(
            id = 9,
            name = "Alendronate",
            createdAt = java.time.Instant.parse("2026-11-01T00:00:00Z"),
            times = 2,
            period = FrequencyPeriod.MONTHLY,
            days = listOf(3, 15),
            remindersEnabled = true,
            reminderTimes = listOf(LocalTime.of(9, 30)),
        )
        val afterNine = ZonedDateTime.of(2026, 12, 3, 10, 0, 0, 0, zone)

        val occurrences = ReminderSchedule.nextOccurrences(medication, emptySet(), afterNine)

        assertThat(occurrences).hasSize(1)
        assertThat(occurrences.single().dueDate).isEqualTo(java.time.LocalDate.of(2026, 12, 15))
        assertThat(occurrences.single().time).isEqualTo(LocalTime.of(9, 30))
    }

    @Test
    fun defaultReminderTimesSpreadDailyDosesAcrossTheDay() {
        assertThat(MedicationSchedule.defaultReminderTimes(FrequencyPeriod.DAILY, 1))
            .containsExactly(LocalTime.of(8, 0))
        assertThat(MedicationSchedule.defaultReminderTimes(FrequencyPeriod.DAILY, 3))
            .containsExactly(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(20, 0))
            .inOrder()
        assertThat(MedicationSchedule.defaultReminderTimes(FrequencyPeriod.WEEKLY, 2))
            .containsExactly(LocalTime.of(8, 0))
    }

    @Test
    fun normalizingRemindersKeepsTheCountDistinctAndOneForWeekly() {
        val increased = MedicationSchedule.normalizeReminderTimes(
            FrequencyPeriod.DAILY,
            count = 2,
            current = listOf(LocalTime.of(9, 0)),
        )
        assertThat(increased).hasSize(2)
        assertThat(increased).contains(LocalTime.of(9, 0))

        val duplicate = MedicationSchedule.normalizeReminderTimes(
            FrequencyPeriod.DAILY,
            count = 2,
            current = listOf(LocalTime.of(9, 0), LocalTime.of(9, 0)),
        )
        assertThat(duplicate).hasSize(2)
        assertThat(duplicate.distinct()).hasSize(2)

        val weekly = MedicationSchedule.normalizeReminderTimes(
            FrequencyPeriod.WEEKLY,
            count = 2,
            current = listOf(LocalTime.of(9, 0), LocalTime.of(20, 0)),
        )
        assertThat(weekly).containsExactly(LocalTime.of(9, 0))
    }

    @Test
    fun missingReminderTimesProduceNoOccurrence() {
        assertThat(
            ReminderSchedule.nextOccurrences(
                daily(reminderTimes = emptyList()),
                emptySet(),
                now,
            ),
        ).isEmpty()
    }

    @Test
    fun anExactTimeNowMovesToTheNextDay() {
        val atEight = ZonedDateTime.of(2026, 12, 3, 8, 0, 0, 0, zone)
        val occurrences = ReminderSchedule.nextOccurrences(
            daily(times = 1, reminderTimes = listOf(LocalTime.of(8, 0))),
            emptySet(),
            atEight,
        )

        assertThat(occurrences.single().dueDate).isEqualTo(atEight.toLocalDate().plusDays(1))
    }
}
