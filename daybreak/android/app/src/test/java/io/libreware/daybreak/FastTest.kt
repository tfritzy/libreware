package io.libreware.daybreak

import io.libreware.daybreak.data.Fast
import io.libreware.daybreak.data.Fast.Companion.HOUR
import io.libreware.daybreak.data.Fast.Companion.MINUTE
import io.libreware.daybreak.data.FastError
import io.libreware.daybreak.data.FastHistory
import io.libreware.daybreak.data.FastRules
import io.libreware.daybreak.data.Plans
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class FastTest {
    private val now = 1_800_000_000_000L
    private val zone = ZoneId.of("America/Chicago")

    private fun done(id: String, startHoursAgo: Double, hours: Double, goalHours: Int = 16) = Fast(
        id = id,
        start = now - (startHoursAgo * HOUR).toLong(),
        end = now - (startHoursAgo * HOUR).toLong() + (hours * HOUR).toLong(),
        goalMinutes = goalHours * 60,
    )

    @Test fun runningFastProgress() {
        val f = Fast("a", now - 12 * HOUR, goalMinutes = 16 * 60)
        assertTrue(f.isActive)
        assertEquals(12 * HOUR, f.duration(now))
        assertEquals(0.75f, f.progress(now), 0.0001f)
        assertFalse(f.reachedGoal(now))
        assertEquals(now + 4 * HOUR, f.goalAt)
        assertTrue(f.reachedGoal(now + 4 * HOUR))
    }

    @Test fun finishedFastStopsCounting() {
        val f = done("a", 30.0, 17.0)
        assertEquals(17 * HOUR, f.duration(now))
        assertEquals(17 * HOUR, f.duration(now + 100 * HOUR))
        assertTrue(f.reachedGoal(now))
    }

    @Test fun startInFutureIsRejected() {
        assertEquals(FastError.InFuture, FastRules.validate(Fast("a", now + MINUTE), emptyList(), now))
        assertEquals(FastError.InFuture, FastRules.validate(Fast("a", now - HOUR, now + MINUTE), emptyList(), now))
    }

    @Test fun endMustFollowStart() {
        assertEquals(FastError.EndBeforeStart, FastRules.validate(Fast("a", now - HOUR, now - HOUR), emptyList(), now))
        assertEquals(FastError.EndBeforeStart, FastRules.validate(Fast("a", now - HOUR, now - 2 * HOUR), emptyList(), now))
    }

    @Test fun overlongFastIsRejected() {
        val f = Fast("a", now - 8 * 24 * HOUR, now - HOUR)
        assertEquals(FastError.TooLong, FastRules.validate(f, emptyList(), now))
        assertNull(FastRules.validate(Fast("a", now - 72 * HOUR, now), emptyList(), now))
    }

    @Test fun overlapsAreRejected() {
        val existing = listOf(done("x", 40.0, 16.0))
        val inside = Fast("a", now - 35 * HOUR, now - 30 * HOUR)
        assertEquals(FastError.Overlaps, FastRules.validate(inside, existing, now))
        val touching = Fast("a", now - 24 * HOUR, now - 10 * HOUR)
        assertNull(FastRules.validate(touching, existing, now))
        val running = listOf(Fast("r", now - 5 * HOUR))
        assertEquals(FastError.Overlaps, FastRules.validate(Fast("a", now - 3 * HOUR, now - 2 * HOUR), running, now))
        assertNull(FastRules.validate(Fast("a", now - 9 * HOUR, now - 6 * HOUR), running, now))
    }

    @Test fun editingAFastDoesNotOverlapItself() {
        val f = done("a", 30.0, 16.0)
        assertNull(FastRules.validate(f.copy(end = f.end!! + HOUR), listOf(f), now))
    }

    @Test fun stats() {
        val fasts = listOf(
            done("1", 200.0, 14.0),
            done("2", 150.0, 18.0),
            done("3", 100.0, 16.0),
            Fast("live", now - 2 * HOUR),
        )
        val s = FastHistory.stats(fasts, now, zone)
        assertEquals(3, s.completed)
        assertEquals(16 * HOUR, s.averageRecent)
        assertEquals(18 * HOUR, s.longest)
        assertEquals(2, s.goalsMet)
        assertEquals("live", FastHistory.active(fasts)?.id)
        assertEquals(listOf("1", "2", "3"), FastHistory.recent(fasts).map { it.id })
        assertEquals(fasts[2].end, FastHistory.lastEnd(fasts))
    }

    @Test fun averageUsesTheLastSeven() {
        val fasts = (1..10).map { i -> done("$i", 300.0 - i * 24, if (i <= 3) 30.0 else 16.0) }
        assertEquals(16 * HOUR, FastHistory.stats(fasts, now, zone).averageRecent)
        assertEquals(7, FastHistory.recent(fasts).size)
        assertEquals("10", FastHistory.recent(fasts).last().id)
    }

    @Test fun emptyStats() {
        val s = FastHistory.stats(emptyList(), now, zone)
        assertEquals(0, s.completed)
        assertNull(s.averageRecent)
        assertNull(s.longest)
        assertEquals(0, s.streak)
    }


    private fun at(day: Int, hour: Int) = ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()

    private fun fast(id: String, startDay: Int, startHour: Int, hours: Int, goalHours: Int = 16): Fast {
        val start = at(startDay, startHour)
        return Fast(id, start, start + hours * HOUR, goalHours * 60)
    }

    @Test fun streakCountsDaysEndingWithAMetGoal() {
        val fasts = listOf(
            fast("a", 10, 20, 16),
            fast("b", 11, 20, 16),
            fast("c", 12, 20, 17),
            fast("d", 13, 20, 16),
        )
        assertEquals(4, FastHistory.streak(fasts, at(14, 18), zone))
        assertEquals(4, FastHistory.streak(fasts, at(15, 9), zone))
        assertEquals(0, FastHistory.streak(fasts, at(16, 9), zone))
    }

    @Test fun missedGoalBreaksTheStreak() {
        val fasts = listOf(
            fast("a", 10, 20, 16),
            fast("b", 11, 20, 12),
            fast("c", 12, 20, 16),
        )
        assertEquals(1, FastHistory.streak(fasts, at(13, 18), zone))
    }

    @Test fun longFastCountsTheDaysInside() {
        val fasts = listOf(
            fast("a", 9, 20, 16),
            fast("b", 10, 20, 72, goalHours = 72),
        )
        assertEquals(4, FastHistory.streak(fasts, at(13, 21), zone))
    }

    @Test fun morningFastsCountOnTheDayTheyMostlyCover() {
        val fasts = listOf(
            fast("a", 10, 7, 18),
            fast("b", 11, 7, 16),
            fast("c", 12, 7, 18),
            fast("d", 13, 7, 16),
        )
        assertEquals(4, FastHistory.streak(fasts, at(14, 10), zone))
    }

    @Test fun everyOtherDayIsNotAStreak() {
        val fasts = listOf(fast("a", 10, 20, 16), fast("b", 12, 20, 16))
        assertEquals(1, FastHistory.streak(fasts, at(13, 18), zone))
    }

    @Test fun runningFastKeepsTheStreakAlive() {
        val fasts = listOf(fast("a", 11, 15, 16), fast("b", 12, 15, 16), Fast("live", at(13, 15)))
        assertEquals(2, FastHistory.streak(fasts, at(14, 4), zone))
        assertEquals(0, FastHistory.streak(fasts.take(2), at(14, 4), zone))
    }

    @Test fun runningFastDoesNotCount() {
        val fasts = listOf(fast("a", 12, 20, 16), Fast("live", at(13, 20)))
        assertEquals(1, FastHistory.streak(fasts, at(14, 15), zone))
    }

    @Test fun planNames() {
        assertEquals("16:8", Plans.ratio(16 * 60))
        assertEquals("23:1", Plans.ratio(23 * 60))
        assertNull(Plans.ratio(24 * 60))
        assertNull(Plans.ratio(36 * 60))
        assertNull(Plans.ratio(16 * 60 + 30))
        assertTrue(Plans.isPreset(18 * 60))
        assertFalse(Plans.isPreset(17 * 60))
        assertEquals(Plans.MAX_HOURS, Plans.clampHours(500))
        assertEquals(Plans.MIN_HOURS, Plans.clampHours(0))
    }
}
