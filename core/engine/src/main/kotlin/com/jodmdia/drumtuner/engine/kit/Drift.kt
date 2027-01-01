package com.jodmdia.drumtuner.engine.kit

import com.jodmdia.drumtuner.engine.note.centsBetween
import kotlin.math.abs

enum class DriftState { STEADY, LOWER, HIGHER }

data class Drift(val savedHz: Double, val nowHz: Double, val cents: Double, val state: DriftState)

/** Hits on the same drum vary by a few cents, so small differences count as steady. */
const val STEADY_CENTS = 15.0

fun drift(savedHz: Double, nowHz: Double, steadyCents: Double = STEADY_CENTS): Drift {
    val cents = centsBetween(savedHz, nowHz)
    val state = when {
        abs(cents) <= steadyCents -> DriftState.STEADY
        cents < 0 -> DriftState.LOWER
        else -> DriftState.HIGHER
    }
    return Drift(savedHz, nowHz, cents, state)
}
