package com.jodmdia.drumtuner.engine.lug

import com.jodmdia.drumtuner.engine.note.centsBetween
import com.jodmdia.drumtuner.engine.note.median
import com.jodmdia.drumtuner.engine.note.spreadCents
import kotlinx.serialization.Serializable
import kotlin.math.abs

enum class LugAdvice { TIGHTEN, LOOSEN, GOOD, HIT_AGAIN }

enum class LugPhase {
    /** Every lug is hit once to map the head. */
    MEASURE,

    /** Only the lugs that are off. Each one stays active until it is good. */
    ADJUST,

    /** All lugs are within tolerance, or the user ended the round. */
    DONE,
}

@Serializable
data class LastLugHit(val lug: Int, val frequencyHz: Double, val offsetCents: Double, val advice: LugAdvice)

/**
 * One tuning session on one head. Immutable, so it can be saved and restored at any point.
 *
 * A session measures all lugs in a star pattern, then walks the user through the ones that are off,
 * then measures again, because turning one rod also changes its neighbours.
 */
@Serializable
data class LugSession(
    val lugCount: Int,
    val targetHz: Double? = null,
    val toleranceCents: Double = DEFAULT_TOLERANCE_CENTS,
    val phase: LugPhase = LugPhase.MEASURE,
    val round: Int = 1,
    val queue: List<Int> = starPattern(lugCount),
    val position: Int = 0,
    val readings: List<Double?> = List(lugCount) { null },
    /** Values of the first complete round, for the before and after comparison. */
    val before: List<Double>? = null,
    /** What the lugs are compared with when no target is set: the median of the last full round. */
    val referenceHz: Double? = null,
    val pendingHz: Double? = null,
    val last: LastLugHit? = null,
) {
    val currentLug: Int? get() = if (phase == LugPhase.DONE) null else queue.getOrNull(position)

    val measured: Int get() = readings.count { it != null }

    val spreadBefore: Double? get() = before?.let(::spreadCents)

    /** Spread of the current values, once every lug has one. */
    val spreadNow: Double? get() = if (measured == lugCount) spreadCents(readings.filterNotNull()) else null

    val hasChanged: Boolean get() = before != null && readings.filterNotNull() != before

    /** The pitch every lug should reach, as far as it is known yet. */
    val goalHz: Double?
        get() = targetHz ?: referenceHz ?: readings.filterNotNull().takeIf { it.isNotEmpty() }?.let(::median)

    fun offsetCents(lug: Int): Double? {
        val goal = goalHz ?: return null
        return readings[lug]?.let { centsBetween(goal, it) }
    }

    fun isGood(lug: Int): Boolean = offsetCents(lug)?.let { abs(it) <= toleranceCents } == true

    /** Handles one accepted hit on the current lug. */
    fun onHit(frequencyHz: Double, confidence: Double): LugSession {
        val lug = currentLug ?: return this
        // A doubtful hit counts only once a second one confirms it.
        val pending = pendingHz
        val confirmed = when {
            confidence >= SURE_CONFIDENCE -> frequencyHz
            pending != null && abs(centsBetween(pending, frequencyHz)) <= CONFIRM_CENTS -> (pending + frequencyHz) / 2
            else -> null
        }
        if (confirmed == null) {
            val goal = goalHz ?: frequencyHz
            return copy(
                pendingHz = frequencyHz,
                last = LastLugHit(lug, frequencyHz, centsBetween(goal, frequencyHz), LugAdvice.HIT_AGAIN),
            )
        }
        val goal = goalHz ?: confirmed
        val offset = centsBetween(goal, confirmed)
        val advice = when {
            abs(offset) <= toleranceCents -> LugAdvice.GOOD
            offset < 0 -> LugAdvice.TIGHTEN
            else -> LugAdvice.LOOSEN
        }
        val next = copy(
            readings = readings.toMutableList().also { it[lug] = confirmed },
            pendingHz = null,
            last = LastLugHit(lug, confirmed, offset, advice),
        )
        return when (phase) {
            LugPhase.MEASURE -> next.advance()
            LugPhase.ADJUST -> if (advice == LugAdvice.GOOD) next.advance() else next
            LugPhase.DONE -> this
        }
    }

    /** Moves on without a reading. In the measuring round the lug is visited again at the end. */
    fun skip(): LugSession {
        val lug = currentLug ?: return this
        return if (phase == LugPhase.MEASURE && readings[lug] == null) {
            if (position == queue.lastIndex) this else copy(queue = queue - lug + lug, pendingHz = null)
        } else {
            copy(pendingHz = null).advance()
        }
    }

    /** Jumps to a lug the user tapped. */
    fun select(lug: Int): LugSession {
        require(lug in 0 until lugCount)
        if (phase == LugPhase.DONE) {
            return copy(phase = LugPhase.ADJUST, queue = listOf(lug), position = 0, pendingHz = null)
        }
        val rest = queue.drop(position).filter { it != lug }
        return copy(queue = queue.take(position).filter { it != lug } + lug + rest, position = queue.take(position).count { it != lug }, pendingHz = null)
    }

    /** Starts another full round and keeps the first one for comparison. */
    fun measureAgain(): LugSession = copy(
        phase = LugPhase.MEASURE,
        round = round + 1,
        queue = starPattern(lugCount),
        position = 0,
        readings = List(lugCount) { null },
        pendingHz = null,
        last = null,
    )

    fun withTarget(hz: Double?): LugSession = copy(targetHz = hz)

    private fun advance(): LugSession {
        if (position < queue.lastIndex) return copy(position = position + 1)
        return when (phase) {
            LugPhase.MEASURE -> finishRound()
            // Turning rods moves the whole head, so the map is taken again before calling it done.
            LugPhase.ADJUST -> if (measured == lugCount) measureAgain().copy(last = last) else copy(phase = LugPhase.MEASURE)
            LugPhase.DONE -> this
        }
    }

    private fun finishRound(): LugSession {
        val values = readings.filterNotNull()
        val reference = median(values)
        val done = copy(before = before ?: values, referenceHz = reference)
        val off = starPattern(lugCount).filter { !done.isGood(it) }
        return if (off.isEmpty()) done.copy(phase = LugPhase.DONE, position = 0) else done.copy(phase = LugPhase.ADJUST, queue = off, position = 0)
    }

    companion object {
        const val DEFAULT_TOLERANCE_CENTS = 20.0
        private const val SURE_CONFIDENCE = 0.55
        private const val CONFIRM_CENTS = 30.0
    }
}
