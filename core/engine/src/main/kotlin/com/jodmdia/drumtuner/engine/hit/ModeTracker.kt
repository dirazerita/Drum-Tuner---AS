package com.jodmdia.drumtuner.engine.hit

import com.jodmdia.drumtuner.engine.dsp.Peak
import com.jodmdia.drumtuner.engine.note.centsBetween
import com.jodmdia.drumtuner.engine.note.shiftCents
import kotlin.math.abs

/**
 * Follows one mode around the drum. Two edge modes often lie close together and swap loudness from
 * lug to lug, so the loudest peak alone would jump between them. This compares the whole pattern of
 * modes with the previous hit and keeps the one that was chosen first.
 */
class ModeTracker {
    private var reference: HitReading? = null

    val isLocked: Boolean get() = reference != null

    fun reset() {
        reference = null
    }

    internal fun choose(modes: List<Peak>): HitAnalyzer.Choice {
        val known = reference ?: return HitAnalyzer.Choice(modes.first(), 1.0)
        val top = modes.first().levelDb
        val neighbours = known.modes.filter { abs(centsBetween(known.frequencyHz, it.frequencyHz)) > 20 && it.levelDb > known.modes.first().levelDb - 22 }

        var best: Peak? = null
        var bestCost = Double.MAX_VALUE
        for (peak in modes) {
            val shift = centsBetween(known.frequencyHz, peak.frequencyHz)
            var matched = 0.0
            for (neighbour in neighbours) {
                val expected = shiftCents(neighbour.frequencyHz, shift)
                val miss = modes.filter { it !== peak }.minOfOrNull { abs(centsBetween(expected, it.frequencyHz)) } ?: 999.0
                matched += (1 - miss / 45).coerceIn(0.0, 1.0)
            }
            val pattern = if (neighbours.isEmpty()) 0.0 else matched / neighbours.size
            val cost = abs(shift) / 110 + (top - peak.levelDb) / 30 - 1.6 * pattern
            if (cost < bestCost) {
                bestCost = cost
                best = peak
            }
        }
        val chosen = best ?: modes.first()
        val shift = abs(centsBetween(known.frequencyHz, chosen.frequencyHz))
        val jump = shift > JUMP_CENTS
        return HitAnalyzer.Choice(chosen, if (jump) 0.75 else 1.0, jump)
    }

    internal fun accept(reading: HitReading) {
        // A suspicious hit must not become the new reference.
        if (reference == null || !reading.modeJump) reference = reading
    }

    private companion object {
        /** More than this between two lugs is rarely tension alone. */
        const val JUMP_CENTS = 260.0
    }
}
