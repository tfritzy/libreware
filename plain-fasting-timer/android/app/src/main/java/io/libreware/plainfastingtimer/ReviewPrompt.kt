package io.libreware.plainfastingtimer

import android.app.Activity
import android.content.Context
import com.google.android.play.core.review.ReviewManagerFactory

object ReviewPrompt {
    private const val PREFS = "review"
    private const val KEY_FASTS = "fasts_finished"
    private const val KEY_FIRST_USE = "first_use"
    private const val KEY_LAST_ASKED = "last_asked"
    private const val MIN_FASTS = 5
    private const val MIN_DAYS = 7L
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun recordFastFinished(context: Context) {
        val p = prefs(context)
        p.edit().putInt(KEY_FASTS, p.getInt(KEY_FASTS, 0) + 1).apply()
    }

    fun maybeAsk(activity: Activity) {
        val p = prefs(activity)
        val now = System.currentTimeMillis()
        if (!p.contains(KEY_FIRST_USE)) p.edit().putLong(KEY_FIRST_USE, now).apply()

        val qualifies = p.getInt(KEY_FASTS, 0) >= MIN_FASTS &&
            now - p.getLong(KEY_FIRST_USE, now) >= MIN_DAYS * DAY_MS &&
            !p.contains(KEY_LAST_ASKED)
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
