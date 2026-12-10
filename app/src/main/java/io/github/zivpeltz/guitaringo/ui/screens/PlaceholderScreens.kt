package io.github.zivpeltz.guitaringo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.ui.theme.GuitaringoTheme

// Placeholders for Phase 1. Each gets replaced by a real screen in later phases (see PLAN.md).

@Composable
fun PathScreen() = Placeholder("🗺️", "Skill path", "Your units from first chord to barre chords. Coming in Phase 2–3.")

@Composable
fun PracticeScreen() = Placeholder("💪", "Practice", "Review old chords and drills. Coming in Phase 2.")

@Composable
fun TunerScreen() = Placeholder("🎤", "Tuner", "Mic-based tuner. Coming in Phase 4.")

@Composable
fun StatsScreen() = Placeholder("🔥", "Stats", "Streaks, XP and personal bests. Coming in Phase 3.")

@Composable
private fun Placeholder(emoji: String, title: String, body: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, style = MaterialTheme.typography.displayLarge)
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Text(body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

@Preview(showBackground = true)
@Composable
private fun PathPreview() = GuitaringoTheme { PathScreen() }
