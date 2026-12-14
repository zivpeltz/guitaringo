package io.github.zivpeltz.guitaringo.ui.tuner

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.zivpeltz.guitaringo.ui.components.ChunkySurface
import io.github.zivpeltz.guitaringo.ui.components.Pip
import io.github.zivpeltz.guitaringo.ui.components.PipMood
import io.github.zivpeltz.guitaringo.ui.theme.Fun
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
    val good = Fun.colors.good
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text(
            reading?.note ?: "–",
            style = if (compact) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold,
            color = if (reading?.inTune == true) good else MaterialTheme.colorScheme.onSurface,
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
            color = if (reading?.inTune == true) good else MaterialTheme.colorScheme.onSurface,
        )
        Headstock(current = reading?.string?.number, tuned = s.tunedStrings)
        if (s.tunedStrings.size == 6) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pip(PipMood.Cheer, size = 56.dp)
                Text("All six strings in tune!", style = MaterialTheme.typography.titleMedium, color = good, modifier = Modifier.padding(start = 8.dp))
            }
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
    // A springy needle that overshoots a little, like a real one (still when motion is reduced).
    val animated by animateFloatAsState(
        target,
        if (Fun.reduceMotion) snap() else spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow),
        label = "needle",
    )
    val InTuneGreen = Fun.colors.good
    val off = Fun.colors.bad
    val track = Fun.colors.locked
    val ticks = MaterialTheme.colorScheme.outline
    val needle = when {
        cents == null -> MaterialTheme.colorScheme.outline
        abs(cents) <= Tuning.IN_TUNE_CENTS -> InTuneGreen
        else -> MaterialTheme.colorScheme.primary
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val description = cents?.let { "%+.0f cents".format(it) } ?: "No note"
    Canvas(modifier.aspectRatio(2f).semantics { contentDescription = description }) {
        val stroke = 10.dp.toPx()
        val radius = size.width / 2 - stroke
        val center = Offset(size.width / 2, size.height - stroke / 2)
        val topLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2, radius * 2)
        drawArc(track, 180f, 180f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        // Far off at the ends, warming up to the in-tune zone (±5 cents of 100 = ±9 degrees) at the top.
        drawArc(off.copy(alpha = 0.35f), 180f, 40f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        drawArc(off.copy(alpha = 0.35f), 320f, 40f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        val zone = (Tuning.IN_TUNE_CENTS / 50.0 * 90.0).toFloat()
        drawArc(InTuneGreen, 270f - zone, zone * 2, false, topLeft, arcSize, style = Stroke(stroke * 1.4f, cap = StrokeCap.Round))
        val flat = measurer.measure("♭", labelStyle)
        val sharp = measurer.measure("♯", labelStyle)
        drawText(flat, topLeft = Offset(center.x - radius * 0.62f - flat.size.width / 2, center.y - flat.size.height * 1.1f))
        drawText(sharp, topLeft = Offset(center.x + radius * 0.62f - sharp.size.width / 2, center.y - sharp.size.height * 1.1f))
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
        drawLine(needle, center, Offset(center.x + len * cos(a).toFloat(), center.y + len * sin(a).toFloat()), 6.dp.toPx(), StrokeCap.Round)
        drawCircle(needle, 11.dp.toPx(), center)
        drawCircle(Color.White.copy(alpha = 0.5f), 4.dp.toPx(), center)
    }
}

/**
 * A 3+3 headstock with a peg per string, where they sit on a real guitar: D, A, low E down the
 * left (E nearest the nut), G, B, high e down the right. The string being played glows; tuned
 * ones get a tick.
 */
@Composable
private fun Headstock(current: Int?, tuned: Set<Int>) {
    val wood = if (Fun.isDark) Color(0xFF5A3A26) else Color(0xFFC98B5B)
    val woodLip = if (Fun.isDark) Color(0xFF3B2618) else Color(0xFF9C6239)
    val stringColor = if (Fun.isDark) Color(0xFFE6D3BF) else Color(0xFFF5E6D3)
    val byNumber = Tuning.STANDARD.associateBy { it.number }
    val left = listOf(4, 5, 6)
    val right = listOf(3, 2, 1)
    Box(Modifier.width(260.dp).height(230.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.width(120.dp).height(230.dp)) {
            val w = size.width
            val h = size.height
            val shape = Path().apply {
                moveTo(w * 0.22f, h)
                lineTo(w * 0.08f, h * 0.12f)
                quadraticTo(w * 0.10f, 0f, w * 0.5f, h * 0.02f)
                quadraticTo(w * 0.90f, 0f, w * 0.92f, h * 0.12f)
                lineTo(w * 0.78f, h)
                close()
            }
            translate(top = 5.dp.toPx()) { drawPath(shape, woodLip) }
            drawPath(shape, wood)
            // Nut and strings.
            drawRect(stringColor, Offset(w * 0.2f, h - 8.dp.toPx()), Size(w * 0.6f, 6.dp.toPx()))
            val ys = listOf(0.22f, 0.5f, 0.78f)
            for (i in 0 until 3) {
                // left pegs are D, A, E from the top: E (i=2) is nearest the nut.
                drawLine(stringColor, Offset(w * 0.18f, h * ys[i]), Offset(w * (0.32f + (2 - i) * 0.06f), h), (2.6f - i * 0.4f).dp.toPx())
                drawLine(stringColor, Offset(w * 0.82f, h * ys[i]), Offset(w * (0.68f - (2 - i) * 0.06f), h), (1.4f - i * 0.25f).dp.toPx())
                drawCircle(stringColor, 4.dp.toPx(), Offset(w * 0.18f, h * ys[i]))
                drawCircle(stringColor, 4.dp.toPx(), Offset(w * 0.82f, h * ys[i]))
            }
        }
        Column(Modifier.align(Alignment.CenterStart).height(230.dp), verticalArrangement = Arrangement.SpaceEvenly) {
            left.forEach { n -> Peg(byNumber.getValue(n), n == current, n in tuned) }
        }
        Column(Modifier.align(Alignment.CenterEnd).height(230.dp), verticalArrangement = Arrangement.SpaceEvenly) {
            right.forEach { n -> Peg(byNumber.getValue(n), n == current, n in tuned) }
        }
    }
}

@Composable
private fun Peg(string: Tuning.GuitarString, isCurrent: Boolean, isTuned: Boolean) {
    val good = Fun.colors.good
    val scale by animateFloatAsState(if (isCurrent) 1.15f else 1f, spring(dampingRatio = 0.5f), label = "peg")
    val label = if (string.number == 1) string.letter.lowercase() else string.letter
    ChunkySurface(
        modifier = Modifier
            .size(56.dp)
            .scale(scale)
            .semantics { contentDescription = "$label string" + if (isTuned) ", in tune" else if (isCurrent) ", playing" else "" },
        color = when {
            isTuned -> good
            isCurrent -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        lip = when {
            isTuned -> Fun.colors.goodLip
            isCurrent -> Fun.colors.primaryLip
            else -> Fun.colors.cardLip
        },
        border = BorderStroke(2.dp, if (isCurrent) MaterialTheme.colorScheme.primary else Fun.colors.cardBorder),
        shape = CircleShape,
        minHeight = 52.dp,
    ) {
        Text(
            if (isTuned) "✓" else label,
            style = MaterialTheme.typography.titleLarge,
            color = if (isTuned) Fun.colors.onGood else MaterialTheme.colorScheme.onSurface,
        )
    }
}
