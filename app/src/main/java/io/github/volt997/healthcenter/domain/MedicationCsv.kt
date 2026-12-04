package io.github.volt997.healthcenter.domain

import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * The interchange format for the medication list, its schedules and its recorded doses.
 *
 * The readings CSV stays a flat table of measurements; medications need two row shapes, so this
 * file carries a `kind` column. One row describes a medication (schedule and archive state), the
 * following `intake` rows describe recorded doses by medication name, scheduled day, dose number
 * and time. The 0.3.0 free-text format is deliberately not supported: the header check rejects
 * it with a clear message instead of guessing at a schedule.
 *
 * Import merges instead of replacing: a medication is matched by its exact name, a missing one is
 * created, and a dose that is already recorded stays as it is. Re-importing is therefore safe.
 */
object MedicationCsv {
    private val REMINDER_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    private const val KIND_MEDICATION = "medication"
    private const val KIND_INTAKE = "intake"

    private val HEADER = listOf(
        "kind",
        "name",
        "dose",
        "times",
        "period",
        "days",
        "notes",
        "created_at",
        "archived_at",
        "reminders_enabled",
        "reminder_times",
        "due_date",
        "slot_index",
        "taken_at",
    )

    /** The 0.5.0 layout, accepted so a backup made before reminders still imports. */
    private val LEGACY_HEADER = listOf(
        "kind",
        "name",
        "dose",
        "times",
        "period",
        "days",
        "notes",
        "created_at",
        "archived_at",
        "due_date",
        "slot_index",
        "taken_at",
    )

    private const val MAX_ROWS = 100_000

    data class Export(
        val medications: List<Medication>,
        val intakes: List<MedicationIntake>,
    )

    data class Mark(
        val medicationName: String,
        val dueDate: Long,
        val slotIndex: Int,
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
        val medicationsWithReminders: Int = 0,
    )

    fun encode(export: Export): String = buildString {
        append(Csv.BOM)
        append(HEADER.joinToString(","))
        append('\n')
        val names = export.medications.associate { it.id to it.name }
        export.medications.forEach { medication ->
            append(
                Csv.encodeRow(
                    listOf(
                        KIND_MEDICATION,
                        medication.name,
                        medication.dosage.orEmpty(),
                        medication.times.toString(),
                        medication.period.name,
                        medication.days.joinToString(","),
                        medication.notes.orEmpty(),
                        medication.createdAt.toString(),
                        medication.archivedAt?.toString().orEmpty(),
                        if (medication.remindersEnabled) "1" else "0",
                        medication.reminderTimes.joinToString(",") {
                            it.format(REMINDER_TIME_FORMAT)
                        },
                        "",
                        "",
                        "",
                    ),
                ),
            )
            append('\n')
        }
        export.intakes.forEach { intake ->
            val name = names[intake.medicationId] ?: return@forEach
            append(
                Csv.encodeRow(
                    listOf(
                        KIND_INTAKE,
                        name,
                        "",
                        "",
                        "",
                        "",
                        "",
                        "",
                        "",
                        "",
                        "",
                        intake.dueDate.toString(),
                        intake.slotIndex.toString(),
                        intake.takenAt.toString(),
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
        val legacy = header == LEGACY_HEADER
        require(legacy || header == HEADER) {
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
            if (row.size != header.size) {
                skipped++
                return@forEach
            }
            when (row[0].trim()) {
                KIND_MEDICATION -> {
                    val medication = decodeMedication(row, legacy)
                    if (medication == null) skipped++ else medications += medication
                }

                KIND_INTAKE -> {
                    val mark = decodeMark(row, legacy)
                    if (mark == null) skipped++ else marks += mark
                }

                else -> skipped++
            }
        }
        return Decoded(medications, marks, skipped)
    }

    private fun decodeMedication(row: List<String>, legacy: Boolean): Medication? {
        val createdAt = runCatching { Instant.parse(row[7].trim()) }.getOrNull() ?: return null
        val archivedAt = row[8].trim()
            .takeIf { it.isNotEmpty() }
            ?.let { stored -> runCatching { Instant.parse(stored) }.getOrNull() }
        if (row[8].isNotBlank() && archivedAt == null) return null
        val period = FrequencyPeriod.entries.firstOrNull { it.name == row[4].trim() } ?: return null
        val days = row[5].split(',')
            .mapNotNull { it.trim().toIntOrNull() }
        val remindersEnabled = !legacy && row[9].trim() == "1"
        val reminderTimes = if (remindersEnabled) {
            row[10].split(',')
                .mapNotNull { stored ->
                    runCatching { LocalTime.parse(stored.trim()) }.getOrNull()
                }
        } else {
            emptyList()
        }
        val validation = validateMedication(
            id = 0L,
            name = row[1],
            dosage = row[2],
            times = row[3],
            period = period,
            days = days,
            notes = row[6],
            createdAt = createdAt,
            remindersEnabled = remindersEnabled,
            reminderTimes = reminderTimes,
        )
        return validation.medication?.copy(archivedAt = archivedAt)
    }

    private fun decodeMark(row: List<String>, legacy: Boolean): Mark? {
        val name = row[1].trim()
        if (name.isEmpty()) return null
        val dueIndex = if (legacy) 9 else 11
        val slotIndex = row[dueIndex + 1].trim().toIntOrNull() ?: return null
        if (slotIndex < 0) return null
        val dueDate = row[dueIndex].trim().toLongOrNull() ?: return null
        val takenAt = runCatching { Instant.parse(row[dueIndex + 2].trim()) }.getOrNull() ?: return null
        return Mark(name, dueDate, slotIndex, takenAt)
    }
}
