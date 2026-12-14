package io.github.zivpeltz.guitaringo.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.zivpeltz.guitaringo.notify.Reminders
import io.github.zivpeltz.guitaringo.ui.about.About
import io.github.zivpeltz.guitaringo.ui.appContainer
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val s = settings ?: return
    var pickTime by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }

    fun saveReminder(enabled: Boolean, hour: Int = s.reminderHour, minute: Int = s.reminderMinute) {
        scope.launch {
            container.settings.setReminder(enabled, hour, minute)
            Reminders.schedule(context, enabled, hour, minute)
        }
    }
    val askPermission = rememberNotificationPermission { granted ->
        permissionDenied = !granted
        if (granted) saveReminder(true)
    }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Settings", style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsCard("Daily goal") {
                Text("How long you want to practise each day. Meeting it keeps your streak going.", style = MaterialTheme.typography.bodyMedium)
                GoalPicker(s.dailyGoalMinutes) { m -> scope.launch { container.settings.setDailyGoal(m) } }
            }
            SettingsCard("Daily reminder") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Remind me if I haven't practised", modifier = Modifier.weight(1f))
                    Switch(
                        checked = s.reminderEnabled,
                        onCheckedChange = { on -> if (on) askPermission() else saveReminder(false) },
                    )
                }
                if (s.reminderEnabled) {
                    TextButton(onClick = { pickTime = true }) { Text("At ${formatTime(s.reminderHour, s.reminderMinute)} · change") }
                }
                if (permissionDenied) {
                    Text(
                        "Notifications are turned off for Guitaringo. Allow them in Android settings to get reminders.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            SettingsCard("Lessons") {
                Row(
                    Modifier.fillMaxWidth().clickable {
                        scope.launch { container.settings.setShowExternalLessonLinks(!s.showExternalLessonLinks) }
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Show links to free video lessons (external sites)", modifier = Modifier.weight(1f))
                    Switch(
                        checked = s.showExternalLessonLinks,
                        onCheckedChange = { scope.launch { container.settings.setShowExternalLessonLinks(it) } },
                    )
                }
            }
            SettingsCard("Microphone") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Save chord-check recordings for debugging", modifier = Modifier.weight(1f))
                    Switch(
                        checked = s.saveRecordings,
                        onCheckedChange = { scope.launch { container.settings.setSaveRecordings(it) } },
                    )
                }
                Text(
                    "Off by default. When on, each chord check keeps a 3-second clip in this app's folder on your phone " +
                        "(Android/data/io.github.zivpeltz.guitaringo/files/recordings), so you can share it to help improve " +
                        "chord detection. Nothing is uploaded. Uninstalling deletes them.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            SettingsCard("About Guitaringo") {
                Text("Version $version · open source (MIT licence)", style = MaterialTheme.typography.bodyMedium)
                Text(About.DISCLAIMER, style = MaterialTheme.typography.bodySmall)
                Text(About.PRIVACY, style = MaterialTheme.typography.bodySmall)
                Text(About.SAFETY, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { uriHandler.openUri(About.REPO_URL) }) { Text("Source code on GitHub") }
            }
        }
    }

    if (pickTime) {
        ReminderTimeDialog(
            hour = s.reminderHour,
            minute = s.reminderMinute,
            onDismiss = { pickTime = false },
            onConfirm = { h, m -> pickTime = false; saveReminder(true, h, m) },
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}
