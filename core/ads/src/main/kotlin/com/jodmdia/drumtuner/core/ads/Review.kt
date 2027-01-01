package com.jodmdia.drumtuner.core.ads

import android.app.Activity
import android.content.Context
import com.google.android.play.core.review.ReviewManagerFactory

/** When the system review sheet may be requested. The user is never asked how they feel first. */
object ReviewPolicy {
    const val CORE_ACTIONS_BEFORE_PROMPT = 3
    const val GAP_MILLIS = 90L * 24 * 60 * 60_000
    const val QUIET_AFTER_AD_OR_ERROR_MILLIS = 2 * 60_000L

    fun mayPrompt(coreActions: Int, lastPromptAt: Long, lastAdAt: Long?, lastErrorAt: Long?, now: Long): Boolean =
        coreActions >= CORE_ACTIONS_BEFORE_PROMPT &&
            (lastPromptAt == 0L || now - lastPromptAt >= GAP_MILLIS) &&
            quiet(lastAdAt, now) && quiet(lastErrorAt, now)

    private fun quiet(at: Long?, now: Long) = at == null || now - at !in 0 until QUIET_AFTER_AD_OR_ERROR_MILLIS
}

fun interface ReviewPrompter {
    /** [onShown] runs when the request was handed to the system. */
    fun request(activity: Activity, onShown: () -> Unit)
}

/** Asks Google Play for its own review sheet. Play decides whether it really appears. */
class PlayReviewPrompter(context: Context) : ReviewPrompter {
    private val manager = ReviewManagerFactory.create(context)

    override fun request(activity: Activity, onShown: () -> Unit) {
        manager.requestReviewFlow().addOnSuccessListener { info ->
            if (activity.isFinishing || activity.isDestroyed) return@addOnSuccessListener
            manager.launchReviewFlow(activity, info)
            onShown()
        }
    }
}
