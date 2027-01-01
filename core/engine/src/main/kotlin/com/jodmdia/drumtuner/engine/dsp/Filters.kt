package com.jodmdia.drumtuner.engine.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Second-order Butterworth section. Keeps state, so one instance per stream. */
class Biquad private constructor(
    private val b0: Double,
    private val b1: Double,
    private val b2: Double,
    private val a1: Double,
    private val a2: Double,
) {
    private var z1 = 0.0
    private var z2 = 0.0

    fun process(x: Double): Double {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    companion object {
        fun highPass(frequencyHz: Double, sampleRate: Int = SAMPLE_RATE): Biquad {
            val w = 2 * PI * frequencyHz / sampleRate
            val alpha = sin(w) / sqrt(2.0)
            val a0 = 1 + alpha
            return Biquad((1 + cos(w)) / 2 / a0, -(1 + cos(w)) / a0, (1 + cos(w)) / 2 / a0, -2 * cos(w) / a0, (1 - alpha) / a0)
        }

        fun lowPass(frequencyHz: Double, sampleRate: Int = SAMPLE_RATE): Biquad {
            val w = 2 * PI * frequencyHz / sampleRate
            val alpha = sin(w) / sqrt(2.0)
            val a0 = 1 + alpha
            return Biquad((1 - cos(w)) / 2 / a0, (1 - cos(w)) / a0, (1 - cos(w)) / 2 / a0, -2 * cos(w) / a0, (1 - alpha) / a0)
        }
    }
}
