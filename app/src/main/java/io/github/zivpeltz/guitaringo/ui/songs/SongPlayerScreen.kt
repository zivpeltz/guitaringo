package io.github.zivpeltz.guitaringo.ui.songs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.data.curriculum.Curriculum
import io.github.zivpeltz.guitaringo.data.curriculum.Song
import io.github.zivpeltz.guitaringo.data.streakFor
import io.github.zivpeltz.guitaringo.domain.AchievementDef
import io.github.zivpeltz.guitaringo.domain.XpRules
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.ChipRow
import io.github.zivpeltz.guitaringo.ui.components.ChunkyButton
import io.github.zivpeltz.guitaringo.ui.components.ChunkyOutlineButton
import io.github.zivpeltz.guitaringo.ui.components.ChunkySurface
import io.github.zivpeltz.guitaringo.ui.components.Confetti
import io.github.zivpeltz.guitaringo.ui.components.FunCard
import io.github.zivpeltz.guitaringo.ui.components.MicPermission
import io.github.zivpeltz.guitaringo.ui.components.Pill
import io.github.zivpeltz.guitaringo.ui.components.RoundButton
import io.github.zivpeltz.guitaringo.ui.components.Pip
import io.github.zivpeltz.guitaringo.ui.components.PipMood
import io.github.zivpeltz.guitaringo.ui.components.rememberFeedback
import io.github.zivpeltz.guitaringo.ui.components.rememberMicPermission
import io.github.zivpeltz.guitaringo.ui.components.retain
import io.github.zivpeltz.guitaringo.ui.practice.minutes
import io.github.zivpeltz.guitaringo.ui.rhythm.BarChart
import io.github.zivpeltz.guitaringo.ui.rhythm.ListenToggle
import io.github.zivpeltz.guitaringo.ui.rhythm.PatternStrip
import io.github.zivpeltz.guitaringo.ui.rhythm.PlayAlongController.Phase
import io.github.zivpeltz.guitaringo.ui.rhythm.PlayAlongStage
import io.github.zivpeltz.guitaringo.ui.rhythm.RhythmResultCard
import io.github.zivpeltz.guitaringo.ui.rhythm.rememberPlayAlong
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class SongSaved(
    val seconds: Int,
    val xp: Int,
    val completed: Boolean,
    val goalJustMet: Boolean,
    val streak: Int,
    val achievements: List<AchievementDef>,
)

/** What the song screen keeps through rotation, besides the player. */
private class SongSession {
    var saved by mutableStateOf<SongSaved?>(null)
    var savedRun = 0
}

/** Loads a built-in song or one of the player's own charts ("my:<id>"). */
private suspend fun loadSong(container: io.github.zivpeltz.guitaringo.data.AppContainer, c: Curriculum, songId: String): Song? {
    if (songId.startsWith(Song.MY_PREFIX)) {
        val id = songId.removePrefix(Song.MY_PREFIX).toLongOrNull() ?: return null
        val my = container.progress.getMySong(id) ?: return null
        return Song.mine(my.id, my.title, my.bpm, my.beatsPerBar, my.chart)
    }
    return c.songs.firstOrNull { it.id == songId }
}

@Composable
fun SongPlayerScreen(songId: String, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val container = appContainer()
    var curriculum by remember { mutableStateOf<Curriculum?>(null) }
    var song by remember { mutableStateOf<Song?>(null) }
    var missing by remember { mutableStateOf(false) }
    LaunchedEffect(songId) {
        val c = container.curriculum.get()
        curriculum = c
        song = loadSong(container, c, songId)
        missing = song == null
    }
    if (missing) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("That song isn't here any more.", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }
    val c = curriculum ?: return
    val s = song ?: return
    SongPlayer(c, s, onBack, onEdit)
}

