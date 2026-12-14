package io.github.zivpeltz.guitaringo.ui.songs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.data.curriculum.Curriculum
import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import io.github.zivpeltz.guitaringo.ui.appContainer

/** Chords taught in lessons the player has finished. */
fun learnedChords(curriculum: Curriculum, completedLessons: Set<String>): Set<String> =
    curriculum.units.flatMap { it.lessons }
        .filter { it.id in completedLessons }
        .flatMap { it.exercises }
        .filterIsInstance<Exercise.LearnChord>()
        .map { it.chord }
        .toSet()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SongsScreen(onBack: () -> Unit, onOpenSong: (String) -> Unit) {
    val container = appContainer()
    var curriculum by remember { mutableStateOf<Curriculum?>(null) }
    LaunchedEffect(Unit) { curriculum = container.curriculum.get() }
    val completions by container.progress.completions.collectAsState(initial = emptyMap())
    val c = curriculum ?: return
    val learned = learnedChords(c, completions.keys)
    // Songs you can already play first.
    val songs = c.songs.sortedBy { s -> s.chordIds.count { it !in learned } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Play along", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        Text(
            "Traditional and public-domain songs, chords only. Strum once on every beat with the metronome; " +
                "sing along if you know the words.",
            style = MaterialTheme.typography.bodyMedium,
        )
        songs.forEach { song ->
            val missing = song.chordIds.filter { it !in learned }
            Card(Modifier.fillMaxWidth().clickable { onOpenSong(song.id) }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(song.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${song.credit} · ${song.beatsPerBar} beats per bar", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        song.chordIds.forEach { id -> AssistChip(onClick = { onOpenSong(song.id) }, label = { Text(c.chords[id]?.name ?: id) }) }
                    }
                    if (missing.isNotEmpty()) {
                        Text(
                            "Uses ${missing.joinToString(", ")}, which you haven't reached in the path yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
