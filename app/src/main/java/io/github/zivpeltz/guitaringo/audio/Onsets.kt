package io.github.zivpeltz.guitaringo.audio

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Finds the moments a strum starts, from rises in the spectrum ("spectral flux") between 60 and
 * 1500 Hz. That band holds most of a guitar's sound but none of [ClickTrack]'s pings, so the phone
 * hearing its own metronome doesn't count as strumming.
 *
 * Feed it overlapping frames ([FRAME] samples, a new one every [HOP]); it reports each onset as
 * seconds from the start of the stream, one frame late (it needs the next frame to spot a peak).
 */
class OnsetDetector(private val sampleRate: Int, private val frameSize: Int = FRAME, private val hop: Int = HOP) {
    private val fft = Fft(frameSize)
    private val binHz = sampleRate.toDouble() / frameSize
    private val lo = ceil(MIN_HZ / binHz).toInt()
    private val hi = floor(MAX_HZ / binHz).toInt()
    private val scale = 4.0 / frameSize
    private val minGapFrames = ceil(MIN_GAP_SECONDS * sampleRate / hop).toLong()
    private val floorFrames = ceil(FLOOR_SECONDS * sampleRate / hop).toInt()

    /** Log spectra of the last [LAG] frames, each max-filtered across neighbouring bins. */
    private val fluxes = ArrayDeque<Double>()
    private val previous = ArrayDeque<DoubleArray>()
    private val recent = ArrayDeque<Double>()
    private val levels = ArrayDeque<Double>()
    private var frame = -1L
    private var flux1 = 0.0
    private var flux2 = 0.0
    private var threshold1 = Double.MAX_VALUE
    private var loud1 = false
    private var lastOnset = Long.MIN_VALUE / 2

    /** Loudness of the newest samples, for a level meter. */
    var level = 0.0
        private set

    fun process(samples: FloatArray): Double? {
        frame++
        var e = 0.0
        for (i in samples.size - hop until samples.size) e += samples[i] * samples[i]
        level = sqrt(e / hop)

        val mag = fft.magnitudes(samples)
        val logMag = DoubleArray(hi - lo + 1)
        var energy = 0.0
        for (k in lo..hi) {
            val m = mag[k] * scale
            energy += m * m
            logMag[k - lo] = ln(1 + COMPRESSION * m)
        }
        val band = sqrt(energy)
        // Noise floor: the quietest moment of the last two seconds. It can't creep up to the playing
        // level (which would hide every strum), and a strum is always well above it.
        levels.addLast(band)
        if (levels.size > floorFrames) levels.removeFirst()
        val noise = levels.min()
        // Compare with the louder of the frames 2 and 3 hops back, max-filtered across neighbouring
        // bins (as in "SuperFlux"): partials beating against each other in a ringing chord don't look
        // like new notes, while a strum's rise, even a slow sweep across the strings, adds up.
        var flux = 0.0
        if (previous.size == LAG) {
            val a = previous[0]
            val b = previous[1]
            for (i in logMag.indices) {
                val d = logMag[i] - maxOf(a[i], b[i])
                if (d > 0) flux += d
            }
        }
        previous.addLast(DoubleArray(logMag.size) { i ->
            maxOf(logMag[i], logMag.getOrElse(i - 1) { 0.0 }, logMag.getOrElse(i + 1) { 0.0 })
        })
        if (previous.size > LAG) previous.removeFirst()

        val sorted = recent.sorted()
        val median = if (sorted.isEmpty()) 0.0 else sorted[sorted.size / 2]
        val threshold = median * THRESHOLD_RATIO + DELTA
        recent.addLast(flux)
        if (recent.size > HISTORY) recent.removeFirst()
        val loud = band > maxOf(noise * GATE_RATIO, MIN_LEVEL)
        fluxes.addLast(flux)
        if (fluxes.size > MAX_RISE_FRAMES + 2) fluxes.removeFirst()

        // Was the previous frame a peak? (Needs this frame to know.)
        val peak = frame - 1
        val onset = if (
            flux1 > threshold1 && flux1 > flux2 && flux1 >= flux && (loud1 || loud) && peak - lastOnset >= minGapFrames
        ) {
            lastOnset = peak
            // Time it from the start of the rise, not the peak: a slow strum peaks late.
            var start = peak
            var back = fluxes.size - 2 // fluxes.last() is this frame, the one before is the peak
            while (back > 0 && peak - start < MAX_RISE_FRAMES && fluxes[back - 1] >= flux1 * RISE_FRACTION) {
                start--
                back--
            }
            (start * hop + frameSize / 2).toDouble() / sampleRate
        } else {
            null
        }
        flux2 = flux1
        flux1 = flux
        threshold1 = threshold
        loud1 = loud
        return onset
    }

    companion object {
        const val FRAME = 1024
        const val HOP = 512
        const val MIN_HZ = 60.0
        const val MAX_HZ = 1500.0
        private const val COMPRESSION = 1000.0
        private const val HISTORY = 16
        private const val LAG = 3
        private const val THRESHOLD_RATIO = 1.5
        private const val DELTA = 2.5
        private const val GATE_RATIO = 1.3
        private const val FLOOR_SECONDS = 2.0
        private const val MIN_LEVEL = 0.002
        private const val MIN_GAP_SECONDS = 0.1
        private const val MAX_RISE_FRAMES = 3
        private const val RISE_FRACTION = 0.4
    }
}
