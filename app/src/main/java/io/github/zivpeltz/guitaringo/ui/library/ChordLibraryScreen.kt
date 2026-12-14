package io.github.zivpeltz.guitaringo.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.data.curriculum.Chord
import io.github.zivpeltz.guitaringo.domain.ChordTheory
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.ChordDiagram

/** Every chord in the app, grouped by grade. Tap one for a bigger view. */
@Composable
fun ChordLibraryScreen(onBack: () -> Unit) {
    val container = appContainer()
    var chords by remember { mutableStateOf<List<Chord>?>(null) }
    var open by remember { mutableStateOf<Chord?>(null) }
    LaunchedEffect(Unit) { chords = container.curriculum.get().chords.values.toList() }

    val list = chords ?: return Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(100.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text("Chord library", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
        }
        list.groupBy { it.grade }.toSortedMap().forEach { (grade, gradeChords) ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Grade $grade", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            items(gradeChords, key = { it.id }) { chord ->
                OutlinedCard(onClick = { open = chord }) {
                    Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(chord.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ChordDiagram(chord, Modifier.fillMaxWidth(), showFingers = false)
                    }
                }
            }
        }
    }

    open?.let { chord ->
        AlertDialog(
            onDismissRequest = { open = null },
            confirmButton = { TextButton(onClick = { open = null }) { Text("Close") } },
            title = { Text(chord.name, fontWeight = FontWeight.Bold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    ChordDiagram(chord, Modifier.width(200.dp))
                    Text("${chord.quality} · strum ${chord.playedStrings} strings")
                    Text("Notes: ${ChordTheory.noteNames(chord).joinToString(" ")}")
                }
            },
        )
    }
}
