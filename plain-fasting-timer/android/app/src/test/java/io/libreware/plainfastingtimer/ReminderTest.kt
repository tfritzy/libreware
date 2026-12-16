package io.libreware.plainfastingtimer

import io.libreware.plainfastingtimer.data.Reminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderTest {
    private val zone = ZoneId.of("America/Chicago")
    private fun at(day: Int, hour: Int, minute: Int = 0) =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun laterToday() {
        assertEquals(at(16, 20), Reminder.next(at(16, 9), zone, 20 * 60, Reminder.ALL_DAYS))
    }

    @Test fun tomorrowOncePassed() {
        assertEquals(at(17, 20), Reminder.next(at(16, 20), zone, 20 * 60, Reminder.ALL_DAYS))
        assertEquals(at(17, 19, 30), Reminder.next(at(16, 21), zone, 19 * 60 + 30, Reminder.ALL_DAYS))
    }

    @Test fun skipsDaysThatAreOff() {
        val weekdays = DayOfWeek.entries.filter { it != DayOfWeek.SATURDAY && it != DayOfWeek.SUNDAY }
            .fold(0) { acc, d -> Reminder.toggle(acc, d) }
        assertTrue(Reminder.includes(weekdays, DayOfWeek.MONDAY))
        assertFalse(Reminder.includes(weekdays, DayOfWeek.SUNDAY))
        assertEquals(at(21, 20), Reminder.next(at(18, 21), zone, 20 * 60, weekdays))
    }

    @Test fun onlyTodaysDayWaitsAWeek() {
        val wednesday = Reminder.toggle(0, DayOfWeek.WEDNESDAY)
        assertEquals(at(23, 20), Reminder.next(at(16, 21), zone, 20 * 60, wednesday))
    }

    @Test fun noDaysMeansNoReminder() {
        assertNull(Reminder.next(at(16, 9), zone, 20 * 60, 0))
    }
}
