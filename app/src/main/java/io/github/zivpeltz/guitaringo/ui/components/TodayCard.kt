package io.github.zivpeltz.guitaringo.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.data.db.DailyActivity
import io.github.zivpeltz.guitaringo.data.settings.Settings
import io.github.zivpeltz.guitaringo.data.streakFor
import io.github.zivpeltz.guitaringo.domain.Level
import io.github.zivpeltz.guitaringo.domain.StreakState
import io.github.zivpeltz.guitaringo.domain.XpRules
import java.time.LocalDate

/** Today's numbers, shared by the Path and Progress screens. */
data class TodayStatus(
    val streak: StreakState,
    val todaySeconds: Int,
    val goalSeconds: Int,
    val xpToday: Int,
    val totalXp: Int,
    val level: Level,
) {
    val goalProgress: Float get() = (todaySeconds.toFloat() / goalSeconds).coerceIn(0f, 1f)

    companion object {
        fun from(days: List<DailyActivity>, settings: Settings, today: LocalDate = LocalDate.now()): TodayStatus {
            val row = days.find { it.date == today.toString() }
            val totalXp = days.sumOf { it.xp }
            return TodayStatus(
                streak = streakFor(days, settings.goalSeconds, today),
                todaySeconds = row?.practiceSeconds ?: 0,
                goalSeconds = settings.goalSeconds,
                xpToday = row?.xp ?: 0,
                totalXp = totalXp,
                level = XpRules.level(totalXp),
            )
        }
    }
}

@Composable
fun TodayCard(
    status: TodayStatus,
    nextLessonTitle: String?,
    onContinue: () -> Unit,
    onLogPractice: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (status.streak.todayDone) "🔥" else "🪵", style = MaterialTheme.typography.headlineLarge)
                Column(Modifier.padding(start = 8.dp).weight(1f)) {
                    Text(
                        "${status.streak.current}-day streak",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        when {
                            status.streak.todayDone -> "Goal done for today. Nice!"
                            status.streak.inDanger -> "Practise today to keep it going"
                            else -> "Meet today's goal to start one"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Level ${status.level.level}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (status.streak.freezes > 0) {
                        Text("🧊 ×${status.streak.freezes}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Text(
                if (status.todaySeconds >= status.goalSeconds) "Today: ${status.todaySeconds / 60} min, goal met ✓ · +${status.xpToday} XP"
                else "Today: ${status.todaySeconds / 60} of ${status.goalSeconds / 60} min · +${status.xpToday} XP",
                style = MaterialTheme.typography.labelLarge,
            )
            LinearProgressIndicator(
                progress = { status.goalProgress },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                trackColor = MaterialTheme.colorScheme.surface,
            )
            Spacer(Modifier.height(2.dp))
            if (nextLessonTitle != null) {
                Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
                    Text("Continue: $nextLessonTitle", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            OutlinedButton(onClick = onLogPractice, modifier = Modifier.fillMaxWidth()) { Text("Practice timer") }
        }
    }
}
