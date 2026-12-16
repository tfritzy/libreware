package io.libreware.plainfastingtimer

import io.libreware.plainfastingtimer.data.Fast.Companion.DAY
import io.libreware.plainfastingtimer.data.WeightCsv
import io.libreware.plainfastingtimer.data.WeightEntry
import io.libreware.plainfastingtimer.data.WeightLog
import io.libreware.plainfastingtimer.data.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class WeightTest {
    private val zone = ZoneId.of("America/Chicago")
    private val t0 = ZonedDateTime.of(2026, 12, 1, 7, 0, 0, 0, zone).toInstant().toEpochMilli()
    private var ids = 0
    private fun newId() = "w${ids++}"

    @Test fun parsesNumbersInEitherUnit() {
        assertEquals(72.5, WeightLog.parse("72.5", WeightUnit.Kg)!!, 1e-9)
        assertEquals(72.5, WeightLog.parse(" 72,5 ", WeightUnit.Kg)!!, 1e-9)
        assertEquals(72.5, WeightLog.parse("٧٢٫٥", WeightUnit.Kg)!!, 1e-9)
        assertEquals(90.7184, WeightLog.parse("200", WeightUnit.Lb)!!, 1e-4)
        assertEquals(80.0, WeightLog.parse("80.", WeightUnit.Kg)!!, 1e-9)
    }

    @Test fun rejectsBadWeights() {
        assertNull(WeightLog.parse("", WeightUnit.Kg))
        assertNull(WeightLog.parse("abc", WeightUnit.Kg))
        assertNull(WeightLog.parse("72.555", WeightUnit.Kg))
        assertNull(WeightLog.parse("-70", WeightUnit.Kg))
        assertNull(WeightLog.parse("5", WeightUnit.Kg))
        assertNull(WeightLog.parse("900", WeightUnit.Kg))
        assertNull(WeightLog.parse("1000", WeightUnit.Lb))
    }

    @Test fun unitsRoundTrip() {
        assertEquals(220.462, WeightUnit.Lb.fromKg(100.0), 1e-3)
        assertEquals(100.0, WeightUnit.Lb.toKg(WeightUnit.Lb.fromKg(100.0)), 1e-9)
        assertEquals(WeightUnit.Lb, WeightUnit.forLocale(Locale.US))
        assertEquals(WeightUnit.Kg, WeightUnit.forLocale(Locale.UK))
        assertEquals(WeightUnit.Kg, WeightUnit.forLocale(Locale.GERMANY))
        assertEquals(WeightUnit.Lb, WeightUnit.fromKey("lb"))
        assertNull(WeightUnit.fromKey("stone"))
    }

    @Test fun changeOverTheLastThirtyDays() {
        val entries = listOf(
            WeightEntry("a", t0 - 40 * DAY, 90.0),
            WeightEntry("b", t0 - 25 * DAY, 85.0),
            WeightEntry("c", t0 - 10 * DAY, 83.0),
            WeightEntry("d", t0, 82.4),
        )
        val change = WeightLog.change(entries)!!
        assertEquals(-2.6, change.kg, 1e-9)
        assertEquals(t0 - 25 * DAY, change.since)
        assertEquals("d", WeightLog.latest(entries)!!.id)
        assertEquals(listOf("d", "c", "b", "a"), WeightLog.sorted(entries).map { it.id })
        assertEquals(listOf("b", "c", "d"), WeightLog.recent(entries, t0, 30).map { it.id })
    }

    @Test fun noChangeWithOneEntry() {
        assertNull(WeightLog.change(listOf(WeightEntry("a", t0, 80.0))))
        assertNull(WeightLog.change(listOf(WeightEntry("a", t0 - 60 * DAY, 90.0), WeightEntry("b", t0, 80.0))))
        assertNull(WeightLog.change(emptyList()))
    }

    @Test fun rounding() {
        assertEquals(72.3, WeightLog.round(72.25), 1e-9)
        assertEquals(72.2, WeightLog.round(72.24), 1e-9)
    }

    @Test fun csvRoundTrip() {
        val entries = listOf(WeightEntry("a", t0, 82.4), WeightEntry("b", t0 + DAY, 90.718474))
        val text = WeightCsv.export(entries, zone)
        assertEquals("time,weight_kg\n2026-12-01T07:00:00-06:00,82.4\n2026-12-02T07:00:00-06:00,90.72\n", text)
        val merged = WeightCsv.merge(emptyList(), WeightCsv.parse(text)!!, t0 + 2 * DAY, ::newId)
        assertEquals(2, merged.added)
        assertEquals(listOf(82.4, 90.72), merged.entries.map { it.kg })
    }

    @Test fun csvSkipsDuplicatesAndFutureEntries() {
        val existing = listOf(WeightEntry("a", t0, 82.4))
        val text = "time,weight_kg\n2026-12-01T07:00:00-06:00,82.4\n2026-12-03T07:00:00-06:00,82.0\n2026-12-30T07:00:00-06:00,81\n"
        val merged = WeightCsv.merge(existing, WeightCsv.parse(text)!!, t0 + 5 * DAY, ::newId)
        assertEquals(1, merged.added)
        assertEquals(2, merged.skipped)
    }

    @Test fun csvRejectsOtherFiles() {
        assertNull(WeightCsv.parse(""))
        assertNull(WeightCsv.parse("start,end,goal_minutes,note\n"))
        assertNull(WeightCsv.parse("time,weight_kg\n2026-12-01T07:00:00-06:00,5\n"))
        assertNull(WeightCsv.parse("time,weight_kg\nyesterday,80\n"))
    }
}
