package io.github.zivpeltz.guitaringo.ui.path

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.zivpeltz.guitaringo.data.AppContainer
import io.github.zivpeltz.guitaringo.data.curriculum.CourseUnit
import io.github.zivpeltz.guitaringo.data.curriculum.Curriculum
import io.github.zivpeltz.guitaringo.data.curriculum.Lesson
import io.github.zivpeltz.guitaringo.domain.LessonState
import io.github.zivpeltz.guitaringo.domain.PathLogic
import io.github.zivpeltz.guitaringo.domain.ReviewBuilder
import io.github.zivpeltz.guitaringo.domain.UnitStatus
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.ChunkyButton
import io.github.zivpeltz.guitaringo.ui.components.ChunkyOutlineButton
import io.github.zivpeltz.guitaringo.ui.components.ChunkySurface
import io.github.zivpeltz.guitaringo.ui.components.Pill
import io.github.zivpeltz.guitaringo.ui.components.Pip
import io.github.zivpeltz.guitaringo.ui.components.PipMood
import io.github.zivpeltz.guitaringo.ui.components.TodayCard
import io.github.zivpeltz.guitaringo.ui.components.TodayStatus
import io.github.zivpeltz.guitaringo.ui.lesson.LessonSource
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import io.github.zivpeltz.guitaringo.ui.theme.GradeColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.sin

data class PathUi(
    val curriculum: Curriculum,
    val statuses: List<UnitStatus>,
    val next: Pair<CourseUnit, Lesson>?,
    val today: TodayStatus,
    val showExternalLinks: Boolean,
)

