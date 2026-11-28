package io.libreware.simplerepeatalarm.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** One ring of an alarm. [windowStart] identifies which day's series it belongs to. */
data class Occurrence(val time: ZonedDateTime, val windowStart: ZonedDateTime)

/** All rings of the series that starts on [date] (ignores whether [date] is an active day). */
fun Alarm.occurrencesStartingOn(date: LocalDate, zone: java.time.ZoneId): List<Occurrence> {
    val start = ZonedDateTime.of(date, LocalTime.of(hour, minute), zone)
    if (!intervalEnabled) return listOf(Occurrence(start, start))

    var end = ZonedDateTime.of(date, LocalTime.of(endHour, endMinute), zone)
    val fullDay = !end.isAfter(start) && end.toLocalTime() == start.toLocalTime()
    if (!end.isAfter(start)) end = end.plusDays(1)

    val step = intervalMinutes.coerceAtLeast(1).toLong()
    val result = ArrayList<Occurrence>()
    var t = start
    while (if (fullDay) t.isBefore(end) else !t.isAfter(end)) {
        result += Occurrence(t, start)
        t = t.plusMinutes(step)
    }
    return result
}

/** The first ring strictly after [after], or null if the alarm can never ring. */
fun Alarm.nextOccurrence(after: ZonedDateTime): Occurrence? {
    // Start one day back so a series that crosses midnight is still found.
    val first = after.toLocalDate().minusDays(1)
    for (i in 0..8) {
        val date = first.plusDays(i.toLong())
        if (days.isNotEmpty() && date.dayOfWeek !in days) continue
        occurrencesStartingOn(date, after.zone).firstOrNull { it.time.isAfter(after) }?.let { return it }
    }
    return null
}

/** Number of rings in one series (shown in the editor). */
fun Alarm.ringsPerSeries(): Int =
    occurrencesStartingOn(LocalDate.of(2001, 1, 1), java.time.ZoneOffset.UTC).size

/**
 * When this alarm next needs to wake the device: the earlier of a pending snooze and the
 * next regular ring (if enabled). Returns the time and whether it is a snooze.
 */
fun Alarm.nextTrigger(now: ZonedDateTime): Pair<ZonedDateTime, Occurrence?>? {
    val snooze = snoozedUntil
        ?.let { java.time.Instant.ofEpochMilli(it).atZone(now.zone) }
        ?.takeIf { it.isAfter(now) }
    val regular = if (enabled) nextOccurrence(now) else null
    return when {
        snooze != null && (regular == null || !regular.time.isBefore(snooze)) -> snooze to null
        regular != null -> regular.time to regular
        else -> null
    }
}
