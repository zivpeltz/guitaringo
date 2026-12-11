package io.github.zivpeltz.guitaringo.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import io.github.zivpeltz.guitaringo.data.curriculum.Barre
import io.github.zivpeltz.guitaringo.data.curriculum.Chord
import io.github.zivpeltz.guitaringo.ui.theme.GuitaringoTheme

private const val FRET_ROWS = 4

/**
 * A chord box: strings run top to bottom (low E on the left), frets run across.
 * Drawn from the fingering data, so any chord in chords.json gets a diagram for free.
 */
@Composable
fun ChordDiagram(
    chord: Chord,
    modifier: Modifier = Modifier,
    showFingers: Boolean = true,
) {
    val measurer = rememberTextMeasurer()
    val line = MaterialTheme.colorScheme.onSurface
    val dot = MaterialTheme.colorScheme.primary
    val onDot = MaterialTheme.colorScheme.onPrimary
    val fretted = chord.frets.filter { it > 0 }
    val baseFret = if ((fretted.maxOrNull() ?: 0) <= FRET_ROWS) 1 else fretted.min()

    Canvas(
        modifier
            .aspectRatio(0.8f)
            .semantics { contentDescription = "Chord diagram for ${chord.name}" },
    ) {
        val padTop = size.height * 0.16f
        val padBottom = size.height * 0.04f
        val padSide = size.width * 0.16f
        val gridW = size.width - 2 * padSide
        val gridH = size.height - padTop - padBottom
        val stringGap = gridW / 5
        val fretGap = gridH / FRET_ROWS
        val stroke = (size.width / 110f).coerceAtLeast(1.5f)
        val r = minOf(stringGap, fretGap) * 0.34f
        fun x(string: Int) = padSide + string * stringGap
        fun yCenter(fret: Int) = padTop + (fret - baseFret + 0.5f) * fretGap

        for (s in 0..5) drawLine(line, Offset(x(s), padTop), Offset(x(s), padTop + gridH), stroke)
        for (f in 0..FRET_ROWS) {
            val y = padTop + f * fretGap
            val w = if (f == 0 && baseFret == 1) stroke * 4 else stroke
            drawLine(line, Offset(padSide - stroke, y), Offset(padSide + gridW + stroke, y), w)
        }
        if (baseFret > 1) {
            drawCenteredText(measurer, "${baseFret}fr", Offset(padSide * 0.45f, yCenter(baseFret)), line, r * 1.1f)
        }

        // Open / muted markers above the nut.
        val markerY = padTop * 0.5f
        chord.frets.forEachIndexed { s, fret ->
            val cx = x(s)
            val m = r * 0.75f
            when (fret) {
                -1 -> {
                    drawLine(line, Offset(cx - m, markerY - m), Offset(cx + m, markerY + m), stroke * 1.4f)
                    drawLine(line, Offset(cx - m, markerY + m), Offset(cx + m, markerY - m), stroke * 1.4f)
                }
                0 -> drawCircle(line, m, Offset(cx, markerY), style = Stroke(stroke * 1.4f))
            }
        }

        val barre = chord.barre
        if (barre != null) {
            val cy = yCenter(barre.fret)
            drawRoundRect(
                color = dot,
                topLeft = Offset(x(barre.from) - r, cy - r),
                size = Size(x(barre.to) - x(barre.from) + 2 * r, 2 * r),
                cornerRadius = CornerRadius(r, r),
            )
            if (showFingers) {
                drawCenteredText(measurer, barre.finger.toString(), Offset((x(barre.from) + x(barre.to)) / 2, cy), onDot, r * 1.2f)
            }
        }

        chord.frets.forEachIndexed { s, fret ->
            if (fret <= 0 || isUnderBarre(barre, s, fret, chord.fingers[s])) return@forEachIndexed
            val c = Offset(x(s), yCenter(fret))
            drawCircle(dot, r, c)
            val finger = chord.fingers[s]
            if (showFingers && finger > 0) drawCenteredText(measurer, finger.toString(), c, onDot, r * 1.2f)
        }
    }
}

private fun isUnderBarre(barre: Barre?, string: Int, fret: Int, finger: Int) =
    barre != null && fret == barre.fret && string in barre.from..barre.to && finger == barre.finger

private fun DrawScope.drawCenteredText(
    measurer: TextMeasurer,
    text: String,
    center: Offset,
    color: Color,
    sizePx: Float,
) {
    val layout = measurer.measure(
        text,
        TextStyle(color = color, fontSize = sizePx.toSp(), fontWeight = FontWeight.Bold),
    )
    drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f))
}

@Preview(widthDp = 160, showBackground = true)
@Composable
private fun ChordDiagramPreview() = GuitaringoTheme {
    ChordDiagram(
        Chord(
            "F", "F", "major", listOf(1, 3, 3, 2, 1, 1), listOf(1, 3, 4, 2, 1, 1),
            barre = Barre(1, 0, 5, 1),
        ),
    )
}
