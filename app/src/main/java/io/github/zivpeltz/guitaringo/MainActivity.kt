package io.github.zivpeltz.guitaringo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.zivpeltz.guitaringo.ui.navigation.GuitaringoNavHost
import io.github.zivpeltz.guitaringo.ui.settings.WelcomeScreen
import io.github.zivpeltz.guitaringo.ui.theme.GuitaringoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
}
