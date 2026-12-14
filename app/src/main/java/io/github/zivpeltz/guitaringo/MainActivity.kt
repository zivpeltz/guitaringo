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
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.zivpeltz.guitaringo.audio.SyntheticInput
import io.github.zivpeltz.guitaringo.ui.navigation.GuitaringoNavHost
import io.github.zivpeltz.guitaringo.ui.settings.WelcomeScreen
import io.github.zivpeltz.guitaringo.ui.theme.GuitaringoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyTestAudio(intent)
        val settingsFlow = (application as GuitaringoApp).container.settings.settings
        setContent {
            GuitaringoTheme {
                Surface(Modifier.fillMaxSize()) {
                    val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = null)
                    when {
                        settings == null -> Unit // DataStore loads in a few ms; avoid flashing the welcome screen
                        settings?.disclaimerSeen == false -> WelcomeScreen()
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
     * replaces the microphone with test tones at those frequencies (Hz); "off" goes back to the mic.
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
        input.frequencies = value.split(",").mapNotNull { it.trim().toDoubleOrNull() }
    }
}
