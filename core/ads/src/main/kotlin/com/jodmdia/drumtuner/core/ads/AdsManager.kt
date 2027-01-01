package com.jodmdia.drumtuner.core.ads

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Ad unit IDs. Debug builds pass Google's sample IDs, release builds the owner's. */
data class AdIds(
    val app: String,
    val banner: String,
    val interstitial: String,
    val rewarded: String,
    val native: String,
    val appOpen: String,
)

/** The only door to ads. Screens never see an SDK type. */
interface AdsManager {
    /** True once consent allows ad requests. */
    val adsAllowed: StateFlow<Boolean>

    /** True when Settings must offer "Privacy options". */
    val privacyOptionsRequired: StateFlow<Boolean>
    val rewardedReady: StateFlow<Boolean>

    /** Wall clock time at which the last full-screen ad closed. */
    val lastFullScreenAt: Long?

    /** Once per launch: asks for consent information, shows the form if required, then starts the SDK. */
    fun onLaunch(activity: Activity)
    fun showPrivacyOptions(activity: Activity)

    /** Something the user finished on purpose. [core] marks the core task of the app. */
    fun recordAction(core: Boolean = false)
    fun setMicrophoneActive(active: Boolean)
    fun setTaskRunning(running: Boolean)
    fun setListeningScreen(listening: Boolean)

    /** Shows an interstitial if one is ready and allowed. Always calls [onFinished], at once if not. */
    fun showInterstitial(activity: Activity, placement: AdPlacement, onFinished: () -> Unit = {})

    /** [onReward] runs only when the SDK reports the reward. */
    fun showRewarded(activity: Activity, placement: AdPlacement, onReward: () -> Unit, onFinished: (shown: Boolean) -> Unit)

    /** Reserves its full height from the first frame and keeps 16 dp to its neighbours. */
    @Composable
    fun Banner(placement: AdPlacement, modifier: Modifier)

    @Composable
    fun Native(placement: AdPlacement, modifier: Modifier)
}

/** For tests and previews. */
class NoAds(rewardedReady: Boolean = false) : AdsManager {
    override val adsAllowed = MutableStateFlow(false)
    override val privacyOptionsRequired = MutableStateFlow(false)
    override val rewardedReady = MutableStateFlow(rewardedReady)
    override val lastFullScreenAt: Long? = null
    override fun onLaunch(activity: Activity) = Unit
    override fun showPrivacyOptions(activity: Activity) = Unit
    override fun recordAction(core: Boolean) = Unit
    override fun setMicrophoneActive(active: Boolean) = Unit
    override fun setTaskRunning(running: Boolean) = Unit
    override fun setListeningScreen(listening: Boolean) = Unit
    override fun showInterstitial(activity: Activity, placement: AdPlacement, onFinished: () -> Unit) = onFinished()
    override fun showRewarded(activity: Activity, placement: AdPlacement, onReward: () -> Unit, onFinished: (Boolean) -> Unit) = onFinished(false)

    @Composable
    override fun Banner(placement: AdPlacement, modifier: Modifier) = Unit

    @Composable
    override fun Native(placement: AdPlacement, modifier: Modifier) = Unit
}

val LocalAds = staticCompositionLocalOf<AdsManager> { NoAds() }
