package io.github.zivpeltz.guitaringo.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.zivpeltz.guitaringo.data.curriculum.Curriculum
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.ChunkyButton
import io.github.zivpeltz.guitaringo.ui.components.ChunkySurface
import io.github.zivpeltz.guitaringo.ui.components.Pip
import io.github.zivpeltz.guitaringo.ui.components.PipMood
import io.github.zivpeltz.guitaringo.ui.components.SpeechBubble
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import kotlinx.coroutines.launch

/**
 * Asked once, after the welcome screen: start from scratch, or pick the unit to start at
 * (everything before it is marked as skipped). Also shown once to people who had the app before
 * skipping existed.
 */
@Composable
fun StartPointScreen() {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var curriculum by remember { mutableStateOf<Curriculum?>(null) }
    LaunchedEffect(Unit) { curriculum = container.curriculum.get() }
    var picking by rememberSaveable { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val c = curriculum ?: return

    fun finish(unitId: String?) = scope.launch {
        if (unitId != null) {
            val first = c.units.first { it.id == unitId }.lessons.first().id
            container.progress.skipTo(c, first)
        }
        container.settings.markStartPointAsked()
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Pip(if (picking) PipMood.Thinking else PipMood.Happy, size = 84.dp)
            SpeechBubble(
                if (picking) "Where should we start? Everything before it will be marked as skipped."
                else "Have you played guitar before?",
                Modifier.weight(1f),
            )
        }
        if (!picking) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ChoiceBlock("🌱", "I'm brand new", "Start from the very first lesson.") { finish(null) }
                ChoiceBlock("🎸", "I know some already", "Pick where to start. You can still go back to anything you skip.") {
                    picking = true
                }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                c.units.groupBy { it.grade }.forEach { (grade, units) ->
                    item(key = "g$grade") {
                        Text("Grade $grade", style = MaterialTheme.typography.titleLarge, color = Fun.grade(grade).main)
                    }
                    items(units, key = { it.id }) { unit ->
                        val on = chosen == unit.id
                        val g = Fun.grade(grade)
                        ChunkySurface(
                            onClick = { chosen = unit.id },
                            color = if (on) g.container else MaterialTheme.colorScheme.surfaceContainerLowest,
                            lip = if (on) g.lip else Fun.colors.cardLip,
                            border = BorderStroke(2.dp, if (on) g.main else Fun.colors.cardBorder),
                            contentAlignment = Alignment.TopStart,
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                Text(unit.title, style = MaterialTheme.typography.titleMedium)
                                Text(unit.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Box(Modifier.padding(20.dp)) {
                val unit = c.units.find { it.id == chosen }
                ChunkyButton(
                    if (unit == null) "Pick a unit" else "Start at “${unit.title}”",
                    onClick = { finish(chosen) },
                    enabled = unit != null,
                )
            }
        }
    }
}

@Composable
private fun ChoiceBlock(emoji: String, title: String, text: String, onClick: () -> Unit) {
    ChunkySurface(
        onClick = onClick,
        border = BorderStroke(2.dp, Fun.colors.cardBorder),
        contentAlignment = Alignment.TopStart,
    ) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, style = MaterialTheme.typography.displaySmall)
            Column(Modifier.padding(start = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
