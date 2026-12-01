package io.github.volt997.healthcenter.domain

/**
 * The small CSV surface both interchange formats share.
 *
 * RFC 4180 parsing is not a library job this app should take a dependency for, and the two
 * exporters must agree on quoting, line endings and the BOM that makes Excel show Polish text.
 */
internal object Csv {
    /** A UTF-8 byte-order mark makes Excel open Polish text as UTF-8 rather than mojibake. */
    const val BOM = "\uFEFF"

    fun parseRows(text: String): List<List<String>> {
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

    fun encodeField(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }

    fun encodeRow(cells: List<String>): String = cells.joinToString(",") { encodeField(it) }
}
