package io.libreware.simplerepeatalarm.ui

import android.content.Context
import android.text.format.DateFormat
import io.libreware.simplerepeatalarm.R
import io.libreware.simplerepeatalarm.data.Alarm
import io.libreware.simplerepeatalarm.data.nextOccurrence
import io.libreware.simplerepeatalarm.data.nextTrigger
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.TextStyle
import java.time.temporal.TemporalAccessor
import java.time.temporal.WeekFields
import java.util.Locale

fun is24Hour(context: Context): Boolean = DateFormat.is24HourFormat(context)

fun formatTime(context: Context, hour: Int, minute: Int): String {
    val locale = Locale.getDefault()
    // 12-hour patterns come from the locale, so AM/PM lands where it belongs ("오전 9:00", "上午9:00").
    val pattern = if (is24Hour(context)) "H:mm" else DateFormat.getBestDateTimePattern(locale, "hmma")
    return LocalTime.of(hour, minute).format(formatter(pattern))
}

/** A formatter that also uses the locale's digits (Arabic-Indic, Bengali, ...), like the rest of the UI. */
private fun formatter(pattern: String): DateTimeFormatter {
    val locale = Locale.getDefault()
    return DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale))
}

/** "7:30" and "AM" separately (period is null in 24-hour mode). */
fun timeParts(context: Context, hour: Int, minute: Int): Pair<String, String?> {
    val t = LocalTime.of(hour, minute)
    return if (is24Hour(context)) {
        t.format(formatter("H:mm")) to null
    } else {
        t.format(formatter("h:mm")) to t.format(formatter("a"))
    }
}

/** Formats a date with the locale's own ordering for the given skeleton, e.g. "EEEMMMd". */
fun formatDate(date: TemporalAccessor, skeleton: String): String =
    formatter(DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton)).format(date)

/** Days of the week in the order the user's locale expects (Sunday or Monday first). */
fun orderedWeek(): List<DayOfWeek> {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    return (0 until 7).map { first.plus(it.toLong()) }
}

private val WEEKDAYS = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

private fun dayList(context: Context, days: Set<DayOfWeek>): String =
    orderedWeek().filter { it in days }
        .joinToString(context.getString(R.string.list_separator)) { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }

fun daysSummary(context: Context, days: Set<DayOfWeek>): String = when {
    days.isEmpty() -> context.getString(R.string.days_once)
    days.size == 7 -> context.getString(R.string.days_every_day)
    days == WEEKDAYS -> context.getString(R.string.days_weekdays)
    days == WEEKEND -> context.getString(R.string.days_weekends)
    else -> dayList(context, days)
}

fun intervalLabel(context: Context, minutes: Int): String = when {
    minutes < 60 -> context.getString(R.string.interval_min, minutes)
    minutes % 60 == 0 -> context.resources.getQuantityString(R.plurals.interval_hours, minutes / 60, minutes / 60)
    else -> context.getString(R.string.interval_h_min, minutes / 60, minutes % 60)
}

/** "every 45 min" / "every hour", for use inside sentences. */
fun everyInterval(context: Context, minutes: Int): String =
    if (minutes == 60) context.getString(R.string.every_hour)
    else context.getString(R.string.every_interval, intervalLabel(context, minutes))

/** Drops a doubled full stop when a sentence ends with an abbreviated day ("Mo., Do.."). */
private fun tidy(sentence: String): String = sentence.replace("..", ".")

fun ringLabel(context: Context, seconds: Int): String =
    if (seconds < 60) context.getString(R.string.seconds_short, seconds)
    else context.getString(R.string.interval_min, seconds / 60)

fun minutesLabel(context: Context, minutes: Int): String = context.getString(R.string.interval_min, minutes)

