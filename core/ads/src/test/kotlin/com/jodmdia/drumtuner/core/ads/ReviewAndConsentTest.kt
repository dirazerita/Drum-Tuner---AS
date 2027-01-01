package com.jodmdia.drumtuner.core.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewAndConsentTest {
    private val day = 24 * 60 * 60_000L
    private val now = 2_000 * day

    private fun may(actions: Int = 3, last: Long = 0, ad: Long? = null, error: Long? = null) =
        ReviewPolicy.mayPrompt(actions, last, ad, error, now)

    @Test
    fun `review only from the third core action`() {
        assertFalse(may(actions = 2))
        assertTrue(may(actions = 3))
    }

    @Test
    fun `review at most once in 90 days`() {
        assertFalse(may(last = now - 89 * day))
        assertTrue(may(last = now - 90 * day))
    }

    @Test
    fun `no review right after an ad or an error`() {
        assertFalse(may(ad = now - 1_000))
        assertFalse(may(error = now - 1_000))
        assertTrue(may(ad = now - 3 * 60_000, error = now - 3 * 60_000))
    }

    @Test
    fun `statistics need consent where the GDPR applies`() {
        assertTrue(statisticsAllowed(0, null))
        assertTrue(statisticsAllowed(null, null))
        assertFalse(statisticsAllowed(1, null))
        assertFalse(statisticsAllowed(1, "00000000000"))
        assertFalse(statisticsAllowed(1, "1000000000"))
        assertTrue(statisticsAllowed(1, "1111111111"))
        assertTrue(statisticsAllowed(1, "1000001011"))
    }

    @Test
    fun `events carry only fixed words and counts`() {
        val events = listOf(
            AnalyticsEvent.FirstCoreAction, AnalyticsEvent.CoreActionDone("lug_round"), AnalyticsEvent.SessionCoreCount(2),
            AnalyticsEvent.AdImpression(AdPlacement.TUNER), AnalyticsEvent.AdBlockedByPolicy(AdPlacement.ROUND_SAVED, BlockReason.TOO_SOON),
            AnalyticsEvent.ReviewPromptShown,
        )
        assertEquals(
            setOf("first_core_action", "core_action_done", "session_core_count", "ad_impression", "ad_blocked_by_policy", "review_prompt_shown"),
            events.map { it.name }.toSet(),
        )
        assertTrue(events.flatMap { it.parameters.values }.all { it.matches(Regex("[a-z0-9_]{1,40}")) })
    }
}
