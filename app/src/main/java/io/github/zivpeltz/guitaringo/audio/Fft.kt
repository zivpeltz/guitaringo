package io.github.zivpeltz.guitaringo.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Radix-2 FFT for one fixed size, with a Hann window for magnitude spectra. */
class Fft(val size: Int) {
    init {
        require(size >= 2 && size and (size - 1) == 0) { "FFT size must be a power of two" }
    }

    private val cosTable = DoubleArray(size / 2) { cos(2 * PI * it / size) }
    private val sinTable = DoubleArray(size / 2) { sin(2 * PI * it / size) }
    private val window = DoubleArray(size) { 0.5 - 0.5 * cos(2 * PI * it / (size - 1)) }
    private val bitReversed = IntArray(size).also { rev ->
        val bits = Integer.numberOfTrailingZeros(size)
        for (i in 0 until size) rev[i] = Integer.reverse(i) ushr (32 - bits)
    }
    private val re = DoubleArray(size)
    private val im = DoubleArray(size)

    /** In-place complex FFT of [re] + i·[im]. */
    fun transform(re: DoubleArray, im: DoubleArray) {
        for (i in 0 until size) {
            val j = bitReversed[i]
            if (j > i) {
                var t = re[i]; re[i] = re[j]; re[j] = t
                t = im[i]; im[i] = im[j]; im[j] = t
            }
        }
        var len = 2
        while (len <= size) {
            val half = len / 2
            val step = size / len
            for (start in 0 until size step len) {
                for (j in 0 until half) {
                    val k = j * step
                    val a = start + j
                    val b = a + half
                    val tre = re[b] * cosTable[k] + im[b] * sinTable[k]
                    val tim = -re[b] * sinTable[k] + im[b] * cosTable[k]
                    re[b] = re[a] - tre
                    im[b] = im[a] - tim
                    re[a] += tre
                    im[a] += tim
                }
            }
            len *= 2
        }
    }

    /** Magnitudes of the first size/2 bins of a Hann-windowed real frame. Not thread-safe. */
    fun magnitudes(frame: FloatArray): DoubleArray {
        require(frame.size == size)
        for (i in 0 until size) {
            re[i] = frame[i] * window[i]
            im[i] = 0.0
        }
        transform(re, im)
        return DoubleArray(size / 2) { hypot(re[it], im[it]) }
    }
}
