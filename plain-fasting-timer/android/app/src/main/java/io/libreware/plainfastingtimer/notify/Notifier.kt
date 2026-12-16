package io.libreware.plainfastingtimer.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.libreware.plainfastingtimer.MainActivity
import io.libreware.plainfastingtimer.R
import io.libreware.plainfastingtimer.data.Fast
import io.libreware.plainfastingtimer.data.FastStore
import io.libreware.plainfastingtimer.data.Settings
import io.libreware.plainfastingtimer.ui.formatTime
import io.libreware.plainfastingtimer.ui.goalHours

object Notifier {
    const val CHANNEL_GOAL = "goal"
    const val CHANNEL_ONGOING = "ongoing"
    private const val ID_ONGOING = 1
    private const val ID_GOAL = 2
    const val EXTRA_FAST_ID = "fast_id"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_GOAL, context.getString(R.string.channel_goal), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_goal_desc)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ONGOING, context.getString(R.string.channel_ongoing), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.channel_ongoing_desc)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            },
        )
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun sync(context: Context) {
        val app = context.applicationContext
        val fast = FastStore.active(app)
        val prefs = Settings.get(app)
        val now = System.currentTimeMillis()
        val nm = NotificationManagerCompat.from(app)

        val am = app.getSystemService(AlarmManager::class.java)
        val pending = goalIntent(app, null)
        am.cancel(pending)
        if (fast != null && fast.goalAt > now) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fast.goalAt, goalIntent(app, fast.id))
        }

        if (fast == null || fast.goalAt > now) nm.cancel(ID_GOAL)
        if (fast != null && prefs.showOngoing) postOngoing(app, fast, now) else nm.cancel(ID_ONGOING)
    }

    private fun goalIntent(context: Context, fastId: String?): PendingIntent {
        val intent = Intent(context, GoalReceiver::class.java)
        if (fastId != null) intent.putExtra(EXTRA_FAST_ID, fastId)
        return PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun postOngoing(context: Context, fast: Fast, now: Long) {
        if (!canPost(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_fast)
            .setContentTitle(context.getString(R.string.notif_fasting_title, goalHours(context, fast.goalMinutes)))
            .setContentText(
                context.getString(
                    if (fast.goalAt > now) R.string.notif_fasting_body else R.string.notif_fasting_body_reached,
                    formatTime(context, fast.goalAt),
                ),
            )
            .setWhen(fast.start)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openApp(context))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID_ONGOING, notification)
        } catch (_: SecurityException) {
        }
    }

    fun showGoalReached(context: Context, fast: Fast) {
        if (!canPost(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_GOAL)
            .setSmallIcon(R.drawable.ic_stat_fast)
            .setContentTitle(context.getString(R.string.notif_goal_title, goalHours(context, fast.goalMinutes)))
            .setContentText(context.getString(R.string.notif_goal_body))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openApp(context))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID_GOAL, notification)
        } catch (_: SecurityException) {
        }
    }
}
