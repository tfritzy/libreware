package io.libreware.daybreak.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import io.libreware.daybreak.R
import io.libreware.daybreak.data.Fast
import io.libreware.daybreak.data.Plans
import io.libreware.daybreak.data.Reminder
import io.libreware.daybreak.data.WeightLog
import io.libreware.daybreak.data.WeightUnit
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.temporal.TemporalAccessor
import java.util.Locale
import kotlin.math.abs

fun is24Hour(context: Context): Boolean = DateFormat.is24HourFormat(context)

private fun formatter(pattern: String): DateTimeFormatter {
    val locale = Locale.getDefault()
    return DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale))
}

private fun zoned(millis: Long, zone: ZoneId = ZoneId.systemDefault()): ZonedDateTime =
    Instant.ofEpochMilli(millis).atZone(zone)

fun formatTime(context: Context, millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val pattern = if (is24Hour(context)) "H:mm" else DateFormat.getBestDateTimePattern(Locale.getDefault(), "hmma")
    return zoned(millis, zone).format(formatter(pattern))
}

fun formatDate(date: TemporalAccessor, skeleton: String): String =
    formatter(DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton)).format(date)

fun dayName(context: Context, millis: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val day = zoned(millis, zone).toLocalDate()
    val today = zoned(now, zone).toLocalDate()
    return when (day) {
        today -> context.getString(R.string.today)
        today.minusDays(1) -> context.getString(R.string.yesterday)
        else -> formatDate(day, if (day.year == today.year) "EEEMMMd" else "EEEMMMdyyyy")
    }
}

fun formatDay(millis: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val day = zoned(millis, zone).toLocalDate()
    val sameYear = day.year == zoned(now, zone).year
    return formatDate(day, if (sameYear) "EEEEMMMMd" else "EEEEMMMMdyyyy")
}

fun dayAndTime(context: Context, millis: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    context.getString(R.string.day_at_time, dayName(context, millis, now, zone), formatTime(context, millis, zone))

fun shortWeekday(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    formatDate(zoned(millis, zone), "EEE")

fun localDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate = zoned(millis, zone).toLocalDate()

fun duration(context: Context, millis: Long): String {
    val totalMin = (millis / Fast.MINUTE).coerceAtLeast(0)
    val hours = (totalMin / 60).toInt()
    val mins = (totalMin % 60).toInt()
    return when {
        hours == 0 -> context.getString(R.string.dur_minutes, mins)
        mins == 0 -> context.getString(R.string.dur_hours, hours)
        else -> context.getString(R.string.dur_hours_minutes, hours, mins)
    }
}

fun clock(millis: Long): String {
    val total = (millis / 1000).coerceAtLeast(0)
    return String.format(Locale.getDefault(), "%d:%02d:%02d", total / 3600, (total / 60) % 60, total % 60)
}

fun goalHours(context: Context, goalMinutes: Int): String = duration(context, goalMinutes * Fast.MINUTE)

fun planTitle(context: Context, goalMinutes: Int): String =
    Plans.ratio(goalMinutes)?.let { localizeDigits(it) } ?: goalHours(context, goalMinutes)

fun planSubtitle(context: Context, goalMinutes: Int): String {
    val eating = Plans.eatingHours(goalMinutes)
    return when {
        eating != null -> context.getString(R.string.plan_daily, goalMinutes / 60, eating)
        goalMinutes < 24 * 60 -> context.getString(R.string.custom)
        else -> context.getString(R.string.plan_extended)
    }
}

class PlanInfo(val level: String, val effort: Int, val about: String)

fun planInfo(context: Context, goalMinutes: Int): PlanInfo? {
    if (goalMinutes % 60 != 0) return null
    val (effort, about) = when (goalMinutes / 60) {
        12 -> 1 to R.string.plan_about_12
        14 -> 1 to R.string.plan_about_14
        16 -> 2 to R.string.plan_about_16
        18 -> 2 to R.string.plan_about_18
        20 -> 3 to R.string.plan_about_20
        23 -> 4 to R.string.plan_about_23
        24 -> 4 to R.string.plan_about_24
        36 -> 0 to R.string.plan_about_36
        48, 72 -> 0 to R.string.plan_about_long
        else -> return null
    }
    val level = when (effort) {
        1 -> R.string.level_easy
        2 -> R.string.level_moderate
        3 -> R.string.level_hard
        4 -> R.string.level_very_hard
        else -> R.string.level_occasional
    }
    return PlanInfo(context.getString(level), effort, context.getString(about))
}

fun localizeDigits(text: String): String {
    val zero = DecimalStyle.of(Locale.getDefault()).zeroDigit
    if (zero == '0') return text
    return text.map { if (it in '0'..'9') zero + (it - '0') else it }.joinToString("")
}

fun tightSpacing(text: String, amount: TextUnit): TextUnit =
    if (text.all { it.code < 128 }) amount else TextUnit(0f, TextUnitType.Sp)

fun weekdayName(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }

fun formatMinuteOfDay(context: Context, minuteOfDay: Int): String {
    val pattern = if (is24Hour(context)) "H:mm" else DateFormat.getBestDateTimePattern(Locale.getDefault(), "hmma")
    return formatter(pattern).format(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60))
}

fun daysSummary(context: Context, days: Int): String = when (days and Reminder.ALL_DAYS) {
    Reminder.ALL_DAYS -> context.getString(R.string.every_day)
    0 -> context.getString(R.string.no_days)
    else -> orderedWeekdays().filter { Reminder.includes(days, it) }
        .joinToString(", ") { it.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault()) }
}

fun weightNumber(kg: Double, unit: WeightUnit): String {
    val format = NumberFormat.getNumberInstance()
    format.minimumFractionDigits = 1
    format.maximumFractionDigits = 1
    return format.format(WeightLog.round(unit.fromKg(kg)))
}

fun unitLabel(context: Context, unit: WeightUnit): String =
    context.getString(if (unit == WeightUnit.Kg) R.string.unit_kg else R.string.unit_lb)

fun weight(context: Context, kg: Double, unit: WeightUnit): String =
    context.getString(R.string.weight_value, weightNumber(kg, unit), unitLabel(context, unit))

fun weightChange(context: Context, kg: Double, unit: WeightUnit): String {
    val rounded = WeightLog.round(unit.fromKg(kg))
    val text = context.getString(R.string.weight_value, weightNumber(abs(rounded), WeightUnit.Kg), unitLabel(context, unit))
    return when {
        rounded > 0 -> "+$text"
        rounded < 0 -> "\u2212$text"
        else -> text
    }
}
