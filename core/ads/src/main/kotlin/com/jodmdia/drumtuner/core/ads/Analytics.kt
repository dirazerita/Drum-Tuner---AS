package com.jodmdia.drumtuner.core.ads

import android.content.Context
import android.os.Bundle
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

/** The complete list of events. None of them carries personal data, free text or a location. */
sealed class AnalyticsEvent(val name: String, val parameters: Map<String, String> = emptyMap()) {
    data object FirstCoreAction : AnalyticsEvent("first_core_action")
    class CoreActionDone(kind: String) : AnalyticsEvent("core_action_done", mapOf("kind" to kind))
    class SessionCoreCount(count: Int) : AnalyticsEvent("session_core_count", mapOf("count" to count.toString()))
    class AdImpression(placement: AdPlacement) :
        AnalyticsEvent("ad_impression", mapOf("ad_format" to placement.format.id, "placement" to placement.id))
    class AdBlockedByPolicy(placement: AdPlacement, reason: BlockReason) :
        AnalyticsEvent("ad_blocked_by_policy", mapOf("ad_format" to placement.format.id, "placement" to placement.id, "reason" to reason.id))
    data object ReviewPromptShown : AnalyticsEvent("review_prompt_shown")
}

interface Analytics {
    /** Starts or stops collection. Nothing is collected before the first call with true. */
    fun setEnabled(enabled: Boolean)
    fun log(event: AnalyticsEvent)
}

object NoAnalytics : Analytics {
    override fun setEnabled(enabled: Boolean) = Unit
    override fun log(event: AnalyticsEvent) = Unit
}

/** Firebase exists only when the owner added google-services.json. Otherwise nothing is sent. */
fun createAnalytics(context: Context): Analytics =
    if (FirebaseApp.getApps(context).isEmpty()) NoAnalytics else FirebaseBackedAnalytics(context)

private class FirebaseBackedAnalytics(context: Context) : Analytics {
    private val analytics = FirebaseAnalytics.getInstance(context)

    @Volatile
    private var enabled = false

    override fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
        val state = if (enabled) FirebaseAnalytics.ConsentStatus.GRANTED else FirebaseAnalytics.ConsentStatus.DENIED
        analytics.setConsent(mapOf(FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE to state))
        analytics.setAnalyticsCollectionEnabled(enabled)
        FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = enabled
    }

    override fun log(event: AnalyticsEvent) {
        if (!enabled) return
        analytics.logEvent(event.name, Bundle().apply { event.parameters.forEach { (key, value) -> putString(key, value) } })
    }
}

/**
 * Whether usage statistics may run, from the consent string that UMP stores. Where the GDPR applies,
 * device storage (purpose 1) and the measurement purposes (7, 9 and 10) must all be accepted.
 */
fun statisticsAllowed(gdprApplies: Int?, purposeConsents: String?): Boolean {
    if (gdprApplies != 1) return true
    val purposes = purposeConsents ?: return false
    return listOf(1, 7, 9, 10).all { purposes.getOrNull(it - 1) == '1' }
}
