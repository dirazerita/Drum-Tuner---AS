package com.jodmdia.drumtuner.engine

import com.jodmdia.drumtuner.engine.dsp.SAMPLE_RATE
import com.jodmdia.drumtuner.engine.metronome.ClickTrack
import com.jodmdia.drumtuner.engine.metronome.MetronomeSettings
import com.jodmdia.drumtuner.engine.metronome.TapTempo
import com.jodmdia.drumtuner.engine.metronome.Tick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.abs
import kotlin.random.Random

/** Measures where the clicks really are in the rendered audio, not where they were planned. */
class ClickTrackTest {
    private fun clickStarts(audio: FloatArray): List<Int> {
        val starts = ArrayList<Int>()
        var quiet = SAMPLE_RATE
        for (i in audio.indices) {
            if (abs(audio[i]) > 0.05f) {
                if (quiet > SAMPLE_RATE / 100) starts += i
                quiet = 0
            } else quiet++
        }
        return starts
    }

    private fun worstJitterMs(starts: List<Int>, bpm: Int, subdivision: Int = 1): Double {
        val interval = SAMPLE_RATE * 60.0 / bpm / subdivision
        return starts.mapIndexed { n, at -> abs(at - starts[0] - n * interval) / SAMPLE_RATE * 1000 }.max()
    }

    /** A real thread pulls blocks of uneven size with random pauses, as a busy device would. */
    @Test
    fun `jitter stays under 2 ms on a disturbed audio thread`() {
        var worst = 0.0
        val results = ConcurrentLinkedQueue<Pair<Int, Double>>()
        val threads = (60..240 step 15).map { bpm ->
            Thread {
                val random = Random(bpm)
                val track = ClickTrack()
                val audio = FloatArray(SAMPLE_RATE * 30)
                var at = 0
                while (at < audio.size) {
                    val frames = minOf(random.nextInt(64, 1_500), audio.size - at)
                    val block = FloatArray(frames)
                    track.render(block, frames, MetronomeSettings(bpm = bpm))
                    block.copyInto(audio, at)
                    at += frames
                    if (random.nextInt(40) == 0) Thread.sleep(random.nextLong(1, 6))
                }
                val starts = clickStarts(audio)
                assertEquals(bpm / 2.0, starts.size.toDouble(), 1.0)
                results += bpm to worstJitterMs(starts, bpm)
            }.apply { priority = Thread.MAX_PRIORITY; start() }
        }
        threads.forEach(Thread::join)
        assertEquals(threads.size, results.size)
        worst = results.maxOf { it.second }
        println("METRO jitter in rendered audio, 60 to 240 BPM, 30 s each: worst %.3f ms".format(worst))
        assertTrue("worst jitter $worst ms", worst < 2.0)
    }

    @Test
    fun `no drift over ten minutes`() {
        val track = ClickTrack()
        val block = FloatArray(960)
        var last: Tick? = null
        var count = 0
        repeat(SAMPLE_RATE * 600 / 960) { track.render(block, 960, MetronomeSettings(bpm = 137)) { last = it; count++ } }
        assertEquals((count - 1) * SAMPLE_RATE * 60.0 / 137, last!!.frame.toDouble(), 1.0)
    }

    @Test
    fun `bars, accents and subdivisions are in order`() {
        val track = ClickTrack()
        val ticks = ArrayList<Tick>()
        val block = FloatArray(SAMPLE_RATE * 5)
        track.render(block, block.size, MetronomeSettings(bpm = 120, beatsPerBar = 3, subdivision = 2), ticks::add)
        assertEquals(listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1, 2 to 0, 2 to 1, 0 to 0), ticks.take(7).map { it.beat to it.subdivision })
        assertTrue(worstJitterMs(clickStarts(block), 120, 2) < 0.1)
        assertTrue(block.all { abs(it) <= 1f })
    }

    @Test
    fun `a tempo change keeps the last click in place`() {
        val track = ClickTrack()
        val ticks = ArrayList<Tick>()
        val block = FloatArray(480)
        repeat(210) { track.render(block, 480, MetronomeSettings(bpm = 60), ticks::add) }
        repeat(200) { track.render(block, 480, MetronomeSettings(bpm = 120), ticks::add) }
        val gaps = ticks.zipWithNext { a, b -> b.frame - a.frame }
        assertEquals(listOf(48_000L, 48_000L, 24_000L, 24_000L), gaps.take(4))
    }

    @Test
    fun `tap tempo averages and forgets`() {
        val tap = TapTempo()
        assertEquals(null, tap.tap(0))
        assertEquals(120, tap.tap(500))
        assertEquals(120, tap.tap(1_000))
        assertEquals(null, tap.tap(9_000))
        assertEquals(60, tap.tap(10_000))
    }
}
