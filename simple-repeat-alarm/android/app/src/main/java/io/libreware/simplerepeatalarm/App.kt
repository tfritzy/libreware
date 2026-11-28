package io.libreware.simplerepeatalarm

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import io.libreware.simplerepeatalarm.data.AlarmStore

class App : Application() {
    companion object {
        const val CHANNEL_RINGING = "ringing"
        const val CHANNEL_STATUS = "status"
        /** Same alarm notification while the full ring screen is visible, so no banner covers it. */
        const val CHANNEL_RINGING_QUIET = "ringing_quiet"
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_RINGING, getString(R.string.channel_ringing), NotificationManager.IMPORTANCE_HIGH).apply {
                description = getString(R.string.channel_ringing_desc)
                // The service plays the sound and vibration itself.
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_STATUS, getString(R.string.channel_status), NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_RINGING_QUIET, getString(R.string.channel_ringing_quiet), NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        AlarmStore.ensureLoaded(this)
    }
}
