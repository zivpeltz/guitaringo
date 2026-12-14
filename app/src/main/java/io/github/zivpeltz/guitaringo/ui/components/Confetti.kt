package io.github.zivpeltz.guitaringo.ui.components

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

private class Piece(val x: Float, val delay: Float, val speed: Float, val drift: Float, val spin: Float, val color: Color, val wide: Boolean)

private val Colors = listOf(
    Color(0xFFE8590C), Color(0xFFF2C14E), Color(0xFF2E7D32), Color(0xFF1E88E5), Color(0xFFD81B60), Color(0xFF8E24AA),
)

/** A short burst of falling confetti. Skipped when the system's animations are turned off. */
@Composable
fun Confetti(modifier: Modifier = Modifier, seconds: Float = 3f) {
    val context = LocalContext.current
    val animationsOff = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    if (animationsOff) return
    val pieces = remember {
        val r = Random(System.nanoTime())
        List(90) {
            Piece(
                x = r.nextFloat(),
                delay = r.nextFloat() * 0.6f,
                speed = 0.35f + r.nextFloat() * 0.35f,
                drift = (r.nextFloat() - 0.5f) * 0.15f,
                spin = (r.nextFloat() - 0.5f) * 720f,
                color = Colors[r.nextInt(Colors.size)],
                wide = r.nextBoolean(),
            )
        }
    }
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (t < seconds) {
            withFrameNanos { now -> t = (now - start) / 1e9f }
        }
    }
    if (t >= seconds) return
    Canvas(modifier.fillMaxSize()) {
        val w = 10.dp.toPx()
        val h = 5.dp.toPx()
        for (p in pieces) {
            val life = t - p.delay
            if (life < 0) continue
            // Falls a screen height in about 1/speed seconds, swaying a little.
            val y = -h + life * p.speed * size.height * (1 + life * 0.3f)
            if (y > size.height + h) continue
            val x = (p.x + p.drift * life + 0.02f * sin(life * 6 + p.x * 10)) * size.width
            val fade = (1 - (t / seconds)).coerceIn(0f, 1f).let { if (it > 0.25f) 1f else it * 4 }
            rotate(p.spin * life, Offset(x, y)) {
                drawRect(
                    p.color.copy(alpha = fade),
                    topLeft = Offset(x - w / 2, y - h / 2),
                    size = if (p.wide) Size(w, h) else Size(h, w),
                )
            }
        }
    }
}
