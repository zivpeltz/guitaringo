package io.github.zivpeltz.guitaringo.ui.settings

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.zivpeltz.guitaringo.audio.Chroma
import io.github.zivpeltz.guitaringo.audio.ChordMatcher
import io.github.zivpeltz.guitaringo.audio.ClipBuffer
import io.github.zivpeltz.guitaringo.audio.Fft
import io.github.zivpeltz.guitaringo.audio.OnsetDetector
import io.github.zivpeltz.guitaringo.audio.PitchReader
import io.github.zivpeltz.guitaringo.audio.StrumListener
import io.github.zivpeltz.guitaringo.audio.Wav
import io.github.zivpeltz.guitaringo.data.AppContainer
import io.github.zivpeltz.guitaringo.domain.ChordTheory
import io.github.zivpeltz.guitaringo.domain.Tuning
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.ChunkyButton
import io.github.zivpeltz.guitaringo.ui.components.ChunkyOutlineButton
import io.github.zivpeltz.guitaringo.ui.components.FunCard
import io.github.zivpeltz.guitaringo.ui.components.KeepScreenOn
import io.github.zivpeltz.guitaringo.ui.components.Pip
import io.github.zivpeltz.guitaringo.ui.components.PipMood
import io.github.zivpeltz.guitaringo.ui.components.ProgressPill
import io.github.zivpeltz.guitaringo.ui.components.SpeechBubble
import io.github.zivpeltz.guitaringo.ui.components.rememberMicPermission
import io.github.zivpeltz.guitaringo.ui.components.retain
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.roundToInt

/**
 * Listens to the mic and shows everything the app's audio features use: loudness, the note the
 * tuner hears, the 12 note-class bars chord checks compare, the closest chord, and each strum the
 * rhythm scorer would count. Can save the last 5 seconds as a WAV file for bug reports.
 */
private class MicTest(private val container: AppContainer, private val scope: CoroutineScope) {
    var running by mutableStateOf(false)
        private set
    var levelDb by mutableFloatStateOf(-90f)
        private set
    var note by mutableStateOf<String?>(null)
        private set
    var hz by mutableStateOf<Double?>(null)
        private set
    var chroma by mutableStateOf(DoubleArray(12))
        private set
    var chord by mutableStateOf<Pair<String, Double>?>(null)
        private set
    var lastChordStrum by mutableStateOf<String?>(null)
        private set
    var strums by mutableIntStateOf(0)
        private set
    /** Times (ms, SystemClock-like) of recent strums, for the blips. */
    val blips = mutableListOf<Long>()
    var blipVersion by mutableLongStateOf(0)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var savedTo by mutableStateOf<String?>(null)
        private set

    private var job: Job? = null
    private var clip: ClipBuffer? = null
    private var rate = 44_100

