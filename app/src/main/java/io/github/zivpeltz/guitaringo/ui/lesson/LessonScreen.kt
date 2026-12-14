package io.github.zivpeltz.guitaringo.ui.lesson

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.remember
import io.github.zivpeltz.guitaringo.ui.components.ChunkyButton
import io.github.zivpeltz.guitaringo.ui.components.FunCard
import io.github.zivpeltz.guitaringo.ui.components.Pill
import io.github.zivpeltz.guitaringo.ui.components.Pip
import io.github.zivpeltz.guitaringo.ui.components.PipMood
import io.github.zivpeltz.guitaringo.ui.components.ProgressPill
import io.github.zivpeltz.guitaringo.ui.components.StatBubble
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import androidx.compose.runtime.getValue
import io.github.zivpeltz.guitaringo.ui.components.rememberFeedback
import io.github.zivpeltz.guitaringo.ui.components.Confetti
import io.github.zivpeltz.guitaringo.data.curriculum.Lesson
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import io.github.zivpeltz.guitaringo.ui.appContainer

@Composable
fun LessonScreen(lessonId: String, onClose: () -> Unit) {
    val container = appContainer()
    val vm = viewModel(key = lessonId) { LessonViewModel(lessonId, container) }

    when (val ui = vm.ui) {
        LessonUi.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is LessonUi.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(ui.message)
        }
        is LessonUi.Finished -> FinishedScreen(ui, onClose)
        is LessonUi.Active -> Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close lesson") }
                ProgressPill(ui.progress, Modifier.weight(1f).padding(end = 12.dp))
            }
            if (ui.isRetry) {
                Pill(
                    "↻ LET'S TRY THIS ONE AGAIN",
                    Fun.colors.badContainer,
                    Fun.colors.badInk,
                    Modifier.padding(horizontal = 24.dp),
                )
            }
            // Keying on step resets each exercise's remembered state (selection, timers).
            key(ui.step) {
                Box(Modifier.weight(1f)) {
                    ExerciseContent(ui.exercise, ui.inARow, vm)
                }
            }
        }
    }
}

@Composable
private fun ExerciseContent(exercise: Exercise, inARow: Int, vm: LessonViewModel) {
    val chords = vm.chords
    when (exercise) {
        is Exercise.Info -> InfoExercise(exercise) { vm.submit(true) }
        is Exercise.LearnChord -> LearnChordExercise(exercise, chords) { vm.submit(true) }
        is Exercise.Choice -> ChoiceExercise(exercise, inARow) { vm.submit(it) }
        is Exercise.IdentifyChord -> IdentifyChordExercise(exercise, chords, inARow) { vm.submit(it) }
        is Exercise.FindDiagram -> FindDiagramExercise(exercise, chords, inARow) { vm.submit(it) }
        is Exercise.Practice -> PracticeExercise(exercise) { vm.submit(true) }
        is Exercise.StrumAlong -> StrumAlongExercise(exercise, chords, onDone = { vm.submitRhythm(it) }, onSkip = { vm.skip() })
        is Exercise.PlayNotes -> PlayNotesExercise(exercise, onDone = { vm.submit(true) }, onSkip = { vm.skip() })
        is Exercise.ChordCheck -> ChordCheckExercise(exercise, chords) { passed, skipped ->
            if (skipped) vm.skip() else vm.submit(passed)
        }
        is Exercise.Changes -> ChangesExercise(
            exercise = exercise,
            chords = chords,
            loadBest = { a, b -> vm.bestChanges(a, b) },
            onSave = { count -> vm.submitChanges(exercise.chords[0], exercise.chords[1], count, exercise.seconds) },
            onSkip = { vm.skip() },
        )
    }
}

@Composable
private fun FinishedScreen(ui: LessonUi.Finished, onClose: () -> Unit) {
    val perfect = ui.gradable > 0 && ui.mistakes == 0
    // Celebrate a perfect run, a passed exam, a met goal or a new achievement (once the save is in).
    val celebrate = (ui.exam && ui.passed) || perfect || ui.day?.goalJustMet == true || ui.newAchievements.isNotEmpty()
    val feedback = rememberFeedback()
    var celebrated by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(celebrate, ui.day) {
        if (celebrate && ui.day != null && !celebrated) {
            celebrated = true
            feedback.celebrate()
        }
    }
    // XP counts up from zero.
    val reduce = Fun.reduceMotion
    val shownXp = remember { Animatable(if (reduce) ui.xp.toFloat() else 0f) }
    LaunchedEffect(ui.xp) { shownXp.animateTo(ui.xp.toFloat(), tween(if (reduce) 0 else 900)) }
    val f = Fun.colors
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val mood = when {
                !ui.passed -> PipMood.Thinking
                perfect || (ui.exam && ui.passed) -> PipMood.Cheer
                else -> PipMood.Happy
            }
            Box(contentAlignment = Alignment.TopEnd) {
                Pip(mood, size = 132.dp)
                if (ui.exam && ui.passed) Text("🏆", style = MaterialTheme.typography.displaySmall)
            }
            Text(ui.headline, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            ui.note?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatBubble("⚡", "+${shownXp.value.toInt()}", "XP", f.sun, Modifier.weight(1f), labelColor = f.sunInk)
                if (ui.gradable > 0) {
                    val pct = (ui.gradable - ui.mistakes).coerceAtLeast(0) * 100 / ui.gradable
                    StatBubble("🎯", "$pct%", if (perfect) "Perfect" else "Accuracy", f.good, Modifier.weight(1f))
                }
                ui.day?.let { day ->
                    StatBubble("🔥", "${day.streak}", if (day.streak == 1) "Day" else "Days", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
            }
            ui.day?.let { day ->
                FunCard(spacing = 8.dp) {
                    when {
                        day.goalJustMet -> Text("🔥 Daily goal done! Streak safe for today.", style = MaterialTheme.typography.titleMedium)
                        day.todaySeconds >= day.goalSeconds -> Text("Goal already met today. Bonus practice!", style = MaterialTheme.typography.titleMedium)
                        else -> {
                            val done = (day.todaySeconds / 60).coerceAtMost(day.goalSeconds / 60)
                            Text("Today: $done of ${day.goalSeconds / 60} minutes", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    ProgressPill((day.todaySeconds.toFloat() / day.goalSeconds).coerceIn(0f, 1f), color = f.sun)
                }
            }
            ui.personalBests.forEach {
                Text("🏅 New best! $it", textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
            }
            ui.newAchievements.forEach {
                FunCard(color = MaterialTheme.colorScheme.tertiaryContainer, border = MaterialTheme.colorScheme.tertiary, lip = MaterialTheme.colorScheme.tertiary) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(it.emoji, style = MaterialTheme.typography.headlineLarge)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text("Achievement unlocked!", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                            Text(it.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            Text(it.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            ChunkyButton("Continue", onClick = onClose)
        }
        if (celebrated) Confetti()
    }
}
