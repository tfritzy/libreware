package io.libreware.plainfastingtimer.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.ZoneId
import java.util.Locale

data class WeightEntry(val id: String, val time: Long, val kg: Double)

enum class WeightUnit(val key: String, val perKg: Double) {
    Kg("kg", 1.0),
    Lb("lb", 1 / 0.45359237);

    fun fromKg(kg: Double): Double = kg * perKg
    fun toKg(value: Double): Double = value / perKg

    companion object {
        fun fromKey(key: String?): WeightUnit? = entries.firstOrNull { it.key == key }

        fun forLocale(locale: Locale): WeightUnit =
            if (locale.country in setOf("US", "LR", "MM")) Lb else Kg
    }
}

data class WeightChange(val kg: Double, val since: Long)

object WeightLog {
    const val MIN_KG = 20.0
    const val MAX_KG = 400.0
    const val CHANGE_DAYS = 30L

    fun sorted(entries: List<WeightEntry>): List<WeightEntry> = entries.sortedByDescending { it.time }

    fun latest(entries: List<WeightEntry>): WeightEntry? = entries.maxByOrNull { it.time }

    fun isValidKg(kg: Double): Boolean = kg in MIN_KG..MAX_KG

    private val NUMBER = Regex("""\d{1,4}(\.\d{0,2})?""")

    fun parse(text: String, unit: WeightUnit): Double? {
        val normalized = text.trim().map { c ->
            when {
                Character.isDigit(c) -> '0' + Character.getNumericValue(c)
                c == ',' || c == '.' || c == '\u066B' -> '.'
                else -> c
            }
        }.joinToString("")
        if (!NUMBER.matches(normalized)) return null
        return unit.toKg(normalized.toDouble()).takeIf { isValidKg(it) }
    }

    fun round(value: Double): Double = BigDecimal(value).setScale(1, RoundingMode.HALF_UP).toDouble()

    fun change(entries: List<WeightEntry>, days: Long = CHANGE_DAYS): WeightChange? {
        val latest = latest(entries) ?: return null
        val cutoff = latest.time - days * Fast.DAY
        val window = entries.filter { it.time in cutoff until latest.time }
        val base = window.minByOrNull { it.time } ?: return null
        return WeightChange(latest.kg - base.kg, base.time)
    }

    fun recent(entries: List<WeightEntry>, now: Long, days: Long = 90): List<WeightEntry> =
        entries.filter { it.time >= now - days * Fast.DAY }.sortedBy { it.time }
}

object WeightCsv {
    const val HEADER = "time,weight_kg"

    fun export(entries: List<WeightEntry>, zone: ZoneId): String = buildString {
        append(HEADER).append('\n')
        entries.sortedBy { it.time }.forEach { e ->
            append(CsvFormat.formatTime(e.time, zone)).append(',')
            append(BigDecimal(e.kg).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()).append('\n')
        }
    }

    data class Row(val time: Long, val kg: Double)

    fun parse(text: String): List<Row>? {
        val records = CsvFormat.records(text) ?: return null
        if (records.isEmpty() || CsvFormat.header(records.first()) != HEADER) return null
        return records.drop(1).map { cells ->
            if (cells.size != 2) return null
            val time = CsvFormat.parseTime(cells[0]) ?: return null
            val kg = cells[1].toDoubleOrNull()?.takeIf { WeightLog.isValidKg(it) } ?: return null
            Row(time, kg)
        }
    }

    data class Merge(val entries: List<WeightEntry>, val added: Int, val skipped: Int)

    fun merge(existing: List<WeightEntry>, rows: List<Row>, now: Long, newId: () -> String): Merge {
        val result = existing.toMutableList()
        var added = 0
        var skipped = 0
        rows.sortedBy { it.time }.forEach { row ->
            if (row.time > now || result.any { it.time == row.time }) {
                skipped++
            } else {
                result += WeightEntry(newId(), row.time, row.kg)
                added++
            }
        }
        return Merge(result, added, skipped)
    }
}
