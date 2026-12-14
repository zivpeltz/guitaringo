package io.github.zivpeltz.guitaringo.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import io.github.zivpeltz.guitaringo.ui.theme.Sunflower
import io.github.zivpeltz.guitaringo.ui.theme.Tangerine

/**
 * The streak flame, lit when today's goal is done (grey embers otherwise), inside a ring that
 * fills up with today's practice.
 */
@Composable
fun StreakFlame(lit: Boolean, goalProgress: Float, modifier: Modifier = Modifier, size: Dp = 76.dp) {
    val reduce = Fun.reduceMotion
    val still = remember { mutableFloatStateOf(0.5f) }
    val flicker = if (reduce || !lit) still else rememberInfiniteTransition(label = "flame").animateFloat(
        0f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "flicker",
    )
    val track = Fun.colors.locked
    val ring = if (lit) Fun.colors.sun else Tangerine
    val outer = if (lit) Tangerine else Fun.colors.lockedLip
    val inner = if (lit) Sunflower else Fun.colors.locked
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.08f
        drawArc(track, 0f, 360f, false, Offset(stroke / 2, stroke / 2), Size(w - stroke, h - stroke), style = Stroke(stroke))
        if (goalProgress > 0f) {
            drawArc(
                ring, -90f, 360f * goalProgress.coerceIn(0f, 1f), false,
                Offset(stroke / 2, stroke / 2), Size(w - stroke, h - stroke), style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        val f = flicker.value
        scale(scaleX = 1f - f * 0.04f, scaleY = 0.96f + f * 0.08f, pivot = Offset(w / 2, h * 0.78f)) {
            drawPath(flamePath(w, h, 0.62f), outer)
            drawPath(flamePath(w, h, 0.36f, lift = 0.06f), inner)
        }
    }
}

/** A rounded teardrop flame, [k] = its size relative to the canvas. */
private fun flamePath(w: Float, h: Float, k: Float, lift: Float = 0f): Path {
    val cx = w / 2
    val bottom = h * (0.80f - lift)
    val height = h * k
    val half = w * k * 0.42f
    return Path().apply {
        moveTo(cx, bottom - height)
        cubicTo(cx + half * 0.3f, bottom - height * 0.62f, cx + half * 1.25f, bottom - height * 0.45f, cx + half, bottom - height * 0.18f)
        cubicTo(cx + half * 0.8f, bottom + height * 0.02f, cx - half * 0.8f, bottom + height * 0.02f, cx - half, bottom - height * 0.18f)
        cubicTo(cx - half * 1.2f, bottom - height * 0.40f, cx - half * 0.35f, bottom - height * 0.55f, cx, bottom - height)
        close()
    }
}
