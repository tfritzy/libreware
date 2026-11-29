package io.libreware.simplerepeatalarm

import android.app.Activity
import android.content.Context
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * Asks for a Play Store rating, but only from people who clearly use the app: at least
 * [MIN_RINGS] alarms handled, [MIN_DAYS] days after first use, and at most once every
 * [REASK_DAYS] days. Google Play further limits how often the dialog really appears.
 */
object ReviewPrompt {
    private const val PREFS = "review"
    private const val KEY_RINGS = "rings_handled"
    private const val KEY_FIRST_USE = "first_use"
    private const val KEY_LAST_ASKED = "last_asked"
    private const val MIN_RINGS = 10
    private const val MIN_DAYS = 7L
    private const val REASK_DAYS = 120L
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    // Device-protected so alarms that ring before the first unlock still count.
    private fun prefs(context: Context) = context.applicationContext
        .createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Call when the user snoozes or dismisses a ringing alarm. */
    fun recordRingHandled(context: Context) {
        val p = prefs(context)
        p.edit().putInt(KEY_RINGS, p.getInt(KEY_RINGS, 0) + 1).apply()
    }

    /** Call when the alarm list is shown. Shows the review dialog if the user qualifies. */
    fun maybeAsk(activity: Activity) {
        val p = prefs(activity)
        val now = System.currentTimeMillis()
        if (!p.contains(KEY_FIRST_USE)) p.edit().putLong(KEY_FIRST_USE, now).apply()

        val qualifies = p.getInt(KEY_RINGS, 0) >= MIN_RINGS &&
            now - p.getLong(KEY_FIRST_USE, now) >= MIN_DAYS * DAY_MS &&
            now - p.getLong(KEY_LAST_ASKED, 0L) >= REASK_DAYS * DAY_MS
        if (!qualifies) return

        p.edit().putLong(KEY_LAST_ASKED, now).apply()
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnCompleteListener { request ->
            if (request.isSuccessful && !activity.isFinishing) {
                manager.launchReviewFlow(activity, request.result)
            }
        }
    }
}
