package io.github.zivpeltz.guitaringo.ui.songs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.data.curriculum.Curriculum
import io.github.zivpeltz.guitaringo.data.curriculum.Exercise
import io.github.zivpeltz.guitaringo.data.curriculum.Song
import io.github.zivpeltz.guitaringo.data.db.SongStat
import io.github.zivpeltz.guitaringo.data.settings.Settings
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.ChunkyButton
import io.github.zivpeltz.guitaringo.ui.components.ChunkySurface
import io.github.zivpeltz.guitaringo.ui.components.FunCard
import io.github.zivpeltz.guitaringo.ui.components.Pill
import io.github.zivpeltz.guitaringo.ui.components.Pip
import io.github.zivpeltz.guitaringo.ui.components.PipMood
import io.github.zivpeltz.guitaringo.ui.components.SectionTitle
import io.github.zivpeltz.guitaringo.ui.components.SpeechBubble
import io.github.zivpeltz.guitaringo.ui.components.ToggleChip
import io.github.zivpeltz.guitaringo.ui.components.bouncyClick
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import kotlinx.coroutines.launch

/** Chords taught in lessons the player has finished (or skipped past). */
fun learnedChords(curriculum: Curriculum, completedLessons: Set<String>): Set<String> =
    curriculum.units.flatMap { it.lessons }
        .filter { it.id in completedLessons }
        .flatMap { it.exercises }
        .filterIsInstance<Exercise.LearnChord>()
        .map { it.chord }
        .toSet()

/** Words for a song's difficulty. */
fun levelName(level: Int) = when (level) {
    1 -> "Easy"
    2 -> "Medium"
    else -> "Harder"
}

@Composable
fun SongsScreen(onBack: () -> Unit, onOpenSong: (String) -> Unit, onEditMySong: (Long) -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var curriculum by remember { mutableStateOf<Curriculum?>(null) }
    LaunchedEffect(Unit) { curriculum = container.curriculum.get() }
    val completions by container.progress.completions.collectAsState(initial = emptyMap())
    val stats by container.progress.songStats.collectAsState(initial = emptyMap())
    val mine by container.progress.mySongs.collectAsState(initial = emptyList())
    val settings by container.settings.settings.collectAsState(initial = Settings())
    var chordFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var favouritesOnly by rememberSaveable { mutableStateOf(false) }
    val c = curriculum ?: return
    val learned = learnedChords(c, completions.keys)
    val mySongs = mine.map { Song.mine(it.id, it.title, it.bpm, it.beatsPerBar, it.chart) }

    fun keep(song: Song) = (chordFilter == null || chordFilter in song.chordIds) &&
        (!favouritesOnly || song.id in settings.favouriteSongs)
    val sorted = c.songs.filter(::keep).sortedWith(compareBy({ it.level }, { it.title }))
    val (ready, later) = sorted.partition { s -> s.chordIds.all { it in learned } }
    val filterChords = c.songs.flatMap { it.chordIds }.distinct()
        .sortedWith(compareBy({ it !in learned }, { c.chords.keys.indexOf(it) }))

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text("Songs", style = MaterialTheme.typography.headlineMedium)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pip(PipMood.Happy, size = 60.dp)
                SpeechBubble(
                    "Traditional and public-domain songs, chords only. Sing along if you know the words!",
                    Modifier.weight(1f),
                )
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ToggleChip("♥ Favourites", favouritesOnly) { favouritesOnly = !favouritesOnly }
                ToggleChip("All chords", chordFilter == null) { chordFilter = null }
                filterChords.forEach { id ->
                    ToggleChip(c.chords[id]?.name ?: id, chordFilter == id) { chordFilter = if (chordFilter == id) null else id }
                }
            }
        }

        item { SectionTitle("My songs") }
        val myShown = mySongs.filter(::keep)
        items(myShown, key = { it.id }) { song ->
            SongCard(song, c, learned, stats[song.id], song.id in settings.favouriteSongs, onOpen = { onOpenSong(song.id) }) {
                scope.launch { container.settings.toggleFavourite(song.id) }
            }
        }
        item {
            if (mySongs.isEmpty()) {
                Text(
                    "Got a song you love? Type its chords in and play along with the metronome. It stays on your phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            ChunkyButton(
                "New chord chart",
                onClick = { onEditMySong(-1L) },
                leading = "✏️",
                color = MaterialTheme.colorScheme.tertiary,
                lip = Fun.grade(3).lip,
                contentColor = MaterialTheme.colorScheme.onTertiary,
            )
        }

        if (ready.isNotEmpty()) item(key = "ready") { SectionTitle("Ready to play") }
        items(ready, key = { it.id }) { song ->
            SongCard(song, c, learned, stats[song.id], song.id in settings.favouriteSongs, onOpen = { onOpenSong(song.id) }) {
                scope.launch { container.settings.toggleFavourite(song.id) }
            }
        }
        if (later.isNotEmpty()) {
            item(key = "later") {
                Column {
                    SectionTitle("Coming up")
                    Text(
                        "These use chords from later in the path. You can still try them!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        items(later, key = { it.id }) { song ->
            SongCard(song, c, learned, stats[song.id], song.id in settings.favouriteSongs, onOpen = { onOpenSong(song.id) }) {
                scope.launch { container.settings.toggleFavourite(song.id) }
            }
        }
        if (ready.isEmpty() && later.isEmpty()) {
            item {
                Text(
                    if (favouritesOnly) "No favourites here yet: tap ♡ on a song to add it." else "No songs use that chord yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SongCard(
    song: Song,
    c: Curriculum,
    learned: Set<String>,
    stat: SongStat?,
    favourite: Boolean,
    onOpen: () -> Unit,
    onFavourite: () -> Unit,
) {
    val missing = song.chordIds.filter { it !in learned && !song.mine }
    FunCard(onClick = onOpen, spacing = 8.dp) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(song.title, style = MaterialTheme.typography.titleLarge)
                Text(song.credit, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(
                Modifier
                    .padding(start = 8.dp)
                    .bouncyClick(onClick = onFavourite)
                    .semantics { contentDescription = if (favourite) "Remove from favourites" else "Add to favourites" }
                    .padding(6.dp),
            ) {
                Text(if (favourite) "♥" else "♡", style = MaterialTheme.typography.headlineSmall, color = Fun.colors.bad)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!song.mine) {
                val g = Fun.grade(song.level)
                Pill(levelName(song.level), g.container, g.main)
            }
            if (song.beatsPerBar != 4) Pill("${song.beatsPerBar}/4", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
            if (song.capo > 0) Pill("Capo ${song.capo}", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
            if (song.strum != null) Pill("↓↑ pattern", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
            song.chordIds.forEach { id ->
                val ok = id in learned || song.mine
                Pill(
                    c.chords[id]?.name ?: id,
                    if (ok) Fun.colors.goodContainer else Fun.colors.locked,
                    if (ok) Fun.colors.goodInk else Fun.colors.inkSoft,
                )
            }
        }
        if (stat != null && stat.plays > 0) {
            Text(
                "▶ Played ${stat.plays} ${if (stat.plays == 1) "time" else "times"}" + (stat.best?.let { " · best $it% on the beat" } ?: ""),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (missing.isNotEmpty()) {
            Text(
                "New chords for you: ${missing.joinToString(", ") { c.chords[it]?.name ?: it }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
