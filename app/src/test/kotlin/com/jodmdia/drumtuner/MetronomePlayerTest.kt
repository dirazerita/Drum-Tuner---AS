package com.jodmdia.drumtuner

import com.jodmdia.drumtuner.audio.AudioSink
import com.jodmdia.drumtuner.audio.MetronomePlayer
import com.jodmdia.drumtuner.engine.metronome.MetronomeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.random.Random

/** Runs the app's real audio thread into a sink that records every frame it receives. */
class MetronomePlayerTest {
    private class RecordingSink(seconds: Int) : AudioSink {
        val audio = FloatArray(48_000 * seconds)
        val full = CountDownLatch(1)
        private val random = Random(4)
        private var at = 0
        var released = false
        override fun start() = Unit
        override fun write(block: FloatArray, frames: Int) {
            if (at + frames <= audio.size) block.copyInto(audio, at, 0, frames) else full.countDown()
            at += frames
            // The scheduler of a busy phone, in fast motion.
            if (random.nextInt(60) == 0) Thread.sleep(random.nextLong(1, 8))
        }

        override val framesPlayed: Long get() = at.toLong()
        override fun release() {
            released = true
        }
    }

    @Test
    fun `clicks from the audio thread stay within 2 ms at 60 to 240 BPM`() {
        var worst = 0.0
        for (bpm in listOf(60, 90, 120, 173, 200, 240)) {
            val sink = RecordingSink(20)
            val player = MetronomePlayer { sink }
            player.update(MetronomeSettings(bpm = bpm))
            player.start()
            assertTrue(sink.full.await(30, TimeUnit.SECONDS))
            player.stop()
            assertTrue(sink.released)
            val starts = ArrayList<Int>()
            var quiet = 48_000
            sink.audio.forEachIndexed { i, sample ->
                if (abs(sample) > 0.05f) {
                    if (quiet > 480) starts += i
                    quiet = 0
                } else {
                    quiet++
                }
            }
            assertEquals(20 * bpm / 60.0, starts.size.toDouble(), 1.0)
            starts.forEachIndexed { n, at -> worst = maxOf(worst, abs(at - starts[0] - n * 48_000 * 60.0 / bpm) / 48) }
        }
        println("METRO audio thread, 60 to 240 BPM: worst jitter %.3f ms".format(worst))
        assertTrue("worst $worst ms", worst < 2.0)
    }

    @Test
    fun `start and stop can follow each other quickly`() {
        val sinks = ArrayList<RecordingSink>()
        val player = MetronomePlayer { RecordingSink(1).also { synchronized(sinks) { sinks += it } } }
        repeat(20) {
            player.start()
            player.stop()
            assertEquals(null, player.tick.value)
        }
        assertTrue(sinks.all { it.released })
    }
}
