package io.github.volt997.healthcenter.domain

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import org.junit.Assert.assertThrows
import org.junit.Test

class MedicationCsvTest {
    private val medication = Medication(
        id = 5L,
        name = "Metformin",
        dosage = "500 mg",
        frequency = "Twice daily",
        notes = "with food, \"morning\"\nand water",
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
    )
    private val mark = MedicationCsv.Mark(
        medicationName = "Metformin",
        epochDay = 20_000L,
        takenAt = Instant.parse("2026-05-24T08:00:00Z"),
    )

    @Test
    fun roundTripKeepsMedicationsAndMarks() {
        val decoded = MedicationCsv.decode(
            MedicationCsv.encode(
                MedicationCsv.Export(
                    medications = listOf(medication),
                    marks = listOf(mark),
                ),
            ),
        )

        assertThat(decoded.skipped).isEqualTo(0)
        val restored = decoded.medications.single()
        assertThat(restored.id).isEqualTo(0L)
        assertThat(restored.name).isEqualTo(medication.name)
        assertThat(restored.dosage).isEqualTo(medication.dosage)
        assertThat(restored.frequency).isEqualTo(medication.frequency)
        assertThat(restored.notes).isEqualTo(medication.notes)
        assertThat(restored.createdAt).isEqualTo(medication.createdAt)
        assertThat(decoded.marks).containsExactly(mark)
    }

    @Test
    fun anEmptyFileIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            MedicationCsv.decode("")
        }
    }

    @Test
    fun aDifferentHeaderIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            MedicationCsv.decode("kind,name\nmedication,Metformin\n")
        }
    }

    @Test
    fun rowsThatCannotBeReadAreCountedAndSkipped() {
        val csv = Csv.BOM +
            "kind,name,dose,frequency,notes,created_at,epoch_day,taken_at\n" +
            "medication,Metformin,,Twice daily,,2026-01-01T00:00:00Z,,\n" +
            "medication,,,,,not-a-date,,\n" +
            "medication,,,Twice daily,,2026-01-01T00:00:00Z,,\n" +
            "intake,Metformin,,,,,not-a-day,2026-05-24T08:00:00Z\n" +
            "intake,Metformin,,,,,20000,2026-05-24T08:00:00Z\n" +
            "supplement,Vitamin D,,,,\n" +
            "intake,Unknown,,,,,20001,2026-05-25T08:00:00Z\n"

        val decoded = MedicationCsv.decode(csv)

        assertThat(decoded.medications.map { it.name }).containsExactly("Metformin")
        assertThat(decoded.marks.map { it.epochDay }).containsExactly(20_000L, 20_001L)
        // Three medication rows fail (bad date, blank name, short row), one kind is unknown.
        assertThat(decoded.skipped).isEqualTo(4)
    }

    @Test
    fun textFieldsSurviveQuoting() {
        val tricky = medication.copy(notes = "line one,\nline \"two\"")

        val decoded = MedicationCsv.decode(
            MedicationCsv.encode(MedicationCsv.Export(listOf(tricky), emptyList())),
        )

        assertThat(decoded.medications.single().notes).isEqualTo("line one,\nline \"two\"")
    }
}
