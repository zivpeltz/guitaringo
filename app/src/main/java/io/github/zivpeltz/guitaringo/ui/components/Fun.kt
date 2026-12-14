package io.github.zivpeltz.guitaringo.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.ui.theme.Fun

/** Springy settings shared by every press: quick, with a little bounce. */
private fun <T> pressSpring() = spring<T>(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow)

/**
 * A chunky, tactile button: a coloured block sitting on a darker "lip" that it sinks into when
 * pressed. [lip] defaults to a darker shade of [color].
 */
@Composable
fun ChunkyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    lip: Color = Fun.colors.primaryLip,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    enabled: Boolean = true,
    leading: String? = null,
    height: Dp = 54.dp,
) {
    val disabled = Fun.colors.locked
    ChunkySurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        color = if (enabled) color else disabled,
        lip = if (enabled) lip else Fun.colors.lockedLip,
        shape = RoundedCornerShape(18.dp),
        enabled = enabled,
        minHeight = height,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) Text(leading, modifier = Modifier.padding(end = 8.dp))
            Text(
                text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) contentColor else Fun.colors.inkSoft,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** A white button with a soft lip, for second choices. */
@Composable
fun ChunkyOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    leading: String? = null,
    enabled: Boolean = true,
) {
    ChunkySurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        lip = Fun.colors.cardLip,
        border = BorderStroke(2.dp, Fun.colors.cardBorder),
        shape = RoundedCornerShape(18.dp),
        enabled = enabled,
        minHeight = 54.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) Text(leading, modifier = Modifier.padding(end = 8.dp))
            Text(
                text,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) contentColor else Fun.colors.inkSoft,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * The building block: a rounded surface with a lip underneath. When [onClick] is set it presses
 * down with a spring and a light haptic tick.
 */
@Composable
fun ChunkySurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    lip: Color = Fun.colors.cardLip,
    border: BorderStroke? = null,
    shape: Shape = MaterialTheme.shapes.large,
    lipHeight: Dp = 4.dp,
    enabled: Boolean = true,
    minHeight: Dp = 0.dp,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val sink by animateDpAsState(if (pressed && enabled && onClick != null) lipHeight else 0.dp, pressSpring(), label = "sink")
    // propagateMinConstraints: the face takes the size the caller gives (e.g. fillMaxWidth or a
    // fixed width) but can also just wrap its content.
    Box(modifier.padding(bottom = lipHeight), propagateMinConstraints = true) {
        // The lip: the same shape, shifted down, in the darker colour.
        Box(
            Modifier.matchParentSize().offset(y = lipHeight).clip(shape).background(lip),
        )
        Box(
            Modifier
                .offset(y = sink)
                .heightIn(min = minHeight)
                .clip(shape)
                .background(color)
                .then(if (border != null) Modifier.border(border, shape) else Modifier)
                .then(
                    if (onClick != null) Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = enabled,
                        role = Role.Button,
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                        onClick()
                    } else Modifier,
                ),
            contentAlignment = contentAlignment,
            content = content,
        )
    }
}

