package io.github.zivpeltz.guitaringo.ui.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
    val vm = viewModel(key = lessonId) {
        LessonViewModel(lessonId, container.curriculum, container.progress)
    }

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
                LinearProgressIndicator(
                    progress = { ui.progress },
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
        is Exercise.Changes -> ChangesExercise(
            exercise = exercise,
            chords = chords,
            loadBest = { a, b -> vm.bestChanges(a, b) },
            onSave = { count -> vm.submitChanges(exercise.chords[0], exercise.chords[1], count, exercise.seconds) },
            onSkip = { vm.submit(true) },
        )
    }
}

@Composable
private fun FinishedScreen(ui: LessonUi.Finished, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (ui.mistakes == 0) "🎉" else "🎸", style = MaterialTheme.typography.displayLarge)
        Text("Lesson complete!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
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
        ui.personalBests.forEach {
            Text("🏆 New best! $it", textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("Continue")
        }
        Spacer(Modifier.width(1.dp))
    }
}
