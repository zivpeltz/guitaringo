package io.github.zivpeltz.guitaringo.ui.lesson

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.zivpeltz.guitaringo.audio.ChordMatcher
import io.github.zivpeltz.guitaringo.audio.ChordVerdict
import io.github.zivpeltz.guitaringo.audio.ClipBuffer
import io.github.zivpeltz.guitaringo.audio.StrumListener
import io.github.zivpeltz.guitaringo.audio.Wav
import io.github.zivpeltz.guitaringo.data.AppContainer
import io.github.zivpeltz.guitaringo.data.curriculum.Chord
import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.ChordDiagram
import io.github.zivpeltz.guitaringo.ui.components.MicPermissionCard
import io.github.zivpeltz.guitaringo.ui.components.rememberMicPermission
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

private val Green = Color(0xFF2E7D32)
private val GreenContainer = Color(0xFFDDF3DF)

/** Listens for strums and judges each one against [chordId]. Lives as long as the exercise step. */
class ChordCheckController(
    private val container: AppContainer,
    private val context: Context,
    private val scope: CoroutineScope,
    private val chordId: String,
) {
    var verdict by mutableStateOf<ChordVerdict?>(null)
        private set
    var level by mutableFloatStateOf(0f)
        private set
    var attempts by mutableIntStateOf(0)
        private set
    var passed by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            val chords = container.curriculum.get().chords
            val save = container.settings.current().saveRecordings
            val matcher = ChordMatcher(chords)
            val input = container.audioInput()
            val listener = StrumListener(input.sampleRate)
            val clip = if (save) ClipBuffer(StrumListener.HOP, 3.0, input.sampleRate) else null
            input.frames(StrumListener.FRAME, StrumListener.HOP)
                .map { frame ->
                    clip?.add(frame)
                    val chroma = listener.process(frame)
                    listener.level to chroma?.let { matcher.judge(chordId, it) }
                }
                .flowOn(Dispatchers.Default)
                .catch { error = it.message ?: "Microphone unavailable" }
                .collect { (lvl, v) ->
                    level = lvl.toFloat()
                    if (v != null) {
                        attempts++
                        verdict = v
                        if (v.correct) passed = true
                        if (clip != null) saveClip(clip.snapshot(), input.sampleRate, v)
                    }
                }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        level = 0f
    }

    private fun saveClip(samples: FloatArray, rate: Int, v: ChordVerdict) {
        scope.launch(Dispatchers.IO) {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val name = "check-${v.target}-${if (v.correct) "ok" else "miss"}-$stamp.wav"
            runCatching { Wav.write(File(context.getExternalFilesDir("recordings"), name), samples, rate) }
        }
    }
}

@Composable
fun ChordCheckExercise(e: Exercise.ChordCheck, chords: Map<String, Chord>, onDone: (passed: Boolean, skipped: Boolean) -> Unit) {
    val chord = chords.getValue(e.chord)
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val check = remember { ChordCheckController(container, context, scope, e.chord) }
    val mic = rememberMicPermission()
    if (mic.granted) {
        LifecycleResumeEffect(Unit) {
            check.start()
            onPauseOrDispose { check.stop() }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier.weight(1f).padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Chord check", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("Play ${chord.name}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            ChordDiagram(chord, Modifier.width(150.dp).align(Alignment.CenterHorizontally))
            if (!mic.granted) {
                MicPermissionCard(onAllow = mic.request, purpose = "check that your chord rings clean")
            } else {
                check.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                val v = check.verdict
                when {
                    v == null -> Text("Strum ${chord.name} once and let it ring…", style = MaterialTheme.typography.bodyLarge)
                    v.correct -> Surface(color = GreenContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Text("✓ That's ${chord.name}! Nice and clean.", color = Green, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
                    }
                    else -> Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val heard = v.soundsLike?.let { chords[it]?.name ?: it }
                            Text(
                                if (v.soundsLike != null) "Not quite: that sounded more like $heard." else "Not quite yet.",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            v.hints.forEach { Text("• $it", color = MaterialTheme.colorScheme.onErrorContainer) }
                            Text("Strum again when you're ready.", color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
                Text("Listening", style = MaterialTheme.typography.labelMedium)
                LinearProgressIndicator(
                    progress = { (check.level * 12).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                )
            }
        }
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (check.passed) {
                Button(onClick = { onDone(true, false) }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Continue") }
            } else {
                // A wrong "no" from the mic shouldn't block anyone: after two tries, trust the player.
                if (check.attempts >= 2) {
                    OutlinedButton(onClick = { onDone(true, false) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Text("I played it right")
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextButton(onClick = { onDone(false, true) }) { Text("Skip for now") }
                }
            }
        }
    }
}
