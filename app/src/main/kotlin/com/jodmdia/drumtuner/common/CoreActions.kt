package com.jodmdia.drumtuner.common

import android.app.Activity
import com.jodmdia.drumtuner.core.ads.AdsManager
import com.jodmdia.drumtuner.core.ads.Analytics
import com.jodmdia.drumtuner.core.ads.AnalyticsEvent
import com.jodmdia.drumtuner.core.ads.ReviewPolicy
import com.jodmdia.drumtuner.core.ads.ReviewPrompter
import com.jodmdia.drumtuner.core.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class CoreAction(val id: String) { TUNER_READING("tuner_reading"), LUG_ROUND("lug_round"), KIT_SAVED("kit_saved") }

/** Counts finished core tasks for analytics, the ad limits and the review rule. */
class CoreActions(
    private val settings: SettingsRepository,
    private val ads: AdsManager,
    private val analytics: Analytics,
    private val reviews: ReviewPrompter,
    private val scope: CoroutineScope,
) {
    private var inSession = 0
    private var lastErrorAt: Long? = null

    fun done(action: CoreAction) {
        inSession++
        ads.recordAction(core = true)
        val count = inSession
        scope.launch {
            var first = false
            settings.update {
                first = it.coreActions == 0
                it.copy(coreActions = it.coreActions + 1)
            }
            if (first) analytics.log(AnalyticsEvent.FirstCoreAction)
            analytics.log(AnalyticsEvent.CoreActionDone(action.id))
            analytics.log(AnalyticsEvent.SessionCoreCount(count))
        }
    }

    fun onError() {
        lastErrorAt = System.currentTimeMillis()
    }

    /** Call after a finished task, never in the middle of one. */
    fun offerReview(activity: Activity) {
        scope.launch {
            val current = settings.settings.first()
            val now = System.currentTimeMillis()
            if (!ReviewPolicy.mayPrompt(current.coreActions, current.lastReviewPromptAt, ads.lastFullScreenAt, lastErrorAt, now)) return@launch
            reviews.request(activity) {
                analytics.log(AnalyticsEvent.ReviewPromptShown)
                scope.launch { settings.update { it.copy(lastReviewPromptAt = now) } }
            }
        }
    }
}
