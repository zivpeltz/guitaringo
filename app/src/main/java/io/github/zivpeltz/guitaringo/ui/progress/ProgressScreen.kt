package io.github.zivpeltz.guitaringo.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.zivpeltz.guitaringo.data.AppContainer
import io.github.zivpeltz.guitaringo.data.db.ChangeRecord
import io.github.zivpeltz.guitaringo.domain.Achievements
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.TodayStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

data class ProgressUi(
    val today: TodayStatus,
    /** Last 7 days, oldest first: date, minutes, goal met. */
    val week: List<Triple<LocalDate, Int, Boolean>>,
    val goalMinutes: Int,
    val totalMinutes: Int,
    val lessonsCompleted: Int,
    val records: List<ChangeRecord>,
    val unlocked: Set<String>,
)

class ProgressViewModel(container: AppContainer) : ViewModel() {
    val ui: StateFlow<ProgressUi?> = combine(
        container.progress.days,
        container.settings.settings,
        container.progress.changeRecords,
        container.progress.achievements,
        container.progress.completions,
    ) { days, settings, records, achievements, completions ->
        val today = TodayStatus.from(days, settings)
        val byDate = days.associateBy { it.date }
        val now = LocalDate.now()
        val week = (6 downTo 0).map { back ->
            val d = now.minusDays(back.toLong())
            val row = byDate[d.toString()]
            Triple(d, (row?.practiceSeconds ?: 0) / 60, row != null && (row.goalMet || row.practiceSeconds >= settings.goalSeconds))
        }
        ProgressUi(
            today = today,
            week = week,
            goalMinutes = settings.dailyGoalMinutes,
            totalMinutes = days.sumOf { it.practiceSeconds } / 60,
            lessonsCompleted = completions.size,
            records = records.sortedByDescending { it.bestPerMinute },
            unlocked = achievements.map { it.id }.toSet(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun ProgressScreen(onOpenSettings: () -> Unit) {
    val container = appContainer()
    val vm = viewModel { ProgressViewModel(container) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val state = ui ?: return Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Progress", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
        }

        Section("Streak") {
            val s = state.today.streak
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Stat("🔥 ${s.current}", "current")
                Stat("🏔️ ${s.longest}", "longest")
                Stat("🧊 ${s.freezes}", "freezes")
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                state.week.forEach { (date, _, met) ->
                    val frozen = date in s.frozenDays
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = MaterialTheme.typography.labelMedium)
                        Text(if (met) "🔥" else if (frozen) "🧊" else "·", style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            Text(
                "You earn a streak freeze every 7 days in a row (up to 2). A freeze covers a missed day automatically.",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Section("Level ${state.today.level.level}") {
            LinearProgressIndicator(
                progress = { state.today.level.xpIntoLevel.toFloat() / state.today.level.xpForNext },
                modifier = Modifier.fillMaxWidth().height(10.dp),
            )
            Text(
                "${state.today.level.xpIntoLevel} / ${state.today.level.xpForNext} XP to level ${state.today.level.level + 1} · ${state.today.totalXp} XP total",
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Section("Practice minutes, last 7 days") {
            WeekChart(state.week.map { it.first to it.second }, state.goalMinutes)
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Stat("${state.totalMinutes / 60}h ${state.totalMinutes % 60}m", "practised in total")
                Stat("${state.lessonsCompleted}", "lessons done")
            }
        }

        Section("Chord change bests") {
            if (state.records.isEmpty()) {
                Text("Do a one-minute changes drill to set your first record.", style = MaterialTheme.typography.bodyMedium)
            }
            state.records.forEach { r ->
                Row(Modifier.fillMaxWidth()) {
                    Text("${r.chordA} ↔ ${r.chordB}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text("${r.bestPerMinute} / min", fontWeight = FontWeight.Bold)
                }
            }
        }

        Section("Achievements · ${state.unlocked.size}/${Achievements.all.size}") {
            Achievements.all.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { a ->
                        val has = a.id in state.unlocked
                        Card(Modifier.weight(1f).alpha(if (has) 1f else 0.45f)) {
                            Column(Modifier.padding(10.dp)) {
                                Text(if (has) a.emoji else "🔒", style = MaterialTheme.typography.titleLarge)
                                Text(a.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text(a.description, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (row.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}
