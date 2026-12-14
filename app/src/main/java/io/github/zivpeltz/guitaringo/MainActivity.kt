package io.github.zivpeltz.guitaringo

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.zivpeltz.guitaringo.audio.SyntheticInput
import io.github.zivpeltz.guitaringo.domain.ChordTheory
import io.github.zivpeltz.guitaringo.domain.Tuning
import kotlinx.coroutines.launch
import io.github.zivpeltz.guitaringo.ui.navigation.GuitaringoNavHost
import io.github.zivpeltz.guitaringo.ui.settings.StartPointScreen
import io.github.zivpeltz.guitaringo.ui.settings.WelcomeScreen
import io.github.zivpeltz.guitaringo.ui.theme.GuitaringoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyTestAudio(intent)
        val settingsFlow = (application as GuitaringoApp).container.settings.settings
        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = null)
            val systemAnimationsOff = remember {
                android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            }
            GuitaringoTheme(reduceMotion = systemAnimationsOff || settings?.reduceMotion == true) {
                Surface(Modifier.fillMaxSize()) {
                    val s = settings
                    when {
                        s == null -> Unit // DataStore loads in a few ms; avoid flashing the welcome screen
                        !s.disclaimerSeen -> WelcomeScreen()
                        !s.startPointAsked -> StartPointScreen()
                        else -> GuitaringoNavHost()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        applyTestAudio(intent)
    }

    /**
     * Debug builds only: `adb shell am start -n <app>/.MainActivity --es synthetic_audio "110,146.83"`
     * replaces the microphone with test tones at those frequencies (Hz); "chord:D" plays a chord from
     * chords.json; add `--es synthetic_strum 3` to strum every 3 s instead of sustaining; "off" goes
     * back to the mic.
     * Lets the audio features be checked on an emulator.
     */
    private fun applyTestAudio(intent: Intent?) {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        val value = intent?.getStringExtra("synthetic_audio") ?: return
        val container = (application as GuitaringoApp).container
        if (value == "off") {
            container.syntheticAudio = null
            return
        }
        val input = container.syntheticAudio ?: SyntheticInput().also { container.syntheticAudio = it }
        input.strumEverySeconds = intent.getStringExtra("synthetic_strum")?.toDoubleOrNull() ?: 0.0
        val chordId = value.removePrefix("chord:")
        if (chordId != value) {
            // "chord:D" strums that chord's voicing from chords.json.
            lifecycleScope.launch {
                val chord = container.curriculum.get().chords[chordId] ?: return@launch
                input.frequencies = ChordTheory.midiNotes(chord).values.map { Tuning.midiToFrequency(it.toDouble()) }
            }
        } else {
            input.frequencies = value.split(",").mapNotNull { it.trim().toDoubleOrNull() }
        }
    }
}
