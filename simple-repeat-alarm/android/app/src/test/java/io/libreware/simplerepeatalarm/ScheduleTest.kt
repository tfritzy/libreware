package io.libreware.simplerepeatalarm

import io.libreware.simplerepeatalarm.data.Alarm
import io.libreware.simplerepeatalarm.data.nextOccurrence
import io.libreware.simplerepeatalarm.data.nextTrigger
import io.libreware.simplerepeatalarm.data.ringsPerSeries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleTest {
    private val zone = ZoneId.of("America/New_York")

    // Wednesday 2026-11-25
    private fun at(day: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 11, day, h, m, 0, 0, zone)

    @Test fun oneTimeLaterToday() {
        val a = Alarm(hour = 9, minute = 0)
        assertEquals(at(25, 9, 0), a.nextOccurrence(at(25, 8, 0))!!.time)
    }

    @Test fun oneTimeTomorrowWhenPassed() {
        val a = Alarm(hour = 7, minute = 0)
        assertEquals(at(26, 7, 0), a.nextOccurrence(at(25, 8, 0))!!.time)
    }

    @Test fun weekdaysSkipWeekend() {
        val a = Alarm(hour = 7, minute = 0, days = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY))
        // Friday 27 after 7:00 -> Monday 30
        assertEquals(at(30, 7, 0), a.nextOccurrence(at(27, 7, 0))!!.time)
    }

    @Test fun intervalInsideWindow() {
        val a = Alarm(hour = 9, minute = 0, intervalEnabled = true, intervalMinutes = 30, endHour = 17, endMinute = 0)
        val n = a.nextOccurrence(at(25, 12, 10))!!
        assertEquals(at(25, 12, 30), n.time)
        assertEquals(at(25, 9, 0), n.windowStart)
        assertEquals(17, a.ringsPerSeries())
    }

    @Test fun intervalLastRingIsEndTime() {
        val a = Alarm(hour = 9, minute = 0, intervalEnabled = true, intervalMinutes = 30, endHour = 17, endMinute = 0)
        assertEquals(at(25, 17, 0), a.nextOccurrence(at(25, 16, 30))!!.time)
        assertEquals(at(26, 9, 0), a.nextOccurrence(at(25, 17, 0))!!.time)
    }

    @Test fun intervalAcrossMidnight() {
        val a = Alarm(
            hour = 22, minute = 0, days = setOf(DayOfWeek.WEDNESDAY),
            intervalEnabled = true, intervalMinutes = 60, endHour = 2, endMinute = 0,
        )
        // Thursday 00:30 still belongs to Wednesday's series.
        val n = a.nextOccurrence(at(26, 0, 30))!!
        assertEquals(at(26, 1, 0), n.time)
        assertEquals(at(25, 22, 0), n.windowStart)
    }

    @Test fun fullDayWindowHasNoDuplicate() {
        val a = Alarm(hour = 8, minute = 0, intervalEnabled = true, intervalMinutes = 60, endHour = 8, endMinute = 0)
        assertEquals(24, a.ringsPerSeries())
    }

    @Test fun snoozeWinsWhenEarlier() {
        val snooze = at(25, 7, 10).toInstant().toEpochMilli()
        val a = Alarm(hour = 9, minute = 0, snoozedUntil = snooze)
        val (t, occ) = a.nextTrigger(at(25, 7, 0))!!
        assertEquals(at(25, 7, 10), t)
        assertNull(occ)
    }

    @Test fun disabledWithoutSnoozeHasNoTrigger() {
        assertNull(Alarm(enabled = false).nextTrigger(at(25, 7, 0)))
    }

    @Test fun dstSpringForward() {
        // 2027-03-14 02:30 doesn't exist in New York; java.time shifts to 03:30.
        val a = Alarm(hour = 2, minute = 30)
        val n = a.nextOccurrence(ZonedDateTime.of(2027, 3, 14, 0, 0, 0, 0, zone))!!
        assertEquals(ZonedDateTime.of(2027, 3, 14, 3, 30, 0, 0, zone), n.time)
    }
}
