package com.jodmdia.drumtuner.engine

import com.jodmdia.drumtuner.engine.hit.AnalysisConfig
import com.jodmdia.drumtuner.engine.hit.HitAnalyzer
import com.jodmdia.drumtuner.engine.hit.HitDetector
import com.jodmdia.drumtuner.engine.hit.HitEvent
import com.jodmdia.drumtuner.engine.hit.HitResult
import com.jodmdia.drumtuner.engine.kit.SearchRange
import com.jodmdia.drumtuner.engine.kit.Strike
import com.jodmdia.drumtuner.engine.note.median
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/** Acceptance: 500 generated hits from 50 to 450 Hz, run through the live detector in small chunks. */
class SyntheticHitTest {
    private class Outcome(val truth: Double, val reading: Double?)

    private fun rangeFor(fundamental: Double) = when {
        fundamental < 110 -> SearchRange(40.0, 220.0)
        fundamental < 200 -> SearchRange(70.0, 330.0)
        else -> SearchRange(100.0, 560.0)
    }

    private fun run(snrDb: Double, count: Int = 500, color: NoiseColor, seed: Int = 7): List<Outcome> {
        val random = Random(seed)
        val analyzer = HitAnalyzer()
        return List(count) { index ->
            val fundamental = 50.0 + 400.0 * index / (count - 1)
            val audio = SyntheticDrum.render(SyntheticDrum.modes(fundamental, Strike.CENTER, random), snrDb, random, color)
            val detector = HitDetector(AnalysisConfig(rangeFor(fundamental), Strike.CENTER), analyzer)
            val accepted = feed(detector, audio).filterIsInstance<HitEvent.Finished>()
                .mapNotNull { (it.result as? HitResult.Accepted)?.reading?.frequencyHz }
            Outcome(fundamental, accepted.firstOrNull())
        }
    }

    private fun isFalse(outcome: Outcome): Boolean {
        val reading = outcome.reading ?: return false
        return abs(reading - outcome.truth) > max(1.5, outcome.truth * 0.01)
    }

    private fun report(name: String, outcomes: List<Outcome>): Triple<Double, Double, Double> {
        val read = outcomes.filter { it.reading != null }
        val error = median(read.map { abs(it.reading!! - it.truth) })
        val falseShare = outcomes.count(::isFalse).toDouble() / outcomes.size
        val readShare = read.size.toDouble() / outcomes.size
        println("SYNTH %-14s hits=%d read=%.1f%% medianError=%.3f Hz false=%.2f%%".format(name, outcomes.size, readShare * 100, error, falseShare * 100))
        outcomes.filter(::isFalse).take(6).forEach { println("   false: truth=%.1f read=%.1f".format(it.truth, it.reading)) }
        return Triple(error, falseShare, readShare)
    }

    @Test
    fun `20 dB - median error under half a hertz`() {
        for (color in NoiseColor.entries) {
            val (error, falseShare, readShare) = report("20 dB $color", run(20.0, color = color))
            assertTrue("median error $error", error < 0.5)
            assertTrue("false $falseShare", falseShare < 0.03)
            assertTrue("read $readShare", readShare > 0.95)
        }
    }

    @Test
    fun `10 dB - still reads most hits`() {
        for (color in NoiseColor.entries) {
            val (error, falseShare, readShare) = report("10 dB $color", run(10.0, color = color))
            assertTrue("median error $error", error < 1.0)
            assertTrue("false $falseShare", falseShare < 0.03)
            assertTrue("read $readShare", readShare > 0.6)
        }
    }

    @Test
    fun `5 dB - false readings under 3 percent`() {
        for (color in NoiseColor.entries) {
            val (_, falseShare, _) = report("5 dB $color", run(5.0, color = color))
            assertTrue("false $falseShare", falseShare < 0.03)
        }
    }

    @Test
    fun `noise alone gives no reading`() {
        val random = Random(3)
        for (color in NoiseColor.entries) {
            val detector = HitDetector(AnalysisConfig(SearchRange(50.0, 450.0), Strike.CENTER))
            val noise = SyntheticDrum.noise(60 * 48_000, random, color)
            val audio = FloatArray(noise.size) { (noise[it] * 0.05).toFloat() }
            val events = feed(detector, audio)
            println("NOISE $color 60 s: ${events.size} events")
            assertTrue(events.none { it is HitEvent.Finished && it.result is HitResult.Accepted })
        }
    }

    @Test
    fun `reading arrives within 700 ms of the hit`() {
        val random = Random(11)
        val analyzer = HitAnalyzer()
        val delays = ArrayList<Double>()
        repeat(40) {
            for (strike in Strike.entries) {
                val audio = SyntheticDrum.render(SyntheticDrum.modes(120.0, strike, random), 25.0, random, leadSeconds = 0.7, tailSeconds = 0.9)
                val detector = HitDetector(AnalysisConfig(SearchRange(50.0, 400.0), strike), analyzer)
                val chunk = 480
                var at = 0
                while (at + chunk <= audio.size) {
                    val started = System.nanoTime()
                    val events = detector.process(audio.copyOfRange(at, at + chunk))
                    val computeMs = (System.nanoTime() - started) / 1e6
                    at += chunk
                    if (events.any { it is HitEvent.Finished }) delays += at / 48.0 - 700 + computeMs
                }
            }
        }
        println("LATENCY hits=${delays.size} median=%.0f ms max=%.0f ms (audio needed + processing on this machine)".format(median(delays), delays.max()))
        assertTrue(delays.size == 80 && median(delays) < 700 && delays.sorted()[75] < 700)
    }
}

internal fun feed(detector: HitDetector, audio: FloatArray, chunk: Int = 480): List<HitEvent> {
    val events = ArrayList<HitEvent>()
    var at = 0
    while (at < audio.size) {
        val length = minOf(chunk, audio.size - at)
        events += detector.process(audio.copyOfRange(at, at + length), length)
        at += length
    }
    return events
}
