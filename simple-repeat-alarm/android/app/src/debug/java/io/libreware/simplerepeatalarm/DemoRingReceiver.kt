package io.libreware.simplerepeatalarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.libreware.simplerepeatalarm.alarm.RingService

/**
 * Debug builds only: rings an alarm on demand, for store screenshots.
 *   adb shell am broadcast -n com.libreware.simplerepeatalarm.debug/io.libreware.simplerepeatalarm.DemoRingReceiver --es id d2
 */
class DemoRingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        RingService.ring(context, intent.getStringExtra("id") ?: return)
    }
}
