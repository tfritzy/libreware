package io.libreware.plainfastingtimer.data

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object Csv {
    const val HEADER = "start,end,goal_minutes"
    private val FORMAT = DateTimeFormatter.ISO_OFFSET_DATE_TIME

    fun export(fasts: List<Fast>, zone: ZoneId): String = buildString {
        append(HEADER).append('\n')
        fasts.sortedBy { it.start }.forEach { f ->
            append(format(f.start, zone)).append(',')
            append(f.end?.let { format(it, zone) } ?: "").append(',')
            append(f.goalMinutes).append('\n')
        }
    }

    private fun format(millis: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(millis).atZone(zone).toOffsetDateTime().truncatedTo(ChronoUnit.SECONDS).format(FORMAT)

    data class Row(val start: Long, val end: Long?, val goalMinutes: Int)

    fun parse(text: String): List<Row>? {
        val lines = text.lineSequence().map { it.trim().removePrefix("\uFEFF") }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty() || lines.first().lowercase() != HEADER) return null
        return lines.drop(1).map { line ->
            val cells = line.split(',').map { it.trim() }
            if (cells.size != 3) return null
            val start = parseTime(cells[0]) ?: return null
            val end = if (cells[1].isEmpty()) null else parseTime(cells[1]) ?: return null
            val goal = cells[2].toIntOrNull()?.takeIf { it in Plans.MIN_HOURS * 60..Plans.MAX_HOURS * 60 } ?: return null
            Row(start, end, goal)
        }
    }

    private fun parseTime(s: String): Long? =
        runCatching { OffsetDateTime.parse(s, FORMAT).toInstant().toEpochMilli() }.getOrNull()

    data class Merge(val fasts: List<Fast>, val added: Int, val skipped: Int)

    fun merge(existing: List<Fast>, rows: List<Row>, now: Long, newId: () -> String): Merge {
        val result = existing.toMutableList()
        var added = 0
        var skipped = 0
        rows.sortedBy { it.start }.forEach { row ->
            val fast = Fast(newId(), row.start, row.end, row.goalMinutes)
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
