package io.github.zivpeltz.guitaringo.ui.lesson

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.data.curriculum.Chord
import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import io.github.zivpeltz.guitaringo.domain.ChordTheory
import io.github.zivpeltz.guitaringo.ui.components.ChordDiagram
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.KeepScreenOn
import io.github.zivpeltz.guitaringo.ui.components.rememberMicPermission
import io.github.zivpeltz.guitaringo.ui.components.rememberFeedback
import io.github.zivpeltz.guitaringo.ui.components.retain
import io.github.zivpeltz.guitaringo.ui.rhythm.BarChart
import io.github.zivpeltz.guitaringo.ui.rhythm.ListenToggle
import io.github.zivpeltz.guitaringo.ui.rhythm.PlayAlongController.Phase
import io.github.zivpeltz.guitaringo.ui.rhythm.PlayAlongStage
import io.github.zivpeltz.guitaringo.ui.rhythm.RhythmResultCard
import io.github.zivpeltz.guitaringo.ui.rhythm.StrumCounter
import io.github.zivpeltz.guitaringo.ui.rhythm.rememberPlayAlong
import io.github.zivpeltz.guitaringo.ui.tools.MetronomePanel
import io.github.zivpeltz.guitaringo.ui.tuner.TunerPanel
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay

private val CorrectColor = Color(0xFF2E7D32)
private val CorrectContainer = Color(0xFFDDF3DF)

/** Scrollable content with a fixed area at the bottom for buttons and feedback. */
@Composable
internal fun ExerciseLayout(
    bottom: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    // imePadding keeps the buttons above the keyboard (e.g. when typing a changes count).
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = bottom)
    }
}

@Composable
internal fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(text) }
}

