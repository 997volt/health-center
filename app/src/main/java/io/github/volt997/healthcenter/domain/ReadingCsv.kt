package io.github.volt997.healthcenter.domain

import java.math.BigDecimal
import java.time.Instant

/**
 * The plain-text interchange format for a reading timeline.
 *
 * CSV rather than JSON because the first thing a user wants to do with an exported health
 * journal is open it in a spreadsheet. Values are canonical (mg/dL, kg, mmHg, percent), so an
 * export is independent of the unit choices on the device that produced it.
 *
 * The file starts with a header row. Empty cells mean "no value for this metric", which keeps
 * the four shapes in one table. Decoding never throws for a row it cannot understand; such a
 * row is counted in [CsvImportResult.skipped] and the rest of the file is still imported.
 */
object ReadingCsv {
    private val HEADER = listOf(
        "recorded_at",
        "metric",
        "systolic",
        "diastolic",
        "pulse",
        "glucose_mg_dl",
        "meal_context",
        "weight_kg",
        "body_fat_percent",
        "note",
    )

    /** A UTF-8 byte-order mark makes Excel open Polish notes as UTF-8 rather than mojibake. */
    const val BOM = "\uFEFF"

    private const val MAX_ROWS = 20_000

    data class CsvImportResult(
        val readings: List<HealthReading>,
        val skipped: Int,
    ) {
        val imported: Int get() = readings.size
    }

    fun encode(readings: List<HealthReading>): String = buildString {
        append(BOM)
        append(HEADER.joinToString(","))
        append('\n')
        readings.forEach { reading ->
            val cells = listOf(
                reading.recordedAt.toString(),
                reading.metric.name,
                reading.systolic?.toString().orEmpty(),
                reading.diastolic?.toString().orEmpty(),
                reading.pulse?.toString().orEmpty(),
                reading.glucoseMgDl?.canonicalNumber().orEmpty(),
                reading.mealContext?.name.orEmpty(),
                reading.weightKg?.canonicalNumber().orEmpty(),
                reading.bodyFatPercent?.canonicalNumber().orEmpty(),
                reading.note.orEmpty(),
            )
            append(cells.joinToString(",") { it.csvField() })
            append('\n')
        }
    }

    fun decode(
        text: String,
        units: HealthUnits = HealthUnits(),
        now: Instant = Instant.now(),
    ): CsvImportResult {
        val body = text.removePrefix(BOM)
        require(body.isNotBlank()) { "The file is empty" }
        val rows = parseRows(body)
        require(rows.isNotEmpty()) { "The file is empty" }
        val header = rows.first().map { it.trim() }
        require(header == HEADER) {
            "Expected a Health Center CSV header, found: ${header.joinToString(",")}"
        }
        val dataRows = rows.drop(1).filterNot { row -> row.all { it.isBlank() } }
        require(dataRows.size <= MAX_ROWS) {
            "The file has more than $MAX_ROWS rows"
        }

        val imported = mutableListOf<HealthReading>()
        var skipped = 0
        dataRows.forEach { row ->
            val reading = decodeRow(row, units, now)
            if (reading == null) skipped++ else imported += reading
        }
        return CsvImportResult(imported, skipped)
    }

    private fun decodeRow(
        row: List<String>,
        units: HealthUnits,
        now: Instant,
    ): HealthReading? {
        if (row.size !in HEADER.size - 1..HEADER.size) return null
        val metric = MetricType.entries.firstOrNull { it.name == row[1].trim() } ?: return null
        val recordedAt = runCatching { Instant.parse(row[0].trim()) }.getOrNull() ?: return null
        val mealContext = row.getOrNull(6)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { stored -> MealContext.entries.firstOrNull { it.name == stored } }
        val input = ReadingInput(
            metric = metric,
            recordedAt = recordedAt,
            systolic = row[2].trim(),
            diastolic = row[3].trim(),
            pulse = row[4].trim(),
            glucose = row[5].trim(),
            mealContext = mealContext,
            weight = row[7].trim(),
            bodyFat = row[8].trim(),
            note = row.getOrNull(9).orEmpty(),
        )
        return input.validate(units, now).reading
    }

    /** RFC 4180 parsing is not a library job this app should take a dependency for. */
    private fun parseRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var index = 0
        fun endField() {
            row.add(field.toString())
            field.setLength(0)
        }

        fun endRow() {
            endField()
            rows.add(row)
            row = mutableListOf()
        }

        while (index < text.length) {
            val char = text[index]
            if (inQuotes) {
                when {
                    char == '"' && index + 1 < text.length && text[index + 1] == '"' -> {
                        field.append('"')
                        index++
                    }

                    char == '"' -> inQuotes = false
                    else -> field.append(char)
                }
            } else {
                when (char) {
                    '"' -> if (field.isEmpty()) inQuotes = true else field.append(char)
                    ',' -> endField()
                    '\n' -> endRow()
                    '\r' -> {
                        // Treat CRLF as one terminator; a lone CR is also a terminator.
                        if (index + 1 < text.length && text[index + 1] == '\n') index++
                        endRow()
                    }

                    else -> field.append(char)
                }
            }
            index++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }

    private fun Double.canonicalNumber(): String =
        BigDecimal.valueOf(this).stripTrailingZeros().toPlainString()

    private fun String.csvField(): String = if (any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
        "\"${replace("\"", "\"\"")}\""
    } else {
        this
    }
}
