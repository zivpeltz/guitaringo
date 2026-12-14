package io.github.zivpeltz.guitaringo.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.data.curriculum.Chord
import io.github.zivpeltz.guitaringo.domain.StrumPattern
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.ChipRow
import io.github.zivpeltz.guitaringo.ui.components.ChordDiagram
import io.github.zivpeltz.guitaringo.ui.components.ChunkyButton
import io.github.zivpeltz.guitaringo.ui.components.ChunkyOutlineButton
import io.github.zivpeltz.guitaringo.ui.components.FunCard
import io.github.zivpeltz.guitaringo.ui.components.Pill
import io.github.zivpeltz.guitaringo.ui.components.Pip
import io.github.zivpeltz.guitaringo.ui.components.PipMood
import io.github.zivpeltz.guitaringo.ui.components.ProgressPill
import io.github.zivpeltz.guitaringo.ui.components.SectionTitle
import io.github.zivpeltz.guitaringo.ui.components.SpeechBubble
import io.github.zivpeltz.guitaringo.ui.components.StatBubble
import io.github.zivpeltz.guitaringo.ui.components.StreakFlame
import io.github.zivpeltz.guitaringo.ui.rhythm.PatternStrip
import io.github.zivpeltz.guitaringo.ui.theme.Fun

/** Test builds only: every building block of the look on one screen, to check light/dark and font sizes. */
@Composable
fun GalleryScreen(onBack: () -> Unit) {
    val container = appContainer()
    var chords by remember { mutableStateOf<Map<String, Chord>>(emptyMap()) }
    LaunchedEffect(Unit) { chords = container.curriculum.get().chords }
    var progress by remember { mutableFloatStateOf(0.35f) }
    var chip by remember { mutableStateOf(1) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Design gallery", style = MaterialTheme.typography.headlineSmall)
        }
        SectionTitle("Pip")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PipMood.entries.forEach { mood ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Pip(mood, size = 72.dp)
                    Text(mood.name, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pip(PipMood.Happy, size = 56.dp)
            SpeechBubble("A speech bubble, for Pip's tips.", Modifier.weight(1f))
        }
        SectionTitle("Type")
        Text("Display small", style = MaterialTheme.typography.displaySmall)
        Text("Headline small", style = MaterialTheme.typography.headlineSmall)
        Text("Title medium", style = MaterialTheme.typography.titleMedium)
        Text("Body large: short lessons, every day.", style = MaterialTheme.typography.bodyLarge)
        Text("LABEL MEDIUM", style = MaterialTheme.typography.labelMedium)
        SectionTitle("Buttons")
        ChunkyButton("Primary", onClick = { progress = (progress + 0.2f) % 1.1f }, leading = "▶")
        ChunkyOutlineButton("Secondary", onClick = {})
        ChunkyButton("Disabled", onClick = {}, enabled = false)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..3).forEach { g ->
                val c = Fun.grade(g)
                ChunkyButton("Grade $g", onClick = {}, color = c.main, lip = c.lip, contentColor = c.onMain, modifier = Modifier.weight(1f))
            }
        }
        ChipRow(listOf(1 to "One", 2 to "Two", 3 to "Three"), chip, { chip = it })
        SectionTitle("Bits")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("Easy", Fun.grade(1).container, Fun.grade(1).main)
            Pill("Medium", Fun.grade(2).container, Fun.grade(2).main)
            Pill("Harder", Fun.grade(3).container, Fun.grade(3).main)
            Pill("Locked", Fun.colors.locked, Fun.colors.inkSoft)
        }
        ProgressPill(progress)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBubble("⚡", "+24", "XP", Fun.colors.sun, Modifier.weight(1f), labelColor = Fun.colors.sunInk)
            StatBubble("🎯", "87%", "Accuracy", Fun.colors.good, Modifier.weight(1f))
            StatBubble("🔥", "5", "Days", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StreakFlame(lit = true, goalProgress = 1f)
            StreakFlame(lit = false, goalProgress = 0.4f)
        }
        FunCard {
            Text("A card", style = MaterialTheme.typography.titleMedium)
            Text("With a soft border and a lip underneath.", style = MaterialTheme.typography.bodyMedium)
        }
        PatternStrip(StrumPattern("D-DU-UDU"), current = 3)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("C", "G", "F").forEach { id ->
                chords[id]?.let { FunCard(Modifier.width(110.dp).weight(1f), padding = 8.dp) { ChordDiagram(it) } }
            }
        }
    }
}
