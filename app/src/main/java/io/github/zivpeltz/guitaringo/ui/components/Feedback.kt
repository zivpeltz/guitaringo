package io.github.zivpeltz.guitaringo.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.zivpeltz.guitaringo.ui.appContainer
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Short synthesized sound effects, played on a background thread. */
object Sfx {
    private const val RATE = 44_100

    private val correct by lazy { notes(listOf(880.0 to 0.0, 1318.5 to 0.08), 0.35) }
    private val wrong by lazy { notes(listOf(311.1 to 0.0, 233.1 to 0.11), 0.3) }
    private val complete by lazy { notes(listOf(523.3 to 0.0, 659.3 to 0.09, 784.0 to 0.18, 1046.5 to 0.27), 0.7) }

    fun correct() = play(correct)
    fun wrong() = play(wrong)
    fun complete() = play(complete)

    /** Soft bell-like tones: each (frequency, start in seconds), a little second harmonic, quick decay. */
    private fun notes(notes: List<Pair<Double, Double>>, seconds: Double): ShortArray {
        val out = DoubleArray((seconds * RATE).toInt())
        for ((f, start) in notes) {
            val from = (start * RATE).toInt()
            for (i in from until out.size) {
                val t = (i - from).toDouble() / RATE
                val attack = (t / 0.005).coerceAtMost(1.0)
                out[i] += attack * exp(-t * 9) * (sin(2 * PI * f * t) + 0.25 * sin(4 * PI * f * t))
            }
        }
        val peak = out.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-9)
        return ShortArray(out.size) { (out[it] / peak * 0.35 * 32767).toInt().toShort() }
    }

    private fun play(samples: ShortArray) {
        Thread {
            runCatching {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * 2)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep(samples.size * 1000L / RATE + 100)
                track.release()
            }
        }.start()
    }
}

/** Sound and vibration for answers and celebrations, following the user's settings. */
class Feedback(private val haptics: HapticFeedback, private val sound: Boolean, private val vibrate: Boolean) {
    fun correct() {
        if (sound) Sfx.correct()
        if (vibrate) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    fun wrong() {
        if (sound) Sfx.wrong()
        if (vibrate) haptics.performHapticFeedback(HapticFeedbackType.Reject)
    }

    fun celebrate() {
        if (sound) Sfx.complete()
        if (vibrate) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }
}

@Composable
fun rememberFeedback(): Feedback {
    val haptics = LocalHapticFeedback.current
    val settings by appContainer().settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val sound = settings?.soundEffects ?: true
    val vibrate = settings?.haptics ?: true
    return remember(haptics, sound, vibrate) { Feedback(haptics, sound, vibrate) }
}
