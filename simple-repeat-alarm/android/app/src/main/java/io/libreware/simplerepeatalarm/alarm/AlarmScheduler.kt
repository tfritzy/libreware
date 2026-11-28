package io.libreware.simplerepeatalarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import io.libreware.simplerepeatalarm.MainActivity
import io.libreware.simplerepeatalarm.data.Alarm
import io.libreware.simplerepeatalarm.data.AlarmStore
import io.libreware.simplerepeatalarm.data.nextTrigger
import java.time.ZonedDateTime

/**
 * Each alarm has exactly one pending system alarm: its next ring (or snooze). When it fires,
 * [AlarmReceiver] rings and schedules the following one. Uses setAlarmClock(), which is exact,
 * exempt from Doze and shows the alarm icon in the status bar.
 */
object AlarmScheduler {
    private const val TAG = "AlarmScheduler"
    const val EXTRA_ALARM_ID = "alarm_id"
    const val EXTRA_FIRE_TIME = "fire_time"
    const val EXTRA_WINDOW_START = "window_start" // -1 for snooze

    fun scheduleAll(context: Context) {
        val now = System.currentTimeMillis()
        // Drop snoozes that already passed (e.g. phone was off).
        AlarmStore.all(context).filter { it.snoozedUntil != null && it.snoozedUntil < now }.forEach {
            AlarmStore.update(context, it.id) { a -> a.copy(snoozedUntil = null) }
        }
        AlarmStore.all(context).forEach { schedule(context, it) }
    }

    fun schedule(context: Context, alarm: Alarm) {
        val am = context.getSystemService(AlarmManager::class.java)
        val trigger = alarm.nextTrigger(ZonedDateTime.now())
        if (trigger == null) {
            cancel(context, alarm.id)
            return
        }
        val (time, occurrence) = trigger
        val at = time.toInstant().toEpochMilli()
        val fire = firePendingIntent(context, alarm.id, at, occurrence?.windowStart?.toInstant()?.toEpochMilli() ?: -1L)
        try {
            if (canScheduleExact(context)) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showPendingIntent(context)), fire)
            } else {
                // Without exact-alarm access the best we can do is an inexact wake-up.
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm not permitted, falling back", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
        }
    }

    fun cancel(context: Context, alarmId: String) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            context, 0, baseIntent(context, alarmId),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    fun canScheduleExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun baseIntent(context: Context, alarmId: String) =
        Intent(context, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.ACTION_FIRE)
            // A unique data URI makes each alarm's PendingIntent distinct.
            .setData(Uri.parse("simplerepeatalarm://alarm/$alarmId"))

    private fun firePendingIntent(context: Context, alarmId: String, fireTime: Long, windowStart: Long) =
        PendingIntent.getBroadcast(
            context, 0,
            baseIntent(context, alarmId)
                .putExtra(EXTRA_ALARM_ID, alarmId)
                .putExtra(EXTRA_FIRE_TIME, fireTime)
                .putExtra(EXTRA_WINDOW_START, windowStart),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun showPendingIntent(context: Context) =
        PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
