package io.github.zivpeltz.guitaringo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.zivpeltz.guitaringo.ui.navigation.GuitaringoNavHost
import io.github.zivpeltz.guitaringo.ui.theme.GuitaringoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GuitaringoTheme {
                GuitaringoNavHost()
            }
        }
    }
}
