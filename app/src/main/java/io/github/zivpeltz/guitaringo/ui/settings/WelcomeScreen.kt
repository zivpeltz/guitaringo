package io.github.zivpeltz.guitaringo.ui.settings

import io.github.zivpeltz.guitaringo.ui.components.ChunkyButton
import io.github.zivpeltz.guitaringo.ui.components.FunCard
import io.github.zivpeltz.guitaringo.ui.components.SpeechBubble
import io.github.zivpeltz.guitaringo.ui.components.PipMood
import io.github.zivpeltz.guitaringo.ui.components.Pip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.notify.Reminders
import io.github.zivpeltz.guitaringo.ui.about.About
import io.github.zivpeltz.guitaringo.ui.appContainer
import kotlinx.coroutines.launch

/** First launch: what the app is, the disclaimer, and a daily goal. */
@Composable
fun WelcomeScreen() {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var goal by remember { mutableIntStateOf(10) }
    var reminder by remember { mutableStateOf(false) }
    val askPermission = rememberNotificationPermission { granted -> reminder = granted }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pip(PipMood.Cheer, size = 92.dp)
            SpeechBubble("Hi, I'm Pip! Let's make guitar a daily habit.", Modifier.weight(1f))
        }
        Text("Welcome to Guitaringo", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Short lessons, one-minute chord drills, songs to play along with, and a streak to keep you coming back.",
            style = MaterialTheme.typography.bodyLarge,
        )
        FunCard {
            Text("Daily goal", style = MaterialTheme.typography.titleMedium)
            GoalPicker(goal) { goal = it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Remind me at ${formatTime(19, 0)} if I haven't practised", modifier = Modifier.weight(1f))
                Switch(checked = reminder, onCheckedChange = { on -> if (on) askPermission() else reminder = false })
            }
        }
        FunCard(color = MaterialTheme.colorScheme.surfaceContainer) {
            Text("Please note", style = MaterialTheme.typography.titleMedium)
            Text(About.DISCLAIMER, style = MaterialTheme.typography.bodySmall)
            Text(About.PRIVACY, style = MaterialTheme.typography.bodySmall)
            Text(About.SAFETY, style = MaterialTheme.typography.bodySmall)
        }
        ChunkyButton("Let's go", onClick = {
            scope.launch {
                container.settings.setDailyGoal(goal)
                container.settings.setReminder(reminder, 19, 0)
                Reminders.schedule(context, reminder, 19, 0)
                container.settings.markDisclaimerSeen()
            }
        })
    }
}