    fun start() {
        if (job?.isActive == true) return
        error = null
        running = true
        job = scope.launch {
            val chords = container.curriculum.get().chords
            val matcher = ChordMatcher(chords)
            val input = container.audioInput()
            rate = input.sampleRate
            val buffer = ClipBuffer(HOP, 5.0, input.sampleRate).also { clip = it }
            val onsets = OnsetDetector(input.sampleRate)
            val pitch = PitchReader(input.sampleRate)
            val strumListener = StrumListener(input.sampleRate)
            val fft = Fft(FRAME)
            var hop = 0L
            input.frames(FRAME, HOP)
                .map { frame ->
                    hop++
                    buffer.add(frame)
                    val update = Update()
                    var e = 0.0
                    for (i in frame.size - HOP until frame.size) e += frame[i] * frame[i]
                    val rms = kotlin.math.sqrt(e / HOP)
                    update.db = if (rms > 0) (20 * log10(rms)).toFloat() else -90f
                    update.onset = onsets.process(frame.copyOfRange(frame.size - OnsetDetector.FRAME, frame.size)) != null
                    if (hop % (PitchReader.HOP / HOP) == 0L) {
                        update.pitch = pitch.read(frame.copyOfRange(frame.size - PitchReader.FRAME, frame.size)) ?: Double.NaN
                    }
                    if (hop % (StrumListener.HOP / HOP) == 0L) {
                        val c = Chroma.normalize(Chroma.fromSpectrum(fft.magnitudes(frame), input.sampleRate, FRAME))
                        update.chroma = c
                        update.best = if (rms > 0.004) matcher.rank(c).first() else null
                        strumListener.process(frame)?.let { update.strumChord = matcher.rank(it).first().first }
                    }
                    update
                }
                .flowOn(Dispatchers.Default)
                .catch { error = it.message ?: "Microphone unavailable" }
                .collect { u ->
                    levelDb = u.db
                    u.pitch?.let { p ->
                        if (p.isNaN()) {
                            note = null
                            hz = null
                        } else {
                            hz = p
                            note = Tuning.noteName(Tuning.frequencyToMidi(p).roundToInt())
                        }
                    }
                    u.chroma?.let { chroma = it; chord = u.best }
                    u.strumChord?.let { lastChordStrum = it }
                    if (u.onset) {
                        strums++
                        val t = System.currentTimeMillis()
                        blips.removeAll { t - it > 4000 }
                        blips += t
                        blipVersion++
                    }
                }
            running = false
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        running = false
        levelDb = -90f
    }

    fun saveClip(context: Context) {
        val samples = clip?.snapshot() ?: return
        scope.launch {
            savedTo = withContext(Dispatchers.IO) {
                runCatching {
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                    val file = File(context.getExternalFilesDir("recordings"), "mic-test-$stamp.wav")
                    Wav.write(file, samples, rate)
                    "Saved ${file.name} (in Android/data/${context.packageName}/files/recordings)"
                }.getOrElse { "Couldn't save: ${it.message}" }
            }
        }
    }

    private class Update {
        var db = -90f
        var onset = false
        var pitch: Double? = null
        var chroma: DoubleArray? = null
        var best: Pair<String, Double>? = null
        var strumChord: String? = null
    }

    companion object {
        const val FRAME = StrumListener.FRAME
        const val HOP = OnsetDetector.HOP
    }
}

@Composable
fun MicTestScreen(onBack: () -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val mic = rememberMicPermission()
    val test = retain(onLeave = { it.stop() }) { scope -> MicTest(container, scope) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { test.stop() }
    KeepScreenOn(test.running)
    var chords by remember { mutableStateOf<Map<String, io.github.zivpeltz.guitaringo.data.curriculum.Chord>>(emptyMap()) }
    LaunchedEffect(Unit) { chords = container.curriculum.get().chords }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Test the microphone", style = MaterialTheme.typography.headlineSmall)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pip(if (test.running) PipMood.Wow else PipMood.Happy, size = 64.dp)
            SpeechBubble(
                if (test.running) "I'm listening! Play single notes, then strum some chords."
                else "Let's see what I can hear from your guitar.",
                Modifier.weight(1f),
            )
        }
        if (!mic.granted) {
            ChunkyButton("Allow the microphone", leading = "🎤", onClick = mic.request)
            return@Column
        }
        if (test.running) ChunkyOutlineButton("Stop listening", onClick = { test.stop() })
        else ChunkyButton("Start listening", leading = "🎤", onClick = { test.start() })
        test.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        FunCard(spacing = 8.dp) {
            Text("Loudness", style = MaterialTheme.typography.titleMedium)
            // -60 dB (very quiet) to 0 dB (as loud as the mic goes).
            ProgressPill(((test.levelDb + 60f) / 60f).coerceIn(0f, 1f), color = if (test.levelDb > -6) Fun.colors.bad else Fun.colors.good)
            Text(
                "${test.levelDb.roundToInt()} dB · " + when {
                    test.levelDb < -50 -> "quiet room"
                    test.levelDb > -6 -> "very loud: move the phone back a bit"
                    else -> "good"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        FunCard(spacing = 4.dp) {
            Text("Note (what the tuner hears)", style = MaterialTheme.typography.titleMedium)
            Text(test.note ?: "–", style = MaterialTheme.typography.displaySmall)
            Text(
                test.hz?.let { "%.1f Hz".format(it) } ?: "Play one string at a time",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        FunCard(spacing = 8.dp) {
            Text("Notes in the sound (what chord checks use)", style = MaterialTheme.typography.titleMedium)
            ChromaBars(test.chroma)
            val best = test.chord
            Text(
                if (best == null) "Strum a chord to see the closest match" else
                    "Sounds most like ${chords[best.first]?.name ?: best.first} (${(best.second * 100).roundToInt()}% match)",
                style = MaterialTheme.typography.bodyMedium,
            )
            test.lastChordStrum?.let {
                Text("Last strum heard as: ${chords[it]?.name ?: it}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        FunCard(spacing = 8.dp) {
            Text("Strums (what the rhythm score counts)", style = MaterialTheme.typography.titleMedium)
            StrumBlips(test.blips, test.blipVersion, test.running)
            Text("${test.strums} strums heard", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        FunCard(spacing = 8.dp) {
            Text("Share a recording", style = MaterialTheme.typography.titleMedium)
            Text(
                "Something not detected right? Save the last 5 seconds as a sound file on your phone and attach it to a " +
                    "bug report. Nothing is uploaded by the app.",
                style = MaterialTheme.typography.bodySmall,
            )
            ChunkyOutlineButton("Save the last 5 seconds", enabled = test.running, onClick = { test.saveClip(context) })
            test.savedTo?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun ChromaBars(chroma: DoubleArray) {
    val bar = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val peak = chroma.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    Column {
        Canvas(
            Modifier.fillMaxWidth().height(90.dp).semantics {
                contentDescription = "Strongest notes: " + chroma.indices.sortedByDescending { chroma[it] }.take(3)
                    .joinToString { ChordTheory.NOTE_NAMES[it] }
            },
        ) {
            val w = size.width / 12
            for (i in 0 until 12) {
                val h = (chroma[i] / peak).toFloat().coerceIn(0f, 1f) * size.height
                drawRoundRect(track, Offset(i * w + w * 0.15f, 0f), Size(w * 0.7f, size.height), CornerRadius(w * 0.3f))
                if (h > 1f) drawRoundRect(bar, Offset(i * w + w * 0.15f, size.height - h), Size(w * 0.7f, h), CornerRadius(w * 0.3f))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            ChordTheory.NOTE_NAMES.forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

/** Strums as dots sliding left across the last four seconds. */
@Composable
private fun StrumBlips(blips: MutableList<Long>, version: Long, running: Boolean) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(running) {
        while (running) {
            withFrameMillis { now = System.currentTimeMillis() }
        }
    }
    val dot = Fun.colors.sun
    val line = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(36.dp)) {
        version // read so new strums redraw
        drawLine(line, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 3f)
        blips.filter { now - it <= 4000 }.forEach { t ->
            val x = size.width * (1f - (now - t) / 4000f)
            drawCircle(dot, size.height * 0.3f, Offset(x, size.height / 2))
        }
    }
}
