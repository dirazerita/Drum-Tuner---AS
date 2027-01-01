package com.jodmdia.drumtuner.engine.hit

import com.jodmdia.drumtuner.engine.dsp.Biquad
import com.jodmdia.drumtuner.engine.dsp.Peak
import com.jodmdia.drumtuner.engine.dsp.SAMPLE_RATE
import com.jodmdia.drumtuner.engine.dsp.SpectrumAnalyzer
import com.jodmdia.drumtuner.engine.dsp.toDb
import com.jodmdia.drumtuner.engine.kit.Strike
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Turns one recorded hit into a pitch or a reason for rejection.
 *
 * A drumhead is not harmonic, so this looks for modes instead of a period: the lowest well-supported
 * mode for centre hits, the strongest or the tracked mode for hits at the edge.
 */
class HitAnalyzer(private val spectrum: SpectrumAnalyzer = SpectrumAnalyzer()) {

    /**
     * @param samples audio around the hit, full scale = 1.0
     * @param onset index of the first sample of the hit
     * @param tracker keeps the same mode between the lugs of one session
     */
    fun analyze(samples: FloatArray, onset: Int, config: AnalysisConfig, tracker: ModeTracker? = null): HitResult {
        val from = onset + config.skipMs.ms
        val fullLength = config.windowMs.ms
        require(from + fullLength <= samples.size) { "Not enough audio after the hit" }

        if (isClipped(samples, from, fullLength)) return rejected(RejectReason.CLIPPED)
        if (rmsDb(samples, from, min(fullLength, 200.ms)) < config.minimumLevelDb) return rejected(RejectReason.TOO_QUIET)
        if (hasSecondHit(samples, onset, from + fullLength)) return rejected(RejectReason.OVERLAPPING)

        // The same length from just before the hit shows what was already sounding.
        val quietFrom = onset - fullLength - 15.ms
        val before = if (quietFrom >= 0) spectrum.magnitudes(samples, quietFrom, fullLength) else null

        val full = spectrum.magnitudes(samples, from, fullLength)
        val earlyLength = min(EARLY_MS.ms, fullLength)
        val early = spectrum.magnitudes(samples, from, earlyLength)

        val wide = spectrum.peaks(full, config.range.lowHz * 0.6, config.range.highHz * 2.2, fullLength, before)
            .filter { isNew(it, before) }
        val inRange = wide.filter { it.frequencyHz in config.range.lowHz..config.range.highHz }
        val clear = inRange.filter { it.snrDb >= MIN_SNR_DB && it.prominenceDb >= MIN_PROMINENCE_DB }
        val strongest = clear.maxByOrNull { it.levelDb }
        if (strongest == null) {
            val outside = wide.firstOrNull()
            return rejected(
                when {
                    outside != null && outside.snrDb > STRONG_SNR_DB && inRange.none { it.levelDb > outside.levelDb - 20 } ->
                        RejectReason.OUT_OF_RANGE
                    diesEarly(samples, onset, from, fullLength) -> RejectReason.TOO_SHORT
                    else -> RejectReason.UNCLEAR
                },
            )
        }
        val loudestAnywhere = wide.maxOf { it.levelDb }
        if (strongest.levelDb < loudestAnywhere - 32) return rejected(RejectReason.OUT_OF_RANGE)

        val modes = clear.filter { it.levelDb >= strongest.levelDb - MODE_SPAN_DB }.sortedByDescending { it.levelDb }
        val choice = when {
            config.strike == Strike.CENTER -> fundamental(modes, early)
            tracker != null -> tracker.choose(modes)
            else -> Choice(strongest, 1.0)
        }
        val confidence = confidence(samples, from, fullLength, choice, strongest)
        if (confidence < MIN_CONFIDENCE) return rejected(RejectReason.UNCLEAR)
        val reading = HitReading(choice.peak.frequencyHz, confidence, choice.peak.snrDb, modes, choice.jump)
        tracker?.accept(reading)
        return HitResult.Accepted(reading)
    }

    /**
     * The (0,1) mode radiates well and fades first, so its level counts from whichever window shows
     * it better. Among the plausible modes the lowest wins, as long as the modes above it fit a drum.
     */
    private fun fundamental(modes: List<Peak>, early: DoubleArray): Choice {
        fun level(peak: Peak) = max(peak.levelDb, toDb(spectrum.levelNear(early, peak.frequencyHz, 4.0)) - 1.5)
        val top = modes.maxOf(::level)
        val byPitch = modes.sortedBy { it.frequencyHz }
        for (candidate in byPitch) {
            val down = top - level(candidate)
            val supported = modes.any { it.frequencyHz / candidate.frequencyHz in FIRST_OVERTONE }
            if (down <= ALONE_SPAN_DB || (supported && down <= SUPPORTED_SPAN_DB)) {
                // A much louder mode above is normal for a drum, a lone weak one below it is less certain.
                val certainty = 1.0 - 0.35 * (down / SUPPORTED_SPAN_DB).coerceIn(0.0, 1.0)
                return Choice(candidate, if (supported || down < 3) certainty else certainty * 0.9)
            }
        }
        return Choice(modes.first(), 0.7)
    }

