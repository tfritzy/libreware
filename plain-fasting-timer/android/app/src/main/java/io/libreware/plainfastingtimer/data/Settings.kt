package io.libreware.plainfastingtimer.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class Prefs(
    val goalMinutes: Int = Plans.DEFAULT_GOAL_MINUTES,
    val notifyGoal: Boolean = true,
    val showOngoing: Boolean = true,
    val reminderOn: Boolean = false,
    val reminderMinute: Int = Reminder.DEFAULT_MINUTE,
    val reminderDays: Int = Reminder.ALL_DAYS,
    val weightUnit: WeightUnit = WeightUnit.Kg,
)

object Settings {
    private const val FILE = "settings"
    private const val GOAL = "goal_minutes"
    private const val NOTIFY_GOAL = "notify_goal"
    private const val SHOW_ONGOING = "show_ongoing"
    private const val REMINDER_ON = "reminder_on"
    private const val REMINDER_MINUTE = "reminder_minute"
    private const val REMINDER_DAYS = "reminder_days"
    private const val WEIGHT_UNIT = "weight_unit"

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
                reminderOn = p.getBoolean(REMINDER_ON, false),
                reminderMinute = p.getInt(REMINDER_MINUTE, Reminder.DEFAULT_MINUTE),
                reminderDays = p.getInt(REMINDER_DAYS, Reminder.ALL_DAYS),
                weightUnit = WeightUnit.fromKey(p.getString(WEIGHT_UNIT, null)) ?: WeightUnit.forLocale(Locale.getDefault()),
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
            .putBoolean(REMINDER_ON, next.reminderOn)
            .putInt(REMINDER_MINUTE, next.reminderMinute)
            .putInt(REMINDER_DAYS, next.reminderDays)
            .putString(WEIGHT_UNIT, next.weightUnit.key)
            .apply()
        _prefs.value = next
    }
}
