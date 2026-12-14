package io.github.zivpeltz.guitaringo.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale

/** Bar colours checked with the dataviz palette validator against the card surfaces (light / dark). */
private val BarLight = Color(0xFFE8590C)
private val BarDark = Color(0xFFEE7030)

/**
 * Practice minutes for the last 7 days (oldest first, today last), with a dashed daily-goal line.
 * One series, so no legend. The value shows for the selected bar only (today, or the one tapped).
 */
@Composable
fun WeekChart(days: List<Pair<LocalDate, Int>>, goalMinutes: Int, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    var selected by remember(days) { mutableIntStateOf(days.lastIndex) }
    val bar = if (isSystemInDarkTheme()) BarDark else BarLight
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val strongText = MaterialTheme.colorScheme.onSurface
    val gridColor = MaterialTheme.colorScheme.outline
    val baseline = MaterialTheme.colorScheme.outlineVariant
    val labelBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val description = days.joinToString(", ", prefix = "Practice minutes, last 7 days: ", postfix = ". Goal $goalMinutes minutes.") { (d, m) ->
        "${d.dayOfWeek.getDisplayName(DateTextStyle.SHORT, Locale.getDefault())} $m"
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(170.dp)
            .semantics { contentDescription = description }
            .pointerInput(days) {
                detectTapGestures { pos ->
                    selected = (pos.x / (size.width / days.size)).toInt().coerceIn(0, days.lastIndex)
                }
            },
    ) {
        val labelH = 22.dp.toPx()
        val topPad = 20.dp.toPx()
        val chartH = size.height - labelH - topPad
        val maxMinutes = maxOf(goalMinutes * 1.25f, (days.maxOfOrNull { it.second } ?: 0) * 1.1f, 1f)
        fun y(minutes: Float) = topPad + chartH * (1 - minutes / maxMinutes)
        val slot = size.width / days.size
        val barW = slot * 0.45f
        val r = 4.dp.toPx()
        val small = TextStyle(color = textColor, fontSize = 11.sp)

        // Goal line, recessive, labelled in text ink.
        val goalY = y(goalMinutes.toFloat())
        drawLine(
            gridColor, Offset(0f, goalY), Offset(size.width, goalY), 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
        )

        val base = topPad + chartH
        days.forEachIndexed { i, (date, minutes) ->
            val cx = slot * i + slot / 2
            if (minutes > 0) {
                val top = y(minutes.toFloat())
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            Rect(cx - barW / 2, top, cx + barW / 2, base),
                            topLeft = CornerRadius(r), topRight = CornerRadius(r),
                            bottomRight = CornerRadius.Zero, bottomLeft = CornerRadius.Zero,
                        ),
                    )
                }
                drawPath(path, bar)
            }
            val isToday = i == days.lastIndex
            val name = if (isToday) "Today" else date.dayOfWeek.getDisplayName(DateTextStyle.SHORT, Locale.getDefault())
            val label = measurer.measure(
                name,
                small.copy(fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal, color = if (isToday) strongText else textColor),
            )
            drawText(label, topLeft = Offset(cx - label.size.width / 2, base + 4.dp.toPx()))
            if (i == selected) {
                val value = measurer.measure("$minutes min", TextStyle(color = strongText, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                val top = if (minutes > 0) y(minutes.toFloat()) else base
                drawText(
                    value,
                    topLeft = Offset(
                        (cx - value.size.width / 2).coerceIn(0f, size.width - value.size.width),
                        (top - value.size.height - 2.dp.toPx()).coerceAtLeast(0f),
                    ),
                )
            }
        }
        drawLine(baseline, Offset(0f, base), Offset(size.width, base), 1.dp.toPx())
        // Drawn last, on a little tag, so a tall bar can't hide it.
        val goalLabel = measurer.measure("Goal $goalMinutes min", small)
        val pad = 4.dp.toPx()
        val tagTop = goalY - goalLabel.size.height - pad * 1.5f
        drawRoundRect(
            labelBg,
            topLeft = Offset(0f, tagTop),
            size = androidx.compose.ui.geometry.Size(goalLabel.size.width + pad * 2, goalLabel.size.height + pad),
            cornerRadius = CornerRadius(pad * 2),
        )
        drawText(goalLabel, topLeft = Offset(pad, tagTop + pad / 2))
    }
}
