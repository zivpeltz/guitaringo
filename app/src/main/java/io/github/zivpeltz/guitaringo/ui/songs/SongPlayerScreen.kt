package io.github.zivpeltz.guitaringo.ui.songs

import androidx.compose.foundation.layout.Box
import io.github.zivpeltz.guitaringo.domain.XpRules
import io.github.zivpeltz.guitaringo.ui.components.Confetti
import io.github.zivpeltz.guitaringo.ui.components.rememberFeedback
import io.github.zivpeltz.guitaringo.ui.components.retain
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.data.curriculum.Curriculum
import io.github.zivpeltz.guitaringo.data.streakFor
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.MicPermission
import io.github.zivpeltz.guitaringo.ui.components.rememberMicPermission
import io.github.zivpeltz.guitaringo.ui.practice.minutes
import io.github.zivpeltz.guitaringo.ui.rhythm.BarChart
import io.github.zivpeltz.guitaringo.ui.rhythm.ListenToggle
import io.github.zivpeltz.guitaringo.ui.rhythm.PlayAlongController.Phase
import io.github.zivpeltz.guitaringo.ui.rhythm.PlayAlongStage
import io.github.zivpeltz.guitaringo.ui.rhythm.RhythmResultCard
import io.github.zivpeltz.guitaringo.ui.rhythm.rememberPlayAlong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class SongSaved(val seconds: Int, val xp: Int, val completed: Boolean, val goalJustMet: Boolean, val streak: Int)

/** What the song screen keeps through rotation, besides the player. */
private class SongSession {
    var saved by mutableStateOf<SongSaved?>(null)
    var savedRun = 0
}

@Composable
fun SongPlayerScreen(songId: String, onBack: () -> Unit) {
    val container = appContainer()
    var curriculum by remember { mutableStateOf<Curriculum?>(null) }
    LaunchedEffect(Unit) { curriculum = container.curriculum.get() }
    val c = curriculum ?: return
    val song = c.songs.firstOrNull { it.id == songId } ?: return
    val player = rememberPlayAlong()
    val mic: MicPermission = rememberMicPermission()
    var listen by rememberSaveable { mutableStateOf(true) }
    var bpm by rememberSaveable { mutableIntStateOf(song.bpm) }
    val session = retain { SongSession() }
    val feedback = rememberFeedback()

    // Save each finished run once (even if the screen was rotated meanwhile).
    LaunchedEffect(player.runs) {
        if (player.runs == session.savedRun) return@LaunchedEffect
        session.savedRun = player.runs
        val seconds = player.playedSeconds
        val completed = player.completed
        if (seconds < MIN_SAVED_SECONDS && !completed) return@LaunchedEffect
        if (completed) feedback.celebrate()
        val percent = player.result?.percent
        container.appScope.launch {
            val settings = container.settings.current()
            val (xp, outcome) = container.progress.recordSong(song.id, seconds, completed, percent, settings.goalSeconds)
            val streak = streakFor(container.progress.days.first(), settings.goalSeconds).current
            container.progress.unlockAchievements(c, settings.goalSeconds)
            withContext(Dispatchers.Main) { session.saved = SongSaved(seconds, xp, completed, outcome.goalJustMet, streak) }
        }
    }
    val saved = session.saved

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Column {
                Text(song.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(song.credit, style = MaterialTheme.typography.bodySmall)
            }
        }
        when (player.phase) {
            Phase.Ready -> {
                Text("Strum once on every beat. A bar of clicks counts you in.", style = MaterialTheme.typography.bodyLarge)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(onClick = { bpm = (bpm - 4).coerceAtLeast(40) }) { Icon(Icons.Filled.Remove, contentDescription = "Slower") }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(110.dp)) {
                        Text("$bpm", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Text("BPM · ${song.beatsPerBar} per bar", style = MaterialTheme.typography.labelMedium)
                    }
                    FilledTonalIconButton(onClick = { bpm = (bpm + 4).coerceAtMost(160) }) { Icon(Icons.Filled.Add, contentDescription = "Faster") }
                }
                ListenToggle(mic, listen) { listen = it }
                Button(
                    onClick = {
                        session.saved = null
                        player.start(song.bars.size * song.beatsPerBar, bpm, song.beatsPerBar, listen && mic.granted)
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Start") }
                BarChart(song.bars)
            }
            Phase.CountIn, Phase.Playing -> {
                PlayAlongStage(player, song.bars, song.beatsPerBar, c.chords)
                OutlinedButton(onClick = { player.stopEarly() }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Stop") }
            }
            Phase.Done -> {
                if (player.completed) {
                    Text("🎵 Song complete!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                RhythmResultCard(player.result, player.listened)
                saved?.let { s ->
                    Text(
                        "Saved ${minutes(s.seconds / 60).takeIf { s.seconds >= 60 } ?: "${s.seconds} seconds"} of practice · +${s.xp} XP" +
                            (if (s.completed) " (incl. ${XpRules.SONG_COMPLETE} for finishing)" else "") +
                            if (s.goalJustMet) "\n🔥 Daily goal done! Streak: ${s.streak}" else "",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Button(onClick = { player.reset() }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Play again") }
                OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Back to songs") }
            }
        }
    }
        if (player.phase == Phase.Done && player.completed) Confetti()
    }
}

private const val MIN_SAVED_SECONDS = 15
