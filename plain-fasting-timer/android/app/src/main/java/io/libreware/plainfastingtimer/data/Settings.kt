package io.libreware.plainfastingtimer.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Prefs(
    val goalMinutes: Int = Plans.DEFAULT_GOAL_MINUTES,
    val notifyGoal: Boolean = true,
    val showOngoing: Boolean = true,
)

object Settings {
    private const val FILE = "settings"
    private const val GOAL = "goal_minutes"
    private const val NOTIFY_GOAL = "notify_goal"
    private const val SHOW_ONGOING = "show_ongoing"

    private val _prefs = MutableStateFlow(Prefs())
    val prefs: StateFlow<Prefs> = _prefs.asStateFlow()
    @Volatile private var loaded = false

    private fun sp(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun get(context: Context): Prefs {
        if (!loaded) {
            val p = sp(context)
            _prefs.value = Prefs(
                goalMinutes = p.getInt(GOAL, Plans.DEFAULT_GOAL_MINUTES),
                notifyGoal = p.getBoolean(NOTIFY_GOAL, true),
                showOngoing = p.getBoolean(SHOW_ONGOING, true),
            )
            loaded = true
        }
        return _prefs.value
    }

    fun update(context: Context, transform: (Prefs) -> Prefs) {
        val next = transform(get(context))
        sp(context).edit()
            .putInt(GOAL, next.goalMinutes)
            .putBoolean(NOTIFY_GOAL, next.notifyGoal)
            .putBoolean(SHOW_ONGOING, next.showOngoing)
            .apply()
        _prefs.value = next
    }
}
