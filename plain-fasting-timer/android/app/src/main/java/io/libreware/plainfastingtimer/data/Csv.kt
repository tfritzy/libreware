package io.libreware.plainfastingtimer.data

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object CsvFormat {
    fun records(text: String): List<List<String>>? {
        val records = mutableListOf<List<String>>()
        var fields = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var wasQuoted = false
        var i = if (text.startsWith("\uFEFF")) 1 else 0

        fun endField() {
            fields += if (wasQuoted) field.toString() else field.toString().trim()
            field.setLength(0)
            wasQuoted = false
        }

        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        quoted = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> if (field.isBlank() && !wasQuoted) {
                        field.setLength(0)
                        quoted = true
                        wasQuoted = true
                    } else {
                        return null
                    }
                    ',' -> endField()
                    '\r' -> Unit
                    '\n' -> {
                        endField()
                        if (fields.any { it.isNotEmpty() }) records += fields
                        fields = mutableListOf()
                    }
                    else -> if (wasQuoted) {
                        if (!c.isWhitespace()) return null
                    } else {
                        field.append(c)
                    }
                }
            }
            i++
        }
        if (quoted) return null
        endField()
        if (fields.any { it.isNotEmpty() }) records += fields
        return records
    }

    fun escape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' } || value != value.trim()) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }

    private val FORMAT = DateTimeFormatter.ISO_OFFSET_DATE_TIME

    fun formatTime(millis: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(millis).atZone(zone).toOffsetDateTime().truncatedTo(ChronoUnit.SECONDS).format(FORMAT)

    fun parseTime(s: String): Long? =
        runCatching { OffsetDateTime.parse(s, FORMAT).toInstant().toEpochMilli() }.getOrNull()

    fun header(record: List<String>): String = record.joinToString(",").lowercase(Locale.ROOT)
}

object Csv {
    const val HEADER = "start,end,goal_minutes,note"
    private const val HEADER_V1 = "start,end,goal_minutes"
    const val MAX_NOTE = 1000

    fun export(fasts: List<Fast>, zone: ZoneId): String = buildString {
        append(HEADER).append('\n')
        fasts.sortedBy { it.start }.forEach { f ->
            append(CsvFormat.formatTime(f.start, zone)).append(',')
            append(f.end?.let { CsvFormat.formatTime(it, zone) } ?: "").append(',')
            append(f.goalMinutes).append(',')
            append(CsvFormat.escape(f.note)).append('\n')
        }
    }

    data class Row(val start: Long, val end: Long?, val goalMinutes: Int, val note: String = "")

    fun parse(text: String): List<Row>? {
        val records = CsvFormat.records(text) ?: return null
        if (records.isEmpty()) return null
        val columns = when (CsvFormat.header(records.first())) {
            HEADER -> 4
            HEADER_V1 -> 3
            else -> return null
        }
        return records.drop(1).map { cells ->
            if (cells.size != columns) return null
            val start = CsvFormat.parseTime(cells[0]) ?: return null
            val end = if (cells[1].isEmpty()) null else CsvFormat.parseTime(cells[1]) ?: return null
            val goal = cells[2].toIntOrNull()?.takeIf { it in Plans.MIN_HOURS * 60..Plans.MAX_HOURS * 60 } ?: return null
            val note = if (columns == 4) cells[3].take(MAX_NOTE) else ""
            Row(start, end, goal, note)
        }
    }

    data class Merge(val fasts: List<Fast>, val added: Int, val skipped: Int)

    fun merge(existing: List<Fast>, rows: List<Row>, now: Long, newId: () -> String): Merge {
        val result = existing.toMutableList()
        var added = 0
        var skipped = 0
        rows.sortedBy { it.start }.forEach { row ->
            val fast = Fast(newId(), row.start, row.end, row.goalMinutes, row.note)
            val duplicate = result.any { it.start == fast.start && it.end == fast.end }
            if (duplicate || FastRules.validate(fast, result, now) != null) {
                skipped++
            } else {
                result += fast
                added++
            }
        }
        return Merge(result, added, skipped)
    }
}
