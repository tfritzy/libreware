package io.libreware.daybreak.data

object Plans {
    const val DEFAULT_GOAL_MINUTES = 16 * 60
    const val MIN_HOURS = 1
    const val MAX_HOURS = 120

    val DAILY_HOURS = listOf(12, 14, 16, 18, 20, 23)
    val LONG_HOURS = listOf(24, 36, 48, 72)
    val PRESET_HOURS = DAILY_HOURS + LONG_HOURS

    fun isPreset(goalMinutes: Int): Boolean = goalMinutes % 60 == 0 && goalMinutes / 60 in PRESET_HOURS

    fun eatingHours(goalMinutes: Int): Int? {
        if (goalMinutes % 60 != 0) return null
        val h = goalMinutes / 60
        return if (h in 1..23) 24 - h else null
    }

    fun ratio(goalMinutes: Int): String? = eatingHours(goalMinutes)?.let { "${goalMinutes / 60}:$it" }

    fun clampHours(hours: Int): Int = hours.coerceIn(MIN_HOURS, MAX_HOURS)
}
