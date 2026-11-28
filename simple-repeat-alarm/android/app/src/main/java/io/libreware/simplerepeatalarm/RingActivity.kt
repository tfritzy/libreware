package io.libreware.simplerepeatalarm

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.libreware.simplerepeatalarm.alarm.RingService
import io.libreware.simplerepeatalarm.ui.AppTheme
import io.libreware.simplerepeatalarm.ui.RingScreen

/** Full-screen alarm shown over the lock screen while an alarm rings. */
class RingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Back must not silently dismiss the alarm; the user picks Snooze or Dismiss.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onStart(owner: androidx.lifecycle.LifecycleOwner) =
                RingService.ringScreenVisible(this@RingActivity, true)
            override fun onStop(owner: androidx.lifecycle.LifecycleOwner) =
                RingService.ringScreenVisible(this@RingActivity, false)
        })

        setContent {
            AppTheme {
                val ringing by RingService.ringing.collectAsState()
                LaunchedEffect(ringing) { if (ringing == null) finish() }
                ringing?.let {
                    RingScreen(
                        ringing = it,
                        onSnooze = { RingService.snooze(this) },
                        onDismiss = { RingService.dismiss(this) },
                    )
                }
            }
        }
    }
}
