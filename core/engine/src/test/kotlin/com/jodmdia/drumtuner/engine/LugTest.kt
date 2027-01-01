package com.jodmdia.drumtuner.engine

import com.jodmdia.drumtuner.engine.hit.AnalysisConfig
import com.jodmdia.drumtuner.engine.hit.HitAnalyzer
import com.jodmdia.drumtuner.engine.hit.HitDetector
import com.jodmdia.drumtuner.engine.hit.HitEvent
import com.jodmdia.drumtuner.engine.hit.HitReading
import com.jodmdia.drumtuner.engine.hit.HitResult
import com.jodmdia.drumtuner.engine.hit.ModeTracker
import com.jodmdia.drumtuner.engine.hit.ReadingStabilizer
import com.jodmdia.drumtuner.engine.kit.LUG_COUNTS
import com.jodmdia.drumtuner.engine.kit.SearchRange
import com.jodmdia.drumtuner.engine.kit.Strike
import com.jodmdia.drumtuner.engine.lug.LugAdvice
import com.jodmdia.drumtuner.engine.lug.LugPhase
import com.jodmdia.drumtuner.engine.lug.LugSession
import com.jodmdia.drumtuner.engine.lug.starPattern
import com.jodmdia.drumtuner.engine.note.shiftCents
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class LugTest {
    @Test
    fun `star pattern visits every lug once and crosses the drum`() {
        for (count in LUG_COUNTS) {
            val order = starPattern(count)
            assertEquals((0 until count).toList(), order.sorted())
            if (count % 2 == 0) for (i in order.indices step 2) assertEquals(count / 2, abs(order[i] - order[i + 1]))
            else order.zipWithNext { a, b -> assertTrue(abs(a - b) in 2..count - 2) }
        }
        assertEquals(listOf(0, 4, 2, 6, 1, 5, 3, 7), starPattern(8))
        assertEquals(listOf(0, 2, 4, 1, 3), starPattern(5))
    }

    /** Two edge modes 5 to 9 percent apart take turns being louder. The round must stay on one. */
    @Test
    fun `two close modes - the same one is kept over a full round`() {
        val random = Random(21)
        val analyzer = HitAnalyzer()
        var hits = 0
        var wrong = 0
        var missed = 0
        var strongestWouldBeWrong = 0
        repeat(40) {
            val lugs = LUG_COUNTS[it % LUG_COUNTS.size]
            val base = random.nextDouble(130.0, 330.0)
            val gap = random.nextDouble(1.05, 1.09)
            val tracker = ModeTracker()
            val detector = HitDetector(AnalysisConfig(SearchRange(90.0, 600.0), Strike.EDGE), analyzer, tracker)
            var followsLower: Boolean? = null
            for (lug in starPattern(lugs)) {
                // Uneven tension moves the whole pattern, the stick position changes the balance.
                val shift = random.nextDouble(-45.0, 45.0)
                val lower = shiftCents(base, shift)
                val upper = lower * gap
                val balance = random.nextDouble(-10.0, 10.0)
                val lowAmp = if (balance < 0) Math.pow(10.0, balance / 20) else 1.0
                val highAmp = if (balance > 0) Math.pow(10.0, -balance / 20) else 1.0
                val modes = listOf(
                    Mode(lower, lowAmp, 0.38), Mode(upper, highAmp, 0.38),
                    Mode(lower / 1.65, 0.3, 0.25), Mode(lower * 1.36, 0.25, 0.3),
                )
                val audio = SyntheticDrum.render(modes, 22.0, random, NoiseColor.PINK)
                val reading = feed(detector, audio).filterIsInstance<HitEvent.Finished>()
                    .firstNotNullOfOrNull { event -> (event.result as? HitResult.Accepted)?.reading }
                hits++
                if (reading == null) { missed++; continue }
                val isLower = abs(reading.frequencyHz - lower) < abs(reading.frequencyHz - upper)
                if (followsLower == null) followsLower = isLower
                if ((lowAmp > highAmp) != followsLower) strongestWouldBeWrong++
                val expected = if (followsLower) lower else upper
                if (abs(reading.frequencyHz - expected) > 2.0) wrong++
            }
        }
        println("LUG close modes: hits=$hits wrong=$wrong missed=$missed; picking the loudest peak would fail $strongestWouldBeWrong times")
        assertEquals(0, wrong)
        assertTrue("missed $missed", missed <= hits * 0.03)
        assertTrue(strongestWouldBeWrong > hits / 4)
    }

    @Test
    fun `a far jump is flagged`() {
        val random = Random(2)
        val detector = HitDetector(AnalysisConfig(SearchRange(90.0, 600.0), Strike.EDGE), tracker = ModeTracker())
        fun hit(hz: Double) = feed(detector, SyntheticDrum.render(listOf(Mode(hz, 1.0, 0.4)), 30.0, random))
            .filterIsInstance<HitEvent.Finished>().map { it.result as HitResult.Accepted }.single().reading
        assertEquals(false, hit(210.0).modeJump)
        assertEquals(false, hit(216.0).modeJump)
        assertEquals(true, hit(300.0).modeJump)
        assertEquals(false, hit(212.0).modeJump)
    }

    private fun LugSession.hitAll(values: (Int) -> Double): LugSession {
        var s = this
        val round = s.round
        while (s.phase == LugPhase.MEASURE && s.round == round) s = s.onHit(values(s.currentLug!!), 0.9)
        return s
    }

    @Test
    fun `an even head is done after one round`() {
        val done = LugSession(6).hitAll { 200.0 + it * 0.3 }
        assertEquals(LugPhase.DONE, done.phase)
        assertTrue(done.spreadNow!! < 15)
        assertNull(done.currentLug)
    }

    @Test
    fun `uneven lugs are fixed one by one, then checked again`() {
        val pitch = mutableListOf(200.0, 188.0, 200.0, 201.0, 214.0, 200.0)
        var s = LugSession(6).hitAll { pitch[it] }
        assertEquals(LugPhase.ADJUST, s.phase)
        assertEquals(setOf(1, 4), s.queue.toSet())
        val before = s.spreadBefore!!
        val first = s.currentLug!!
        s = s.onHit(pitch[first], 0.9)
        assertEquals(first, s.currentLug)
        assertEquals(if (first == 1) LugAdvice.TIGHTEN else LugAdvice.LOOSEN, s.last!!.advice)
        pitch[first] = 200.0
        s = s.onHit(200.0, 0.9)
        assertEquals(LugAdvice.GOOD, s.last!!.advice)
        assertNotEquals(first, s.currentLug)
        pitch[s.currentLug!!] = 200.5
        s = s.onHit(200.5, 0.9)
        assertEquals(LugPhase.MEASURE, s.phase)
        assertEquals(2, s.round)
        s = s.hitAll { pitch[it] }
        assertEquals(LugPhase.DONE, s.phase)
        assertEquals(before, s.spreadBefore!!, 1e-9)
        assertTrue(s.spreadNow!! < 15 && before > 200)
    }

    @Test
    fun `a target gives advice from the first hit`() {
        val s = LugSession(8, targetHz = 250.0).onHit(235.0, 0.9)
        assertEquals(LugAdvice.TIGHTEN, s.last!!.advice)
        assertEquals(4, s.currentLug)
    }

    @Test
    fun `a doubtful hit needs a second one`() {
        var s = LugSession(6).onHit(200.0, 0.4)
        assertEquals(LugAdvice.HIT_AGAIN, s.last!!.advice)
        assertEquals(0, s.currentLug)
        s = s.onHit(201.0, 0.4)
        assertEquals(3, s.currentLug)
        assertEquals(200.5, s.readings[0]!!, 1e-9)
    }

    @Test
    fun `skipping and tapping keep every lug in the round`() {
        var s = LugSession(6).skip()
        assertEquals(3, s.currentLug)
        s = s.select(5)
        assertEquals(5, s.currentLug)
        s = s.hitAll { 180.0 }
        assertEquals(LugPhase.DONE, s.phase)
        assertEquals(6, s.measured)
        s = s.select(2)
        assertEquals(2, s.currentLug)
        assertEquals(LugPhase.ADJUST, s.phase)
    }

    @Test
    fun `a session survives being saved and restored`() {
        val s = LugSession(10, targetHz = 300.0).onHit(290.0, 0.9).onHit(305.0, 0.3)
        assertEquals(s, Json.decodeFromString<LugSession>(Json.encodeToString(LugSession.serializer(), s)))
    }

    @Test
    fun `the median ignores one odd hit but follows a retune`() {
        val stable = ReadingStabilizer()
        fun add(hz: Double) = stable.add(HitReading(hz, 0.8, 30.0))
        listOf(100.0, 100.4, 99.8).forEach(::add)
        assertEquals(100.0, add(160.0).frequencyHz, 0.5)
        assertEquals(100.0, add(100.1).frequencyHz, 0.5)
        add(112.0)
        assertEquals(112.1, add(112.2).frequencyHz, 0.2)
        assertEquals(5, stable.history.size)
    }
}