class PathViewModel(private val container: AppContainer) : ViewModel() {
    val ui: StateFlow<PathUi?> = combine(
        flow { emit(container.curriculum.get()) },
        container.progress.completions,
        container.progress.units,
        container.progress.days,
        container.settings.settings,
    ) { c, done, units, days, settings ->
        val statuses = PathLogic.statuses(c.units, done, units, System.currentTimeMillis())
        PathUi(c, statuses, PathLogic.nextLesson(statuses), TodayStatus.from(days, settings), settings.showExternalLessonLinks)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun skipTo(lessonId: String) {
        val c = ui.value?.curriculum ?: return
        viewModelScope.launch { container.progress.skipTo(c, lessonId) }
    }

    fun undoSkips(unitId: String) {
        val c = ui.value?.curriculum ?: return
        viewModelScope.launch { container.progress.undoSkips(c, listOf(unitId)) }
    }
}

/** A tapped lesson: what the bottom sheet is about. */
private data class Picked(val unit: UnitStatus, val index: Int) {
    val lesson: Lesson get() = unit.unit.lessons[index]
    val state: LessonState get() = if (unit.unlocked) unit.lessonStates[index] else LessonState.Locked
}

private val NodeSize = 70.dp
private val ExamSize = 84.dp
private val RowHeight = 104.dp
private val Swing = 78.dp

/** Horizontal place of the n-th lesson on the winding trail, from -1 (left) to 1 (right). */
private fun trail(n: Int): Float = sin(n * 0.9f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PathScreen(onOpenLesson: (String) -> Unit, onOpenTimer: () -> Unit) {
    val container = appContainer()
    val vm = viewModel { PathViewModel(container) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    var picked by remember { mutableStateOf<Picked?>(null) }
    val state = ui ?: return Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 40.dp)) {
        item {
            TodayCard(
                status = state.today,
                nextLessonTitle = state.next?.second?.title,
                onContinue = { state.next?.let { onOpenLesson(it.second.id) } },
                onLogPractice = onOpenTimer,
            )
            Spacer(Modifier.height(20.dp))
        }
        var n = 0
        state.statuses.forEachIndexed { u, status ->
            item(key = status.unit.id) {
                UnitBanner(
                    status = status,
                    number = state.statuses.take(u + 1).count { it.unit.grade == status.unit.grade },
                    showExternalLinks = state.showExternalLinks,
                    onReview = { onOpenLesson(LessonSource.review(status.unit.id)) },
                    onUndoSkips = { vm.undoSkips(status.unit.id) },
                    onLockedTap = { picked = Picked(status, 0) },
                )
            }
            status.unit.lessons.forEachIndexed { i, lesson ->
                val position = n++
                val isLast = i == status.unit.lessons.lastIndex
                item(key = lesson.id) {
                    LessonNodeRow(
                        lesson = lesson,
                        state = if (status.unlocked) status.lessonStates[i] else LessonState.Locked,
                        isNext = state.next?.second?.id == lesson.id,
                        colors = Fun.grade(status.unit.grade),
                        x = trail(position),
                        nextX = if (isLast) null else trail(position + 1),
                        onClick = { picked = Picked(status, i) },
                    )
                }
            }
            item(key = status.unit.id + "_end") { Spacer(Modifier.height(18.dp)) }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Pip(PipMood.Sleepy, size = 64.dp)
                Text(
                    "That's the end of the beginner grades, for now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    picked?.let { p ->
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { picked = null }, sheetState = sheet) {
            LessonSheet(
                picked = p,
                curriculum = state.curriculum,
                onStart = { picked = null; onOpenLesson(p.lesson.id) },
                onQuickCheck = { picked = null; onOpenLesson(LessonSource.placement(p.lesson.id)) },
                onSkip = { picked = null; vm.skipTo(p.lesson.id) },
            )
        }
    }
}

@Composable
private fun UnitBanner(
    status: UnitStatus,
    number: Int,
    showExternalLinks: Boolean,
    onReview: () -> Unit,
    onUndoSkips: () -> Unit,
    onLockedTap: () -> Unit,
) {
    val unit = status.unit
    val g = Fun.grade(unit.grade)
    val uriHandler = LocalUriHandler.current
    val locked = !status.unlocked
    ChunkySurface(
        onClick = if (locked) onLockedTap else null,
        color = if (locked) Fun.colors.locked else g.main,
        lip = if (locked) Fun.colors.lockedLip else g.lip,
        contentAlignment = Alignment.TopStart,
    ) {
        val ink = if (locked) Fun.colors.inkSoft else g.onMain
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "GRADE ${unit.grade} · UNIT $number",
                    style = MaterialTheme.typography.labelMedium,
                    color = ink.copy(alpha = 0.85f),
                    modifier = Modifier.weight(1f),
                )
                when {
                    locked -> Text("🔒", style = MaterialTheme.typography.titleMedium)
                    status.complete -> Text(
                        "★".repeat(status.crowns) + "☆".repeat(PathLogic.MAX_CROWNS - status.crowns),
                        color = ink,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            Text(unit.title, style = MaterialTheme.typography.headlineSmall, color = ink)
            Text(unit.description, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.9f))
            if (locked) {
                Text("Already know this? Tap to jump here.", style = MaterialTheme.typography.labelLarge, color = ink)
            }
            val actions = buildList<Pair<String, () -> Unit>> {
                if (status.needsReview) add("🔁 Getting rusty: review" to onReview)
                if (status.skippedCount > 0) add("↩ Undo ${status.skippedCount} skipped" to onUndoSkips)
                if (showExternalLinks && unit.externalUrl != null && !locked) {
                    add("▶ Free video lessons ↗" to { uriHandler.openUri(unit.externalUrl) })
                }
            }
            if (actions.isNotEmpty()) {
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.forEach { (label, action) ->
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = ink,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable(onClick = action)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

/** One stop on the trail: a round node, its title beside it, and a dotted line to the next stop. */
@Composable
private fun LessonNodeRow(
    lesson: Lesson,
    state: LessonState,
    isNext: Boolean,
    colors: GradeColors,
    x: Float,
    nextX: Float?,
    onClick: () -> Unit,
) {
    val dots = if (state == LessonState.Locked) Fun.colors.lockedLip else colors.main.copy(alpha = 0.55f)
    val size = if (lesson.exam) ExamSize else NodeSize
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .drawBehind {
                if (nextX != null) {
                    val cx = this.size.width / 2
                    val swing = Swing.toPx()
                    val from = Offset(cx + x * swing, this.size.height / 2)
                    val to = Offset(cx + nextX * swing, this.size.height * 1.5f)
                    val bend = this.size.height * 0.5f
                    val path = Path().apply {
                        moveTo(from.x, from.y)
                        cubicTo(from.x, from.y + bend, to.x, to.y - bend, to.x, to.y)
                    }
                    drawPath(
                        path, dots,
                        style = Stroke(
                            width = 6.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 14.dp.toPx())),
                        ),
                    )
                }
            },
    ) {
        val half = maxWidth / 2
        val centre = half + Swing * x
        LessonNode(
            lesson, state, isNext, colors, size, onClick,
            Modifier.align(Alignment.CenterStart).offset(x = centre - size / 2),
        )
        // Title on the roomier side of the node, as wide as the space there.
        val gap = size / 2 + 12.dp
        val onRight = x <= 0f
        val labelWidth = if (onRight) maxWidth - (centre + gap) else centre - gap
        Column(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = if (onRight) centre + gap else 0.dp)
                .width(labelWidth.coerceAtLeast(60.dp)),
            horizontalAlignment = if (onRight) Alignment.Start else Alignment.End,
        ) {
            Text(
                lesson.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (state == LessonState.Locked) Fun.colors.inkSoft else MaterialTheme.colorScheme.onSurface,
                textAlign = if (onRight) TextAlign.Start else TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = when (state) {
                LessonState.Done -> if (lesson.exam) "Passed" else "Done"
                LessonState.Skipped -> "Skipped"
                LessonState.Available -> if (lesson.exam) "Exam" else "${lesson.exercises.size} steps"
                LessonState.Locked -> if (lesson.exam) "Exam" else ""
            }
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.labelSmall, color = Fun.colors.inkSoft)
        }
    }
}

@Composable
private fun LessonNode(
    lesson: Lesson,
    state: LessonState,
    isNext: Boolean,
    colors: GradeColors,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduce = Fun.reduceMotion
    val still = remember { mutableFloatStateOf(0f) }
    val bob = if (isNext && !reduce) rememberInfiniteTransition(label = "bob").animateFloat(
        0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "bob",
    ) else still
    val (face, lip, ink) = when (state) {
        LessonState.Done -> Triple(colors.main, colors.lip, colors.onMain)
        LessonState.Available -> Triple(colors.main, colors.lip, colors.onMain)
        LessonState.Skipped -> Triple(MaterialTheme.colorScheme.surfaceContainerLowest, colors.main.copy(alpha = 0.45f), colors.main)
        LessonState.Locked -> Triple(Fun.colors.locked, Fun.colors.lockedLip, Fun.colors.inkSoft)
    }
    val icon = when {
        lesson.exam -> "🏆"
        state == LessonState.Done -> "✓"
        state == LessonState.Skipped -> "↷"
        state == LessonState.Available -> "★"
        else -> "🔒"
    }
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        ChunkySurface(
            onClick = onClick,
            modifier = Modifier
                .width(size)
                .offset(y = (-6 * bob.value).dp)
                .semantics(mergeDescendants = true) { contentDescription = "${lesson.title}: ${state.name.lowercase()}" },
            color = face,
            lip = lip,
            shape = CircleShape,
            lipHeight = 6.dp,
            minHeight = size,
            border = if (state == LessonState.Skipped) BorderStroke(3.dp, colors.main) else null,
        ) {
            Text(
                icon,
                style = if (lesson.exam) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
                color = ink,
            )
        }
        if (isNext) {
            Text(
                "START",
                style = MaterialTheme.typography.labelMedium,
                color = colors.main,
                modifier = Modifier
                    .offset(y = (-30 - 6 * bob.value).dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun LessonSheet(
    picked: Picked,
    curriculum: Curriculum,
    onStart: () -> Unit,
    onQuickCheck: () -> Unit,
    onSkip: () -> Unit,
) {
    val lesson = picked.lesson
    val unit = picked.unit.unit
    val g = Fun.grade(unit.grade)
    Column(
        Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Pill("GRADE ${unit.grade} · ${unit.title.uppercase()}", g.container, g.main)
        Text((if (lesson.exam) "🏆 " else "") + lesson.title, style = MaterialTheme.typography.headlineSmall)
        val steps = "${lesson.exercises.size} steps"
        when (picked.state) {
            LessonState.Available -> {
                Text(
                    if (lesson.exam) "$steps · pass with ${Lesson.MAX_EXAM_MISTAKES} mistakes or fewer to finish the grade." else steps,
                    style = MaterialTheme.typography.bodyLarge,
                )
                ChunkyButton("Start", onClick = onStart, color = g.main, lip = g.lip, contentColor = g.onMain)
            }
            LessonState.Done -> {
                Text("$steps · done. Practising it again earns XP and crowns.", style = MaterialTheme.typography.bodyLarge)
                ChunkyButton("Practise again", onClick = onStart, color = g.main, lip = g.lip, contentColor = g.onMain)
            }
            LessonState.Skipped -> {
                Text("You skipped this one. Doing it for real earns its XP.", style = MaterialTheme.typography.bodyLarge)
                ChunkyButton("Do it now", onClick = onStart, color = g.main, lip = g.lip, contentColor = g.onMain)
            }
            LessonState.Locked -> {
                Text(
                    "Already know the lessons before this one? Jump here: earlier lessons are marked as skipped " +
                        "(no XP), and you can go back to any of them.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                val canCheck = ReviewBuilder.placement(curriculum.units, lesson.id).size >= 4
                if (canCheck) {
                    ChunkyButton(
                        "Quick check first (${ReviewBuilder.PLACEMENT_ITEMS} questions)",
                        onClick = onQuickCheck,
                        color = g.main, lip = g.lip, contentColor = g.onMain,
                    )
                }
                ChunkyOutlineButton("Just skip to here", onClick = onSkip, contentColor = g.main)
            }
        }
    }
}
