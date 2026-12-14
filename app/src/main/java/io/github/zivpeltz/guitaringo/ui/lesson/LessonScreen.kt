package io.github.zivpeltz.guitaringo.ui.lesson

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
                val progress by animateFloatAsState(ui.progress, label = "lesson progress")
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.weight(1f).height(10.dp).padding(end = 12.dp),
                )
            }
            if (ui.isRetry) {
                Text(
                    "Let's try this one again",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
            // Keying on step resets each exercise's remembered state (selection, timers).
            key(ui.step) {
                Box(Modifier.weight(1f)) {
                    ExerciseContent(ui.exercise, vm)
                }
            }
        }
    }
}

@Composable
private fun ExerciseContent(exercise: Exercise, vm: LessonViewModel) {
    val chords = vm.chords
    when (exercise) {
        is Exercise.Info -> InfoExercise(exercise) { vm.submit(true) }
        is Exercise.LearnChord -> LearnChordExercise(exercise, chords) { vm.submit(true) }
        is Exercise.Choice -> ChoiceExercise(exercise) { vm.submit(it) }
        is Exercise.IdentifyChord -> IdentifyChordExercise(exercise, chords) { vm.submit(it) }
        is Exercise.FindDiagram -> FindDiagramExercise(exercise, chords) { vm.submit(it) }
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
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val emoji = when {
            ui.exam && ui.passed -> "🏆"
            ui.exam -> "📝"
            perfect -> "🎉"
            else -> "🎸"
        }
        Text(emoji, style = MaterialTheme.typography.displayLarge)
        Text(ui.headline, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (ui.exam && !ui.passed) {
            Text(
                "You made ${ui.mistakes} mistakes; the exam needs ${Lesson.MAX_EXAM_MISTAKES} or fewer. " +
                    "Go over the lessons that tripped you up, then try again. Your XP still counts.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            "+${ui.xp} XP",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        if (ui.gradable > 0) {
            val text = if (ui.mistakes == 0) "Perfect: no mistakes" else
                "${ui.gradable - ui.mistakes} of ${ui.gradable} right first time"
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
        ui.day?.let { day ->
            val streak = "${day.streak} ${if (day.streak == 1) "day" else "days"}"
            if (day.goalJustMet) {
                Text(
                    "🔥 Daily goal done! Streak: $streak",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            } else if (day.todaySeconds >= day.goalSeconds) {
                Text("🔥 Goal already met today · $streak streak", style = MaterialTheme.typography.bodyLarge)
            } else {
                val done = (day.todaySeconds / 60).coerceAtMost(day.goalSeconds / 60)
                Text("Today: $done of ${day.goalSeconds / 60} minutes", style = MaterialTheme.typography.bodyLarge)
                LinearProgressIndicator(
                    progress = { (day.todaySeconds.toFloat() / day.goalSeconds).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                )
            }
        }
        ui.personalBests.forEach {
            Text("🏆 New best! $it", textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        }
        ui.newAchievements.forEach {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(it.emoji, style = MaterialTheme.typography.headlineMedium)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text("Achievement unlocked: ${it.title}", fontWeight = FontWeight.Bold)
                        Text(it.description, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("Continue")
        }
    }
        if (celebrated) Confetti()
    }
}
