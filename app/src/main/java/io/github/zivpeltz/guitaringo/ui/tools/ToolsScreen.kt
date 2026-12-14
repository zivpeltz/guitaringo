package io.github.zivpeltz.guitaringo.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.ui.tuner.TunerPanel

/** The Tools tab: tuner and metronome. */
@Composable
fun ToolsScreen() {
    var tool by rememberSaveable { mutableIntStateOf(0) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Tools", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        val tools = listOf("Tuner", "Metronome")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            tools.forEachIndexed { i, label ->
                SegmentedButton(
                    selected = tool == i,
                    onClick = { tool = i },
                    shape = SegmentedButtonDefaults.itemShape(i, tools.size),
                ) { Text(label) }
            }
        }
        if (tool == 0) {
            Text("Standard tuning: E A D G B E, thickest to thinnest. Pluck one string and let it ring.", style = MaterialTheme.typography.bodyMedium)
            TunerPanel()
        } else {
            MetronomePanel()
        }
    }
}
