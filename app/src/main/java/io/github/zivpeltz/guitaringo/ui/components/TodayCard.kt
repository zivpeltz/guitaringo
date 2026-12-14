package io.github.zivpeltz.guitaringo.ui.components

import io.github.zivpeltz.guitaringo.ui.theme.Fun
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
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
    FunCard(spacing = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StreakFlame(lit = status.streak.todayDone, goalProgress = status.goalProgress)
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text(
                    "${status.streak.current}-day streak",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    when {
                        status.streak.todayDone -> "Goal done for today. Nice!"
                        status.streak.inDanger -> "Practise today to keep it going"
                        else -> "Meet today's goal to start one"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("⭐ Level ${status.level.level}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    if (status.streak.freezes > 0) {
                        Pill("🧊 ×${status.streak.freezes}", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
        }
        Text(
            if (status.todaySeconds >= status.goalSeconds) "Today: ${status.todaySeconds / 60} min, goal met ✓ · +${status.xpToday} XP"
            else "Today: ${status.todaySeconds / 60} of ${status.goalSeconds / 60} min · +${status.xpToday} XP",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ProgressPill(status.goalProgress, color = Fun.colors.sun)
        if (nextLessonTitle != null) {
            ChunkyButton("Continue: $nextLessonTitle", onClick = onContinue, leading = "▶")
        }
        ChunkyOutlineButton("Practice timer", onClick = onLogPractice, leading = "⏱️")
    }
}
