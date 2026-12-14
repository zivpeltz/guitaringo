package io.github.zivpeltz.guitaringo.ui.tuner

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.zivpeltz.guitaringo.domain.Tuning
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.MicPermissionCard
import io.github.zivpeltz.guitaringo.ui.components.rememberMicPermission
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

val InTuneGreen = Color(0xFF2E7D32)

/** The tuner: used on its own tab and inside the tuning lesson. Listens only while visible. */
@Composable
fun TunerPanel(modifier: Modifier = Modifier, compact: Boolean = false) {
    val container = appContainer()
    val vm = viewModel(key = "tuner") { TunerViewModel(container) }
    val mic = rememberMicPermission()

    if (!mic.granted) {
        MicPermissionCard(onAllow = mic.request)
        return
    }
    LifecycleResumeEffect(Unit) {
        vm.start()
        onPauseOrDispose { vm.stop() }
    }
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val s = vm.state
    val reading = s.reading
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text(
            reading?.note ?: "–",
            style = if (compact) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold,
            color = if (reading?.inTune == true) InTuneGreen else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            reading?.let { "%.1f Hz · %s string (%s)".format(it.frequency, ordinal(it.string.number), it.string.name) }
                ?: "Play one string at a time",
            style = MaterialTheme.typography.bodyMedium,
        )
        CentsGauge(reading?.cents, Modifier.fillMaxWidth(if (compact) 0.8f else 1f))
        Text(
            instruction(reading),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = if (reading?.inTune == true) InTuneGreen else MaterialTheme.colorScheme.onSurface,
        )
        StringRow(current = reading?.string?.number, tuned = s.tunedStrings)
        if (s.tunedStrings.size == 6) {
            Text("All six strings in tune! 🎉", style = MaterialTheme.typography.titleMedium, color = InTuneGreen)
        }
        if (s.tunedStrings.isNotEmpty()) TextButton(onClick = vm::resetStrings) { Text("Start over") }
    }
}

private fun ordinal(n: Int) = when (n) {
    1 -> "1st"
    2 -> "2nd"
    3 -> "3rd"
    else -> "${n}th"
}

private fun instruction(r: Tuning.Reading?): String = when {
    r == null -> "Waiting for a note…"
    r.inTune -> "In tune ✓"
    abs(r.cents) > 100 -> if (r.cents < 0) "Far too low: tighten the string" else "Far too high: loosen the string"
    r.cents < 0 -> "Too low: tighten a little"
    else -> "Too high: loosen a little"
}

/** A half-circle gauge from -50 to +50 cents with a green in-tune zone. */
@Composable
private fun CentsGauge(cents: Double?, modifier: Modifier = Modifier) {
    val target = (cents ?: 0.0).coerceIn(-50.0, 50.0).toFloat()
    val animated by animateFloatAsState(target, label = "needle")
    val track = MaterialTheme.colorScheme.outlineVariant
    val ticks = MaterialTheme.colorScheme.outline
    val needle = when {
        cents == null -> MaterialTheme.colorScheme.outline
        abs(cents) <= Tuning.IN_TUNE_CENTS -> InTuneGreen
        else -> MaterialTheme.colorScheme.primary
    }
    val description = cents?.let { "%+.0f cents".format(it) } ?: "No note"
    Canvas(modifier.aspectRatio(2f).semantics { contentDescription = description }) {
        val stroke = 10.dp.toPx()
        val radius = size.width / 2 - stroke
        val center = Offset(size.width / 2, size.height - stroke / 2)
        val topLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2, radius * 2)
        drawArc(track, 180f, 180f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        // In-tune zone: ±5 cents of 100 = ±9 degrees around the top.
        val zone = (Tuning.IN_TUNE_CENTS / 50.0 * 90.0).toFloat()
        drawArc(InTuneGreen.copy(alpha = 0.6f), 270f - zone, zone * 2, false, topLeft, arcSize, style = Stroke(stroke))
        for (c in -50..50 step 10) {
            val a = Math.toRadians(270.0 + c / 50.0 * 90.0)
            val inner = radius - stroke * (if (c == 0) 2.2f else 1.5f)
            val outer = radius - stroke
            drawLine(
                ticks,
                Offset(center.x + inner * cos(a).toFloat(), center.y + inner * sin(a).toFloat()),
                Offset(center.x + outer * cos(a).toFloat(), center.y + outer * sin(a).toFloat()),
                2.dp.toPx(),
            )
        }
        val a = Math.toRadians(270.0 + animated / 50.0 * 90.0)
        val len = radius - stroke * 1.2f
        drawLine(needle, center, Offset(center.x + len * cos(a).toFloat(), center.y + len * sin(a).toFloat()), 4.dp.toPx(), StrokeCap.Round)
        drawCircle(needle, 7.dp.toPx(), center)
    }
}

/** The six strings, thickest first; the one being played is outlined, tuned ones are ticked. */
@Composable
private fun StringRow(current: Int?, tuned: Set<Int>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Tuning.STANDARD.forEach { string ->
            val isTuned = string.number in tuned
            val isCurrent = string.number == current
            Surface(
                shape = CircleShape,
                color = if (isTuned) InTuneGreen else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(44.dp)
                    .then(if (isCurrent) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        if (isTuned) "✓" else string.letter.let { if (string.number == 1) it.lowercase() else it },
                        color = if (isTuned) Color.White else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
