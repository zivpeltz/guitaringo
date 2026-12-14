package io.github.zivpeltz.guitaringo.ui.tools

import androidx.compose.material3.SliderDefaults
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import io.github.zivpeltz.guitaringo.ui.components.ChunkyButton
import io.github.zivpeltz.guitaringo.ui.components.ChunkyOutlineButton
import io.github.zivpeltz.guitaringo.ui.components.RoundButton
import io.github.zivpeltz.guitaringo.ui.components.ToggleChip
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import kotlin.math.PI
import kotlin.math.cos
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
    /** Beats played so far, with the fraction: drives the pendulum. */
    var beatPosition by remember { mutableFloatStateOf(0f) }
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
            beatPosition = (metronome.playedFrames().toDouble() / metronome.sampleRate * metronome.clicks.bpm / 60.0).toFloat()
        }
    }
    // Tempo and metre changes apply from the next click.
    LaunchedEffect(bpm) { metronome.clicks.bpm = bpm.toDouble() }
    LaunchedEffect(beatsPerBar) { metronome.clicks.beatsPerBar = beatsPerBar }
    LaunchedEffect(accent) { metronome.clicks.accent = accent }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp)) {
        if (!compact && !Fun.reduceMotion) {
            Pendulum(if (running) beatPosition else 0.5f, bpm, Modifier.align(Alignment.CenterHorizontally))
        }
        BeatDots(beatsPerBar, inBar, dot = if (compact) 16.dp else 22.dp)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton("−", "Slower") { bpm = (bpm - 1).coerceAtLeast(TapTempo.MIN_BPM) }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(120.dp)) {
                Text("$bpm", style = if (compact) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displayLarge)
                Text("BPM", style = MaterialTheme.typography.labelLarge)
            }
            RoundButton("+", "Faster") { bpm = (bpm + 1).coerceAtMost(TapTempo.MAX_BPM) }
        }
        Slider(
            value = bpm.toFloat(),
            onValueChange = { bpm = it.toInt() },
            valueRange = TapTempo.MIN_BPM.toFloat()..TapTempo.MAX_BPM.toFloat(),
            colors = SliderDefaults.colors(inactiveTrackColor = Fun.colors.locked),
        )
        if (!compact) {
            Text("Beats per bar", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 3, 4, 6).forEach { n ->
                    ToggleChip("$n", beatsPerBar == n) { beatsPerBar = n }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Accent the first beat", modifier = Modifier.weight(1f))
                Switch(checked = accent, onCheckedChange = { accent = it })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ChunkyButton(if (running) "Stop" else "Start", onClick = { running = !running }, modifier = Modifier.weight(1f))
            ChunkyOutlineButton("Tap tempo", onClick = { tap.tap(System.currentTimeMillis())?.let { bpm = it } }, modifier = Modifier.weight(1f))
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

/**
 * A wind-up metronome: the arm swings from side to side, reaching an end on every click. The
 * weight sits lower on the arm for faster tempos, as on a real one.
 */
@Composable
private fun Pendulum(beatPosition: Float, bpm: Int, modifier: Modifier = Modifier) {
    val body = MaterialTheme.colorScheme.primary
    val bodyLip = Fun.colors.primaryLip
    val face = MaterialTheme.colorScheme.surfaceContainerLowest
    val arm = Fun.colors.ink
    val weight = Fun.colors.sun
    Canvas(modifier.width(170.dp).height(190.dp)) {
        val w = size.width
        val h = size.height
        val case = Path().apply {
            moveTo(w * 0.36f, 0f)
            lineTo(w * 0.64f, 0f)
            lineTo(w * 0.95f, h)
            lineTo(w * 0.05f, h)
            close()
        }
        translate(top = 6.dp.toPx()) { drawPath(case, bodyLip) }
        drawPath(case, body)
        val inner = Path().apply {
            moveTo(w * 0.41f, h * 0.07f)
            lineTo(w * 0.59f, h * 0.07f)
            lineTo(w * 0.80f, h * 0.80f)
            lineTo(w * 0.20f, h * 0.80f)
            close()
        }
        drawPath(inner, face)
        // At a whole beat the arm is at one end; it passes the middle halfway between clicks.
        val swing = cos(PI * beatPosition).toFloat()
        val pivot = Offset(w / 2, h * 0.86f)
        rotate(swing * 24f, pivot) {
            drawLine(arm, pivot, Offset(w / 2, h * 0.05f), 5.dp.toPx(), StrokeCap.Round)
            val t = 0.25f + 0.55f * ((bpm - TapTempo.MIN_BPM).toFloat() / (TapTempo.MAX_BPM - TapTempo.MIN_BPM))
            val y = h * 0.05f + (pivot.y - h * 0.05f) * t
            drawRoundRect(weight, Offset(w / 2 - 14.dp.toPx(), y - 9.dp.toPx()), Size(28.dp.toPx(), 18.dp.toPx()), CornerRadius(6.dp.toPx()))
        }
        drawCircle(arm, 7.dp.toPx(), pivot)
    }
}
