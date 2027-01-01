package com.jodmdia.drumtuner.engine.kit

import com.jodmdia.drumtuner.engine.note.DEFAULT_A4
import com.jodmdia.drumtuner.engine.note.Note
import com.jodmdia.drumtuner.engine.note.nearestNote
import kotlin.math.pow
import kotlin.math.sqrt

enum class TomInterval(val semitones: Int) {
    MAJOR_SECOND(2), MINOR_THIRD(3), MAJOR_THIRD(4), PERFECT_FOURTH(5), PERFECT_FIFTH(7)
}

enum class Feel(val factor: Double) { LOW(0.86), MEDIUM(1.0), HIGH(1.17) }

/** Pitch of the resonant head relative to the batter head when both are tapped at the edge. */
enum class HeadRelation(val semitones: Int) {
    RESONANT_LOWER(-4), EQUAL(0), RESONANT_HIGHER(4)
}

data class PlannedDrum(val type: DrumType, val diameterInches: Double)

data class DrumTarget(
    val drum: PlannedDrum,
    val note: Note,
    val pitchHz: Double,
    val batterLugHz: Double,
    val resonantLugHz: Double,
    /** The target is far from what this size usually does, so the head may feel slack or choked. */
    val unusualForSize: Boolean,
)

sealed interface KitApproach {
    data class ByFeel(val feel: Feel) : KitApproach

    /** Toms a fixed interval apart, built up from the largest tom. [anchor] is that tom's note. */
    data class ByInterval(val interval: TomInterval, val anchor: Note? = null, val feel: Feel = Feel.MEDIUM) : KitApproach
}

/** Every value is a starting point. The head relation is a simple two-spring model, see [lugTargets]. */
object KitPlanner {
    /** Edge pitch over drum pitch when both heads are tuned alike. Published values run from about 1.6 to 1.9. */
    const val EQUAL_HEAD_RATIO = 1.75

    fun plan(
        drums: List<PlannedDrum>,
        approach: KitApproach,
        relation: HeadRelation = HeadRelation.RESONANT_HIGHER,
        a4: Double = DEFAULT_A4,
    ): List<DrumTarget> {
        val feel = when (approach) {
            is KitApproach.ByFeel -> approach.feel
            is KitApproach.ByInterval -> approach.feel
        }
        val notes = arrayOfNulls<Note>(drums.size)
        val toms = drums.withIndex().filter { it.value.type.isTom }.sortedByDescending { it.value.diameterInches }
        var previous: Note? = null
        var previousSize = 0.0
        for ((index, tom) in toms) {
            val below = previous
            val note = when {
                below != null && tom.diameterInches == previousSize -> below
                approach is KitApproach.ByInterval ->
                    below?.transpose(approach.interval.semitones) ?: approach.anchor ?: suggested(tom, feel, a4)
                else -> {
                    val own = suggested(tom, feel, a4)
                    if (below != null && own.midi < below.midi + MIN_STEP) below.transpose(MIN_STEP) else own
                }
            }
            notes[index] = note
            previous = note
            previousSize = tom.diameterInches
        }
        return drums.mapIndexed { index, drum ->
            val note = notes[index] ?: suggested(drum, feel, a4)
            target(drum, note, if (drum.type == DrumType.SNARE) SNARE_RELATION else relation.semitones, a4)
        }
    }

    fun suggested(drum: PlannedDrum, feel: Feel, a4: Double = DEFAULT_A4): Note =
        nearestNote(typicalPitchHz(drum.type, drum.diameterInches) * feel.factor, a4).note

    fun target(drum: PlannedDrum, note: Note, relation: HeadRelation, a4: Double = DEFAULT_A4): DrumTarget =
        target(drum, note, relation.semitones, a4)

    private fun target(drum: PlannedDrum, note: Note, relationSemitones: Int, a4: Double): DrumTarget {
        val pitch = note.frequency(a4)
        val (batter, resonant) = lugTargets(pitch, relationSemitones)
        val ratio = pitch / typicalPitchHz(drum.type, drum.diameterInches)
        return DrumTarget(drum, note, pitch, batter, resonant, ratio !in 0.72..1.4)
    }

    /**
     * Splits a drum pitch into edge pitches for both heads. The heads act like two springs on the
     * same air, so the squared drum pitch follows the mean of the squared edge pitches.
     */
    fun lugTargets(pitchHz: Double, relationSemitones: Int): Pair<Double, Double> {
        val relation = 2.0.pow(relationSemitones / 12.0)
        val batter = pitchHz * EQUAL_HEAD_RATIO * sqrt(2 / (1 + relation * relation))
        return batter to batter * relation
    }

    private val DrumType.isTom get() = this == DrumType.FLOOR_TOM || this == DrumType.RACK_TOM
    private const val MIN_STEP = 2
    private const val SNARE_RELATION = 7
}
