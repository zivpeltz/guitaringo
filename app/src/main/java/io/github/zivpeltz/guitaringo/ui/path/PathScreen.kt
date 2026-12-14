package io.github.zivpeltz.guitaringo.ui.path

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.zivpeltz.guitaringo.data.AppContainer
import io.github.zivpeltz.guitaringo.data.curriculum.CourseUnit
import io.github.zivpeltz.guitaringo.data.curriculum.Lesson
import io.github.zivpeltz.guitaringo.domain.LessonState
import io.github.zivpeltz.guitaringo.domain.PathLogic
import io.github.zivpeltz.guitaringo.domain.UnitStatus
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.TodayCard
import io.github.zivpeltz.guitaringo.ui.components.TodayStatus
import io.github.zivpeltz.guitaringo.ui.lesson.LessonSource
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PathUi(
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
        PathUi(statuses, PathLogic.nextLesson(statuses), TodayStatus.from(days, settings), settings.showExternalLessonLinks)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun unlock(unitId: String) {
        viewModelScope.launch { container.progress.unlockUnit(unitId) }
    }
}

@Composable
fun PathScreen(onOpenLesson: (String) -> Unit, onOpenTimer: () -> Unit) {
    val container = appContainer()
    val vm = viewModel { PathViewModel(container) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    var askUnlock by remember { mutableStateOf<CourseUnit?>(null) }
    val state = ui ?: return Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            TodayCard(
                status = state.today,
                nextLessonTitle = state.next?.second?.title,
                onContinue = { state.next?.let { onOpenLesson(it.second.id) } },
                onLogPractice = onOpenTimer,
            )
        }
        items(state.statuses, key = { it.unit.id }) { status ->
            UnitCard(
                status = status,
                showExternalLinks = state.showExternalLinks,
                onOpenLesson = onOpenLesson,
                onLockedTap = { askUnlock = status.unit },
            )
        }
    }

    askUnlock?.let { unit ->
        AlertDialog(
            onDismissRequest = { askUnlock = null },
            title = { Text("Unlock “${unit.title}”?") },
            text = {
                Text("Units open once you finish the one before. If you already know this material, you can unlock it now.")
            },
            confirmButton = {
                TextButton(onClick = { vm.unlock(unit.id); askUnlock = null }) { Text("Unlock") }
            },
            dismissButton = { TextButton(onClick = { askUnlock = null }) { Text("Not yet") } },
        )
    }
}

@Composable
private fun UnitCard(
    status: UnitStatus,
    showExternalLinks: Boolean,
    onOpenLesson: (String) -> Unit,
    onLockedTap: () -> Unit,
) {
    val unit = status.unit
    val uriHandler = LocalUriHandler.current
    val done = status.lessonStates.count { it == LessonState.Done }
    Card(
        Modifier
            .fillMaxWidth()
            .alpha(if (status.unlocked) 1f else 0.6f)
            .then(if (status.unlocked) Modifier else Modifier.clickable(onClick = onLockedTap)),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Grade ${unit.grade} · $done/${unit.lessons.size} lessons",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (!status.unlocked) {
                    Icon(Icons.Filled.Lock, contentDescription = "Locked")
                } else if (status.complete) {
                    Text(
                        "★".repeat(status.crowns) + "☆".repeat(PathLogic.MAX_CROWNS - status.crowns),
                        color = MaterialTheme.colorScheme.tertiary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            Text(unit.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(unit.description, style = MaterialTheme.typography.bodyMedium)
            if (status.needsReview) {
                AssistChip(
                    onClick = { onOpenLesson(LessonSource.review(unit.id)) },
                    label = { Text("Getting rusty: review (${status.daysSincePractice} days)") },
                    leadingIcon = { Text("🔁") },
                )
            }
            if (showExternalLinks && unit.externalUrl != null && status.unlocked) {
                TextButton(
                    onClick = { uriHandler.openUri(unit.externalUrl) },
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                    Text("  Watch free video lessons (external site)")
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
        unit.lessons.forEachIndexed { i, lesson ->
            val state = status.lessonStates[i]
            ListItem(
                headlineContent = {
                    Text(
                        (if (lesson.exam) "🏆 " else "") + lesson.title,
                        fontWeight = if (state == LessonState.Available || lesson.exam) FontWeight.Bold else null,
                    )
                },
                supportingContent = {
                    Text(
                        when (state) {
                            LessonState.Done -> if (lesson.exam) "Passed · tap to take it again" else "Done · tap to practise again"
                            LessonState.Available -> "${lesson.exercises.size} steps · " +
                                if (lesson.exam) "exam: pass with ${Lesson.MAX_EXAM_MISTAKES} mistakes or fewer" else "up next"
                            LessonState.Locked -> "Locked"
                        },
                    )
                },
                leadingContent = {
                    when (state) {
                        LessonState.Done -> Icon(Icons.Filled.CheckCircle, "Completed", tint = MaterialTheme.colorScheme.primary)
                        LessonState.Available -> Icon(Icons.Filled.PlayCircle, "Start", tint = MaterialTheme.colorScheme.primary)
                        LessonState.Locked -> Icon(Icons.Filled.Lock, "Locked")
                    }
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                modifier = Modifier.clickable {
                    when {
                        !status.unlocked -> onLockedTap()
                        state != LessonState.Locked -> onOpenLesson(lesson.id)
                    }
                },
            )
        }
    }
}
