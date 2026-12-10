package io.github.zivpeltz.guitaringo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Warm "amp and tonewood" palette: orange for streak fire, rosewood brown, brass gold.
val Ember = Color(0xFFE8590C)
val EmberLight = Color(0xFFFFB38A)
val Rosewood = Color(0xFF6B3E26)
val Brass = Color(0xFFD4A017)

private val LightColors = lightColorScheme(
    primary = Ember,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCB),
    onPrimaryContainer = Color(0xFF3A1400),
    secondary = Rosewood,
    onSecondary = Color.White,
    tertiary = Brass,
    background = Color(0xFFFFFBF5),
    surface = Color(0xFFFFFBF5),
)

private val DarkColors = darkColorScheme(
    primary = EmberLight,
    onPrimary = Color(0xFF5A1D00),
    primaryContainer = Color(0xFF7F2C00),
    onPrimaryContainer = Color(0xFFFFDBCB),
    secondary = Color(0xFFE0BFA9),
    tertiary = Color(0xFFF0C64A),
    background = Color(0xFF1A1410),
    surface = Color(0xFF1A1410),
)

@Composable
fun GuitaringoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
