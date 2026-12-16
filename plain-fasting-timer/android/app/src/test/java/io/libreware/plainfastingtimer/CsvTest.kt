package io.libreware.plainfastingtimer

import io.libreware.plainfastingtimer.data.Csv
import io.libreware.plainfastingtimer.data.Fast
import io.libreware.plainfastingtimer.data.Fast.Companion.HOUR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CsvTest {
    private val zone = ZoneId.of("America/Chicago")
    private val t0 = ZonedDateTime.of(2026, 12, 14, 20, 30, 0, 0, zone).toInstant().toEpochMilli()
    private val now = t0 + 100 * HOUR
    private var ids = 0
    private fun newId() = "n${ids++}"

    @Test fun exportFormat() {
        val csv = Csv.export(listOf(Fast("a", t0, t0 + 16 * HOUR + 12 * 60_000, 960), Fast("b", t0 + 40 * HOUR)), zone)
        assertEquals(
            "start,end,goal_minutes\n" +
                "2026-12-14T20:30:00-06:00,2026-12-15T12:42:00-06:00,960\n" +
                "2026-12-16T12:30:00-06:00,,960\n",
            csv,
        )
    }

    @Test fun roundTrip() {
        val fasts = listOf(Fast("a", t0, t0 + 16 * HOUR, 960), Fast("b", t0 + 30 * HOUR, t0 + 48 * HOUR, 18 * 60))
        val rows = Csv.parse(Csv.export(fasts, zone))!!
        val merged = Csv.merge(emptyList(), rows, now, ::newId)
        assertEquals(2, merged.added)
        assertEquals(fasts.map { Triple(it.start, it.end, it.goalMinutes) }, merged.fasts.map { Triple(it.start, it.end, it.goalMinutes) })
    }

    @Test fun importSkipsDuplicatesAndOverlaps() {
        val existing = listOf(Fast("a", t0, t0 + 16 * HOUR, 960))
        val text = "start,end,goal_minutes\r\n" +
            "2026-12-14T20:30:00-06:00,2026-12-15T12:30:00-06:00,960\r\n" +
            "2026-12-15T10:00:00-06:00,2026-12-15T20:00:00-06:00,960\r\n" +
            "2026-12-16T02:30:00Z,2026-12-16T18:30:00Z,960\r\n"
        val merged = Csv.merge(existing, Csv.parse(text)!!, now, ::newId)
        assertEquals(1, merged.added)
        assertEquals(2, merged.skipped)
        assertEquals(2, merged.fasts.size)
    }

    @Test fun rejectsOtherFiles() {
        assertNull(Csv.parse(""))
        assertNull(Csv.parse("name,amount\nx,1\n"))
        assertNull(Csv.parse("start,end,goal_minutes\nnot a date,,960\n"))
        assertNull(Csv.parse("start,end,goal_minutes\n2026-12-14T20:30:00-06:00,,0\n"))
        assertEquals(0, Csv.parse("\uFEFFstart,end,goal_minutes\n")!!.size)
    }
}
