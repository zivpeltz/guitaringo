package io.github.zivpeltz.guitaringo.ui.songs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.data.curriculum.Curriculum
import io.github.zivpeltz.guitaringo.data.curriculum.Song
import io.github.zivpeltz.guitaringo.data.db.MySong
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.ChipRow
import io.github.zivpeltz.guitaringo.ui.components.ChunkyButton
import io.github.zivpeltz.guitaringo.ui.components.ChunkyOutlineButton
import io.github.zivpeltz.guitaringo.ui.components.FunCard
import io.github.zivpeltz.guitaringo.ui.components.bouncyClick
import io.github.zivpeltz.guitaringo.ui.components.Pill
import io.github.zivpeltz.guitaringo.ui.components.RoundButton
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import kotlinx.coroutines.launch

/**
 * Type in a chord chart for a song you want to play: bars separated by "|". [id] -1 makes a new one.
 * Charts stay on the phone (and in backups); the app never shares them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MySongScreen(id: Long, onBack: () -> Unit, onSaved: (String) -> Unit, onDeleted: () -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var curriculum by remember { mutableStateOf<Curriculum?>(null) }
    var loaded by rememberSaveable { mutableStateOf(id < 0) }
    var title by rememberSaveable { mutableStateOf("") }
    var bpm by rememberSaveable { mutableIntStateOf(80) }
    var beatsPerBar by rememberSaveable { mutableIntStateOf(4) }
    var chart by rememberSaveable { mutableStateOf("") }
    var createdAt by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(id) {
        curriculum = container.curriculum.get()
        if (!loaded) {
            container.progress.getMySong(id)?.let {
                title = it.title
                bpm = it.bpm
                beatsPerBar = it.beatsPerBar
                chart = it.chart
                createdAt = it.createdAt
            }
            loaded = true
        }
    }
    val c = curriculum ?: return
    if (!loaded) return
    val check = Song.checkChart(chart, c.chords.keys, beatsPerBar)
    val canSave = title.isNotBlank() && check.isSuccess

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text(if (id < 0) "New chord chart" else "Edit chord chart", style = MaterialTheme.typography.headlineSmall)
        }
        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(60) },
            label = { Text("Song title") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
        )
        FunCard(spacing = 10.dp) {
            Text("Tempo and time", style = MaterialTheme.typography.titleMedium)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundButton("−", "Slower") { bpm = (bpm - 4).coerceAtLeast(40) }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(100.dp)) {
                    Text("$bpm", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
                    Text("BPM", style = MaterialTheme.typography.labelMedium)
                }
                RoundButton("+", "Faster") { bpm = (bpm + 4).coerceAtMost(160) }
            }
            ChipRow(listOf(4 to "4 beats per bar", 3 to "3 (waltz)"), beatsPerBar, { beatsPerBar = it })
        }
        OutlinedTextField(
            value = chart,
            onValueChange = { chart = it.take(2000) },
            label = { Text("Chords") },
            placeholder = { Text("G | C | G | D\nG | C | D | G") },
            supportingText = {
                Text(
                    check.exceptionOrNull()?.message?.takeIf { chart.isNotBlank() }
                        ?: "Bars go between | signs. Two chords in a bar share it.",
                    color = if (check.isFailure && chart.isNotBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            isError = check.isFailure && chart.isNotBlank(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
        )
        Text("Tap to add a chord", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("|  new bar", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, Modifier.bouncyClick {
                chart = chart.trimEnd() + " | "
            })
            c.chords.values.forEach { ch ->
                Pill(ch.name, Fun.colors.goodContainer, Fun.colors.goodInk, Modifier.bouncyClick {
                    chart = (chart.trimEnd() + " " + ch.id).trimStart()
                })
            }
        }
        Text(
            "Only chord names are stored, on this phone. Please don't paste lyrics or charts copied from websites.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChunkyButton("Save", enabled = canSave, onClick = {
            val clean = check.getOrNull() ?: return@ChunkyButton
            scope.launch {
                val saved = container.progress.saveMySong(
                    MySong(id = if (id < 0) 0 else id, title = title.trim(), bpm = bpm, beatsPerBar = beatsPerBar, chart = clean, createdAt = createdAt),
                )
                onSaved(Song.MY_PREFIX + (if (id < 0) saved else id))
            }
        })
        if (id >= 0) {
            ChunkyOutlineButton("Delete this chart", contentColor = Fun.colors.bad, onClick = { confirmDelete = true })
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete “$title”?") },
            text = { Text("This can't be undone. XP you earned playing it is kept.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        container.progress.deleteMySong(id)
                        onDeleted()
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep it") } },
        )
    }
}