/** e.g. "Weekdays · every 30 min until 5:00 PM" */
fun scheduleSummary(context: Context, alarm: Alarm, now: ZonedDateTime = ZonedDateTime.now()): String {
    val days = if (alarm.isOneTime) {
        val next = alarm.nextOccurrence(now)?.windowStart?.toLocalDate()
        when (next) {
            null -> context.getString(R.string.days_once)
            LocalDate.now(now.zone) -> context.getString(R.string.today)
            LocalDate.now(now.zone).plusDays(1) -> context.getString(R.string.tomorrow)
            else -> formatDate(next, "EEEMMMd")
        }
    } else {
        daysSummary(context, alarm.days)
    }
    if (!alarm.intervalEnabled) return days
    return context.getString(
        R.string.schedule_interval,
        days,
        everyInterval(context, alarm.intervalMinutes),
        formatTime(context, alarm.endHour, alarm.endMinute),
    )
}

/** "6 h 12 min" style countdown. */
fun shortDuration(context: Context, d: Duration): String {
    val totalMin = ((d.seconds + 59) / 60).coerceAtLeast(0)
    if (totalMin == 0L) return context.getString(R.string.dur_less_than_minute)
    val days = (totalMin / (60 * 24)).toInt()
    val hours = ((totalMin / 60) % 24).toInt()
    val mins = (totalMin % 60).toInt()
    return buildList {
        if (days > 0) add(context.getString(R.string.dur_days, days))
        if (hours > 0) add(context.getString(R.string.dur_hours, hours))
        if (mins > 0) add(context.getString(R.string.dur_minutes, mins))
    }.joinToString(" ")
}

/** "Alarm set for 6 hours and 12 minutes from now." */
fun alarmSetMessage(context: Context, alarm: Alarm, now: ZonedDateTime = ZonedDateTime.now()): String? {
    val next = alarm.nextTrigger(now)?.first ?: return null
    val totalMin = ((Duration.between(now, next).seconds + 59) / 60).coerceAtLeast(0)
    if (totalMin < 1) return context.getString(R.string.alarm_set_soon)
    val days = (totalMin / (60 * 24)).toInt()
    val hours = ((totalMin / 60) % 24).toInt()
    val mins = (totalMin % 60).toInt()
    val res = context.resources
    val parts = buildList {
        if (days > 0) add(res.getQuantityString(R.plurals.n_days, days, days))
        if (hours > 0) add(res.getQuantityString(R.plurals.n_hours, hours, hours))
        if (mins > 0) add(res.getQuantityString(R.plurals.n_minutes, mins, mins))
    }
    val joined = when (parts.size) {
        1 -> parts[0]
        2 -> context.getString(R.string.join_two, parts[0], parts[1])
        else -> context.getString(R.string.join_three, parts[0], parts[1], parts[2])
    }
    return context.getString(R.string.alarm_set, joined)
}

/**
 * One sentence describing exactly what an alarm does, e.g.
 * "Rings at 9:00, then every 45 min until 17:00, on weekdays."
 */
fun describeAlarm(context: Context, alarm: Alarm): String {
    val start = formatTime(context, alarm.hour, alarm.minute)
    val dayPhrase = when {
        alarm.isOneTime -> null
        alarm.days.size == 7 -> context.getString(R.string.phrase_every_day)
        alarm.days == WEEKDAYS -> context.getString(R.string.phrase_weekdays)
        alarm.days == WEEKEND -> context.getString(R.string.phrase_weekends)
        else -> context.getString(R.string.phrase_days, dayList(context, alarm.days))
    }
    if (!alarm.intervalEnabled) {
        return if (dayPhrase == null) context.getString(R.string.desc_once, start)
        else tidy(context.getString(R.string.desc_days, start, dayPhrase))
    }
    val every = everyInterval(context, alarm.intervalMinutes)
    val end = formatTime(context, alarm.endHour, alarm.endMinute)
    return if (dayPhrase == null) context.getString(R.string.desc_interval_once, start, every, end)
    else tidy(context.getString(R.string.desc_interval_days, start, every, end, dayPhrase))
}

/**
 * Tight tracking for the big clock digits, but only for Latin digits: Arabic-Indic and Bengali
 * digits come from a fallback font, and negative spacing clips their last glyph.
 */
fun tightSpacing(text: String, amount: androidx.compose.ui.unit.TextUnit): androidx.compose.ui.unit.TextUnit =
    if (text.all { it.code < 128 }) amount else androidx.compose.ui.unit.TextUnit(0f, androidx.compose.ui.unit.TextUnitType.Sp)
