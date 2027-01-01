package com.jodmdia.drumtuner.core.ads

import org.junit.Assert.assertEquals
import org.junit.Test

/** One test per hard limit in section 8 of the master prompt. */
class AdPolicyTest {
    private val now = 1_800_000_000_000L
    private val minute = 60_000L
    private val settled = AdHistory(launches = 10, coreTaskDone = true)
    private val finished = AdContext(AdMoment.TASK_FINISHED)
    private val returned = AdContext(AdMoment.APP_RETURN, awayMillis = 31 * minute, adAgeMillis = 40 * minute)

    private fun interstitial(history: AdHistory = settled, context: AdContext = finished, at: Long = now) =
        AdPolicy.decide(AdFormat.INTERSTITIAL, history, context, at)

    private fun appOpen(history: AdHistory = settled, context: AdContext = returned) =
        AdPolicy.decide(AdFormat.APP_OPEN, history, context, now)

    private fun blocked(reason: BlockReason) = AdDecision.Block(reason)

    @Test
    fun `interstitial after a finished task is allowed`() = assertEquals(AdDecision.Allow, interstitial())

    @Test
    fun `no interstitial on launch, exit or back`() {
        for (moment in listOf(AdMoment.APP_LAUNCH, AdMoment.APP_EXIT, AdMoment.BACK)) {
            assertEquals(blocked(BlockReason.WRONG_MOMENT), interstitial(context = AdContext(moment)))
        }
    }

    @Test
    fun `no full-screen ad in the middle of a task`() {
        assertEquals(blocked(BlockReason.TASK_RUNNING), interstitial(context = finished.copy(taskRunning = true)))
        assertEquals(blocked(BlockReason.TASK_RUNNING), appOpen(context = returned.copy(taskRunning = true)))
    }

    @Test
    fun `no full-screen ad while the microphone is active`() {
        for (format in AdFormat.entries.filter { it.isFullScreen }) {
            val decision = AdPolicy.decide(format, settled, finished.copy(microphoneActive = true), now)
            assertEquals(blocked(BlockReason.MICROPHONE), decision)
        }
    }

    @Test
    fun `at most one interstitial in five minutes`() {
        val shown = AdPolicy.onAction(AdPolicy.onAction(AdPolicy.onShown(AdFormat.INTERSTITIAL, settled, now)))
        assertEquals(blocked(BlockReason.TOO_SOON), interstitial(shown, at = now + 5 * minute - 1))
        assertEquals(AdDecision.Allow, interstitial(shown, at = now + 5 * minute))
    }

    @Test
    fun `a clock set back does not open the gate`() {
        val shown = AdPolicy.onAction(AdPolicy.onAction(AdPolicy.onShown(AdFormat.INTERSTITIAL, settled, now)))
        assertEquals(blocked(BlockReason.TOO_SOON), interstitial(shown, at = now - 90 * minute))
    }

    @Test
    fun `at least two actions between interstitials`() {
        val shown = AdPolicy.onAction(AdPolicy.onShown(AdFormat.INTERSTITIAL, settled, now))
        assertEquals(blocked(BlockReason.TOO_FEW_ACTIONS), interstitial(shown, at = now + 60 * minute))
        assertEquals(AdDecision.Allow, interstitial(AdPolicy.onAction(shown), at = now + 60 * minute))
    }

    @Test
    fun `never two full-screen ads in a row, in any order of formats`() {
        val later = now + 600 * minute
        val moments = mapOf(
            AdFormat.INTERSTITIAL to finished,
            AdFormat.REWARDED to AdContext(AdMoment.USER_REQUEST),
            AdFormat.APP_OPEN to returned,
        )
        for (first in moments.keys) for ((second, context) in moments) {
            val shown = AdPolicy.onShown(first, settled, now)
            assertEquals("$first then $second", blocked(BlockReason.TWO_IN_A_ROW), AdPolicy.decide(second, shown, context, later))
        }
        val afterAction = AdPolicy.onAction(AdPolicy.onShown(AdFormat.APP_OPEN, settled, now))
        assertEquals(AdDecision.Allow, AdPolicy.decide(AdFormat.REWARDED, afterAction, moments.getValue(AdFormat.REWARDED), later))
    }

    @Test
    fun `nothing full-screen before the core task was done once`() {
        val fresh = settled.copy(coreTaskDone = false)
        assertEquals(blocked(BlockReason.CORE_TASK_NEVER_DONE), interstitial(fresh))
        assertEquals(blocked(BlockReason.CORE_TASK_NEVER_DONE), appOpen(fresh))
        assertEquals(AdDecision.Allow, interstitial(AdPolicy.onCoreTask(fresh)))
    }

    @Test
    fun `app open only after thirty minutes away`() {
        assertEquals(blocked(BlockReason.SHORT_ABSENCE), appOpen(context = returned.copy(awayMillis = 30 * minute - 1)))
        assertEquals(AdDecision.Allow, appOpen(context = returned.copy(awayMillis = 30 * minute)))
    }

    @Test
    fun `no app open on the first three launches`() {
        var history = AdHistory(coreTaskDone = true)
        repeat(3) {
            history = AdPolicy.onLaunch(history)
            assertEquals(blocked(BlockReason.FIRST_LAUNCHES), appOpen(history))
        }
        assertEquals(AdDecision.Allow, appOpen(AdPolicy.onLaunch(history)))
    }

    @Test
    fun `no app open when Tuner or Lugs was the last screen`() =
        assertEquals(blocked(BlockReason.LISTENING_SCREEN), appOpen(context = returned.copy(lastScreenWasListening = true)))

    @Test
    fun `no ad older than four hours`() {
        assertEquals(AdDecision.Allow, appOpen(context = returned.copy(adAgeMillis = 240 * minute)))
        assertEquals(blocked(BlockReason.EXPIRED), appOpen(context = returned.copy(adAgeMillis = 240 * minute + 1)))
    }

    @Test
    fun `nothing at all without consent`() {
        for (format in AdFormat.entries) {
            assertEquals(blocked(BlockReason.CONSENT), AdPolicy.decide(format, settled, finished.copy(canRequestAds = false), now))
        }
    }

    @Test
    fun `a rewarded ad only on request`() {
        assertEquals(blocked(BlockReason.WRONG_MOMENT), AdPolicy.decide(AdFormat.REWARDED, settled, finished, now))
        assertEquals(AdDecision.Allow, AdPolicy.decide(AdFormat.REWARDED, settled.copy(coreTaskDone = false), AdContext(AdMoment.USER_REQUEST), now))
    }

    @Test
    fun `every placement uses the format from the plan`() {
        assertEquals(
            mapOf(
                "tuner" to "banner", "lugs" to "banner", "learn_list" to "native",
                "round_saved" to "interstitial", "kit_slots" to "rewarded", "app_return" to "app_open",
            ),
            AdPlacement.entries.associate { it.id to it.format.id },
        )
    }
}
