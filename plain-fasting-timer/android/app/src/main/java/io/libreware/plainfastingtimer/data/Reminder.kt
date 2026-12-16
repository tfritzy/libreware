package io.libreware.plainfastingtimer.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

object Reminder {
    const val ALL_DAYS = 0b1111111
    const val DEFAULT_MINUTE = 20 * 60

    fun includes(days: Int, day: DayOfWeek): Boolean = days and (1 shl (day.value - 1)) != 0

    fun toggle(days: Int, day: DayOfWeek): Int = days xor (1 shl (day.value - 1))

    fun next(now: Long, zone: ZoneId, minuteOfDay: Int, days: Int): Long? {
        if (days and ALL_DAYS == 0) return null
        val time = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        for (offset in 0..7L) {
            val date = today.plusDays(offset)
            if (!includes(days, date.dayOfWeek)) continue
            val at = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
            if (at > now) return at
        }
        return null
    }
}
