package io.libreware.simplerepeatalarm.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.util.UUID

/**
 * A single alarm.
 *
 * - [days] empty  -> one-time alarm (rings at the next occurrence, then turns itself off).
 * - [days] set    -> repeats weekly on those days.
 * - [intervalEnabled] -> after [hour]:[minute] it keeps ringing every [intervalMinutes]
 *   until [endHour]:[endMinute] (an end time earlier than the start means "past midnight").
 */
data class Alarm(
    val id: String = UUID.randomUUID().toString(),
    val hour: Int = 7,
    val minute: Int = 0,
    val days: Set<DayOfWeek> = emptySet(),
    val intervalEnabled: Boolean = false,
    val intervalMinutes: Int = 30,
    val endHour: Int = 17,
    val endMinute: Int = 0,
    val label: String = "",
    val enabled: Boolean = true,
    /** null = default alarm sound, "" = silent, otherwise a content:// ringtone URI. */
    val soundUri: String? = null,
    val vibrate: Boolean = true,
    val gradualVolume: Boolean = false,
    /** 0 = snooze disabled. */
    val snoozeMinutes: Int = 10,
    /** Each ring stops on its own after this many seconds. */
    val ringSeconds: Int = DEFAULT_RING_SECONDS,
    /** Epoch millis of a pending snooze, if any. */
    val snoozedUntil: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val isOneTime: Boolean get() = days.isEmpty()

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("hour", hour)
        put("minute", minute)
        put("days", JSONArray(days.map { it.value }.sorted()))
        put("intervalEnabled", intervalEnabled)
        put("intervalMinutes", intervalMinutes)
        put("endHour", endHour)
        put("endMinute", endMinute)
        put("label", label)
        put("enabled", enabled)
        if (soundUri != null) put("soundUri", soundUri)
        put("vibrate", vibrate)
        put("gradualVolume", gradualVolume)
        put("snoozeMinutes", snoozeMinutes)
        put("ringSeconds", ringSeconds)
        if (snoozedUntil != null) put("snoozedUntil", snoozedUntil)
        put("createdAt", createdAt)
    }

    companion object {
        val INTERVAL_OPTIONS = listOf(1, 2, 3, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240, 360, 480, 720)
        val SNOOZE_OPTIONS = listOf(0, 1, 3, 5, 10, 15, 20, 30)
        /** Ring duration choices, in seconds. */
        val RING_OPTIONS = listOf(5, 10, 15, 30, 60, 120, 300, 600, 900, 1800)
        const val DEFAULT_RING_SECONDS = 60

        fun ringLabel(seconds: Int): String =
            if (seconds < 60) "$seconds sec" else "${seconds / 60} min"

        fun fromJson(o: JSONObject): Alarm {
            val daysArr = o.optJSONArray("days") ?: JSONArray()
            val days = (0 until daysArr.length()).map { DayOfWeek.of(daysArr.getInt(it)) }.toSet()
            return Alarm(
                id = o.getString("id"),
                hour = o.optInt("hour", 7),
                minute = o.optInt("minute", 0),
                days = days,
                intervalEnabled = o.optBoolean("intervalEnabled", false),
                intervalMinutes = o.optInt("intervalMinutes", 30).coerceAtLeast(1),
                endHour = o.optInt("endHour", 17),
                endMinute = o.optInt("endMinute", 0),
                label = o.optString("label", ""),
                enabled = o.optBoolean("enabled", true),
                soundUri = if (o.has("soundUri")) o.getString("soundUri") else null,
                vibrate = o.optBoolean("vibrate", true),
                gradualVolume = o.optBoolean("gradualVolume", false),
                snoozeMinutes = o.optInt("snoozeMinutes", 10),
                ringSeconds = when {
                    o.has("ringSeconds") -> o.getInt("ringSeconds")
                    o.has("ringMinutes") -> o.getInt("ringMinutes") * 60 // saved by 1.0 builds
                    else -> DEFAULT_RING_SECONDS
                }.coerceAtLeast(1),
                snoozedUntil = if (o.has("snoozedUntil")) o.getLong("snoozedUntil") else null,
                createdAt = o.optLong("createdAt", 0L),
            )
        }
    }
}
