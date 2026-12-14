package io.github.zivpeltz.guitaringo.ui.lesson

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.zivpeltz.guitaringo.audio.PitchReader
import io.github.zivpeltz.guitaringo.data.AppContainer
import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import io.github.zivpeltz.guitaringo.data.curriculum.NotePosition
import io.github.zivpeltz.guitaringo.domain.NoteFollower
import io.github.zivpeltz.guitaringo.domain.Tuning
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.MicPermissionCard
import io.github.zivpeltz.guitaringo.ui.components.rememberMicPermission
import io.github.zivpeltz.guitaringo.ui.components.retain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Listens to single notes and follows the player through [notes]. */
class NoteListener(private val container: AppContainer, private val scope: CoroutineScope, private val notes: List<NotePosition>) {
    private var follower = NoteFollower(notes.map { it.midi })
    var index by mutableIntStateOf(0)
        private set
    var heard by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    val done: Boolean get() = index >= notes.size
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true || done) return
        job = scope.launch {
            val input = container.audioInput()
            val reader = PitchReader(input.sampleRate)
            input.frames(PitchReader.FRAME, PitchReader.HOP)
                .map { frame -> reader.read(frame)?.let(Tuning::frequencyToMidi) }
                .flowOn(Dispatchers.Default)
                .catch { error = it.message ?: "Microphone unavailable" }
                .collect { midi ->
                    heard = midi?.let { Tuning.noteName(it.roundToInt()) }
                    if (follower.update(midi)) index = follower.index
                    if (follower.done) stop()
                }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        heard = null
    }

    /** "I played it": move on when the mic missed a note. */
    fun skipNote() {
        follower.skip()
        index = follower.index
        if (done) stop()
    }

    fun restart() {
        follower = NoteFollower(notes.map { it.midi })
        index = 0
    }
}

fun stringName(string: Int) = when (string) {
    6 -> "low E"
    1 -> "high E"
    else -> listOf("", "", "B", "G", "D", "A")[string]
} + " string"

fun noteLabel(n: NotePosition) = "${stringName(n.string)}, " + (if (n.fret == 0) "open" else "fret ${n.fret}") +
    " (" + Tuning.noteName(n.midi).dropLast(1) + ")"

/** Guitar tab: six lines (high E on top) with fret numbers; [current] is highlighted. */
@Composable
fun TabStaff(notes: List<NotePosition>, current: Int, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val ink = MaterialTheme.colorScheme.onSurface
    val line = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    // Painted behind fret numbers so the string line doesn't run through them.
    val hole = MaterialTheme.colorScheme.background
    val perRow = 8
    val rows = notes.chunked(perRow)
    Column(
        modifier.semantics {
            contentDescription = notes.getOrNull(current)?.let { "Note ${current + 1} of ${notes.size}: ${noteLabel(it)}" } ?: "All notes played"
        },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rows.forEachIndexed { r, row ->
            Canvas(Modifier.fillMaxWidth().height(96.dp)) {
                val gap = size.height / 7
                val left = 22.dp.toPx()
                val step = (size.width - left) / perRow
                val labels = listOf("e", "B", "G", "D", "A", "E")
                for (s in 0 until 6) {
                    val y = gap * (s + 1)
                    drawLine(line, Offset(left, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    val label = measurer.measure(labels[s], TextStyle(fontSize = 11.sp, color = ink.copy(alpha = 0.6f)))
                    drawText(label, topLeft = Offset(0f, y - label.size.height / 2f))
                }
                row.forEachIndexed { i, n ->
                    val index = r * perRow + i
                    val x = left + step * (i + 0.5f)
                    val y = gap * n.string // string 1 = top line
                    val isCurrent = index == current
                    val color = when {
                        isCurrent -> onAccent
                        index < current -> ink.copy(alpha = 0.35f)
                        else -> ink
                    }
                    val text = measurer.measure(
                        "${n.fret}",
                        TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = color),
                    )
                    val radius = maxOf(text.size.width, text.size.height) / 2f + 3.dp.toPx()
                    drawCircle(if (isCurrent) accent else hole, if (isCurrent) radius else radius * 0.85f, Offset(x, y))
                    drawText(text, topLeft = Offset(x - text.size.width / 2f, y - text.size.height / 2f))
                }
            }
        }
    }
}

@Composable
fun PlayNotesExercise(e: Exercise.PlayNotes, onDone: () -> Unit, onSkip: () -> Unit) {
    val container = appContainer()
    val notes = e.positions
    val listener = retain(onLeave = { it.stop() }) { scope -> NoteListener(container, scope, notes) }
    val mic = rememberMicPermission()
    if (mic.granted) {
        LifecycleResumeEffect(Unit) {
            listener.start()
            onPauseOrDispose { listener.stop() }
        }
    }
    ExerciseLayout(
        bottom = {
            if (listener.done) {
                PrimaryButton("Continue", onClick = onDone)
            } else {
                OutlinedButton(onClick = { listener.skipNote() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("I played it: next note")
                }
                TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
            }
        },
    ) {
        Text("Play the notes", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(e.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(e.text, style = MaterialTheme.typography.bodyLarge)
        TabStaff(notes, listener.index, Modifier.fillMaxWidth())
        if (listener.done) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "✓ All ${notes.size} notes played!",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            TextButton(onClick = { listener.restart(); if (mic.granted) listener.start() }) { Text("Play it again") }
        } else {
            Text(
                "Next: " + noteLabel(notes[listener.index]),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text("${listener.index} of ${notes.size} played", style = MaterialTheme.typography.bodyMedium)
            if (mic.granted) {
                Text(
                    listener.heard?.let { "Hearing: $it" } ?: "Listening…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                listener.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } else {
                MicPermissionCard(onAllow = mic.request, purpose = "hear each note you play")
            }
        }
    }
}
