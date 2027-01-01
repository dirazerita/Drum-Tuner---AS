package com.jodmdia.drumtuner.engine.hit

import com.jodmdia.drumtuner.engine.dsp.Peak
import com.jodmdia.drumtuner.engine.kit.SearchRange
import com.jodmdia.drumtuner.engine.kit.Strike

enum class RejectReason {
    /** Too soft to rise clearly above the room. */
    TOO_QUIET,

    /** The microphone overloaded. */
    CLIPPED,

    /** A second hit landed inside the analysis window. */
    OVERLAPPING,

    /** The sound died before a pitch could form, usually because of heavy muffling. */
    TOO_SHORT,

    /** No peak stands out enough from noise or from its neighbours. */
    UNCLEAR,

    /** The loudest mode lies outside the search range. */
    OUT_OF_RANGE,
}

enum class ConfidenceLevel { LOW, MEDIUM, HIGH }

fun confidenceLevel(confidence: Double): ConfidenceLevel = when {
    confidence >= 0.72 -> ConfidenceLevel.HIGH
    confidence >= 0.5 -> ConfidenceLevel.MEDIUM
    else -> ConfidenceLevel.LOW
}

/** Readings below this are never shown. */
const val MIN_CONFIDENCE = 0.35

data class HitReading(
    val frequencyHz: Double,
    val confidence: Double,
    val snrDb: Double,
    /** Every significant mode of this hit, strongest first. The chosen one is among them. */
    val modes: List<Peak> = emptyList(),
    /** In lug mode: the tracked mode moved so far that this may be a different one. */
    val modeJump: Boolean = false,
)

sealed interface HitResult {
    data class Accepted(val reading: HitReading) : HitResult
    data class Rejected(val reason: RejectReason) : HitResult
}

data class AnalysisConfig(
    val range: SearchRange,
    val strike: Strike,
    /** Stick attack that is skipped before the analysis starts. */
    val skipMs: Int = 25,
    val windowMs: Int = if (strike == Strike.CENTER) 500 else 550,
    /** How far a hit must rise above the background, in dB. Lower is more sensitive. */
    val onsetThresholdDb: Double = 9.0,
    /** Absolute gate, in dB relative to full scale. */
    val minimumLevelDb: Double = -58.0,
)
