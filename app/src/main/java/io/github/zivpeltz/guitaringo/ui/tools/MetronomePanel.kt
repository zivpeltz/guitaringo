package io.github.zivpeltz.guitaringo.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.zivpeltz.guitaringo.audio.Metronome
import io.github.zivpeltz.guitaringo.domain.TapTempo
import io.github.zivpeltz.guitaringo.ui.components.KeepScreenOn
import io.github.zivpeltz.guitaringo.ui.components.rememberIsChangingConfigurations
import io.github.zivpeltz.guitaringo.ui.components.retain
import io.github.zivpeltz.guitaringo.ui.rhythm.BeatDots

/** Keeps the metronome ticking through rotation. */
private class MetronomeHolder {
    val metronome = Metronome()
    var running by mutableStateOf(false)

    fun stop() {
        running = false
        metronome.stop()
    }
}

/** A metronome: tempo, beats per bar, accent, tap tempo. Stops when the screen is left. */
@Composable
fun MetronomePanel(initialBpm: Int = 80, compact: Boolean = false) {
    val holder = retain(onLeave = { it.stop() }) { MetronomeHolder() }
    val metronome = holder.metronome
    var running by holder::running
    var bpm by rememberSaveable { mutableIntStateOf(initialBpm.coerceIn(TapTempo.MIN_BPM, TapTempo.MAX_BPM)) }
    var beatsPerBar by rememberSaveable { mutableIntStateOf(4) }
    var accent by rememberSaveable { mutableStateOf(true) }
    var inBar by remember { mutableIntStateOf(-1) }
    val tap = remember { TapTempo() }
    val changingConfig = rememberIsChangingConfigurations()

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (!changingConfig()) holder.stop() }
    KeepScreenOn(running)
    LaunchedEffect(running) {
        if (!running) {
            metronome.stop()
            inBar = -1
            return@LaunchedEffect
        }
        if (!metronome.isRunning) metronome.start(bpm.toDouble(), beatsPerBar, accent)
        while (true) {
            withFrameMillis { }
            inBar = metronome.currentBeat()?.inBar ?: -1
        }
    }
    // Tempo and metre changes apply from the next click.
    LaunchedEffect(bpm) { metronome.clicks.bpm = bpm.toDouble() }
    LaunchedEffect(beatsPerBar) { metronome.clicks.beatsPerBar = beatsPerBar }
    LaunchedEffect(accent) { metronome.clicks.accent = accent }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp)) {
        BeatDots(beatsPerBar, inBar, dot = if (compact) 16.dp else 22.dp)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(onClick = { bpm = (bpm - 1).coerceAtLeast(TapTempo.MIN_BPM) }) {
                Icon(Icons.Filled.Remove, contentDescription = "Slower")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(120.dp)) {
                Text("$bpm", style = if (compact) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
                Text("BPM", style = MaterialTheme.typography.labelLarge)
            }
            FilledTonalIconButton(onClick = { bpm = (bpm + 1).coerceAtMost(TapTempo.MAX_BPM) }) {
                Icon(Icons.Filled.Add, contentDescription = "Faster")
            }
        }
        Slider(
            value = bpm.toFloat(),
            onValueChange = { bpm = it.toInt() },
            valueRange = TapTempo.MIN_BPM.toFloat()..TapTempo.MAX_BPM.toFloat(),
        )
        if (!compact) {
            Text("Beats per bar", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 3, 4, 6).forEach { n ->
                    FilterChip(selected = beatsPerBar == n, onClick = { beatsPerBar = n }, label = { Text("$n") })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Accent the first beat", modifier = Modifier.weight(1f))
                Switch(checked = accent, onCheckedChange = { accent = it })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { running = !running }, modifier = Modifier.weight(1f).height(52.dp)) {
                Text(if (running) "Stop" else "Start")
            }
            OutlinedButton(onClick = { tap.tap(System.currentTimeMillis())?.let { bpm = it } }, modifier = Modifier.weight(1f).height(52.dp)) {
                Text("Tap tempo")
            }
        }
        if (!compact) {
            Text(
                "Tip: practise slowly enough that every chord change is on time, then nudge the tempo up a few BPM at a time.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
