package io.libreware.simplerepeatalarm

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import io.libreware.simplerepeatalarm.data.Alarm
import io.libreware.simplerepeatalarm.ui.alarmSetMessage
import io.libreware.simplerepeatalarm.ui.describeAlarm
import io.libreware.simplerepeatalarm.ui.intervalLabel
import io.libreware.simplerepeatalarm.ui.ringLabel
import io.libreware.simplerepeatalarm.ui.scheduleSummary
import io.libreware.simplerepeatalarm.ui.shortDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** Renders every formatted string in every shipped language, so a bad translation fails here, not on a phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalizationTest {
    private val languages = listOf(
        "en", "es", "pt", "de", "fr", "ja", "hi", "in", "ru", "uk", "pl", "it", "nl", "tr", "vi", "th",
        "ms", "ko", "zh-Hans", "zh-Hant", "ar", "ur", "bn",
    )
    private val weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
    private val now = ZonedDateTime.of(2026, 11, 25, 8, 0, 0, 0, ZoneId.of("America/New_York"))

    private val alarms = listOf(
        Alarm(hour = 9, minute = 0),
        Alarm(hour = 7, minute = 30, days = weekdays),
        Alarm(hour = 7, minute = 30, days = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
        Alarm(hour = 9, minute = 0, days = weekdays, intervalEnabled = true, intervalMinutes = 45, endHour = 17),
        Alarm(hour = 22, minute = 0, intervalEnabled = true, intervalMinutes = 60, endHour = 2),
        Alarm(hour = 6, minute = 0, days = DayOfWeek.entries.toSet(), intervalEnabled = true, intervalMinutes = 90, endHour = 8),
    )

    private fun contextFor(lang: String): Context {
        val base = ApplicationProvider.getApplicationContext<Context>()
        Locale.setDefault(Locale.forLanguageTag(lang))
        val config = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) }
        return base.createConfigurationContext(config)
    }

    private fun renderAll(lang: String): List<String> {
        val c = contextFor(lang)
        return buildList {
            alarms.forEach {
                add(describeAlarm(c, it))
                add(scheduleSummary(c, it, now))
                add(alarmSetMessage(c, it.copy(enabled = true), now) ?: "")
            }
            listOf(1, 45, 60, 90, 120).forEach { add(intervalLabel(c, it)) }
            listOf(5, 60, 600).forEach { add(ringLabel(c, it)) }
            listOf(0L, 61L, 3_700L, 90_000L).forEach { add(shortDuration(c, Duration.ofSeconds(it))) }
            add(c.resources.getQuantityString(R.plurals.rings_range, 1, 1, "9:00", "9:00"))
            add(c.resources.getQuantityString(R.plurals.rings_range, 11, 11, "9:00", "17:00"))
            add(c.getString(R.string.step_channel_body, c.getString(R.string.channel_ringing)))
            add(c.getString(R.string.snooze_for, 10))
        }
    }

    @Test fun everyLanguageRendersWithoutErrors() {
        val english = renderAll("en")
        for (lang in languages) {
            val out = renderAll(lang)
            out.forEach { assertFalse("[$lang] unfilled placeholder in: $it", it.contains('%')) }
            println("---- $lang")
            out.take(18).forEach { println(it) }
            if (lang != "en") assertNotEquals("[$lang] fell back to English", english[0], out[0])
        }
    }

    @Test fun englishSentencesUnchanged() {
        val c = contextFor("en")
        assertEquals(
            "Rings at 9:00 AM, then every 45 min until 5:00 PM, on weekdays.",
            describeAlarm(c, alarms[3]),
        )
        assertEquals("Rings once at 9:00 AM.", describeAlarm(c, alarms[0]))
        assertEquals("Alarm set for 1 hour and 30 minutes from now.",
            alarmSetMessage(c, Alarm(hour = 9, minute = 30), now))
    }
}