/** A white card with a soft border and lip. */
@Composable
fun FunCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    lip: Color = Fun.colors.cardLip,
    border: Color? = Fun.colors.cardBorder,
    padding: Dp = 18.dp,
    spacing: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    ChunkySurface(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        color = color,
        lip = lip,
        border = border?.let { BorderStroke(2.dp, it) },
        contentAlignment = Alignment.TopStart,
    ) {
        Column(Modifier.fillMaxWidth().padding(padding), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
}

/** Shrinks a little while pressed, then springs back. */
@Composable
fun Modifier.bouncyClick(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, pressSpring(), label = "bounce")
    return this
        .scale(scale)
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

/** A small rounded tag. */
@Composable
fun Pill(text: String, color: Color, contentColor: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = contentColor,
        modifier = modifier.clip(CircleShape).background(color).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** A number with a label in a soft bubble: XP, accuracy, time… */
@Composable
fun StatBubble(icon: String, value: String, label: String, color: Color, modifier: Modifier = Modifier, labelColor: Color = color) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .border(2.dp, color, RoundedCornerShape(20.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = labelColor)
        Text("$icon $value", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * A fat, rounded progress bar with a highlight stripe; the fill eases to its new value with a
 * spring, and a soft shine slides across it every few seconds.
 */
@Composable
fun ProgressPill(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    track: Color = Fun.colors.locked,
    height: Dp = 16.dp,
) {
    val animated by animateFloatAsState(
        progress.coerceIn(0f, 1f),
        spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
        label = "progress",
    )
    val reduce = Fun.reduceMotion
    val shine = if (reduce) null else rememberInfiniteTransition(label = "shine").animateFloat(
        -0.3f, 1.6f, infiniteRepeatable(tween(2600)), label = "shine",
    )
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        if (animated > 0.001f) {
            Box(
                Modifier
                    .fillMaxWidth(animated)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(color)
                    .drawWithContent {
                        drawContent()
                        // Highlight stripe along the top.
                        val inset = size.height * 0.28f
                        drawRoundRect(
                            Color.White.copy(alpha = 0.32f),
                            topLeft = Offset(inset, size.height * 0.2f),
                            size = Size((size.width - inset * 2).coerceAtLeast(0f), size.height * 0.22f),
                            cornerRadius = CornerRadius(size.height),
                        )
                        shine?.let { s ->
                            val x = s.value * size.width
                            drawRect(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent),
                                    startX = x - size.height * 2, endX = x + size.height * 2,
                                ),
                            )
                        }
                    },
            )
        }
    }
}

/** A speech bubble with a little tail pointing left (towards whoever is talking). */
@Composable
fun SpeechBubble(text: String, modifier: Modifier = Modifier) {
    val bg = MaterialTheme.colorScheme.surfaceContainerLowest
    val border = Fun.colors.cardBorder
    Box(
        modifier
            .padding(start = 10.dp)
            .drawBehind {
                val tail = 10.dp.toPx()
                val y = size.height / 2
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, y - tail)
                    lineTo(-tail, y)
                    lineTo(0f, y + tail)
                    close()
                }
                drawPath(path, border)
                translate(left = 2.5f) { drawPath(path, bg) }
            }
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(2.dp, border, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** A heading for a section of a screen. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = modifier.padding(top = 6.dp))
}

/** Content coloured for sitting on a [color] background. */
@Composable
fun OnColor(color: Color, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides color, content = content)
}

/** A round chunky button with a symbol, for +/− controls. */
@Composable
fun RoundButton(symbol: String, description: String, size: Dp = 56.dp, onClick: () -> Unit) {
    ChunkySurface(
        onClick = onClick,
        modifier = Modifier.size(size).semantics(mergeDescendants = true) { contentDescription = description },
        color = MaterialTheme.colorScheme.primaryContainer,
        lip = Fun.colors.primaryLip.copy(alpha = 0.5f),
        shape = CircleShape,
        minHeight = size - 4.dp,
    ) {
        Text(symbol, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
    }
}

/** One chunky chip that can be on or off. */
@Composable
fun ToggleChip(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    ChunkySurface(
        onClick = onClick,
        modifier = modifier.semantics { stateDescription = if (on) "Selected" else "Not selected" },
        color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        lip = if (on) Fun.colors.primaryLip.copy(alpha = 0.6f) else Fun.colors.cardLip,
        border = BorderStroke(2.dp, if (on) MaterialTheme.colorScheme.primary else Fun.colors.cardBorder),
        shape = CircleShape,
        lipHeight = 3.dp,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

/** A round, coloured badge holding an emoji: the icon for a card. */
@Composable
fun EmojiBadge(emoji: String, color: Color, modifier: Modifier = Modifier, size: Dp = 52.dp) {
    Box(
        modifier.size(size).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) { Text(emoji, style = MaterialTheme.typography.headlineSmall) }
}

/** A row of chunky choice chips (only one selected). */
@Composable
fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            ChunkySurface(
                onClick = { onSelect(value) },
                modifier = Modifier.weight(1f).semantics { stateDescription = if (on) "Selected" else "Not selected" },
                color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                lip = if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else Fun.colors.cardLip,
                border = BorderStroke(2.dp, if (on) MaterialTheme.colorScheme.primary else Fun.colors.cardBorder),
                shape = CircleShape,
                lipHeight = 3.dp,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}
