package io.libreware.simplerepeatalarm.alarm

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.libreware.simplerepeatalarm.App
import io.libreware.simplerepeatalarm.MainActivity
import io.libreware.simplerepeatalarm.R
import io.libreware.simplerepeatalarm.RingActivity
import io.libreware.simplerepeatalarm.data.Alarm
import io.libreware.simplerepeatalarm.data.AlarmStore
import io.libreware.simplerepeatalarm.ui.formatTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Ringing(val alarmId: String, val label: String, val canSnooze: Boolean, val snoozeMinutes: Int)

/** Foreground service that plays the alarm sound, vibrates and shows the full-screen alarm. */
class RingService : Service() {

    companion object {
        private const val TAG = "RingService"
        private const val ACTION_RING = "ring"
        private const val ACTION_SNOOZE = "snooze"
        private const val ACTION_DISMISS = "dismiss"
        private const val EXTRA_ID = "id"
        private const val NOTIFICATION_ID = 1
        /** Used while the ring screen is visible; switching IDs is what removes the banner. */
        private const val NOTIFICATION_ID_QUIET = 2
        private const val MAX_RAMP_MS = 60_000L

        private val _ringing = MutableStateFlow<Ringing?>(null)
        val ringing: StateFlow<Ringing?> = _ringing.asStateFlow()

        fun ring(context: Context, alarmId: String) {
            ContextCompat.startForegroundService(
                context, Intent(context, RingService::class.java).setAction(ACTION_RING).putExtra(EXTRA_ID, alarmId),
            )
        }

        private const val ACTION_SCREEN_SHOWN = "screen_shown"
        private const val ACTION_SCREEN_HIDDEN = "screen_hidden"

        /** The full ring screen is (or stops being) visible; swaps the banner off/on. */
        fun ringScreenVisible(context: Context, visible: Boolean) =
            send(context, if (visible) ACTION_SCREEN_SHOWN else ACTION_SCREEN_HIDDEN)

        fun snooze(context: Context) = send(context, ACTION_SNOOZE)
        fun dismiss(context: Context) = send(context, ACTION_DISMISS)

        private fun send(context: Context, action: String) {
            if (_ringing.value == null) return
            context.startService(Intent(context, RingService::class.java).setAction(action))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var current: Alarm? = null
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var focusRequest: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var rampStart = 0L
    private var screenVisible = false

    private var rampMs = MAX_RAMP_MS

    // The ring duration is a user choice, so ending on its own is normal: no "missed" nag.
    private val timeout = Runnable { stopRinging() }

    private val ramp = object : Runnable {
        override fun run() {
            val p = player ?: return
            val f = ((System.currentTimeMillis() - rampStart).toFloat() / rampMs).coerceIn(0f, 1f)
            val v = 0.05f + 0.95f * f * f
            runCatching { p.setVolume(v, v) }
            if (f < 1f) handler.postDelayed(this, 500)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RING -> {
                val id = intent.getStringExtra(EXTRA_ID)
                val alarm = id?.let { AlarmStore.get(this, it) }
                if (alarm == null) {
                    // Must still satisfy the foreground-service contract before stopping.
                    startInForeground(Notifications.placeholder(this))
                    stopRinging()
                } else {
                    startRinging(alarm)
                }
            }
            ACTION_SNOOZE -> {
                if (current != null) io.libreware.simplerepeatalarm.ReviewPrompt.recordRingHandled(this)
                snoozeCurrent()
            }
            ACTION_DISMISS -> {
                if (current != null) io.libreware.simplerepeatalarm.ReviewPrompt.recordRingHandled(this)
                stopRinging()
            }
            ACTION_SCREEN_SHOWN, ACTION_SCREEN_HIDDEN -> current?.let {
                val visible = intent.action == ACTION_SCREEN_SHOWN
                if (visible != screenVisible) {
                    screenVisible = visible
                    val (show, hide) = if (visible) NOTIFICATION_ID_QUIET to NOTIFICATION_ID else NOTIFICATION_ID to NOTIFICATION_ID_QUIET
                    startInForeground(buildRingingNotification(it), show)
                    getSystemService(NotificationManager::class.java).cancel(hide)
                }
            }
            else -> if (current == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startRinging(alarm: Alarm) {
        stopPlayback()
        current = alarm
        screenVisible = false
        _ringing.value = Ringing(alarm.id, alarm.label, alarm.snoozeMinutes > 0, alarm.snoozeMinutes)
        Notifications.cancelSnoozed(this, alarm.id)
        startInForeground(buildRingingNotification(alarm))
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID_QUIET)

        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SimpleRepeatAlarm:ring")
            .apply { acquire(alarm.ringSeconds * 1_000L + 10_000L) }

        requestFocus()
        startSound(alarm)
        if (alarm.vibrate) startVibration()
        handler.postDelayed(timeout, alarm.ringSeconds * 1_000L)
    }

    private fun startInForeground(notification: Notification, id: Int = NOTIFICATION_ID) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, id, notification, type)
    }

    private fun snoozeCurrent() {
        val alarm = current ?: return stopRinging()
        if (alarm.snoozeMinutes > 0) {
            val until = System.currentTimeMillis() + alarm.snoozeMinutes * 60_000L
            AlarmStore.update(this, alarm.id) { it.copy(snoozedUntil = until) }
            AlarmStore.get(this, alarm.id)?.let {
                AlarmScheduler.schedule(this, it)
                Notifications.showSnoozed(this, it, until)
            }
        }
        stopRinging()
    }

    private fun stopRinging() {
        stopPlayback()
        current = null
        _ringing.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        getSystemService(NotificationManager::class.java).apply {
            cancel(NOTIFICATION_ID)
            cancel(NOTIFICATION_ID_QUIET)
        }
        stopSelf()
    }

    private fun stopPlayback() {
        handler.removeCallbacks(timeout)
        handler.removeCallbacks(ramp)
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        vibrator?.cancel()
        vibrator = null
        focusRequest?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }
        focusRequest = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        stopPlayback()
        _ringing.value = null
        super.onDestroy()
    }

    // --- Sound -------------------------------------------------------------------------------

    private val alarmAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private fun requestFocus() {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(alarmAttributes)
            .setOnAudioFocusChangeListener { }
            .build()
        getSystemService(AudioManager::class.java).requestAudioFocus(req)
        focusRequest = req
    }

    private fun startSound(alarm: Alarm) {
        if (alarm.soundUri == "") return // silent
        val candidates = listOfNotNull(
            alarm.soundUri?.let(Uri::parse),
            RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE),
            Uri.parse("android.resource://$packageName/${R.raw.fallback_alarm}"),
        )
        for (uri in candidates) {
            val p = MediaPlayer()
            try {
                p.setAudioAttributes(alarmAttributes)
                p.setDataSource(this, uri)
                p.isLooping = true
                p.prepare()
                if (alarm.gradualVolume) p.setVolume(0.05f, 0.05f)
                p.start()
                player = p
                if (alarm.gradualVolume) {
                    // Reach full volume within half the ring, so short rings are still audible.
                    rampMs = minOf(MAX_RAMP_MS, alarm.ringSeconds * 500L).coerceAtLeast(1_000L)
                    rampStart = System.currentTimeMillis()
                    handler.post(ramp)
                }
                return
            } catch (e: Exception) {
                Log.w(TAG, "Could not play $uri", e)
                p.release()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun startVibration() {
        val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            getSystemService(Vibrator::class.java)
        }
        if (v == null || !v.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 700, 700), 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            v.vibrate(effect, alarmAttributes)
        }
        vibrator = v
    }

    // --- Notification ------------------------------------------------------------------------

    private fun buildRingingNotification(alarm: Alarm): Notification {
        val fullScreen = PendingIntent.getActivity(
            this, 10,
            Intent(this, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dismiss = PendingIntent.getService(
            this, 11, Intent(this, RingService::class.java).setAction(ACTION_DISMISS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val channel = if (screenVisible) App.CHANNEL_RINGING_QUIET else App.CHANNEL_RINGING
        val builder = NotificationCompat.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(alarm.label.ifBlank { getString(R.string.alarm) })
            .setContentText(java.time.LocalTime.now().let { formatTime(this, it.hour, it.minute) })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            // No setSilent(): NotificationCompat implements it with group-summary alerting, which
            // makes Android suppress the full-screen intent. The channel itself has no sound.
            .setOnlyAlertOnce(true)
            .setContentIntent(fullScreen)
            .setFullScreenIntent(fullScreen, true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (alarm.snoozeMinutes > 0) {
            val snooze = PendingIntent.getService(
                this, 12, Intent(this, RingService::class.java).setAction(ACTION_SNOOZE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, getString(R.string.snooze), snooze)
        }
        builder.addAction(0, getString(R.string.dismiss), dismiss)
        return builder.build()
    }
}

/** Secondary notifications: snoozed and missed alarms. */
object Notifications {
    fun placeholder(context: Context): Notification =
        NotificationCompat.Builder(context, App.CHANNEL_RINGING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(context.getString(R.string.app_name))
            .setSilent(true)
            .build()

    private fun idFor(alarmId: String, kind: Int) = (alarmId.hashCode() and 0x0FFFFFFF) * 4 + kind + 100

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 20, Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun showSnoozed(context: Context, alarm: Alarm, until: Long) {
        val cancel = PendingIntent.getBroadcast(
            context, idFor(alarm.id, 0),
            Intent(context, AlarmActionReceiver::class.java)
                .setAction(AlarmActionReceiver.ACTION_CANCEL_SNOOZE)
                .putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarm.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val time = java.time.Instant.ofEpochMilli(until).atZone(java.time.ZoneId.systemDefault())
        val n = NotificationCompat.Builder(context, App.CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(alarm.label.ifBlank { context.getString(R.string.alarm) })
            .setContentText(context.getString(R.string.snoozed_until, formatTime(context, time.hour, time.minute)))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openApp(context))
            .addAction(0, context.getString(R.string.cancel_snooze), cancel)
            .build()
        post(context, idFor(alarm.id, 0), n)
    }

    fun cancelSnoozed(context: Context, alarmId: String) {
        context.getSystemService(NotificationManager::class.java).cancel(idFor(alarmId, 0))
    }

    private fun post(context: Context, id: Int, n: Notification) {
        try {
            context.getSystemService(NotificationManager::class.java).notify(id, n)
        } catch (_: SecurityException) {
            // Notifications not permitted; nothing else to do.
        }
    }
}
