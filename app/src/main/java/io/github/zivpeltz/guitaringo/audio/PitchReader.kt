package io.github.zivpeltz.guitaringo.audio

/**
 * Frame in, steady pitch out (Hz, or null for silence/noise): a loudness gate, [Yin] and a
 * smoothing [PitchTracker]. Shared by the tuner and the note exercises.
 */
class PitchReader(sampleRate: Int) {
    private val yin = Yin(sampleRate)
    private val tracker = PitchTracker()

    fun read(frame: FloatArray): Double? {
        val raw = if (Yin.rms(frame) < SILENCE_RMS) null
        else yin.detect(frame)?.takeIf { it.confidence >= MIN_CONFIDENCE }?.frequency
        return tracker.update(raw)
    }

    companion object {
        const val FRAME = 2048
        const val HOP = 1024
        const val SILENCE_RMS = 0.004
        const val MIN_CONFIDENCE = 0.8
    }
}
