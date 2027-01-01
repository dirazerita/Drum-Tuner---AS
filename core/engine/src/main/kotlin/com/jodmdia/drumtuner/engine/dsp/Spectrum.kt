package com.jodmdia.drumtuner.engine.dsp

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

const val SAMPLE_RATE = 48_000
const val FFT_SIZE = 32_768

/** A spectral peak. [levelDb] is relative to full scale, [snrDb] relative to the local noise floor. */
data class Peak(
    val frequencyHz: Double,
    val levelDb: Double,
    val snrDb: Double,
    val prominenceDb: Double,
)

fun toDb(amplitude: Double): Double = 20 * log10(max(amplitude, 1e-9))

/** Hann window, zero-padded FFT and parabolic interpolation on the log magnitude. */
class SpectrumAnalyzer(
    private val sampleRate: Int = SAMPLE_RATE,
    private val fftSize: Int = FFT_SIZE,
) {
    private val fft = Fft(fftSize)
    private val windows = HashMap<Int, DoubleArray>()
    private val binHz = sampleRate.toDouble() / fftSize

    fun magnitudes(samples: FloatArray, from: Int, length: Int): DoubleArray {
        val out = DoubleArray(fftSize / 2)
        fft.magnitudes(samples, from, length, windows.getOrPut(length) { hannWindow(length) }, out)
        return out
    }

    fun binOf(frequencyHz: Double): Double = frequencyHz / binHz

    /** Largest magnitude within [toleranceHz] of [frequencyHz]. */
    fun levelNear(magnitudes: DoubleArray, frequencyHz: Double, toleranceHz: Double): Double {
        val lo = max(0, floor(binOf(frequencyHz - toleranceHz)).toInt())
        val hi = min(magnitudes.size - 1, ceil(binOf(frequencyHz + toleranceHz)).toInt())
        var best = 0.0
        for (i in lo..hi) best = max(best, magnitudes[i])
        return best
    }

    /**
     * Local maxima between [lowHz] and [highHz], strongest first.
     * [background] is the spectrum from just before the hit, when one is available.
     */
    fun peaks(
        magnitudes: DoubleArray,
        lowHz: Double,
        highHz: Double,
        windowLength: Int,
        background: DoubleArray? = null,
    ): List<Peak> {
        val lo = max(2, ceil(binOf(lowHz)).toInt())
        val hi = min(magnitudes.size - 3, floor(binOf(highHz)).toInt())
        if (hi <= lo) return emptyList()
        // Half the Hann main lobe: a true maximum rules its own lobe.
        val lobe = max(2, (1.5 * fftSize / windowLength).toInt())
        val found = ArrayList<Peak>()
        for (i in lo..hi) {
            val value = magnitudes[i]
            if (value < magnitudes[i - 1] || value <= magnitudes[i + 1]) continue
            var isMax = true
            for (j in max(0, i - lobe)..min(magnitudes.size - 1, i + lobe)) {
                if (magnitudes[j] > value) {
                    isMax = false
                    break
                }
            }
            if (!isMax) continue
            val a = ln(max(magnitudes[i - 1], 1e-12))
            val b = ln(max(value, 1e-12))
            val c = ln(max(magnitudes[i + 1], 1e-12))
            val curvature = a - 2 * b + c
            val offset = if (curvature < 0) (0.5 * (a - c) / curvature).coerceIn(-0.5, 0.5) else 0.0
            val frequency = (i + offset) * binHz
            if (frequency < lowHz || frequency > highHz) continue
            val noise = max(localFloor(magnitudes, i), background?.let { localMean(it, i) } ?: 0.0)
            found += Peak(
                frequencyHz = frequency,
                levelDb = toDb(value),
                snrDb = toDb(value) - toDb(noise),
                prominenceDb = prominence(magnitudes, i),
            )
        }
        return found.sortedByDescending { it.levelDb }
    }

    /** Lower-quartile magnitude around a bin: a noise estimate that neighbouring modes barely move. */
    private fun localFloor(magnitudes: DoubleArray, bin: Int): Double {
        val reach = binOf(110.0).toInt()
        val lo = max(4, bin - reach)
        val hi = min(magnitudes.size - 1, bin + reach)
        val slice = magnitudes.copyOfRange(lo, hi + 1)
        slice.sort()
        // For Rayleigh-distributed noise the 25th percentile is 0.76 of the rms level / sqrt(2).
        return slice[slice.size / 4] * 1.86
    }

    private fun localMean(magnitudes: DoubleArray, bin: Int): Double {
        val reach = binOf(12.0).toInt()
        var power = 0.0
        var count = 0
        for (i in max(0, bin - reach)..min(magnitudes.size - 1, bin + reach)) {
            power += magnitudes[i] * magnitudes[i]
            count++
        }
        return kotlin.math.sqrt(power / count)
    }

    /** Height over the higher of the two valleys that separate the peak from a stronger one. */
    private fun prominence(magnitudes: DoubleArray, bin: Int): Double {
        val reach = binOf(60.0).toInt()
        val value = magnitudes[bin]
        var left = value
        var i = bin - 1
        while (i >= max(1, bin - reach) && magnitudes[i] <= value) left = min(left, magnitudes[i--])
        var right = value
        i = bin + 1
        while (i <= min(magnitudes.size - 1, bin + reach) && magnitudes[i] <= value) right = min(right, magnitudes[i++])
        return toDb(value) - toDb(max(left, right))
    }
}
