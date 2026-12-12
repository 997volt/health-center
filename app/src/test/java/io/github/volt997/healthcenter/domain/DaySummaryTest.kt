package io.github.volt997.healthcenter.domain

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Test

class DaySummaryTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private val date = LocalDate.of(2026, 12, 7) // Monday

    private fun medication(
        id: Long = 1L,
        name: String = "Metformin",
        times: Int = 1,
        period: FrequencyPeriod = FrequencyPeriod.DAILY,
        days: List<Int> = emptyList(),
        createdAt: Instant = Instant.parse("2026-11-01T09:00:00Z"),
        archivedAt: Instant? = null,
    ) = Medication(
        id = id,
        name = name,
        createdAt = createdAt,
        times = times,
        period = period,
        days = days,
        archivedAt = archivedAt,
    )

    private fun intake(
        medicationId: Long = 1L,
        dueDate: LocalDate = date,
        slotIndex: Int = 0,
        takenAt: Instant = Instant.parse("2026-12-07T08:00:00Z"),
    ) = MedicationIntake(
        medicationId = medicationId,
        dueDate = dueDate.toEpochDay(),
        slotIndex = slotIndex,
        takenAt = takenAt,
    )

    @Test
    fun aDailyMedicationWithNoDosesReportsEveryDose() {
        val summary = DaySummaryCalculator.summarize(
            medications = listOf(medication(times = 3)),
            intakes = emptyList(),
            date = date,
            zone = zone,
        )

        assertThat(summary.total).isEqualTo(3)
        assertThat(summary.medications.single().missing).isEqualTo(3)
        assertThat(summary.medications.single().scheduled).isEqualTo(3)
        assertThat(summary.isEmpty).isFalse()
    }

    @Test
    fun oneRecordedDoseLeavesTheRemainderMissing() {
        val summary = DaySummaryCalculator.summarize(
            medications = listOf(medication(times = 3)),
            intakes = listOf(intake(slotIndex = 0)),
            date = date,
            zone = zone,
        )

        assertThat(summary.total).isEqualTo(2)
        assertThat(summary.medications.single().missing).isEqualTo(2)
    }

    @Test
    fun everyScheduledDoseRecordedProducesAnEmptySummary() {
        val summary = DaySummaryCalculator.summarize(
            medications = listOf(medication(times = 2)),
            intakes = listOf(intake(slotIndex = 0), intake(slotIndex = 1)),
            date = date,
            zone = zone,
        )

        assertThat(summary.total).isEqualTo(0)
        assertThat(summary.medications).isEmpty()
        assertThat(summary.isEmpty).isTrue()
    }

    @Test
    fun medicationsAreOrderedByMissingCountThenName() {
        val summary = DaySummaryCalculator.summarize(
            medications = listOf(
                medication(id = 1, name = "Metformin", times = 1),
                medication(id = 2, name = "Vitamin D", times = 2),
                medication(id = 3, name = "Amoxicillin", times = 1),
            ),
            intakes = emptyList(),
            date = date,
            zone = zone,
        )

        assertThat(summary.medications.map { it.medicationName })
            .containsExactly("Vitamin D", "Amoxicillin", "Metformin")
            .inOrder()
    }

    @Test
    fun anArchivedMedicationIsNotReported() {
        val summary = DaySummaryCalculator.summarize(
            medications = listOf(
                medication(archivedAt = Instant.parse("2026-12-01T09:00:00Z")),
            ),
            intakes = emptyList(),
            date = date,
            zone = zone,
        )

        assertThat(summary.isEmpty).isTrue()
    }

    @Test
    fun aMedicationCreatedAfterTheDayIsNotReported() {
        val summary = DaySummaryCalculator.summarize(
            medications = listOf(
                medication(createdAt = Instant.parse("2026-12-08T09:00:00Z")),
            ),
            intakes = emptyList(),
            date = date,
            zone = zone,
        )

        assertThat(summary.isEmpty).isTrue()
    }

    @Test
    fun theCreationDayItselfStillCounts() {
        val summary = DaySummaryCalculator.summarize(
            medications = listOf(
                medication(createdAt = Instant.parse("2026-12-07T09:00:00Z")),
            ),
            intakes = emptyList(),
            date = date,
            zone = zone,
        )

        assertThat(summary.total).isEqualTo(1)
    }

    @Test
    fun aWeeklyMedicationOnlyContributesOnItsAssignedDay() {
        val weekly = medication(
            times = 1,
            period = FrequencyPeriod.WEEKLY,
            days = listOf(1),
        )

        val monday = DaySummaryCalculator.summarize(listOf(weekly), emptyList(), date, zone)
        val tuesday = DaySummaryCalculator.summarize(
            listOf(weekly),
            emptyList(),
            date.plusDays(1),
            zone,
        )

        assertThat(monday.total).isEqualTo(1)
        assertThat(tuesday.isEmpty).isTrue()
    }

    @Test
    fun aMonthlyMedicationOnlyContributesOnItsAssignedDay() {
        val monthly = medication(
            times = 1,
            period = FrequencyPeriod.MONTHLY,
            days = listOf(7),
        )

        assertThat(
            DaySummaryCalculator.summarize(listOf(monthly), emptyList(), date, zone).total,
        ).isEqualTo(1)
        assertThat(
            DaySummaryCalculator.summarize(
                listOf(monthly),
                emptyList(),
                date.plusDays(1),
                zone,
            ).isEmpty,
        ).isTrue()
    }

    @Test
    fun anExtraMarkDoesNotFillAScheduledSlot() {
        val summary = DaySummaryCalculator.summarize(
            medications = listOf(medication(times = 2)),
            intakes = listOf(intake(slotIndex = 5)),
            date = date,
            zone = zone,
        )

        assertThat(summary.total).isEqualTo(2)
    }

    @Test
    fun anUnscheduledDayMarkDoesNotFillAScheduledSlot() {
        val summary = DaySummaryCalculator.summarize(
            medications = listOf(medication(times = 1, days = listOf(1), period = FrequencyPeriod.WEEKLY)),
            intakes = listOf(
                intake(
                    dueDate = date.plusDays(1),
                    slotIndex = 0,
                    takenAt = Instant.parse("2026-12-08T08:00:00Z"),
                ),
            ),
            date = date,
            zone = zone,
        )

        assertThat(summary.total).isEqualTo(1)
    }

    @Test
    fun aLateDoseFillsItsScheduledDay() {
        val summary = DaySummaryCalculator.summarize(
            medications = listOf(medication(times = 1)),
            intakes = listOf(
                intake(
                    dueDate = date,
                    slotIndex = 0,
                    takenAt = Instant.parse("2026-12-08T09:00:00Z"),
                ),
            ),
            date = date,
            zone = zone,
        )

        assertThat(summary.isEmpty).isTrue()
    }

    @Test
    fun anEmptyMedicationListProducesAnEmptySummary() {
        val summary = DaySummaryCalculator.summarize(emptyList(), emptyList(), date, zone)

        assertThat(summary.total).isEqualTo(0)
        assertThat(summary.date).isEqualTo(date)
    }

    @Test
    fun theCreationCutoffUsesTheLocalZone() {
        // 23:30 UTC on 7 December is already 8 December in Warsaw.
        val createdLateUtc = Instant.parse("2026-12-07T23:30:00Z")

        val summary = DaySummaryCalculator.summarize(
            medications = listOf(medication(createdAt = createdLateUtc)),
            intakes = emptyList(),
            date = date,
            zone = zone,
        )

        assertThat(summary.isEmpty).isTrue()
    }
}