@Composable
private fun SongPlayer(c: Curriculum, song: Song, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val container = appContainer()
    val player = rememberPlayAlong()
    val mic: MicPermission = rememberMicPermission()
    var listen by rememberSaveable { mutableStateOf(true) }
    var bpm by rememberSaveable { mutableIntStateOf(song.bpm) }
    val pattern = song.strum
    var usePattern by rememberSaveable { mutableStateOf(pattern != null) }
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
            val unlocked = container.progress.unlockAchievements(c, settings.goalSeconds)
            withContext(Dispatchers.Main) {
                session.saved = SongSaved(seconds, xp, completed, outcome.goalJustMet, streak, unlocked)
            }
        }
    }
    val saved = session.saved
    val activePattern = pattern?.takeIf { usePattern }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Column(Modifier.weight(1f)) {
                    Text(song.title, style = MaterialTheme.typography.titleLarge)
                    Text(song.credit, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (song.mine && player.phase == Phase.Ready) {
                    val id = song.id.removePrefix(Song.MY_PREFIX).toLong()
                    TextButton(onClick = { onEdit(id) }) { Text("✏️ Edit") }
                }
            }
            when (player.phase) {
                Phase.Ready -> {
                    if (song.capo > 0) {
                        Pill("Capo on fret ${song.capo} (optional: it just suits singing)", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
                    }
                    TempoPicker(bpm, song.beatsPerBar) { bpm = it }
                    if (pattern != null) {
                        FunCard(spacing = 10.dp) {
                            Text("How to strum", style = MaterialTheme.typography.titleMedium)
                            ChipRow(
                                options = listOf(false to "↓ every beat", true to "Pattern"),
                                selected = usePattern,
                                onSelect = { usePattern = it },
                            )
                            if (usePattern) {
                                PatternStrip(pattern)
                                Text(
                                    "Keep your hand moving down and up in time; only touch the strings on the arrows.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Text("One down strum on every beat. Easy does it.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        Text("Strum down once on every beat. A bar of clicks counts you in.", style = MaterialTheme.typography.bodyLarge)
                    }
                    ListenToggle(mic, listen) { listen = it }
                    ChunkyButton("Start", leading = "▶", onClick = {
                        session.saved = null
                        player.start(song.bars.size * song.beatsPerBar, bpm, song.beatsPerBar, listen && mic.granted, activePattern)
                    })
                    BarChart(song.bars)
                }
                Phase.CountIn, Phase.Playing -> {
                    PlayAlongStage(player, song.bars, song.beatsPerBar, c.chords, activePattern)
                    ChunkyOutlineButton("Stop", onClick = { player.stopEarly() })
                }
                Phase.Done -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pip(if (player.completed) PipMood.Cheer else PipMood.Happy, size = 72.dp)
                        Text(
                            if (player.completed) "Song complete!" else "Nice playing!",
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                    RhythmResultCard(player.result, player.listened, pattern = activePattern?.hasOffbeats == true)
                    saved?.let { sv ->
                        Text(
                            "Saved ${minutes(sv.seconds / 60).takeIf { sv.seconds >= 60 } ?: "${sv.seconds} seconds"} of practice · +${sv.xp} XP" +
                                (if (sv.completed) " (incl. ${XpRules.SONG_COMPLETE} for finishing)" else "") +
                                if (sv.goalJustMet) "\n🔥 Daily goal done! Streak: ${sv.streak}" else "",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        sv.achievements.forEach { a ->
                            FunCard(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                border = MaterialTheme.colorScheme.tertiary,
                                lip = MaterialTheme.colorScheme.tertiary,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(a.emoji, style = MaterialTheme.typography.headlineLarge)
                                    Column(Modifier.padding(start = 12.dp)) {
                                        Text("Achievement unlocked!", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                                        Text(a.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                        Text(a.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                    }
                                }
                            }
                        }
                    }
                    ChunkyButton("Play again", leading = "↻", onClick = { player.reset() })
                    ChunkyOutlineButton("Back to songs", onClick = onBack)
                }
            }
        }
        if (player.phase == Phase.Done && (player.completed || saved?.achievements?.isNotEmpty() == true)) Confetti()
    }
}

@Composable
private fun TempoPicker(bpm: Int, beatsPerBar: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton("−", "Slower") { onChange((bpm - 4).coerceAtLeast(40)) }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(120.dp)) {
            Text("$bpm", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
            Text("BPM · $beatsPerBar per bar", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RoundButton("+", "Faster") { onChange((bpm + 4).coerceAtMost(160)) }
    }
}

private const val MIN_SAVED_SECONDS = 15