    private fun confidence(samples: FloatArray, from: Int, length: Int, choice: Choice, strongest: Peak): Double {
        val peak = choice.peak
        val snr = ((peak.snrDb - 9) / 24).coerceIn(0.0, 1.0)
        val prominence = ((peak.prominenceDb - 4) / 18).coerceIn(0.0, 1.0)
        // A real mode keeps its frequency while it fades; a bump in the noise does not.
        val half = length / 2
        val first = nearestPeak(spectrum.magnitudes(samples, from, half), peak.frequencyHz, half)
        val second = nearestPeak(spectrum.magnitudes(samples, from + half, half), peak.frequencyHz, half)
        val drift = if (first == null || second == null) 1.0 else {
            (max(abs(first - peak.frequencyHz), abs(second - peak.frequencyHz)) / max(2.0, peak.frequencyHz * 0.02)).coerceIn(0.0, 1.0)
        }
        val steady = 1 - 0.6 * drift
        val relative = 1 - ((strongest.levelDb - peak.levelDb - 12) / 40).coerceIn(0.0, 0.4)
        return sqrt((0.15 + 0.85 * snr) * (0.3 + 0.7 * prominence)) * steady * choice.certainty * relative
    }

    private fun nearestPeak(magnitudes: DoubleArray, frequencyHz: Double, length: Int): Double? =
        spectrum.peaks(magnitudes, max(15.0, frequencyHz - 10), frequencyHz + 10, length)
            .minByOrNull { abs(it.frequencyHz - frequencyHz) }?.frequencyHz

    /** Steady tones such as mains hum, and modes still ringing from before, are not part of this hit. */
    private fun isNew(peak: Peak, before: DoubleArray?): Boolean {
        if (before == null) return true
        return peak.levelDb > toDb(spectrum.levelNear(before, peak.frequencyHz, 3.0)) + 5
    }

    private fun isClipped(samples: FloatArray, from: Int, length: Int): Boolean {
        var flat = 0
        for (i in from until from + length) if (abs(samples[i]) >= CLIP_LEVEL && ++flat >= 6) return true
        return false
    }

    /**
     * Looks for a new stick attack above 900 Hz. The full band would not do: two close modes beat, and
     * the swelling of a beat looks just like a second hit.
     */
    private fun hasSecondHit(samples: FloatArray, onset: Int, end: Int): Boolean {
        val filter = Biquad.highPass(900.0)
        val frame = 5.ms
        val start = max(0, onset - 20.ms)
        val count = (end - start) / frame
        val levels = DoubleArray(count) { index ->
            var sum = 0.0
            for (i in start + index * frame until start + (index + 1) * frame) {
                val y = filter.process(samples[i].toDouble())
                sum += y * y
            }
            toDb(sqrt(sum / frame))
        }
        val hitFrame = (onset - start) / frame
        val attack = (hitFrame until min(count, hitFrame + 4)).maxOf { levels[it] }
        for (i in hitFrame + 10 until count) {
            var recent = -200.0
            for (j in i - 6 until i) recent = max(recent, levels[j])
            if (levels[i] > recent + SECOND_HIT_DB && levels[i] > attack - 20) return true
        }
        return false
    }

    private fun diesEarly(samples: FloatArray, onset: Int, from: Int, length: Int): Boolean {
        val start = rmsDb(samples, onset, 15.ms)
        return start - rmsDb(samples, from + 60.ms, length - 60.ms) > 26
    }

    private fun rmsDb(samples: FloatArray, from: Int, length: Int): Double {
        var sum = 0.0
        for (i in from until from + length) sum += samples[i].toDouble() * samples[i]
        return toDb(sqrt(sum / length))
    }

    private fun rejected(reason: RejectReason) = HitResult.Rejected(reason)

    private val Int.ms: Int get() = this * SAMPLE_RATE / 1000

    internal data class Choice(val peak: Peak, val certainty: Double, val jump: Boolean = false)

    private companion object {
        const val EARLY_MS = 180
        const val CLIP_LEVEL = 0.985f
        const val MIN_SNR_DB = 11.0
        const val MIN_PROMINENCE_DB = 5.0
        const val STRONG_SNR_DB = 18.0
        const val MODE_SPAN_DB = 34.0
        const val ALONE_SPAN_DB = 10.0
        const val SUPPORTED_SPAN_DB = 24.0
        const val SECOND_HIT_DB = 10.0

        /** (1,1) over (0,1): 1.59 in the ideal membrane, higher once air and a second head load it. */
        val FIRST_OVERTONE = 1.35..2.45
    }
}