@Composable
fun InfoExercise(e: Exercise.Info, onDone: () -> Unit) {
    ExerciseLayout(bottom = { PrimaryButton("Continue", onClick = onDone) }) {
        Text(e.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(e.text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun LearnChordExercise(e: Exercise.LearnChord, chords: Map<String, Chord>, onDone: () -> Unit) {
    val chord = chords.getValue(e.chord)
    ExerciseLayout(bottom = { PrimaryButton("Got it", onClick = onDone) }) {
        Text("New chord", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(chord.name, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
        ChordDiagram(chord, Modifier.width(220.dp).align(Alignment.CenterHorizontally))
        Text(
            "Strum ${chord.playedStrings} strings · ${chord.quality} · notes ${ChordTheory.noteNames(chord).joinToString(" ")}",
            style = MaterialTheme.typography.labelLarge,
        )
        Text(e.text, style = MaterialTheme.typography.bodyLarge)
    }
}

// ---- Quizzes ----

/**
 * Shared flow for every quiz: pick an option, press Check, see feedback, press Continue.
 * [T] is whatever identifies an option (an index or a chord id).
 */
@Composable
private fun <T> Quiz(
    options: List<T>,
    correct: T,
    correctLabel: String,
    explanation: String?,
    onDone: (Boolean) -> Unit,
    grid: Boolean = false,
    prompt: @Composable ColumnScope.() -> Unit,
    option: @Composable (T) -> Unit,
) {
    var selected by remember { mutableStateOf<T?>(null) }
    var checked by remember { mutableStateOf(false) }
    val feedback = rememberFeedback()
    val shuffled = remember { options.shuffled() }

    ExerciseLayout(
        bottom = {
            if (!checked) {
                PrimaryButton("Check", enabled = selected != null) {
                    checked = true
                    if (selected == correct) feedback.correct() else feedback.wrong()
                }
            } else {
                val right = selected == correct
                Surface(
                    color = if (right) CorrectContainer else MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (right) "Correct!" else "Not quite. The answer is: $correctLabel",
                            fontWeight = FontWeight.Bold,
                            color = if (right) CorrectColor else MaterialTheme.colorScheme.onErrorContainer,
                        )
                        if (explanation != null) {
                            Text(
                                explanation,
                                color = if (right) Color(0xFF1B3A1D) else MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
                PrimaryButton("Continue") { onDone(right) }
            }
        },
    ) {
        prompt()
        val card: @Composable (T, Modifier) -> Unit = { t, modifier ->
            QuizCard(
                isCorrect = t == correct,
                isSelected = t == selected,
                checked = checked,
                onClick = { if (!checked) selected = t },
                modifier = modifier,
            ) { option(t) }
        }
        if (grid) {
            shuffled.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { card(it, Modifier.weight(1f)) }
                    if (row.size == 1) Column(Modifier.weight(1f)) {}
                }
            }
        } else {
            shuffled.forEach { card(it, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun QuizCard(
    isCorrect: Boolean,
    isSelected: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val border = when {
        checked && isCorrect -> BorderStroke(3.dp, CorrectColor)
        checked && isSelected -> BorderStroke(3.dp, MaterialTheme.colorScheme.error)
        isSelected -> BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    }
    OutlinedCard(onClick = onClick, border = border, modifier = modifier) { content() }
}

@Composable
private fun OptionText(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(18.dp))
}

@Composable
fun ChoiceExercise(e: Exercise.Choice, onDone: (Boolean) -> Unit) {
    Quiz(
        options = e.options.indices.toList(),
        correct = e.answer,
        correctLabel = e.options[e.answer],
        explanation = e.explanation,
        onDone = onDone,
        prompt = { Text(e.question, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) },
        option = { OptionText(e.options[it]) },
    )
}

@Composable
fun IdentifyChordExercise(e: Exercise.IdentifyChord, chords: Map<String, Chord>, onDone: (Boolean) -> Unit) {
    Quiz(
        options = e.options,
        correct = e.chord,
        correctLabel = chords.getValue(e.chord).name,
        explanation = null,
        onDone = onDone,
        prompt = {
            Text("Which chord is this?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            ChordDiagram(chords.getValue(e.chord), Modifier.width(180.dp).align(Alignment.CenterHorizontally))
        },
        option = { OptionText(chords.getValue(it).name) },
    )
}

@Composable
fun FindDiagramExercise(e: Exercise.FindDiagram, chords: Map<String, Chord>, onDone: (Boolean) -> Unit) {
    Quiz(
        options = e.options,
        correct = e.chord,
        correctLabel = "the highlighted diagram",
        explanation = null,
        onDone = onDone,
        grid = true,
        prompt = {
            Text(
                "Which one is ${chords.getValue(e.chord).name}?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        option = { ChordDiagram(chords.getValue(it), Modifier.fillMaxWidth().padding(8.dp)) },
    )
}

// ---- Practice ----

private fun beep() {
    runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 90)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tone.release() }, 600)
    }
}

private fun formatTime(seconds: Int) = "%d:%02d".format(seconds / 60, seconds % 60)

@Composable
fun PracticeExercise(e: Exercise.Practice, onDone: () -> Unit) {
    var remaining by rememberSaveable { mutableIntStateOf(e.seconds) }
    var running by rememberSaveable { mutableStateOf(false) }
    KeepScreenOn(running)
    LaunchedEffect(running) {
        while (running && remaining > 0) {
            delay(1000)
            remaining--
        }
        if (running && remaining == 0) {
            running = false
            beep()
        }
    }

    ExerciseLayout(bottom = { PrimaryButton("I did it", onClick = onDone) }) {
        Text("Practice", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(e.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(e.text, style = MaterialTheme.typography.bodyLarge)
        if (e.tool == "tuner") {
            TunerPanel(compact = true)
            return@ExerciseLayout
        }
        if (e.tool == "metronome") {
            MetronomePanel(initialBpm = e.bpm ?: 60, compact = true)
            return@ExerciseLayout
        }
        Text(
            formatTime(remaining),
            style = MaterialTheme.typography.displayLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.align(Alignment.CenterHorizontally)) {
            OutlinedButton(onClick = {
                if (remaining == 0) remaining = e.seconds
                running = !running
            }) {
                Text(if (running) "Pause" else if (remaining == e.seconds) "Start timer" else "Resume")
            }
            if (remaining != e.seconds) {
                TextButton(onClick = { running = false; remaining = e.seconds }) { Text("Reset") }
            }
        }
    }
}

private enum class ChangesPhase { Ready, Running, Counting }

@Composable
fun ChangesExercise(
    exercise: Exercise.Changes,
    chords: Map<String, Chord>,
    loadBest: suspend (String, String) -> Int?,
    onSave: (Int) -> Unit,
    onSkip: () -> Unit,
) {
    val (a, b) = exercise.chords.map(chords::getValue)
    var phase by rememberSaveable { mutableStateOf(ChangesPhase.Ready) }
    var remaining by rememberSaveable { mutableIntStateOf(exercise.seconds) }
    var countText by rememberSaveable { mutableStateOf("") }
    var best by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) { best = loadBest(a.id, b.id) }
    KeepScreenOn(phase == ChangesPhase.Running)
    val mic = rememberMicPermission()
    var useMic by rememberSaveable { mutableStateOf(true) }
    val container = appContainer()
    val counter = retain(onLeave = { it.stop() }) { scope -> StrumCounter(container, scope) }
    LaunchedEffect(phase) {
        if (phase == ChangesPhase.Counting) {
            counter.stop()
            // Strumming once per chord: the first strum isn't a change.
            if (counter.used && countText.isEmpty()) countText = (counter.count - 1).coerceAtLeast(0).toString()
        }
        if (phase != ChangesPhase.Running) return@LaunchedEffect
        if (mic.granted && useMic) counter.start()
        while (remaining > 0) {
            delay(1000)
            remaining--
        }
        beep()
        phase = ChangesPhase.Counting
    }
    val count = countText.toIntOrNull()

    ExerciseLayout(
        bottom = {
            when (phase) {
                ChangesPhase.Ready -> {
                    PrimaryButton("Start ${formatTime(exercise.seconds)}") { phase = ChangesPhase.Running }
                    TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
                }
                ChangesPhase.Running -> OutlinedButton(
                    onClick = { phase = ChangesPhase.Counting },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Stop early") }
                ChangesPhase.Counting -> PrimaryButton("Save", enabled = count != null && count in 0..300) {
                    onSave(count!!)
                }
            }
        },
    ) {
        Text("One-minute changes", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text("${a.name} ↔ ${b.name}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(a, b).forEach { c ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(c.name, style = MaterialTheme.typography.titleLarge)
                    ChordDiagram(c, Modifier.fillMaxWidth())
                }
            }
        }
        when (phase) {
            ChangesPhase.Ready -> {
                Text(
                    "Switch between ${a.name} and ${b.name} as many times as you can, strumming once on each chord. " +
                        "Count every switch. Only count it if the chord rings clean. A beep tells you when time's up.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    best?.let { "Your best: $it per minute" } ?: "No record yet: this sets your first one.",
                    style = MaterialTheme.typography.titleMedium,
                )
                if (mic.granted) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Count my strums with the mic", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        androidx.compose.material3.Switch(checked = useMic, onCheckedChange = { useMic = it })
                    }
                } else {
                    TextButton(onClick = mic.request) { Text("🎤 Let the mic count your strums") }
                }
            }
            ChangesPhase.Running -> {
                Text(
                    formatTime(remaining),
                    style = MaterialTheme.typography.displayLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (counter.used) {
                    Text(
                        "Strums heard: ${counter.count}",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            ChangesPhase.Counting -> {
                if (counter.used) {
                    Text(
                        "The mic heard ${counter.count} strums, so about ${(counter.count - 1).coerceAtLeast(0)} changes. " +
                            "Fix the number if some weren't clean.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                counter.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Text("How many changes did you make?", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = countText,
                    onValueChange = { v -> countText = v.filter(Char::isDigit).take(3) },
                    label = { Text("Changes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (count != null && count in 0..300) onSave(count) }),
                    modifier = Modifier.fillMaxWidth(),
                )
                best?.let { Text("Your best: $it per minute") }
            }
        }
    }
}

// ---- Strum along ----

@Composable
fun StrumAlongExercise(e: Exercise.StrumAlong, chords: Map<String, Chord>, onDone: (percent: Int?) -> Unit, onSkip: () -> Unit) {
    val player = rememberPlayAlong()
    val mic = rememberMicPermission()
    var listen by rememberSaveable { mutableStateOf(true) }
    val bars = remember(e) { e.bars }
    ExerciseLayout(
        bottom = {
            when (player.phase) {
                Phase.Ready -> {
                    PrimaryButton("Start") { player.start(bars.size * e.beatsPerBar, e.bpm, e.beatsPerBar, listen && mic.granted) }
                    TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
                }
                Phase.CountIn, Phase.Playing -> OutlinedButton(
                    onClick = { player.stopEarly() },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Stop") }
                Phase.Done -> {
                    PrimaryButton("Continue") { onDone(player.result?.percent) }
                    TextButton(onClick = { player.reset() }, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
                }
            }
        },
    ) {
        Text("Strum along", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(e.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        when (player.phase) {
            Phase.Ready -> {
                Text(e.text, style = MaterialTheme.typography.bodyLarge)
                Text("${e.bpm} BPM · ${bars.size} bars · one down strum per beat", style = MaterialTheme.typography.titleSmall)
                ListenToggle(mic, listen) { listen = it }
                BarChart(bars)
            }
            Phase.CountIn, Phase.Playing -> PlayAlongStage(player, bars, e.beatsPerBar, chords)
            Phase.Done -> RhythmResultCard(player.result, player.listened)
        }
    }
}
