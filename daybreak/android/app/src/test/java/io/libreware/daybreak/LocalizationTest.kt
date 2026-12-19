package io.libreware.daybreak

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import io.libreware.daybreak.data.Fast
import io.libreware.daybreak.data.Plans
import io.libreware.daybreak.data.Reminder
import io.libreware.daybreak.data.WeightUnit
import io.libreware.daybreak.ui.dayAndTime
import io.libreware.daybreak.ui.daysSummary
import io.libreware.daybreak.ui.duration
import io.libreware.daybreak.ui.formatMinuteOfDay
import io.libreware.daybreak.ui.planInfo
import io.libreware.daybreak.ui.planSubtitle
import io.libreware.daybreak.ui.planTitle
import io.libreware.daybreak.ui.weight
import io.libreware.daybreak.ui.weightChange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalizationTest {
    private val languages = listOf(
        "en", "es", "pt", "de", "fr", "ja", "hi", "in", "ru", "uk", "pl", "it", "nl", "tr", "vi", "th",
        "ms", "ko", "zh-Hans", "zh-Hant", "ar", "ur", "bn",
    )
    private val zone = ZoneId.of("America/Chicago")
    private val now = ZonedDateTime.of(2026, 12, 15, 12, 30, 0, 0, zone).toInstant().toEpochMilli()

    private fun contextFor(lang: String): Context {
        val base = ApplicationProvider.getApplicationContext<Context>()
        Locale.setDefault(Locale.forLanguageTag(lang))
        val config = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) }
        return base.createConfigurationContext(config)
    }

    private fun renderAll(lang: String): List<String> {
        val c = contextFor(lang)
        val res = c.resources
        return buildList {
            add(planSubtitle(c, 16 * 60))
            listOf(12, 16, 20, 23, 24, 36, 72).forEach {
                add(planTitle(c, it * 60))
                add(planSubtitle(c, it * 60))
            }
            Plans.PRESET_HOURS.forEach { planInfo(c, it * 60)!!.let { i -> add(i.level); add(i.about) } }
            listOf(0L, 45L, 60L, 61L, 16 * 60L + 12).forEach { add(duration(c, it * Fast.MINUTE)) }
            add(dayAndTime(c, now - 16 * Fast.HOUR, now, zone))
            add(dayAndTime(c, now - 3 * Fast.DAY, now, zone))
            add(c.getString(R.string.time_left, duration(c, 3 * Fast.HOUR + 20 * Fast.MINUTE)))
            add(c.getString(R.string.end_early_body, duration(c, 9 * Fast.HOUR), duration(c, 16 * Fast.HOUR)))
            add(c.getString(R.string.fast_saved, duration(c, 16 * Fast.HOUR + 5 * Fast.MINUTE)))
            add(c.getString(R.string.goals_met_value, 5, 7))
            add(c.getString(R.string.last_fasts, 7))
            add(c.getString(R.string.goal_of, duration(c, 16 * Fast.HOUR)))
            add(c.getString(R.string.time_range, "20:30", "12:30"))
            add(c.getString(R.string.notif_goal_title, duration(c, 16 * Fast.HOUR)))
            add(c.getString(R.string.notif_fasting_title, duration(c, 16 * Fast.HOUR)))
            add(c.getString(R.string.notif_fasting_body, "12:30"))
            add(c.getString(R.string.notif_fasting_body_reached, "12:30"))
            add(c.getString(R.string.notif_reminder_body, duration(c, 16 * Fast.HOUR)))
            add(c.getString(R.string.err_weight, "20", "400"))
            add(c.getString(R.string.weight_range, "70.1", "82.4"))
            add(weight(c, 82.44, WeightUnit.Kg))
            add(weight(c, 82.44, WeightUnit.Lb))
            add(weightChange(c, -2.6, WeightUnit.Kg))
            add(daysSummary(c, Reminder.ALL_DAYS))
            add(daysSummary(c, 0b0011111))
            add(formatMinuteOfDay(c, 20 * 60))
            listOf(0, 1, 2, 3, 5, 11, 21, 100).forEach { n ->
                add(res.getQuantityString(R.plurals.streak_days, n, n))
                add(
                    c.getString(
                        R.string.imported_with_skipped,
                        res.getQuantityString(R.plurals.imported_entries, n, n),
                        res.getQuantityString(R.plurals.skipped_entries, n, n),
                    ),
                )
            }
            listOf(1, 2, 5, 21).forEach { n ->
                add(
                    c.getString(
                        R.string.imported_with_skipped,
                        res.getQuantityString(R.plurals.imported, n, n),
                        res.getQuantityString(R.plurals.skipped, n, n),
                    ),
                )
            }
        }
    }

    @Test fun everyLanguageRendersWithoutErrors() {
        val english = renderAll("en")
        for (lang in languages) {
            val out = renderAll(lang)
            out.forEach { assertFalse("[$lang] unfilled placeholder in: $it", it.contains('%')) }
            println("---- $lang")
            out.forEach { println(it) }
            if (lang != "en") assertNotEquals("[$lang] fell back to English", english[0], out[0])
        }
    }

    @Test fun englishSentencesUnchanged() {
        val c = contextFor("en")
        assertEquals("16 h fasting, 8 h eating", planSubtitle(c, 16 * 60))
        assertEquals("16:8", planTitle(c, 16 * 60))
        assertEquals("36 h", planTitle(c, 36 * 60))
        assertEquals("Extended fast", planSubtitle(c, 36 * 60))
        assertEquals("Moderate", planInfo(c, 16 * 60)!!.level)
        assertEquals("The most popular plan. Usually means skipping breakfast.", planInfo(c, 16 * 60)!!.about)
        assertEquals(null, planInfo(c, 17 * 60))
        assertEquals("16 h 12 min", duration(c, (16 * 60 + 12) * Fast.MINUTE))
        assertEquals("Yesterday, 8:30 PM", dayAndTime(c, now - 16 * Fast.HOUR, now, zone).replace('\u202F', ' '))
    }
}
