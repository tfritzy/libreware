package io.libreware.simplerepeatalarm

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import io.libreware.simplerepeatalarm.alarm.AlarmScheduler

/** Everything an alarm needs from the OS, and where to send the user to fix each item. */
object Permissions {

    data class Status(
        val notifications: Boolean,
        val alarmChannel: Boolean,
        val fullScreen: Boolean,
        val exactAlarms: Boolean,
        val batteryUnrestricted: Boolean,
        val alarmVolumeMuted: Boolean,
    ) {
        val requiredOk: Boolean get() = notifications && alarmChannel && fullScreen && exactAlarms
    }

    fun status(context: Context): Status {
        val nm = context.getSystemService(NotificationManager::class.java)
        val notifications = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val channel = nm.getNotificationChannel(App.CHANNEL_RINGING)
        return Status(
            notifications = notifications,
            alarmChannel = channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE,
            fullScreen = Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent(),
            exactAlarms = AlarmScheduler.canScheduleExact(context),
            batteryUnrestricted = context.getSystemService(PowerManager::class.java)
                .isIgnoringBatteryOptimizations(context.packageName),
            alarmVolumeMuted = context.getSystemService(AudioManager::class.java)
                .getStreamVolume(AudioManager.STREAM_ALARM) == 0,
        )
    }

    /** Whether the full-screen step is relevant on this OS version. */
    val fullScreenApplies get() = Build.VERSION.SDK_INT >= 34

    /** Exact alarms are auto-granted on 33+ via USE_EXACT_ALARM; only 31-32 can be denied. */
    val exactApplies get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    fun openNotificationSettings(context: Context) = open(
        context,
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )

    fun openAlarmChannelSettings(context: Context) = open(
        context,
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, App.CHANNEL_RINGING),
    )

    fun openFullScreenSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= 34) {
            open(context, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}")))
        }
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            open(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
        }
    }

    /**
     * Shows the standard system prompt "Let app always run in background?" (Allow / Deny).
     * Falls back to the system list of battery-optimized apps on phones without the prompt.
     */
    @android.annotation.SuppressLint("BatteryLife") // Alarm clock: core function needs it on aggressive OEMs.
    fun requestBatteryExemption(context: Context) {
        val prompt = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
        try {
            context.startActivity(prompt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            open(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    fun raiseAlarmVolume(context: Context) {
        val am = context.getSystemService(AudioManager::class.java)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        am.setStreamVolume(AudioManager.STREAM_ALARM, (max * 0.7f).toInt().coerceAtLeast(1), AudioManager.FLAG_SHOW_UI)
    }

    private fun appDetails(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

    private fun open(context: Context, intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            runCatching { context.startActivity(appDetails(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        } catch (_: SecurityException) {
            runCatching { context.startActivity(appDetails(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
