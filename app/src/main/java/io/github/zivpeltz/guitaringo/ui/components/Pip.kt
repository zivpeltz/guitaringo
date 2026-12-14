package io.github.zivpeltz.guitaringo.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import io.github.zivpeltz.guitaringo.ui.theme.Tangerine
import io.github.zivpeltz.guitaringo.ui.theme.TangerineLip
import kotlin.math.PI
import kotlin.math.sin

enum class PipMood { Happy, Cheer, Oops, Thinking, Sleepy, Wow }

/**
 * Pip, Guitaringo's mascot: a guitar pick with a face. Drawn from one rounded shape, two eyes and
 * a mouth, so it can move: it bobs gently, blinks, and bounces when cheering. Stays still when
 * motion is reduced.
 */
@Composable
fun Pip(
    mood: PipMood = PipMood.Happy,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    color: Color = Tangerine,
    lip: Color = TangerineLip,
) {
    val reduce = Fun.reduceMotion
    val ink = Color(0xFF2B2118)
    val cheek = Fun.colors.cheek
    val still = remember { mutableFloatStateOf(0f) }
    val t = if (reduce) still else rememberInfiniteTransition(label = "pip").animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (mood == PipMood.Cheer) 700 else 2400, easing = LinearEasing)), label = "t",
    )
    val blink = if (reduce || mood == PipMood.Sleepy) still else rememberInfiniteTransition(label = "blink").animateFloat(
        0f, 0f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 4200
                0f at 0
                0f at 3900
                1f at 3990
                0f at 4100
            },
            RepeatMode.Restart,
        ),
        label = "blink",
    )
    Canvas(
        modifier
            .size(size)
            .semantics { contentDescription = "Pip the guitar pick looks " + mood.name.lowercase() },
    ) {
        val w = this.size.width
        val h = this.size.height
        val phase = t.value * 2 * PI.toFloat()
        val bob = when (mood) {
            PipMood.Cheer -> -kotlin.math.abs(sin(phase)) * h * 0.08f
            PipMood.Sleepy -> sin(phase) * h * 0.01f
            else -> sin(phase) * h * 0.025f
        }
        val tilt = when (mood) {
            PipMood.Cheer -> sin(phase) * 6f
            PipMood.Thinking -> -6f
            PipMood.Oops -> 4f
            else -> 0f
        }
        // Soft pill-shaped shadow on the "floor".
        drawOval(
            Color.Black.copy(alpha = 0.10f),
            topLeft = Offset(w * 0.24f, h * 0.93f),
            size = Size(w * 0.52f, h * 0.06f),
        )
        translate(top = bob) {
            rotate(tilt, pivot = Offset(w / 2, h / 2)) {
                val body = pickPath(w, h * 0.92f)
                translate(top = h * 0.035f) { drawPath(body, lip) }
                drawPath(body, color)
                // Shine.
                drawOval(Color.White.copy(alpha = 0.30f), Offset(w * 0.17f, h * 0.15f), Size(w * 0.20f, h * 0.10f))
                drawFace(mood, w, h, ink, cheek, blink.value)
            }
        }
    }
}

/** A guitar pick: wide rounded top, sides curving down to a rounded tip. */
private fun pickPath(w: Float, h: Float) = Path().apply {
    moveTo(w * 0.50f, h * 0.04f)
    cubicTo(w * 0.82f, h * 0.04f, w * 0.99f, h * 0.15f, w * 0.97f, h * 0.35f)
    cubicTo(w * 0.95f, h * 0.57f, w * 0.72f, h * 0.84f, w * 0.57f, h * 0.96f)
    cubicTo(w * 0.53f, h * 0.99f, w * 0.47f, h * 0.99f, w * 0.43f, h * 0.96f)
    cubicTo(w * 0.28f, h * 0.84f, w * 0.05f, h * 0.57f, w * 0.03f, h * 0.35f)
    cubicTo(w * 0.01f, h * 0.15f, w * 0.18f, h * 0.04f, w * 0.50f, h * 0.04f)
    close()
}

private fun DrawScope.drawFace(mood: PipMood, w: Float, h: Float, ink: Color, cheek: Color, blink: Float) {
    val eyeY = h * 0.37f
    val eyes = listOf(w * 0.36f, w * 0.64f)
    val stroke = Stroke(width = w * 0.045f, cap = StrokeCap.Round)
    // Cheeks.
    eyes.forEach { x ->
        val cx = if (x < w / 2) x - w * 0.10f else x + w * 0.10f
        drawOval(cheek.copy(alpha = 0.55f), Offset(cx - w * 0.06f, h * 0.47f), Size(w * 0.12f, h * 0.06f))
    }
    // Eyes.
    when {
        mood == PipMood.Sleepy || mood == PipMood.Cheer -> eyes.forEach { x ->
            // Closed, happy arcs (∩ for cheer, ∪-ish lids for sleepy).
            val up = mood == PipMood.Cheer
            drawArc(
                ink, if (up) 200f else 20f, 140f, false,
                topLeft = Offset(x - w * 0.07f, eyeY - h * (if (up) 0.03f else 0.06f)),
                size = Size(w * 0.14f, h * 0.10f), style = stroke,
            )
        }
        else -> eyes.forEach { x ->
            val r = w * (if (mood == PipMood.Wow) 0.085f else 0.075f)
            val squash = 1f - blink * 0.9f
            drawOval(Color.White, Offset(x - r, eyeY - r * squash), Size(r * 2, r * 2 * squash))
            val look = when (mood) {
                PipMood.Thinking -> Offset(w * 0.02f, -h * 0.025f)
                PipMood.Oops -> Offset(0f, h * 0.015f)
                else -> Offset(w * 0.008f, h * 0.008f)
            }
            if (blink < 0.6f) drawCircle(ink, r * 0.55f, Offset(x, eyeY) + look)
            if (blink < 0.6f) drawCircle(Color.White, r * 0.18f, Offset(x, eyeY) + look + Offset(r * 0.2f, -r * 0.2f))
        }
    }
    // Mouth.
    val mouthY = h * 0.55f
    when (mood) {
        PipMood.Happy -> drawArc(
            ink, 20f, 140f, false, Offset(w * 0.40f, mouthY - h * 0.07f), Size(w * 0.20f, h * 0.12f), style = stroke,
        )
        PipMood.Cheer, PipMood.Wow -> {
            val mouth = Path().apply {
                moveTo(w * 0.39f, mouthY - h * 0.01f)
                quadraticTo(w * 0.50f, mouthY + h * (if (mood == PipMood.Wow) 0.10f else 0.13f), w * 0.61f, mouthY - h * 0.01f)
                close()
            }
            drawPath(mouth, ink)
            drawOval(Color(0xFFFF6F8B), Offset(w * 0.45f, mouthY + h * 0.03f), Size(w * 0.10f, h * 0.04f))
        }
        PipMood.Oops -> drawArc(
            ink, 200f, 140f, false, Offset(w * 0.42f, mouthY + h * 0.005f), Size(w * 0.16f, h * 0.09f), style = stroke,
        )
        PipMood.Thinking -> drawLine(ink, Offset(w * 0.44f, mouthY + h * 0.01f), Offset(w * 0.57f, mouthY - h * 0.005f), stroke.width, StrokeCap.Round)
        PipMood.Sleepy -> drawOval(ink, Offset(w * 0.47f, mouthY), Size(w * 0.06f, h * 0.05f))
    }
}
