package io.github.volt997.healthcenter.domain

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalTime
import org.junit.Assert.assertThrows
import org.junit.Test

class MedicationCsvTest {
    private val medication = Medication(
        id = 5L,
        name = "Metformin",
        dosage = "500 mg",
        notes = "with food, \"morning\"\nand water",
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        times = 2,
        period = FrequencyPeriod.WEEKLY,
        days = listOf(1, 4),
        archivedAt = Instant.parse("2026-06-01T00:00:00Z"),
    )
    private val intake = MedicationIntake(
        id = 9L,
        medicationId = 5L,
        dueDate = 20_000L,
        slotIndex = 1,
        takenAt = Instant.parse("2026-05-24T08:00:00Z"),
    )

    @Test
    fun roundTripKeepsTheScheduleArchiveAndDoses() {
        val decoded = MedicationCsv.decode(
            MedicationCsv.encode(
                MedicationCsv.Export(listOf(medication), listOf(intake)),
            ),
        )

        assertThat(decoded.skipped).isEqualTo(0)
        val restored = decoded.medications.single()
        assertThat(restored.id).isEqualTo(0L)
        assertThat(restored.name).isEqualTo(medication.name)
        assertThat(restored.dosage).isEqualTo(medication.dosage)
        assertThat(restored.notes).isEqualTo(medication.notes)
        assertThat(restored.createdAt).isEqualTo(medication.createdAt)
        assertThat(restored.times).isEqualTo(2)
        assertThat(restored.period).isEqualTo(FrequencyPeriod.WEEKLY)
        assertThat(restored.days).containsExactly(1, 4).inOrder()
        assertThat(restored.archivedAt).isEqualTo(medication.archivedAt)
        val mark = decoded.marks.single()
        assertThat(mark.medicationName).isEqualTo("Metformin")
        assertThat(mark.dueDate).isEqualTo(20_000L)
        assertThat(mark.slotIndex).isEqualTo(1)
        assertThat(mark.takenAt).isEqualTo(intake.takenAt)
    }

    @Test
    fun reminderTimesSurviveTheNewCsvLayout() {
        val withReminders = medication.copy(
            period = FrequencyPeriod.DAILY,
            times = 2,
            days = emptyList(),
            remindersEnabled = true,
            reminderTimes = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
        )

        val decoded = MedicationCsv.decode(
            MedicationCsv.encode(
                MedicationCsv.Export(listOf(withReminders), emptyList()),
            ),
        )

        assertThat(decoded.skipped).isEqualTo(0)
        val restored = decoded.medications.single()
        assertThat(restored.remindersEnabled).isTrue()
        assertThat(restored.reminderTimes)
            .containsExactly(LocalTime.of(8, 0), LocalTime.of(20, 0)).inOrder()
    }

    @Test
    fun aLegacyZeroPointFiveFileStillDecodes() {
        val legacy = "\uFEFF" + listOf(
            "kind,name,dose,times,period,days,notes,created_at,archived_at,due_date,slot_index,taken_at",
            "medication,Metformin,500 mg,2,DAILY,,,2026-05-24T08:00:00Z,,,,",
            "intake,Metformin,,,,,,,,20000,1,2026-05-24T09:00:00Z",
        ).joinToString("\n")

        val decoded = MedicationCsv.decode(legacy)

        assertThat(decoded.skipped).isEqualTo(0)
        assertThat(decoded.medications.single().remindersEnabled).isFalse()
        assertThat(decoded.medications.single().reminderTimes).isEmpty()
        assertThat(decoded.marks.single().slotIndex).isEqualTo(1)
    }

    @Test
    fun anEmptyFileIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { MedicationCsv.decode("") }
    }

    @Test
    fun theOldFreeTextFormatIsRejected() {
        val old = "kind,name,dose,frequency,notes,created_at,epoch_day,taken_at\n" +
            "medication,Metformin,500 mg,Twice daily,,2026-01-01T00:00:00Z,,\n"
        val error = assertThrows(IllegalArgumentException::class.java) {
            MedicationCsv.decode(old)
        }
        assertThat(error.message).contains("header")
    }

    @Test
    fun rowsThatCannotBeReadAreCountedAndSkipped() {
        val csv = Csv.BOM +
            "kind,name,dose,times,period,days,notes,created_at,archived_at," +
            "due_date,slot_index,taken_at\n" +
            "medication,Metformin,,2,DAILY,,,2026-01-01T00:00:00Z,,,,\n" +
            "medication,Broken,,two,DAILY,,,2026-01-01T00:00:00Z,,,,\n" +
            "medication,,,1,DAILY,,,2026-01-01T00:00:00Z,,,,\n" +
            "intake,Metformin,,,,,,,,not-a-day,0,2026-05-24T08:00:00Z\n" +
            "intake,Metformin,,,,,,,,20000,1,2026-05-24T08:00:00Z\n" +
            "supplement,Vitamin D,,,,\n" +
            "intake,Unknown,,,,,,,,20001,0,2026-05-25T08:00:00Z\n"

        val decoded = MedicationCsv.decode(csv)

        assertThat(decoded.medications.map { it.name }).containsExactly("Metformin")
        assertThat(decoded.marks.map { it.dueDate }).containsExactly(20_000L, 20_001L)
        assertThat(decoded.skipped).isEqualTo(4)
    }
}
