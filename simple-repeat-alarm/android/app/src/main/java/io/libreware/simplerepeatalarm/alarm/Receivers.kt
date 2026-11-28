package io.libreware.simplerepeatalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.libreware.simplerepeatalarm.data.AlarmStore
import io.libreware.simplerepeatalarm.data.nextOccurrence
import java.time.Instant
import java.time.ZoneId

/** Fired by AlarmManager: rings the alarm and schedules its next occurrence. */
class AlarmReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_FIRE = "io.libreware.simplerepeatalarm.FIRE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val id = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: return
        val alarm = AlarmStore.get(context, id) ?: return
        val windowStart = intent.getLongExtra(AlarmScheduler.EXTRA_WINDOW_START, -1L)
        val fireTime = intent.getLongExtra(AlarmScheduler.EXTRA_FIRE_TIME, System.currentTimeMillis())
        val isSnooze = windowStart == -1L

        if (!isSnooze && !alarm.enabled) return

        var updated = alarm.copy(snoozedUntil = null)
        if (!isSnooze && alarm.isOneTime) {
            // A one-time alarm turns off after the last ring of its series.
            val next = alarm.nextOccurrence(Instant.ofEpochMilli(fireTime).atZone(ZoneId.systemDefault()))
            if (next == null || next.windowStart.toInstant().toEpochMilli() != windowStart) {
                updated = updated.copy(enabled = false)
            }
        }
        AlarmStore.upsert(context, updated)
        AlarmScheduler.schedule(context, updated)

        RingService.ring(context, id)
    }
}

/** Actions from secondary notifications. */
class AlarmActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_CANCEL_SNOOZE = "io.libreware.simplerepeatalarm.CANCEL_SNOOZE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CANCEL_SNOOZE) return
        val id = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: return
        AlarmStore.update(context, id) { it.copy(snoozedUntil = null) }
        AlarmStore.get(context, id)?.let { AlarmScheduler.schedule(context, it) }
        Notifications.cancelSnoozed(context, id)
    }
}

/** Re-arms every alarm after reboot, app update, clock/time-zone changes, or permission changes. */
class RescheduleReceiver : BroadcastReceiver() {
    private val actions = setOf(
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_LOCKED_BOOT_COMPLETED,
        Intent.ACTION_MY_PACKAGE_REPLACED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
        "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
    )

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in actions) AlarmScheduler.scheduleAll(context)
    }
}
