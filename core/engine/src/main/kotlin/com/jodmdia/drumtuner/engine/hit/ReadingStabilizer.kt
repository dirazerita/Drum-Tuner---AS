package com.jodmdia.drumtuner.engine.hit

import com.jodmdia.drumtuner.engine.note.centsBetween
import com.jodmdia.drumtuner.engine.note.median
import kotlin.math.abs

data class StableReading(
    val frequencyHz: Double,
    val confidence: Double,
    /** How many of the recent hits agree with this value. */
    val agreeing: Int,
) {
    val level: ConfidenceLevel get() = confidenceLevel(confidence)
}

/** Median of the last hits. Follows a real change of tuning after two hits that agree with each other. */
class ReadingStabilizer(private val capacity: Int = 5) {
    private val hits = ArrayDeque<HitReading>()

    val history: List<HitReading> get() = hits.toList()

    fun clear() = hits.clear()

    fun add(hit: HitReading): StableReading {
        hits.addLast(hit)
        if (hits.size > capacity) hits.removeFirst()
        return current()!!
    }

    fun current(): StableReading? {
        val newest = hits.lastOrNull() ?: return null
        val frequencies = hits.map { it.frequencyHz }
        val all = median(frequencies)
        val previous = hits.getOrNull(hits.size - 2)
        val anchor = when {
            near(newest.frequencyHz, all) -> all
            // Two fresh hits agree: the drum was retuned, so older hits no longer count.
            previous != null && near(newest.frequencyHz, previous.frequencyHz) -> newest.frequencyHz
            hits.size <= 2 -> newest.frequencyHz
            else -> all
        }
        val group = hits.filter { near(it.frequencyHz, anchor) }.ifEmpty { listOf(newest) }
        val value = median(group.map { it.frequencyHz })
        val own = group.map { it.confidence }.average()
        val agreement = when {
            hits.size == 1 -> 0.85
            else -> 0.6 + 0.4 * group.size / hits.size + 0.04 * (group.size - 1)
        }
        return StableReading(value, (own * agreement).coerceIn(0.0, 1.0), group.size)
    }

    private fun near(a: Double, b: Double) = abs(centsBetween(a, b)) <= GROUP_CENTS

    private companion object {
        const val GROUP_CENTS = 45.0
    }
}
