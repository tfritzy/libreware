package io.libreware.simplerepeatalarm.ui

import android.content.Context
import android.text.format.DateFormat
import io.libreware.simplerepeatalarm.data.Alarm
import io.libreware.simplerepeatalarm.data.nextOccurrence
import io.libreware.simplerepeatalarm.data.nextTrigger
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

fun is24Hour(context: Context): Boolean = DateFormat.is24HourFormat(context)

fun formatTime(context: Context, hour: Int, minute: Int): String {
    val pattern = if (is24Hour(context)) "H:mm" else "h:mm a"
    return LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}

/** "7:30" and "AM" separately (period is null in 24-hour mode). */
fun timeParts(context: Context, hour: Int, minute: Int): Pair<String, String?> {
    val t = LocalTime.of(hour, minute)
    return if (is24Hour(context)) {
        t.format(DateTimeFormatter.ofPattern("H:mm")) to null
    } else {
        t.format(DateTimeFormatter.ofPattern("h:mm")) to t.format(DateTimeFormatter.ofPattern("a", Locale.getDefault()))
    }
}

/** Days of the week in the order the user's locale expects (Sunday or Monday first). */
fun orderedWeek(): List<DayOfWeek> {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    return (0 until 7).map { first.plus(it.toLong()) }
}

private val WEEKDAYS = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

fun daysSummary(days: Set<DayOfWeek>): String = when {
    days.isEmpty() -> "Once"
    days.size == 7 -> "Every day"
    days == WEEKDAYS -> "Weekdays"
    days == WEEKEND -> "Weekends"
    else -> orderedWeek().filter { it in days }
        .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
}

fun intervalLabel(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> if (minutes == 60) "1 hour" else "${minutes / 60} hours"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

/** e.g. "Weekdays · every 30 min until 5:00 PM" */
fun scheduleSummary(context: Context, alarm: Alarm, now: ZonedDateTime = ZonedDateTime.now()): String {
    val days = if (alarm.isOneTime) {
        val next = alarm.nextOccurrence(now)?.windowStart?.toLocalDate()
        when (next) {
            null -> "Once"
            LocalDate.now(now.zone) -> "Today"
            LocalDate.now(now.zone).plusDays(1) -> "Tomorrow"
            else -> next.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
        }
    } else {
        daysSummary(alarm.days)
    }
    if (!alarm.intervalEnabled) return days
    return "$days · every ${intervalLabel(alarm.intervalMinutes)} until ${formatTime(context, alarm.endHour, alarm.endMinute)}"
}

/** "6 h 12 min" style countdown. */
fun shortDuration(d: Duration): String {
    val totalMin = ((d.seconds + 59) / 60).coerceAtLeast(0)
    val days = totalMin / (60 * 24)
    val hours = (totalMin / 60) % 24
    val mins = totalMin % 60
    return buildList {
        if (days > 0) add("$days d")
        if (hours > 0) add("$hours h")
        if (mins > 0 || (days == 0L && hours == 0L)) add(if (totalMin == 0L) "less than 1 min" else "$mins min")
    }.joinToString(" ")
}

/** "Alarm set for 6 hours and 12 minutes from now." */
fun alarmSetMessage(alarm: Alarm, now: ZonedDateTime = ZonedDateTime.now()): String? {
    val next = alarm.nextTrigger(now)?.first ?: return null
    val totalMin = ((Duration.between(now, next).seconds + 59) / 60).coerceAtLeast(0)
    if (totalMin < 1) return "Alarm set for less than 1 minute from now."
    val days = totalMin / (60 * 24)
    val hours = (totalMin / 60) % 24
    val mins = totalMin % 60
    fun unit(n: Long, s: String) = "$n $s${if (n == 1L) "" else "s"}"
    val parts = buildList {
        if (days > 0) add(unit(days, "day"))
        if (hours > 0) add(unit(hours, "hour"))
        if (mins > 0) add(unit(mins, "minute"))
    }
    val joined = when (parts.size) {
        1 -> parts[0]
        2 -> "${parts[0]} and ${parts[1]}"
        else -> "${parts[0]}, ${parts[1]} and ${parts[2]}"
    }
    return "Alarm set for $joined from now."
}

/**
 * One sentence describing exactly what an alarm does, e.g.
 * "Rings at 9:00, then every 45 min until 17:00, on weekdays."
 */
fun describeAlarm(context: Context, alarm: Alarm): String {
    val start = formatTime(context, alarm.hour, alarm.minute)
    val sb = StringBuilder()
    sb.append(if (alarm.isOneTime && !alarm.intervalEnabled) "Rings once at $start" else "Rings at $start")
    if (alarm.intervalEnabled) {
        sb.append(", then every ${intervalLabel(alarm.intervalMinutes)} until ${formatTime(context, alarm.endHour, alarm.endMinute)}")
    }
    sb.append(
        when {
            alarm.isOneTime -> if (alarm.intervalEnabled) ", one day only" else ""
            alarm.days.size == 7 -> ", every day"
            alarm.days == WEEKDAYS -> ", on weekdays"
            alarm.days == WEEKEND -> ", on weekends"
            else -> ", on " + orderedWeek().filter { it in alarm.days }
                .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
        },
    )
    return sb.append('.').toString()
}
