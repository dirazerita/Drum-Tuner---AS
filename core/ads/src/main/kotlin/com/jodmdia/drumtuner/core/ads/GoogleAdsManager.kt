package com.jodmdia.drumtuner.core.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.Ad
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Google Mobile Ads (Next-Gen) behind [AdsManager]. SDK callbacks arrive on background threads, so
 * every change of state is posted to the main thread first.
 */
class GoogleAdsManager(
    private val context: Context,
    private val ids: AdIds,
    private val analytics: Analytics,
    /** Called whenever the user's consent may have changed. */
    private val onConsentChanged: (canRequestAds: Boolean) -> Unit,
) : AdsManager, DefaultLifecycleObserver {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store = AdHistoryStore(context, CoroutineScope(SupervisorJob() + Dispatchers.IO))
    private val consent: ConsentInformation by lazy { UserMessagingPlatform.getConsentInformation(context) }
    private val started = AtomicBoolean(false)

    override val adsAllowed = MutableStateFlow(false)
    override val privacyOptionsRequired = MutableStateFlow(false)
    override val rewardedReady = MutableStateFlow(false)
    override var lastFullScreenAt: Long? = null
        private set

    private var microphoneActive = false
    private var taskRunning = false
    private var listeningScreen = true
    private var leftAt: Long? = null
    private var showing = false
    private var activity = WeakReference<Activity>(null)

    private val interstitials = Slot<InterstitialAd> { request, callback -> InterstitialAd.load(request, callback) }
    private val rewardeds = Slot<RewardedAd> { request, callback -> RewardedAd.load(request, callback) }
    private val appOpens = Slot<AppOpenAd> { request, callback -> AppOpenAd.load(request, callback) }

    override fun onLaunch(activity: Activity) {
        this.activity = WeakReference(activity)
        if (launched.compareAndSet(false, true)) {
            store.load()
            store.update(AdPolicy::onLaunch)
            ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        }
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                if (activity.isFinishing || activity.isDestroyed) return@requestConsentInfoUpdate
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "Consent form: ${error.message}")
                    onConsentKnown()
                }
            },
            { error ->
                Log.w(TAG, "Consent info: ${error.message}")
                onConsentKnown()
            },
        )
        // Consent from an earlier session is valid right away.
        onConsentKnown()
    }

    override fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "Privacy options: ${error.message}")
            onConsentKnown()
        }
    }

    private fun onConsentKnown() {
        privacyOptionsRequired.value =
            consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        onConsentChanged(consent.canRequestAds())
        if (!consent.canRequestAds()) {
            adsAllowed.value = false
            return
        }
        if (started.compareAndSet(false, true)) startSdk() else if (MobileAds.isInitialized) adsAllowed.value = true
    }

    private fun startSdk() {
        scope.launch(Dispatchers.IO) {
            val config = InitializationConfig.Builder(ids.app)
                .setRequestConfiguration(
                    RequestConfiguration.Builder()
                        .setMaxAdContentRating(RequestConfiguration.MaxAdContentRating.MAX_AD_CONTENT_RATING_G)
                        .setCoarseLocationCollectionEnabled(false)
                        .build(),
                )
                .build()
            MobileAds.initialize(context, config) {
                // Ads must never make a sound next to an open microphone.
                MobileAds.setUserMutedApp(true)
                scope.launch {
                    adsAllowed.value = consent.canRequestAds()
                    preload()
                }
            }
        }
    }

    private fun preload() {
        interstitials.load(ids.interstitial)
        rewardeds.load(ids.rewarded)
        appOpens.load(ids.appOpen)
    }

    override fun recordAction(core: Boolean) {
        store.update(if (core) AdPolicy::onCoreTask else AdPolicy::onAction)
        preload()
    }

    override fun setMicrophoneActive(active: Boolean) {
        microphoneActive = active
    }

    override fun setTaskRunning(running: Boolean) {
        taskRunning = running
    }

    override fun setListeningScreen(listening: Boolean) {
        listeningScreen = listening
    }

    private fun allowed(placement: AdPlacement, moment: AdMoment, ageMillis: Long, awayMillis: Long = 0): Boolean {
        val decision = AdPolicy.decide(
            placement.format,
            store.history,
            AdContext(moment, adsAllowed.value, microphoneActive, taskRunning, listeningScreen, awayMillis, ageMillis),
            System.currentTimeMillis(),
        )
        if (decision is AdDecision.Block) analytics.log(AnalyticsEvent.AdBlockedByPolicy(placement, decision.reason))
        return decision is AdDecision.Allow && !showing
    }

    private fun onShown(placement: AdPlacement) {
        showing = true
        store.update { AdPolicy.onShown(placement.format, it, System.currentTimeMillis()) }
    }

    private fun onClosed() {
        showing = false
        lastFullScreenAt = System.currentTimeMillis()
        preload()
    }

    override fun showInterstitial(activity: Activity, placement: AdPlacement, onFinished: () -> Unit) {
        if (!allowed(placement, AdMoment.TASK_FINISHED, interstitials.ageMillis)) return onFinished()
        val ad = interstitials.take() ?: return onFinished()
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdShowedFullScreenContent() = main { onShown(placement) }
            override fun onAdImpression() = analytics.log(AnalyticsEvent.AdImpression(placement))
            override fun onAdDismissedFullScreenContent() = main {
                onClosed()
                onFinished()
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = main {
                showing = false
                onFinished()
            }
        }
        ad.show(activity)
    }

    override fun showRewarded(activity: Activity, placement: AdPlacement, onReward: () -> Unit, onFinished: (Boolean) -> Unit) {
        if (!allowed(placement, AdMoment.USER_REQUEST, rewardeds.ageMillis)) return onFinished(false)
        val ad = rewardeds.take()
        rewardedReady.value = false
        if (ad == null) {
            rewardeds.load(ids.rewarded)
            return onFinished(false)
        }
        ad.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdShowedFullScreenContent() = main { onShown(placement) }
            override fun onAdImpression() = analytics.log(AnalyticsEvent.AdImpression(placement))
            override fun onAdDismissedFullScreenContent() = main {
                onClosed()
                onFinished(true)
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = main {
                showing = false
                onFinished(false)
            }
        }
        ad.show(activity) { main { onReward() } }
    }

    override fun onStart(owner: LifecycleOwner) {
        val away = leftAt?.let { System.currentTimeMillis() - it } ?: return
        leftAt = null
        val activity = activity.get() ?: return
        if (showing || activity.isFinishing || activity.isDestroyed) return
        if (!allowed(AdPlacement.APP_RETURN, AdMoment.APP_RETURN, appOpens.ageMillis, away)) {
            appOpens.dropIfOld()
            preload()
            return
        }
        val ad = appOpens.take() ?: return preload()
        ad.adEventCallback = object : AppOpenAdEventCallback {
            override fun onAdShowedFullScreenContent() = main { onShown(AdPlacement.APP_RETURN) }
            override fun onAdImpression() = analytics.log(AnalyticsEvent.AdImpression(AdPlacement.APP_RETURN))
            override fun onAdDismissedFullScreenContent() = main { onClosed() }
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = main { showing = false }
        }
        ad.show(activity)
    }

    override fun onStop(owner: LifecycleOwner) {
        leftAt = System.currentTimeMillis()
    }

    @Composable
    override fun Banner(placement: AdPlacement, modifier: Modifier) {
        val allowed by adsAllowed.collectAsState()
        BannerSlot(ids.banner, placement, allowed, analytics, modifier)
    }

    @Composable
    override fun Native(placement: AdPlacement, modifier: Modifier) {
        val allowed by adsAllowed.collectAsState()
        NativeSlot(ids.native, placement, allowed, analytics, modifier)
    }

    private fun main(block: () -> Unit) {
        scope.launch { block() }
    }

    /** Holds one preloaded ad. Failed loads are retried on the next action, at most once a minute. */
    private inner class Slot<T : Ad>(private val loader: (AdRequest, AdLoadCallback<T>) -> Unit) {
        private var ad: T? = null
        private var loadedAt = 0L
        private var loading = false
        private var lastTryAt = 0L

        val ageMillis: Long get() = if (ad == null) 0 else System.currentTimeMillis() - loadedAt

        fun load(unitId: String) {
            dropIfOld()
            val now = System.currentTimeMillis()
            if (!adsAllowed.value || ad != null || loading || now - lastTryAt in 0 until RETRY_MILLIS) return
            loading = true
            lastTryAt = now
            loader(
                AdRequest.Builder(unitId).build(),
                object : AdLoadCallback<T> {
                    override fun onAdLoaded(ad: T) = main {
                        this@Slot.ad = ad
                        loadedAt = System.currentTimeMillis()
                        loading = false
                        rewardedReady.value = rewardeds.ad != null
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) = main { loading = false }
                },
            )
        }

        fun take(): T? = ad.also {
            ad = null
            lastTryAt = 0
        }

        fun dropIfOld() {
            if (ad != null && ageMillis > AdPolicy.AD_LIFETIME_MILLIS) {
                ad?.destroy()
                take()
                rewardedReady.value = rewardeds.ad != null
            }
        }
    }

    private companion object {
        const val TAG = "Ads"
        const val RETRY_MILLIS = 60_000L

        /** One launch per process, however often the activity is recreated. */
        val launched = AtomicBoolean(false)
    }
}
