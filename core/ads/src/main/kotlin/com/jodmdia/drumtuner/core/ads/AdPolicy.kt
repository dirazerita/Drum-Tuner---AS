package com.jodmdia.drumtuner.core.ads

import kotlinx.serialization.Serializable

enum class AdFormat(val id: String, val isFullScreen: Boolean) {
    BANNER("banner", false),
    NATIVE("native", false),
    INTERSTITIAL("interstitial", true),
    REWARDED("rewarded", true),
    APP_OPEN("app_open", true),
}

enum class AdPlacement(val id: String, val format: AdFormat) {
    TUNER("tuner", AdFormat.BANNER),
    LUGS("lugs", AdFormat.BANNER),
    LEARN_LIST("learn_list", AdFormat.NATIVE),
    ROUND_SAVED("round_saved", AdFormat.INTERSTITIAL),
    KIT_SLOTS("kit_slots", AdFormat.REWARDED),
    APP_RETURN("app_return", AdFormat.APP_OPEN),
}

/** What led to the request. Only a finished task may end in an interstitial. */
enum class AdMoment { TASK_FINISHED, APP_LAUNCH, APP_EXIT, BACK, USER_REQUEST, APP_RETURN }

enum class BlockReason(val id: String) {
    CONSENT("no_consent"),
    WRONG_MOMENT("wrong_moment"),
    TASK_RUNNING("task_running"),
    MICROPHONE("microphone_active"),
    CORE_TASK_NEVER_DONE("core_task_never_done"),
    TOO_SOON("too_soon"),
    TOO_FEW_ACTIONS("too_few_actions"),
    TWO_IN_A_ROW("two_in_a_row"),
    FIRST_LAUNCHES("first_launches"),
    SHORT_ABSENCE("short_absence"),
    LISTENING_SCREEN("listening_screen"),
    EXPIRED("expired"),
}

/** Everything the limits depend on that must outlive the process. */
@Serializable
data class AdHistory(
    val launches: Int = 0,
    val coreTaskDone: Boolean = false,
    val lastInterstitialAt: Long? = null,
    val actionsSinceInterstitial: Int = 0,
    /** Null until the first full-screen ad was shown. */
    val actionsSinceFullScreen: Int? = null,
)

/** The situation at the moment of the request. */
data class AdContext(
    val moment: AdMoment,
    val canRequestAds: Boolean = true,
    val microphoneActive: Boolean = false,
    val taskRunning: Boolean = false,
    val lastScreenWasListening: Boolean = false,
    val awayMillis: Long = 0,
    val adAgeMillis: Long = 0,
)

sealed interface AdDecision {
    data object Allow : AdDecision
    data class Block(val reason: BlockReason) : AdDecision
}

/** All hard limits for ads in one place. No Android types, no clock of its own. */
object AdPolicy {
    const val INTERSTITIAL_GAP_MILLIS = 5 * 60_000L
    const val ACTIONS_BETWEEN_INTERSTITIALS = 2
    const val APP_OPEN_AWAY_MILLIS = 30 * 60_000L
    const val LAUNCHES_WITHOUT_APP_OPEN = 3
    const val AD_LIFETIME_MILLIS = 4 * 60 * 60_000L

    fun decide(format: AdFormat, history: AdHistory, context: AdContext, now: Long): AdDecision {
        val reason = blockReason(format, history, context, now)
        return if (reason == null) AdDecision.Allow else AdDecision.Block(reason)
    }

    private fun blockReason(format: AdFormat, history: AdHistory, context: AdContext, now: Long): BlockReason? {
        if (!context.canRequestAds) return BlockReason.CONSENT
        if (!format.isFullScreen) return null
        if (context.microphoneActive) return BlockReason.MICROPHONE
        if (context.taskRunning) return BlockReason.TASK_RUNNING
        val expectedMoment = when (format) {
            AdFormat.INTERSTITIAL -> AdMoment.TASK_FINISHED
            AdFormat.REWARDED -> AdMoment.USER_REQUEST
            else -> AdMoment.APP_RETURN
        }
        if (context.moment != expectedMoment) return BlockReason.WRONG_MOMENT
        // The user asks for a rewarded ad, so it needs no earlier core task. Ads we choose to show do.
        if (format != AdFormat.REWARDED && !history.coreTaskDone) return BlockReason.CORE_TASK_NEVER_DONE
        if (history.actionsSinceFullScreen == 0) return BlockReason.TWO_IN_A_ROW
        if (context.adAgeMillis > AD_LIFETIME_MILLIS) return BlockReason.EXPIRED
        return when (format) {
            AdFormat.INTERSTITIAL -> {
                val last = history.lastInterstitialAt
                when {
                    last == null -> null
                    // A clock that was set back counts as too soon.
                    now - last < INTERSTITIAL_GAP_MILLIS -> BlockReason.TOO_SOON
                    history.actionsSinceInterstitial < ACTIONS_BETWEEN_INTERSTITIALS -> BlockReason.TOO_FEW_ACTIONS
                    else -> null
                }
            }
            AdFormat.APP_OPEN -> when {
                history.launches <= LAUNCHES_WITHOUT_APP_OPEN -> BlockReason.FIRST_LAUNCHES
                context.awayMillis < APP_OPEN_AWAY_MILLIS -> BlockReason.SHORT_ABSENCE
                context.lastScreenWasListening -> BlockReason.LISTENING_SCREEN
                else -> null
            }
            else -> null
        }
    }

    fun onLaunch(history: AdHistory) = history.copy(launches = history.launches + 1)

    /** A meaningful action: something the user finished on purpose, not a tap on a tab. */
    fun onAction(history: AdHistory) = history.copy(
        actionsSinceInterstitial = history.actionsSinceInterstitial + 1,
        actionsSinceFullScreen = history.actionsSinceFullScreen?.plus(1),
    )

    fun onCoreTask(history: AdHistory) = onAction(history).copy(coreTaskDone = true)

    fun onShown(format: AdFormat, history: AdHistory, now: Long): AdHistory = when {
        !format.isFullScreen -> history
        format == AdFormat.INTERSTITIAL -> history.copy(lastInterstitialAt = now, actionsSinceInterstitial = 0, actionsSinceFullScreen = 0)
        else -> history.copy(actionsSinceFullScreen = 0)
    }
}
