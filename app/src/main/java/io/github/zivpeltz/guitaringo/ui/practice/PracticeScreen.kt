package io.github.zivpeltz.guitaringo.ui.practice

import androidx.compose.ui.graphics.Color
import io.github.zivpeltz.guitaringo.ui.components.ChunkyButton
import io.github.zivpeltz.guitaringo.ui.components.ChunkyOutlineButton
import io.github.zivpeltz.guitaringo.ui.components.EmojiBadge
import io.github.zivpeltz.guitaringo.ui.components.FunCard
import io.github.zivpeltz.guitaringo.ui.components.ToggleChip
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.lesson.LessonSource

/** The Practice tab: ways to practise outside the path. */
@Composable
fun PracticeScreen(onOpenLesson: (String) -> Unit, onOpenTimer: () -> Unit, onOpenLibrary: () -> Unit, onOpenSongs: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Practice", style = MaterialTheme.typography.headlineMedium)
        HubCard(
            emoji = "🔁",
            color = MaterialTheme.colorScheme.secondaryContainer,
            title = "Mixed review",
            text = "Quick questions from lessons you've finished, picking more from what you haven't practised lately, plus one changes drill.",
            action = "Start review",
            onClick = { onOpenLesson(LessonSource.review()) },
        )
        HubCard(
            emoji = "🎵",
            color = MaterialTheme.colorScheme.primaryContainer,
            title = "Play along",
            text = "Strum through traditional songs with the metronome. Turn on the mic to see how steady your timing is.",
            action = "Pick a song",
            onClick = onOpenSongs,
        )
        HubCard(
            emoji = "⏱️",
            color = Fun.colors.sun.copy(alpha = 0.35f),
            title = "Practice timer",
            text = "Practising with a video lesson, playing songs, or just noodling? Time it here and it counts towards your daily goal.",
            action = "Open timer",
            onClick = onOpenTimer,
        )
        ChangesPicker(onStart = { a, b -> onOpenLesson(LessonSource.changes(a, b)) })
        HubCard(
            emoji = "📖",
            color = MaterialTheme.colorScheme.tertiaryContainer,
            title = "Chord library",
            text = "Every chord in the app, with diagrams and notes.",
            action = "Browse chords",
            onClick = onOpenLibrary,
            primary = false,
        )
    }
}

@Composable
private fun HubCard(
    emoji: String,
    color: Color,
    title: String,
    text: String,
    action: String,
    onClick: () -> Unit,
    primary: Boolean = true,
) {
    FunCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge(emoji, color)
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 12.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (primary) ChunkyButton(action, onClick = onClick) else ChunkyOutlineButton(action, onClick = onClick)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChangesPicker(onStart: (String, String) -> Unit) {
    val container = appContainer()
    var chordIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var a by remember { mutableStateOf("D") }
    var b by remember { mutableStateOf("A") }
    var best by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        chordIds = container.curriculum.get().chords.values.filter { it.grade == 1 }.map { it.id }
    }
    LaunchedEffect(a, b) { best = if (a != b) container.progress.bestChanges(a, b) else null }

    FunCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EmojiBadge("⚡", Fun.grade(2).container)
                Text("One-minute changes", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 12.dp))
            }
            Text("Pick any two chords and see how many clean changes you can make in a minute.", style = MaterialTheme.typography.bodyMedium)
            listOf("First chord" to a, "Second chord" to b).forEachIndexed { row, (label, selected) ->
                Text(label, style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    chordIds.forEach { id ->
                        ToggleChip(id, id == selected) { if (row == 0) a = id else b = id }
                    }
                }
            }
            Text(
                when {
                    a == b -> "Pick two different chords."
                    best != null -> "$a ↔ $b best: $best per minute"
                    else -> "$a ↔ $b: no record yet"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            ChunkyButton("Start drill", onClick = { onStart(a, b) }, enabled = a != b)
        }
    }
}
