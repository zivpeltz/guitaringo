package io.github.zivpeltz.guitaringo.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlin.random.Random

/** A source of mono audio, delivered as overlapping frames of floats in [-1, 1]. */
interface AudioInput {
    val sampleRate: Int

    /** Frames of [frameSize] samples, a new one every [hop] samples. Stops when collection is cancelled. */
    fun frames(frameSize: Int, hop: Int): Flow<FloatArray>
}

/** Keeps the latest [size] samples; [push] slides new samples in at the end. */
class SlidingWindow(size: Int) {
    val samples = FloatArray(size)
    var filled = 0
        private set

    fun push(source: FloatArray, count: Int) {
        val n = count.coerceAtMost(samples.size)
        System.arraycopy(samples, n, samples, 0, samples.size - n)
        System.arraycopy(source, count - n, samples, samples.size - n, n)
        filled = (filled + n).coerceAtMost(samples.size)
    }

    val isFull: Boolean get() = filled == samples.size
}

/** The phone's microphone. Audio is analysed in memory only; nothing is stored. */
class MicInput(private val context: Context) : AudioInput {
    override val sampleRate = 44_100

    @SuppressLint("MissingPermission") // callers check RECORD_AUDIO first
    override fun frames(frameSize: Int, hop: Int): Flow<FloatArray> = flow {
        val minBuffer = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        // UNPROCESSED (or VOICE_RECOGNITION) skips the noise suppression and gain control meant for speech.
        val unprocessed = context.getSystemService(AudioManager::class.java)
            .getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
        val source = if (unprocessed) MediaRecorder.AudioSource.UNPROCESSED else MediaRecorder.AudioSource.VOICE_RECOGNITION
        val record = AudioRecord(
            source, sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuffer, frameSize * 4),
        )
        check(record.state == AudioRecord.STATE_INITIALIZED) { "Microphone unavailable" }
        val shorts = ShortArray(hop)
        val floats = FloatArray(hop)
        val window = SlidingWindow(frameSize)
        record.startRecording()
        try {
            while (currentCoroutineContext().isActive) {
                val n = record.read(shorts, 0, hop)
                if (n <= 0) continue
                for (i in 0 until n) floats[i] = shorts[i] / 32768f
                window.push(floats, n)
                if (window.isFull) emit(window.samples.copyOf())
            }
        } finally {
            record.stop()
            record.release()
        }
    }.flowOn(Dispatchers.IO)
}

/**
 * Guitar-like test tones instead of the microphone. Debug builds only: used to check the audio
 * features on an emulator, where there's no guitar to play. Set [frequencies] to change the sound.
 */
class SyntheticInput(override val sampleRate: Int = 44_100) : AudioInput {
    @Volatile var frequencies: List<Double> = emptyList()

    /** If above 0, the notes are strummed (decaying) every this many seconds instead of sustained. */
    @Volatile var strumEverySeconds: Double = 0.0

    override fun frames(frameSize: Int, hop: Int): Flow<FloatArray> = flow {
        val window = SlidingWindow(frameSize)
        val chunk = FloatArray(hop)
        var t = 0L
        val start = System.nanoTime()
        while (currentCoroutineContext().isActive) {
            render(t, chunk)
            t += hop
            window.push(chunk, hop)
            if (window.isFull) emit(window.samples.copyOf())
            // Keep pace with real time, like a microphone would.
            val wait = (start + t * 1_000_000_000L / sampleRate - System.nanoTime()) / 1_000_000L
            if (wait > 0) delay(wait)
        }
    }.flowOn(Dispatchers.Default)

    private val random = Random(7)

    /** Fills [out] with the samples starting at sample [t] of the stream. */
    fun render(t: Long, out: FloatArray) {
        val freqs = frequencies
        val every = strumEverySeconds
        for (i in out.indices) {
            val time = (t + i).toDouble() / sampleRate
            var v = 0.0
            if (every > 0) {
                val since = time % every
                // A down-strum: each string a little later than the one before.
                freqs.forEachIndexed { n, f -> v += GuitarSynth.pluck(f, since - n * 0.012) }
            } else {
                for (f in freqs) v += GuitarSynth.sample(f, time)
            }
            out[i] = (v * 0.25 / maxOf(1, freqs.size) + 0.002 * (random.nextDouble() * 2 - 1)).toFloat()
        }
    }
}

/** A rough plucked-string timbre: a few harmonics, the fundamental not always the loudest. */
object GuitarSynth {
    private val amplitudes = doubleArrayOf(0.6, 1.0, 0.7, 0.45, 0.3, 0.2, 0.12, 0.08)
    private val phases = doubleArrayOf(0.0, 1.3, 2.1, 0.4, 2.9, 1.7, 0.9, 2.4)

    /** One sample at [time] seconds of a sustained note at [frequency] Hz, roughly in [-3, 3]. */
    fun sample(frequency: Double, time: Double): Double {
        var v = 0.0
        for (h in amplitudes.indices) {
            val f = frequency * (h + 1)
            if (f > 8000) break
            v += amplitudes[h] * kotlin.math.sin(2 * Math.PI * f * time + phases[h])
        }
        return v
    }

    /** A plucked note [since] seconds after the pluck: higher harmonics die away faster. */
    fun pluck(frequency: Double, since: Double): Double {
        if (since < 0) return 0.0
        var v = 0.0
        for (h in amplitudes.indices) {
            val f = frequency * (h + 1)
            if (f > 8000) break
            v += amplitudes[h] * kotlin.math.exp(-since * (1.2 + 0.5 * h)) * kotlin.math.sin(2 * Math.PI * f * since + phases[h])
        }
        return v
    }
}
