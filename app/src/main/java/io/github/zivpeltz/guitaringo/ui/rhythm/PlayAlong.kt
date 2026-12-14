package io.github.zivpeltz.guitaringo.ui.rhythm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import io.github.zivpeltz.guitaringo.domain.StrumPattern
import io.github.zivpeltz.guitaringo.ui.components.FunCard
import io.github.zivpeltz.guitaringo.ui.components.ProgressPill
import io.github.zivpeltz.guitaringo.ui.theme.Fun
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.zivpeltz.guitaringo.audio.Metronome
import io.github.zivpeltz.guitaringo.audio.OnsetDetector
import io.github.zivpeltz.guitaringo.data.AppContainer
import io.github.zivpeltz.guitaringo.data.curriculum.Chord
import io.github.zivpeltz.guitaringo.data.curriculum.SongBar
import io.github.zivpeltz.guitaringo.domain.RhythmResult
import io.github.zivpeltz.guitaringo.domain.RhythmScorer
import io.github.zivpeltz.guitaringo.ui.appContainer
import io.github.zivpeltz.guitaringo.ui.components.ChordDiagram
import io.github.zivpeltz.guitaringo.ui.components.KeepScreenOn
import io.github.zivpeltz.guitaringo.ui.components.MicPermission
import io.github.zivpeltz.guitaringo.ui.components.rememberIsChangingConfigurations
import io.github.zivpeltz.guitaringo.ui.components.retain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * Plays a count-in and then [beats] beats on the metronome, optionally listening for strums
 * and scoring them when it ends.
 */
class PlayAlongController(private val container: AppContainer, private val scope: CoroutineScope) {
    enum class Phase { Ready, CountIn, Playing, Done }

    var phase by mutableStateOf(Phase.Ready)
        private set
    /** Beat being heard, counted from 0 at the first beat after the count-in; negative during the count-in. */
    var beat by mutableIntStateOf(Int.MIN_VALUE)
        private set
    var beatInBar by mutableIntStateOf(-1)
        private set
    /** Eighth note being heard within the bar (0 = beat 1, 1 = "and"…), -1 when stopped. */
    var eighthInBar by mutableIntStateOf(-1)
        private set
    var strums by mutableIntStateOf(0)
        private set
    var result by mutableStateOf<RhythmResult?>(null)
        private set
    var listened by mutableStateOf(false)
        private set
    var playedSeconds by mutableIntStateOf(0)
        private set
    var micError by mutableStateOf<String?>(null)
        private set
    /** Counts finished runs, so a screen can react to each one exactly once. */
    var runs by mutableIntStateOf(0)
        private set
    /** True if the last run went to the end rather than being stopped. */
    var completed by mutableStateOf(false)
        private set

    private val metronome = Metronome()
    private var job: Job? = null
    @Volatile private var stopRequested = false

