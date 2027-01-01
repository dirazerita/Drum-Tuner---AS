package com.jodmdia.drumtuner.di

import android.content.Context
import android.content.SharedPreferences
import com.jodmdia.drumtuner.BuildConfig
import com.jodmdia.drumtuner.audio.AndroidMicSource
import com.jodmdia.drumtuner.audio.AndroidVoicePrompter
import com.jodmdia.drumtuner.audio.AudioSinkFactory
import com.jodmdia.drumtuner.audio.DrumListener
import com.jodmdia.drumtuner.audio.MicSource
import com.jodmdia.drumtuner.audio.TrackSink
import com.jodmdia.drumtuner.audio.VoicePrompter
import com.jodmdia.drumtuner.common.CoreActions
import com.jodmdia.drumtuner.core.ads.AdIds
import com.jodmdia.drumtuner.core.ads.AdsManager
import com.jodmdia.drumtuner.core.ads.Analytics
import com.jodmdia.drumtuner.core.ads.GoogleAdsManager
import com.jodmdia.drumtuner.core.ads.PlayReviewPrompter
import com.jodmdia.drumtuner.core.ads.createAnalytics
import com.jodmdia.drumtuner.core.ads.statisticsAllowed
import com.jodmdia.drumtuner.core.data.SettingsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun scope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Provides
    @Singleton
    fun microphone(@ApplicationContext context: Context): MicSource = AndroidMicSource(context)

    @Provides
    @Singleton
    fun voice(@ApplicationContext context: Context): VoicePrompter = AndroidVoicePrompter(context)

    @Provides
    fun listener(mic: MicSource, voice: VoicePrompter) = DrumListener(mic, voice)

    @Provides
    fun sinks(): AudioSinkFactory = AudioSinkFactory(::TrackSink)

    @Provides
    @Singleton
    fun analytics(@ApplicationContext context: Context): Analytics = createAnalytics(context)

    @Provides
    @Singleton
    fun ads(
        @ApplicationContext context: Context,
        analytics: Analytics,
        settings: SettingsRepository,
        scope: CoroutineScope,
    ): AdsManager {
        // Statistics run only when both the consent form and the switch in Settings allow them.
        val consent = MutableStateFlow(false)
        scope.launch {
            combine(consent, settings.settings.map { it.usageStatistics }) { given, wanted -> given && wanted }
                .distinctUntilChanged()
                .collect(analytics::setEnabled)
        }
        val ids = AdIds(
            app = BuildConfig.ADMOB_APP_ID,
            banner = BuildConfig.AD_BANNER,
            interstitial = BuildConfig.AD_INTERSTITIAL,
            rewarded = BuildConfig.AD_REWARDED,
            native = BuildConfig.AD_NATIVE,
            appOpen = BuildConfig.AD_APP_OPEN,
        )
        return GoogleAdsManager(context, ids, analytics) { canRequestAds ->
            val stored = consentPreferences(context)
            consent.value = canRequestAds && statisticsAllowed(
                stored.getInt("IABTCF_gdprApplies", 0),
                stored.getString("IABTCF_PurposeConsents", null),
            )
        }
    }

    @Provides
    @Singleton
    fun coreActions(
        @ApplicationContext context: Context,
        settings: SettingsRepository,
        ads: AdsManager,
        analytics: Analytics,
        scope: CoroutineScope,
    ) = CoreActions(settings, ads, analytics, PlayReviewPrompter(context), scope)

    /** The default preferences file, which is where the consent standard (IAB TCF) stores its result. */
    private fun consentPreferences(context: Context): SharedPreferences =
        context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
}
