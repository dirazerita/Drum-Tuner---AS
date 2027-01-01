package com.jodmdia.drumtuner.engine.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** In-place radix-2 complex FFT with precomputed tables. One instance per thread. */
class Fft(val size: Int) {
    private val cosTable: DoubleArray
    private val sinTable: DoubleArray
    private val reversed: IntArray
    private val re = DoubleArray(size)
    private val im = DoubleArray(size)

    init {
        require(size >= 2 && size and (size - 1) == 0) { "FFT size must be a power of two" }
        cosTable = DoubleArray(size / 2) { cos(2 * PI * it / size) }
        sinTable = DoubleArray(size / 2) { -sin(2 * PI * it / size) }
        val bits = Integer.numberOfTrailingZeros(size)
        reversed = IntArray(size) { Integer.reverse(it) ushr (32 - bits) }
    }

    /**
     * Magnitudes of the first `size / 2` bins for a windowed slice of [input].
     * The slice is zero-padded to [size]; values are scaled so that a full-scale sine reads about 1.0.
     */
    fun magnitudes(input: FloatArray, from: Int, length: Int, window: DoubleArray, out: DoubleArray) {
        require(length <= size && window.size == length && out.size >= size / 2)
        var mean = 0.0
        for (i in 0 until length) mean += input[from + i]
        mean /= length
        var gain = 0.0
        for (i in 0 until size) {
            val target = reversed[i]
            re[target] = if (i < length) (input[from + i] - mean) * window[i] else 0.0
            im[target] = 0.0
            if (i < length) gain += window[i]
        }
        transform()
        val scale = 2.0 / gain
        for (i in 0 until size / 2) out[i] = scale * sqrt(re[i] * re[i] + im[i] * im[i])
    }

    private fun transform() {
        var half = 1
        while (half < size) {
            val step = size / (2 * half)
            var start = 0
            while (start < size) {
                var k = 0
                for (a in start until start + half) {
                    val b = a + half
                    val wr = cosTable[k]
                    val wi = sinTable[k]
                    val tr = re[b] * wr - im[b] * wi
                    val ti = re[b] * wi + im[b] * wr
                    re[b] = re[a] - tr
                    im[b] = im[a] - ti
                    re[a] += tr
                    im[a] += ti
                    k += step
                }
                start += 2 * half
            }
            half *= 2
        }
    }
}

fun hannWindow(length: Int): DoubleArray =
    DoubleArray(length) { 0.5 - 0.5 * cos(2 * PI * (it + 0.5) / length) }
