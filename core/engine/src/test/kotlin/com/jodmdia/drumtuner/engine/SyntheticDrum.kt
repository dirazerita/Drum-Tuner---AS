package com.jodmdia.drumtuner.engine

import com.jodmdia.drumtuner.engine.dsp.SAMPLE_RATE
import com.jodmdia.drumtuner.engine.kit.Strike
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class Mode(val frequencyHz: Double, val amplitude: Double, val decaySeconds: Double)

enum class NoiseColor { WHITE, PINK }

/** Sum of decaying inharmonic modes plus a stick click, in noise of a given signal-to-noise ratio. */
object SyntheticDrum {
    fun modes(fundamental: Double, strike: Strike, random: Random): List<Mode> {
        // Air loading pushes the overtones of a real drum up from the ideal 1.59 : 2.14 : 2.30 : 2.65.
        val load = random.nextDouble(1.0, 1.18)
        val ratios = doubleArrayOf(1.0, 1.594 * load, 2.136 * load, 2.296 * load, 2.653 * load)
        val decay = random.nextDouble(0.22, 0.5)
        fun r(low: Double, high: Double) = random.nextDouble(low, high)
        return if (strike == Strike.CENTER) {
            listOf(
                Mode(fundamental * ratios[0], 1.0, decay),
                Mode(fundamental * ratios[1], r(0.08, 0.5), decay * r(1.0, 1.8)),
                Mode(fundamental * ratios[2], r(0.02, 0.2), decay * r(0.8, 1.4)),
                Mode(fundamental * ratios[3], r(0.15, 0.5), decay * r(0.5, 0.9)),
                Mode(fundamental * ratios[4], r(0.02, 0.12), decay * r(0.6, 1.1)),
            )
        } else {
            listOf(
                Mode(fundamental * ratios[0], r(0.15, 0.55), decay),
                Mode(fundamental * ratios[1], 1.0, decay * r(1.1, 1.7)),
                Mode(fundamental * ratios[2], r(0.2, 0.7), decay * r(0.8, 1.2)),
                Mode(fundamental * ratios[3], r(0.05, 0.3), decay * r(0.5, 0.9)),
                Mode(fundamental * ratios[4], r(0.1, 0.4), decay * r(0.6, 1.0)),
            )
        }
    }

    /** SNR compares the rms of the first 500 ms of the hit with the rms of the noise. */
    fun render(
        modes: List<Mode>,
        snrDb: Double,
        random: Random,
        color: NoiseColor = NoiseColor.WHITE,
        leadSeconds: Double = 0.7,
        tailSeconds: Double = 0.75,
        peak: Double = 0.5,
    ): FloatArray {
        val lead = (leadSeconds * SAMPLE_RATE).toInt()
        val tail = (tailSeconds * SAMPLE_RATE).toInt()
        val hit = DoubleArray(tail)
        for (mode in modes) {
            val phase = random.nextDouble(0.0, 2 * PI)
            for (i in hit.indices) {
                val t = i.toDouble() / SAMPLE_RATE
                hit[i] += mode.amplitude * exp(-t / mode.decaySeconds) * sin(2 * PI * mode.frequencyHz * t + phase) * (1 - exp(-t / 0.002))
            }
        }
        // Stick attack: a few milliseconds of broadband noise.
        for (i in 0 until SAMPLE_RATE / 60) hit[i] += 0.9 * (random.nextDouble() * 2 - 1) * exp(-i / (0.003 * SAMPLE_RATE))
        val loudest = hit.maxOf { kotlin.math.abs(it) }
        for (i in hit.indices) hit[i] *= peak / loudest
        val half = SAMPLE_RATE / 2
        var power = 0.0
        for (i in 0 until half) power += hit[i] * hit[i]
        val noiseRms = sqrt(power / half) / 10.0.pow(snrDb / 20)
        val noise = noise(lead + tail, random, color)
        return FloatArray(lead + tail) { i -> (noise[i] * noiseRms + if (i >= lead) hit[i - lead] else 0.0).toFloat() }
    }

    /** Unit rms noise. Pink noise is closer to a real room than white noise. */
    fun noise(length: Int, random: Random, color: NoiseColor): DoubleArray {
        val out = DoubleArray(length)
        val java = java.util.Random(random.nextLong())
        if (color == NoiseColor.WHITE) {
            for (i in out.indices) out[i] = java.nextGaussian()
        } else {
            val b = DoubleArray(6)
            for (i in out.indices) {
                val w = java.nextGaussian()
                b[0] = 0.99886 * b[0] + w * 0.0555179
                b[1] = 0.99332 * b[1] + w * 0.0750759
                b[2] = 0.96900 * b[2] + w * 0.1538520
                b[3] = 0.86650 * b[3] + w * 0.3104856
                b[4] = 0.55000 * b[4] + w * 0.5329522
                b[5] = -0.7616 * b[5] - w * 0.0168980
                out[i] = b.sum() + w * 0.5362
            }
        }
        val rms = sqrt(out.sumOf { it * it } / length)
        for (i in out.indices) out[i] /= rms
        return out
    }
}
