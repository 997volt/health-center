package io.github.volt997.healthcenter.domain

import java.time.Instant

/**
 * The interchange format for the medication list and its daily marks.
 *
 * The readings CSV deliberately stays a flat table of measurements; medications need two row
 * shapes, so this file carries a `kind` column. One row describes a medication, the following
 * `intake` rows describe its marked days. The `taken_at` time is exported so nothing the app
 * stores is lost, even though only the day is shown.
 *
 * Import merges instead of replacing: a medication is matched by its exact name, and a day that
 * is already marked stays marked. That makes importing the same file twice harmless. Because the
 * name is the only key, two medications that share an exact name are indistinguishable in this
 * format: the first by id receives the marks on import.
 */
object MedicationCsv {
    private const val KIND_MEDICATION = "medication"
    private const val KIND_INTAKE = "intake"

    private val HEADER = listOf(
        "kind",
        "name",
        "dose",
        "frequency",
        "notes",
        "created_at",
        "epoch_day",
        "taken_at",
    )

    private const val MAX_ROWS = 100_000

    /** A medication plus every mark that belongs to it. */
    data class Export(
        val medications: List<Medication>,
        val marks: List<Mark>,
    )

    /** One taken day, tied to its medication by name so a file survives a database id change. */
    data class Mark(
        val medicationName: String,
        val epochDay: Long,
        val takenAt: Instant,
    )

    data class Decoded(
        val medications: List<Medication>,
        val marks: List<Mark>,
        val skipped: Int,
    )

    data class ImportCounts(
        val medications: Int,
        val marks: Int,
        val skipped: Int,
    )

    fun encode(export: Export): String = buildString {
        append(Csv.BOM)
        append(HEADER.joinToString(","))
        append('\n')
        export.medications.forEach { medication ->
            append(
                Csv.encodeRow(
                    listOf(
                        KIND_MEDICATION,
                        medication.name,
                        medication.dosage.orEmpty(),
                        medication.frequency,
                        medication.notes.orEmpty(),
                        medication.createdAt.toString(),
                        "",
                        "",
                    ),
                ),
            )
            append('\n')
        }
        export.marks.forEach { mark ->
            append(
                Csv.encodeRow(
                    listOf(
                        KIND_INTAKE,
                        mark.medicationName,
                        "",
                        "",
                        "",
                        "",
                        mark.epochDay.toString(),
                        mark.takenAt.toString(),
                    ),
                ),
            )
            append('\n')
        }
    }

    fun decode(text: String): Decoded {
        val body = text.removePrefix(Csv.BOM)
        require(body.isNotBlank()) { "The file is empty" }
        val rows = Csv.parseRows(body)
        require(rows.isNotEmpty()) { "The file is empty" }
        val header = rows.first().map { it.trim() }
        require(header == HEADER) {
            "Expected a Health Center medication CSV header, found: ${header.joinToString(",")}"
        }
        val dataRows = rows.drop(1).filterNot { row -> row.all { it.isBlank() } }
        require(dataRows.size <= MAX_ROWS) {
            "The file has more than $MAX_ROWS rows"
        }

        val medications = mutableListOf<Medication>()
        val marks = mutableListOf<Mark>()
        var skipped = 0
        dataRows.forEach { row ->
            if (row.size != HEADER.size) {
                skipped++
                return@forEach
            }
            when (row[0].trim()) {
                KIND_MEDICATION -> {
                    val medication = decodeMedication(row)
                    if (medication == null) skipped++ else medications += medication
                }

                KIND_INTAKE -> {
                    val mark = decodeMark(row)
                    if (mark == null) skipped++ else marks += mark
                }

                else -> skipped++
            }
        }
        return Decoded(medications, marks, skipped)
    }

    private fun decodeMedication(row: List<String>): Medication? {
        val createdAt = runCatching { Instant.parse(row[5].trim()) }.getOrNull() ?: return null
        val validation = validateMedication(
            id = 0L,
            name = row[1],
            dosage = row[2],
            frequency = row[3],
            notes = row[4],
            createdAt = createdAt,
        )
        return validation.medication
    }

    private fun decodeMark(row: List<String>): Mark? {
        val name = row[1].trim()
        if (name.isEmpty()) return null
        val epochDay = row[6].trim().toLongOrNull() ?: return null
        val takenAt = runCatching { Instant.parse(row[7].trim()) }.getOrNull() ?: return null
        return Mark(medicationName = name, epochDay = epochDay, takenAt = takenAt)
    }
}
