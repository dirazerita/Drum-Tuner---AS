package com.jodmdia.drumtuner.engine

import com.jodmdia.drumtuner.engine.dsp.SAMPLE_RATE
import com.jodmdia.drumtuner.engine.hit.AnalysisConfig
import com.jodmdia.drumtuner.engine.hit.HitDetector
import com.jodmdia.drumtuner.engine.hit.HitEvent
import com.jodmdia.drumtuner.engine.hit.HitResult
import com.jodmdia.drumtuner.engine.hit.RejectReason
import com.jodmdia.drumtuner.engine.kit.SearchRange
import com.jodmdia.drumtuner.engine.kit.Strike
import com.jodmdia.drumtuner.engine.note.centsBetween
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class RejectionTest {
    private val random = Random(5)
    private val config = AnalysisConfig(SearchRange(60.0, 330.0), Strike.CENTER)

    private fun results(audio: FloatArray, config: AnalysisConfig = this.config) =
        feed(HitDetector(config), audio).filterIsInstance<HitEvent.Finished>().map { it.result }

    private fun tom(hz: Double = 130.0, peak: Double = 0.5, snr: Double = 30.0) =
        SyntheticDrum.render(SyntheticDrum.modes(hz, Strike.CENTER, random), snr, random, peak = peak)

    @Test
    fun `an overloaded microphone is reported as clipping`() {
        val audio = tom(peak = 6.0)
        for (i in audio.indices) audio[i] = audio[i].coerceIn(-1f, 1f)
        assertEquals(listOf(HitResult.Rejected(RejectReason.CLIPPED)), results(audio))
    }

    @Test
    fun `a clipped stick attack alone does not spoil the hit`() {
        val audio = tom()
        for (i in 0 until 400) audio[(0.7 * SAMPLE_RATE).toInt() + i] = if (i % 40 < 20) 1f else -1f
        assertTrue(results(audio).single() is HitResult.Accepted)
    }

    @Test
    fun `a second hit inside the window is reported as overlapping`() {
        val first = tom()
        val second = tom()
        val shift = (0.25 * SAMPLE_RATE).toInt()
        val audio = FloatArray(first.size + SAMPLE_RATE) { i ->
            (first.getOrElse(i) { 0f }) + (second.getOrElse(i - shift) { 0f })
        }
        assertEquals(HitResult.Rejected(RejectReason.OVERLAPPING), results(audio).first())
    }

    @Test
    fun `a dead thud is reported as too short`() {
        val lead = SAMPLE_RATE
        val audio = FloatArray(2 * SAMPLE_RATE) { i ->
            val t = (i - lead).toDouble() / SAMPLE_RATE
            val noise = (random.nextDouble() - 0.5) * 0.002
            (noise + if (t >= 0) 0.6 * exp(-t / 0.008) * sin(2 * PI * 140 * t) else 0.0).toFloat()
        }
        assertEquals(listOf(HitResult.Rejected(RejectReason.TOO_SHORT)), results(audio))
    }

    @Test
    fun `a drum outside the range is reported as such`() {
        val audio = tom(hz = 420.0)
        assertEquals(listOf(HitResult.Rejected(RejectReason.OUT_OF_RANGE)), results(audio, config.copy(range = SearchRange(60.0, 200.0))))
    }

    @Test
    fun `a hand clap gives no pitch`() {
        val lead = SAMPLE_RATE
        repeat(10) {
            val audio = FloatArray(2 * SAMPLE_RATE) { i ->
                val t = (i - lead).toDouble() / SAMPLE_RATE
                ((random.nextDouble() - 0.5) * (0.004 + if (t >= 0) 1.2 * exp(-t / 0.03) else 0.0)).toFloat()
            }
            assertTrue(results(audio).none { it is HitResult.Accepted })
        }
    }

    @Test
    fun `mains hum does not replace the drum`() {
        for (hum in listOf(50.0, 60.0, 100.0, 120.0)) {
            val audio = tom(hz = 138.0)
            for (i in audio.indices) audio[i] += (0.05 * sin(2 * PI * hum * i / SAMPLE_RATE)).toFloat()
            val reading = results(audio, config.copy(range = SearchRange(45.0, 330.0))).single() as HitResult.Accepted
            assertEquals("hum $hum", 138.0, reading.reading.frequencyHz, 1.0)
        }
    }

    @Test
    fun `consecutive hits are all read, even while the drum still rings`() {
        val one = tom(hz = 118.0)
        val gap = (0.8 * SAMPLE_RATE).toInt()
        val audio = FloatArray(gap * 6 + one.size)
        repeat(6) { n -> for (i in one.indices) audio[n * gap + i] += if (n == 0 || i >= 0.7 * SAMPLE_RATE) one[i] else 0f }
        val read = results(audio).filterIsInstance<HitResult.Accepted>()
        assertEquals(6, read.size)
        assertTrue(read.all { abs(it.reading.frequencyHz - 118.0) < 1.0 })
    }

    /**
     * Closer to a real shell than the acceptance set: the pitch starts a little high and settles, and
     * each asymmetric mode is split in two. The truth is the settled pitch.
     */
    @Test
    fun `gliding and split modes are still read closely`() {
        val errors = ArrayList<Double>()
        var read = 0
        val count = 200
        repeat(count) { n ->
            val f = 60.0 + 340.0 * n / count
            val split = random.nextDouble(1.005, 1.03)
            val glide = random.nextDouble(0.005, 0.025)
            val lead = (0.7 * SAMPLE_RATE).toInt()
            val partials = listOf(
                Triple(f, 1.0, 0.3), Triple(f * 1.68, 0.3, 0.4), Triple(f * 1.68 * split, 0.25, 0.4),
                Triple(f * 2.25, 0.12, 0.3), Triple(f * 2.25 * split, 0.1, 0.3), Triple(f * 2.4, 0.3, 0.2),
            )
            val phase = DoubleArray(partials.size) { random.nextDouble(0.0, 6.28) }
            val noise = SyntheticDrum.noise(lead + SAMPLE_RATE, random, NoiseColor.PINK)
            val audio = FloatArray(lead + SAMPLE_RATE) { i ->
                var s = noise[i] * 0.012
                if (i >= lead) {
                    val t = (i - lead).toDouble() / SAMPLE_RATE
                    val stretch = 1 + glide * exp(-t / 0.09)
                    partials.forEachIndexed { k, (hz, amp, tau) ->
                        phase[k] += 2 * PI * hz * stretch / SAMPLE_RATE
                        s += 0.25 * amp * exp(-t / tau) * sin(phase[k])
                    }
                }
                s.toFloat()
            }
            val range = if (f < 150) SearchRange(40.0, 300.0) else SearchRange(90.0, 600.0)
            val result = results(audio, config.copy(range = range)).filterIsInstance<HitResult.Accepted>().firstOrNull()
            if (result != null) {
                read++
                errors += abs(centsBetween(f, result.reading.frequencyHz))
            }
        }
        errors.sort()
        println("SYNTH glide+split hits=$count read=$read medianError=%.1f cents p95=%.1f cents".format(errors[errors.size / 2], errors[(errors.size * 0.95).toInt()]))
        assertTrue(read > count * 0.9)
        assertTrue(errors[errors.size / 2] < 12)
    }
}