    fun start(beats: Int, bpm: Int, beatsPerBar: Int, listen: Boolean, pattern: StrumPattern? = null) {
        cancel()
        result = null
        strums = 0
        micError = null
        listened = listen
        stopRequested = false
        val period = 60.0 / bpm
        val countIn = beatsPerBar
        job = scope.launch {
            val onsets = Collections.synchronizedList(mutableListOf<Double>())
            val micStart = AtomicLong(0)
            val listener = if (listen) launch(Dispatchers.Default) {
                try {
                    val input = container.audioInput()
                    val detector = OnsetDetector(input.sampleRate)
                    input.frames(OnsetDetector.FRAME, OnsetDetector.HOP).collect { frame ->
                        micStart.compareAndSet(0, System.nanoTime() - OnsetDetector.FRAME * 1_000_000_000L / input.sampleRate)
                        detector.process(frame)?.let {
                            onsets += it
                            strums++
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    micError = e.message ?: "Microphone unavailable"
                }
            } else null

            metronome.start(bpm.toDouble(), beatsPerBar, accent = true, maxBeats = countIn + beats)
            phase = Phase.CountIn
            beat = -countIn
            val endFrames = ((countIn + beats) * period * metronome.sampleRate).toLong()
            while (isActive && !stopRequested) {
                metronome.currentBeat()?.let { b ->
                    beat = b.index - countIn
                    beatInBar = b.inBar
                    if (b.index >= countIn && phase != Phase.Playing) {
                        phase = Phase.Playing
                        strums = 0 // count from the first real beat
                    }
                }
                val frames = metronome.playedFrames()
                val eighths = (frames / (period / 2 * metronome.sampleRate)).toInt()
                eighthInBar = eighths % (beatsPerBar * 2)
                if (frames >= endFrames) break
                delay(16)
            }
            val played = if (stopRequested) beat.coerceIn(0, beats) else beats
            completed = !stopRequested
            val metronomeStart = metronome.startedAtNanos
            metronome.stop()
            listener?.cancelAndJoin()
            playedSeconds = (played * period).roundToInt()
            val micT0 = micStart.get()
            result = if (listen && micT0 != 0L && played > 0) {
                val firstBeat = (metronomeStart - micT0) / 1e9 + countIn * period
                RhythmScorer.score(onsets.toList(), firstBeat, period, played, pattern)
            } else {
                null
            }
            beatInBar = -1
            eighthInBar = -1
            phase = Phase.Done
            runs++
        }
    }

    /** Stops and keeps the result so far; during the count-in it just goes back to the start. */
    fun stopEarly() {
        if (phase == Phase.Playing) stopRequested = true else cancel()
    }

    /** Stops without a result. */
    fun cancel() {
        job?.cancel()
        job = null
        metronome.stop()
        if (phase == Phase.CountIn || phase == Phase.Playing) phase = Phase.Ready
        beatInBar = -1
        eighthInBar = -1
    }

    fun reset() {
        cancel()
        result = null
        phase = Phase.Ready
    }
}

/**
 * A [PlayAlongController] for this screen. It keeps playing through rotation, and stops when the
 * screen goes away or the app is hidden.
 */
@Composable
fun rememberPlayAlong(): PlayAlongController {
    val container = appContainer()
    val controller = retain(onLeave = { it.cancel() }) { scope -> PlayAlongController(container, scope) }
    val changingConfig = rememberIsChangingConfigurations()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (!changingConfig()) controller.cancel() }
    KeepScreenOn(controller.phase == PlayAlongController.Phase.CountIn || controller.phase == PlayAlongController.Phase.Playing)
    return controller
}

/** One dot per beat in the bar; the current one lights up, the first one bigger. */
@Composable
fun BeatDots(beatsPerBar: Int, current: Int, dot: Dp = 18.dp) {
    Row(
        Modifier.fillMaxWidth().semantics { contentDescription = if (current >= 0) "Beat ${current + 1} of $beatsPerBar" else "Stopped" },
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(beatsPerBar) { i ->
            val on = i == current
            val size = if (i == 0) dot * 1.35f else dot
            Box(
                Modifier.size(size).background(
                    if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                    CircleShape,
                ),
            )
        }
    }
}

/**
 * A strumming pattern as a row of slots: counts on top (1 & 2 & …), arrows below. [current] lights
 * up the eighth note being played.
 */
@Composable
fun PatternStrip(pattern: StrumPattern, current: Int = -1, modifier: Modifier = Modifier) {
    val desc = pattern.slots.map { when (it) { 'D' -> "down"; 'U' -> "up"; else -> "miss" } }.joinToString(", ")
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "Strumming pattern: $desc" },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        pattern.slots.forEachIndexed { i, slot ->
            val on = i == current
            val onBeat = i % 2 == 0
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            on -> MaterialTheme.colorScheme.primary
                            onBeat -> MaterialTheme.colorScheme.surfaceContainerHigh
                            else -> MaterialTheme.colorScheme.surfaceContainer
                        },
                    )
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val ink = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                Text(pattern.counts()[i], style = MaterialTheme.typography.labelMedium, color = ink)
                Text(
                    when (slot) { 'D' -> "↓"; 'U' -> "↑"; else -> "·" },
                    style = MaterialTheme.typography.titleLarge,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else if (slot == '-') ink.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** The chart: bars in rows of four. [current] highlights a bar; [rows] limits which rows show. */
@Composable
fun BarChart(bars: List<SongBar>, current: Int = -1, rows: IntRange? = null) {
    val perRow = 4
    val rowCount = (bars.size + perRow - 1) / perRow
    val labelled = bars.any { it.partStart != null }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in rows?.let { it.first.coerceAtLeast(0)..it.last.coerceAtMost(rowCount - 1) } ?: 0 until rowCount) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (col in 0 until perRow) {
                    val i = row * perRow + col
                    val bar = bars.getOrNull(i)
                    if (bar == null) {
                        Spacer(Modifier.weight(1f))
                        continue
                    }
                    val now = i == current
                    Surface(
                        color = if (now) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(2.dp, if (now) MaterialTheme.colorScheme.primary else Fun.colors.cardBorder),
                        modifier = Modifier.weight(1f).alpha(if (current >= 0 && i < current) 0.45f else 1f),
                    ) {
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            if (labelled) {
                                Text(bar.partStart ?: " ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                            }
                            Text(
                                bar.chords.joinToString("  "),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (now) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** What to show while the count-in and the song play. */
@Composable
fun PlayAlongStage(
    controller: PlayAlongController,
    bars: List<SongBar>,
    beatsPerBar: Int,
    chords: Map<String, Chord>,
    pattern: StrumPattern? = null,
) {
    val beat = controller.beat
    val counting = controller.phase == PlayAlongController.Phase.CountIn
    val barIndex = if (counting) 0 else (beat / beatsPerBar).coerceIn(0, bars.size - 1)
    val inBar = if (counting) 0 else beat % beatsPerBar
    val chordId = bars[barIndex].chordAt(inBar, beatsPerBar)
    // The next chord change, looking ahead through the bars.
    val next = run {
        var b = barIndex
        var i = inBar + 1
        while (b < bars.size) {
            while (i < beatsPerBar) {
                val c = bars[b].chordAt(i, beatsPerBar)
                if (c != chordId) return@run c
                i++
            }
            b++
            i = 0
        }
        null
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (counting) {
            Text("Count-in", style = MaterialTheme.typography.titleMedium)
            Text("${(controller.beatInBar + 1).coerceAtLeast(1)}", style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
            Text("First chord: ${chords[chordId]?.name ?: chordId}", style = MaterialTheme.typography.titleMedium)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                chords[chordId]?.let { ChordDiagram(it, Modifier.width(96.dp)) }
                Column {
                    Text(chords[chordId]?.name ?: chordId, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                    Text(next?.let { "next: ${chords[it]?.name ?: it}" } ?: "last chord", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        if (pattern != null && !counting) PatternStrip(pattern, controller.eighthInBar) else BeatDots(beatsPerBar, controller.beatInBar)
        if (controller.listened) {
            Text("Strums heard: ${controller.strums}", style = MaterialTheme.typography.labelLarge)
        }
        controller.micError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val row = barIndex / 4
        BarChart(bars, current = if (counting) -1 else barIndex, rows = row..row + 1)
    }
}

/** "Score my timing" switch, or a button asking for the microphone. */
@Composable
fun ListenToggle(mic: MicPermission, listen: Boolean, onListen: (Boolean) -> Unit) {
    if (mic.granted) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Score my timing", style = MaterialTheme.typography.titleSmall)
                Text("Listens for your strums. Sound stays on your phone.", style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = listen, onCheckedChange = onListen)
        }
        Text(
            "Tip: the mic hears your voice too, so count in your head while it's listening.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        TextButton(onClick = mic.request) { Text("🎤 Score my timing with the microphone") }
    }
}

/** The end-of-run summary. */
@Composable
fun RhythmResultCard(result: RhythmResult?, listened: Boolean, pattern: Boolean = false) {
    FunCard(spacing = 6.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (result == null) {
                Text("Nice playing!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    if (listened) "Not enough was played to score your timing." else "Turn on \"Score my timing\" next time to see how steady you were.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                return@Column
            }
            Text("${result.percent}% on the beat", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            ProgressPill(result.percent / 100f, color = Fun.colors.good)
            Text(
                if (pattern) "${result.onBeat} of ${result.beats} strums in the pattern landed on time."
                else "${result.onBeat} of ${result.beats} beats had a strum close to the click.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (result.onBeat > 0) Text("Typical timing wobble: ±${result.spreadMs} ms", style = MaterialTheme.typography.bodyMedium)
            if (result.extra > 0) {
                Text(
                    if (pattern) "Strums outside the pattern: ${result.extra}" else "Strums between beats: ${result.extra}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(result.verdict, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start)
        }
    }
}
