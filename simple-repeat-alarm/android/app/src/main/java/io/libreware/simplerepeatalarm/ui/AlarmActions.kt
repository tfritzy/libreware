package io.libreware.simplerepeatalarm.ui

import android.content.Context
import io.libreware.simplerepeatalarm.alarm.AlarmScheduler
import io.libreware.simplerepeatalarm.alarm.Notifications
import io.libreware.simplerepeatalarm.data.Alarm
import io.libreware.simplerepeatalarm.data.AlarmStore

/** User actions from the UI; each keeps storage and the system alarm in sync. */
object AlarmActions {
    /** Saves (and enables) an alarm. Returns the "Alarm set for ..." message. */
    fun save(context: Context, alarm: Alarm): String? {
        val saved = alarm.copy(enabled = true, snoozedUntil = null)
        Notifications.cancelSnoozed(context, saved.id)
        AlarmStore.upsert(context, saved)
        AlarmScheduler.schedule(context, saved)
        return alarmSetMessage(context, saved)
    }

    fun setEnabled(context: Context, alarm: Alarm, enabled: Boolean): String? {
        val updated = alarm.copy(enabled = enabled, snoozedUntil = null)
        Notifications.cancelSnoozed(context, alarm.id)
        AlarmStore.upsert(context, updated)
        AlarmScheduler.schedule(context, updated)
        return if (enabled) alarmSetMessage(context, updated) else null
    }

    fun cancelSnooze(context: Context, alarm: Alarm) {
        val updated = alarm.copy(snoozedUntil = null)
        Notifications.cancelSnoozed(context, alarm.id)
        AlarmStore.upsert(context, updated)
        AlarmScheduler.schedule(context, updated)
    }

    fun delete(context: Context, alarm: Alarm) {
        AlarmScheduler.cancel(context, alarm.id)
        Notifications.cancelSnoozed(context, alarm.id)
        AlarmStore.delete(context, alarm.id)
    }

    /** Puts a deleted alarm back (undo). */
    fun restore(context: Context, alarm: Alarm) {
        val restored = alarm.copy(snoozedUntil = null)
        AlarmStore.upsert(context, restored)
        AlarmScheduler.schedule(context, restored)
    }
}
