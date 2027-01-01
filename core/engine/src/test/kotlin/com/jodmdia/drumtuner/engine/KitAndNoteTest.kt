package com.jodmdia.drumtuner.engine

import com.jodmdia.drumtuner.engine.kit.DriftState
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.Feel
import com.jodmdia.drumtuner.engine.kit.HeadRelation
import com.jodmdia.drumtuner.engine.kit.KitApproach
import com.jodmdia.drumtuner.engine.kit.KitPlanner
import com.jodmdia.drumtuner.engine.kit.PlannedDrum
import com.jodmdia.drumtuner.engine.kit.Strike
import com.jodmdia.drumtuner.engine.kit.TomInterval
import com.jodmdia.drumtuner.engine.kit.defaultRange
import com.jodmdia.drumtuner.engine.kit.diameterChoices
import com.jodmdia.drumtuner.engine.kit.drift
import com.jodmdia.drumtuner.engine.note.Note
import com.jodmdia.drumtuner.engine.note.NoteNaming
import com.jodmdia.drumtuner.engine.note.name
import com.jodmdia.drumtuner.engine.note.nearestNote
import com.jodmdia.drumtuner.engine.tone.renderTargetTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class KitAndNoteTest {
    @Test
    fun `notes follow equal temperament and the A4 setting`() {
        assertEquals(440.0, Note(69).frequency(), 1e-9)
        assertEquals(146.832, Note(50).frequency(), 1e-3)
        assertEquals("D", Note(50).name())
        assertEquals(3, Note(50).octave)
        val sharp = nearestNote(150.0)
        assertEquals(50, sharp.note.midi)
        assertEquals(36.9, sharp.cents, 0.1)
        assertEquals(0.0, nearestNote(432.0, 432.0).cents, 1e-9)
        assertEquals("H", Note(59).name(NoteNaming.GERMAN))
        assertEquals("B", Note(58).name(NoteNaming.GERMAN))
        assertEquals("Sol", Note(55).name(NoteNaming.SOLFEGE))
    }

    private val kit = listOf(
        PlannedDrum(DrumType.KICK, 22.0), PlannedDrum(DrumType.SNARE, 14.0),
        PlannedDrum(DrumType.RACK_TOM, 10.0), PlannedDrum(DrumType.RACK_TOM, 12.0), PlannedDrum(DrumType.FLOOR_TOM, 16.0),
    )

    @Test
    fun `intervals stack from the largest tom up`() {
        for (interval in TomInterval.entries) {
            val plan = KitPlanner.plan(kit, KitApproach.ByInterval(interval, Note(38)))
            assertEquals(38, plan[4].note.midi)
            assertEquals(interval.semitones, plan[3].note.midi - plan[4].note.midi)
            assertEquals(interval.semitones, plan[2].note.midi - plan[3].note.midi)
        }
    }

    @Test
    fun `feel moves the whole kit and keeps toms apart`() {
        val (low, mid, high) = Feel.entries.map { KitPlanner.plan(kit, KitApproach.ByFeel(it)) }
        for (i in kit.indices) assertTrue(low[i].pitchHz < mid[i].pitchHz && mid[i].pitchHz < high[i].pitchHz)
        assertTrue(mid[2].note.midi >= mid[3].note.midi + 2 && mid[3].note.midi >= mid[4].note.midi + 2)
        assertTrue(mid.none { it.unusualForSize })
    }

    @Test
    fun `head targets respect the chosen relation`() {
        for (relation in HeadRelation.entries) {
            val tom = KitPlanner.plan(kit, KitApproach.ByFeel(Feel.MEDIUM), relation)[3]
            val semitones = 12 * Math.log(tom.resonantLugHz / tom.batterLugHz) / Math.log(2.0)
            assertEquals(relation.semitones.toDouble(), semitones, 1e-6)
            assertTrue(tom.batterLugHz / tom.pitchHz in 1.1..2.3)
        }
        val equal = KitPlanner.plan(kit, KitApproach.ByFeel(Feel.MEDIUM), HeadRelation.EQUAL)[3]
        assertEquals(1.75, equal.batterLugHz / equal.pitchHz, 1e-9)
    }

    @Test
    fun `every suggested pitch lies inside the search range for its size`() {
        for (type in DrumType.entries) for (size in diameterChoices(type)) for (feel in Feel.entries) {
            val drum = PlannedDrum(type, size.toDouble())
            val target = KitPlanner.plan(listOf(drum), KitApproach.ByFeel(feel)).single()
            val center = defaultRange(type, size.toDouble(), Strike.CENTER)
            val edge = defaultRange(type, size.toDouble(), Strike.EDGE)
            assertTrue("$type $size $feel ${target.pitchHz}", target.pitchHz in center.lowHz..center.highHz)
            assertTrue("$type $size $feel ${target.batterLugHz}", target.batterLugHz in edge.lowHz..edge.highHz)
            assertTrue("$type $size $feel ${target.resonantLugHz}", target.resonantLugHz in edge.lowHz..edge.highHz)
        }
    }

    @Test
    fun `drift ignores the natural spread of hits`() {
        assertEquals(DriftState.STEADY, drift(100.0, 100.5).state)
        assertEquals(DriftState.LOWER, drift(100.0, 97.0).state)
        assertEquals(DriftState.HIGHER, drift(100.0, 103.0).state)
    }

    @Test
    fun `target tones never clip and end in silence`() {
        for (hz in listOf(40.0, 120.0, 330.0)) {
            val tone = renderTargetTone(hz)
            assertTrue(tone.all { abs(it) <= 1f })
            assertEquals(0f, tone.last(), 0.01f)
        }
    }
}
