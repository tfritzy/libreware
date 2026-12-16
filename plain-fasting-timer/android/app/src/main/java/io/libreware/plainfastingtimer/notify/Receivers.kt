package io.libreware.plainfastingtimer.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.libreware.plainfastingtimer.FastActions
import io.libreware.plainfastingtimer.data.FastStore
import io.libreware.plainfastingtimer.data.Settings

class GoalReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(Notifier.EXTRA_FAST_ID) ?: return
        val fast = FastStore.active(context)?.takeIf { it.id == id } ?: return
        val due = fast.reachedGoal(System.currentTimeMillis() + 60_000)
        if (due && Settings.get(context).notifyGoal) Notifier.showGoalReached(context, fast)
        Notifier.sync(context)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Settings.get(context).reminderOn && FastStore.active(context) == null) Notifier.showReminder(context)
        Notifier.sync(context)
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Notifier.ACTION_START -> {
                Notifier.cancelReminder(context)
                FastActions.start(context)
            }
            Notifier.ACTION_END -> FastActions.end(context)
        }
        Notifier.sync(context)
    }
}

class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Notifier.sync(context)
    }
}
