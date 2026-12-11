package io.github.zivpeltz.guitaringo.ui.path

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayCircle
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.zivpeltz.guitaringo.data.ProgressRepository
import io.github.zivpeltz.guitaringo.data.curriculum.CourseUnit
import io.github.zivpeltz.guitaringo.data.curriculum.CurriculumRepository
import io.github.zivpeltz.guitaringo.data.db.LessonCompletion
import io.github.zivpeltz.guitaringo.data.settings.SettingsRepository
import io.github.zivpeltz.guitaringo.ui.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

data class PathUi(
    val units: List<CourseUnit>,
    val completions: Map<String, LessonCompletion>,
    val showExternalLinks: Boolean,
)

class PathViewModel(
    curriculum: CurriculumRepository,
    progress: ProgressRepository,
    settings: SettingsRepository,
) : ViewModel() {
    val ui: StateFlow<PathUi?> = combine(
        flow { emit(curriculum.get()) },
        progress.completions,
        settings.settings,
    ) { c, done, s -> PathUi(c.units, done, s.showExternalLessonLinks) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun PathScreen(onOpenLesson: (String) -> Unit) {
    val container = appContainer()
    val vm = viewModel { PathViewModel(container.curriculum, container.progress, container.settings) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val state = ui ?: return Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Your path", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        items(state.units, key = { it.id }) { unit ->
            UnitCard(unit, state.completions, state.showExternalLinks, onOpenLesson)
        }
    }
}

@Composable
private fun UnitCard(
    unit: CourseUnit,
    completions: Map<String, LessonCompletion>,
    showExternalLinks: Boolean,
    onOpenLesson: (String) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val done = unit.lessons.count { it.id in completions }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            Text(
                "Grade ${unit.grade} · $done/${unit.lessons.size} lessons",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(unit.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(unit.description, style = MaterialTheme.typography.bodyMedium)
            if (showExternalLinks && unit.externalUrl != null) {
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
        unit.lessons.forEach { lesson ->
            val completion = completions[lesson.id]
            ListItem(
                headlineContent = { Text(lesson.title) },
                supportingContent = {
                    Text(
                        if (completion == null) "${lesson.exercises.size} steps"
                        else if (completion.timesCompleted == 1) "Done" else "Done ×${completion.timesCompleted}",
                    )
                },
                leadingContent = {
                    if (completion != null) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Completed", tint = MaterialTheme.colorScheme.primary)
                    } else {
                        Icon(Icons.Filled.PlayCircle, contentDescription = null)
                    }
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                modifier = Modifier.clickable { onOpenLesson(lesson.id) },
            )
        }
    }
}

