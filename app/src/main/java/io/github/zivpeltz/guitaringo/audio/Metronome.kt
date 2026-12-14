package io.github.zivpeltz.guitaringo.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Renders metronome clicks into sample buffers, starting every click on the exact sample its beat
 * falls on, so the tempo never drifts. Pure Kotlin for unit tests; [Metronome] plays it.
 *
 * The clicks are short high pings (2.4 and 3.2 kHz). [OnsetDetector] only looks below 1.5 kHz, so
 * the microphone hearing the phone's own metronome doesn't count as a strum.
 */
class ClickTrack(val sampleRate: Int) {
    data class Beat(val index: Int, val inBar: Int, val sample: Long)

    /** Takes effect from the next beat. */
    @Volatile var bpm: Double = 80.0
    @Volatile var beatsPerBar: Int = 4
    @Volatile var accent: Boolean = true
    /** Clicks stop after this many beats; null keeps going. */
    @Volatile var maxBeats: Int? = null

    private val accentClick = click(ACCENT_HZ, 1.0)
    private val beatClick = click(BEAT_HZ, 0.7)
    private var position = 0L
    private var nextBeat = 0.0
    private var inBar = 0
    private var current: FloatArray? = null
    private var currentAt = 0
    private val beats = ArrayList<Beat>()

    fun reset() {
        position = 0
        nextBeat = 0.0
        inBar = 0
        current = null
        synchronized(beats) { beats.clear() }
    }

    fun render(out: FloatArray, count: Int = out.size) {
        for (i in 0 until count) {
            if (position >= nextBeat) {
                val n = synchronized(beats) { beats.size }
                val limit = maxBeats
                if (limit == null || n < limit) {
                    if (inBar >= beatsPerBar) inBar = 0
                    synchronized(beats) { beats += Beat(n, inBar, position) }
                    current = if (accent && inBar == 0) accentClick else beatClick
                    currentAt = 0
                    inBar++
                }
                nextBeat += sampleRate * 60.0 / bpm
            }
            val c = current
            out[i] = if (c != null && currentAt < c.size) c[currentAt++] else 0f
            position++
        }
    }

    /** The latest beat that started at or before [sample], or null if none has. */
    fun beatAt(sample: Long): Beat? = synchronized(beats) {
        var lo = 0
        var hi = beats.size - 1
        var found: Beat? = null
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (beats[mid].sample <= sample) {
                found = beats[mid]
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        found
    }

    private fun click(freq: Double, gain: Double): FloatArray {
        val n = (CLICK_SECONDS * sampleRate).toInt()
        val attack = (0.004 * sampleRate).toInt()
        val fade = (0.01 * sampleRate).toInt()
        return FloatArray(n) { i ->
            val t = i.toDouble() / sampleRate
            var env = exp(-t / 0.012)
            if (i < attack) env *= 0.5 - 0.5 * cos(PI * i / attack)
            if (i > n - fade) env *= 0.5 - 0.5 * cos(PI * (n - i) / fade)
            (gain * 0.8 * env * sin(2 * PI * freq * t)).toFloat()
        }
    }

    companion object {
        const val ACCENT_HZ = 3200.0
        const val BEAT_HZ = 2400.0
        const val CLICK_SECONDS = 0.06
    }
}

/** Streams a [ClickTrack] to the speaker on its own high-priority thread. */
class Metronome(val sampleRate: Int = 44_100) {
    val clicks = ClickTrack(sampleRate)
    @Volatile private var running = false
    @Volatile private var track: AudioTrack? = null
    private var thread: Thread? = null

    /** System.nanoTime() when the first sample was handed to the speaker. */
    var startedAtNanos = 0L
        private set

    val isRunning: Boolean get() = running

    fun start(bpm: Double, beatsPerBar: Int, accent: Boolean = true, maxBeats: Int? = null) {
        stop()
        clicks.reset()
        clicks.bpm = bpm
        clicks.beatsPerBar = beatsPerBar
        clicks.accent = accent
        clicks.maxBeats = maxBeats
        val minBuffer = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(maxOf(minBuffer, sampleRate / 10 * 2))
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
        track = t
        running = true
        t.play()
        startedAtNanos = System.nanoTime()
        thread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val floats = FloatArray(CHUNK)
            val shorts = ShortArray(CHUNK)
            while (running) {
                clicks.render(floats)
                for (i in 0 until CHUNK) shorts[i] = (floats[i] * 32767).toInt().toShort()
                var offset = 0
                while (offset < CHUNK && running) {
                    val written = t.write(shorts, offset, CHUNK - offset)
                    if (written < 0) {
                        running = false
                        break
                    }
                    offset += written
                }
            }
        }, "metronome").apply { start() }
    }

    fun stop() {
        running = false
        val t = track ?: return
        track = null
        runCatching {
            t.pause()
            t.flush()
        }
        thread?.join(300)
        thread = null
        t.release()
    }

    /** Samples the speaker has played since [start]. */
    fun playedFrames(): Long {
        val t = track ?: return 0
        val head = runCatching { t.playbackHeadPosition.toLong() and 0xFFFFFFFFL }.getOrDefault(0L)
        val elapsed = (System.nanoTime() - startedAtNanos) * sampleRate / 1_000_000_000L
        // A few devices (and emulators without sound) never move the play head: fall back to the clock.
        return if (head == 0L && elapsed > sampleRate / 2) elapsed else head
    }

    /** The beat being heard right now, or null before the first click. */
    fun currentBeat(): ClickTrack.Beat? = if (running) clicks.beatAt(playedFrames()) else null

    private companion object {
        const val CHUNK = 256
    }
}
