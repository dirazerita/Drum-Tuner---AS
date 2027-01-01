package com.jodmdia.drumtuner.engine.tone

import com.jodmdia.drumtuner.engine.dsp.SAMPLE_RATE
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * A soft, decaying tone at a target pitch. Phone speakers hardly move below 200 Hz, so low targets
 * carry extra harmonics: the ear then still hears the intended pitch.
 */
fun renderTargetTone(frequencyHz: Double, seconds: Double = 1.8, sampleRate: Int = SAMPLE_RATE): FloatArray {
    require(frequencyHz in 20.0..2_000.0)
    val partials = when {
        frequencyHz < 90 -> doubleArrayOf(1.0, 0.8, 0.65, 0.5, 0.35, 0.25)
        frequencyHz < 200 -> doubleArrayOf(1.0, 0.55, 0.3, 0.15)
        else -> doubleArrayOf(1.0, 0.25, 0.08)
    }
    val total = partials.sum()
    return FloatArray((seconds * sampleRate).toInt()) {
        val t = it.toDouble() / sampleRate
        var sample = 0.0
        for (n in partials.indices) sample += partials[n] * sin(2 * PI * frequencyHz * (n + 1) * t)
        val attack = min(1.0, t / 0.008)
        val release = min(1.0, (seconds - t) / 0.06)
        (0.8 * sample / total * attack * release * exp(-1.6 * t / seconds)).toFloat()
    }
}
