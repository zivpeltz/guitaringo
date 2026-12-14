package io.github.zivpeltz.guitaringo.ui.practice

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.zivpeltz.guitaringo.data.AppContainer
import io.github.zivpeltz.guitaringo.data.streakFor
import io.github.zivpeltz.guitaringo.domain.AchievementDef
import io.github.zivpeltz.guitaringo.ui.appContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SavedPractice(
    val seconds: Int,
    val xp: Int,
    val goalJustMet: Boolean,
    val streak: Int,
    val achievements: List<AchievementDef>,
)

/** A stopwatch that keeps counting while the app is in the background. */
class PracticeTimerViewModel(private val container: AppContainer) : ViewModel() {
    var running by mutableStateOf(false)
        private set
    var saved by mutableStateOf<SavedPractice?>(null)
        private set
    private var accumulatedMs = 0L
    private var startedAt = 0L

    fun elapsedMs(): Long = accumulatedMs + if (running) SystemClock.elapsedRealtime() - startedAt else 0

    fun toggle() {
        if (running) accumulatedMs = elapsedMs() else startedAt = SystemClock.elapsedRealtime()
        running = !running
    }

    fun reset() {
        running = false
        accumulatedMs = 0
    }

    fun save() {
        val seconds = (elapsedMs() / 1000).toInt().coerceAtMost(MAX_SESSION_SECONDS)
        running = false
        accumulatedMs = seconds * 1000L
        container.appScope.launch {
            val settings = container.settings.current()
            val (xp, outcome) = container.progress.recordFreePractice(seconds, settings.goalSeconds)
            val streak = streakFor(container.progress.days.first(), settings.goalSeconds).current
            val curriculum = container.curriculum.get()
            val achievements = container.progress.unlockAchievements(curriculum, settings.goalSeconds)
            withContext(Dispatchers.Main) {
                saved = SavedPractice(seconds, xp, outcome.goalJustMet, streak, achievements)
            }
        }
    }

    companion object {
        /** A session longer than this was probably a timer left running. */
        const val MAX_SESSION_SECONDS = 3 * 60 * 60
    }
}

fun minutes(n: Int) = if (n == 1) "1 minute" else "$n minutes"

@Composable
fun PracticeTimerScreen(onClose: () -> Unit) {
    val container = appContainer()
    val vm = viewModel { PracticeTimerViewModel(container) }
    var elapsed by remember { mutableLongStateOf(vm.elapsedMs()) }
    LaunchedEffect(vm.running) {
        while (true) {
            elapsed = vm.elapsedMs()
            if (!vm.running) break
            delay(250)
        }
    }
    val view = LocalView.current
    DisposableEffect(vm.running) {
        view.keepScreenOn = vm.running
        onDispose { view.keepScreenOn = false }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close timer") }
            Text("Practice timer", style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val saved = vm.saved
            if (saved == null) {
                val total = elapsed / 1000
                Text(
                    "%d:%02d:%02d".format(total / 3600, total / 60 % 60, total % 60),
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Time any practice: a video lesson, songs, scales. It counts towards your daily goal, and you earn 1 XP per minute.",
                    textAlign = TextAlign.Center,
                )
                Button(onClick = vm::toggle, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(if (vm.running) "Pause" else if (elapsed == 0L) "Start" else "Resume")
                }
                if (elapsed > 0) {
                    OutlinedButton(
                        onClick = vm::save,
                        enabled = elapsed >= 60_000,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text(if (elapsed >= 60_000) "Finish and save" else "Save (after 1 minute)") }
                    TextButton(onClick = vm::reset) { Text("Reset") }
                }
            } else {
                Text("🎸", style = MaterialTheme.typography.displayLarge)
                Text("Saved " + minutes(saved.seconds / 60), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("+${saved.xp} XP", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
                if (saved.goalJustMet) {
                    Text("🔥 Daily goal done! Streak: ${saved.streak}", style = MaterialTheme.typography.titleMedium)
                }
                saved.achievements.forEach {
                    Text("${it.emoji} Achievement unlocked: ${it.title}", textAlign = TextAlign.Center)
                }
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Done") }
            }
        }
    }
}
