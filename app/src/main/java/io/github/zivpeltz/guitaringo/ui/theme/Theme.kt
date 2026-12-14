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
    secondaryContainer = Color(0xFFF7DCCB),
    onSecondaryContainer = Color(0xFF2C160A),
    tertiary = Brass,
    background = Color(0xFFFFFBF5),
    onBackground = Color(0xFF221A15),
    surface = Color(0xFFFFFBF5),
    onSurface = Color(0xFF221A15),
    surfaceVariant = Color(0xFFF4DED3),
    onSurfaceVariant = Color(0xFF52443C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF5EC),
    surfaceContainer = Color(0xFFFBEEE3),
    surfaceContainerHigh = Color(0xFFF7E9DD),
    surfaceContainerHighest = Color(0xFFF2E3D6),
    outline = Color(0xFF85736B),
    outlineVariant = Color(0xFFD8C2B8),
)

private val DarkColors = darkColorScheme(
    primary = EmberLight,
    onPrimary = Color(0xFF5A1D00),
    primaryContainer = Color(0xFF7F2C00),
    onPrimaryContainer = Color(0xFFFFDBCB),
    secondary = Color(0xFFE0BFA9),
    secondaryContainer = Color(0xFF5D4033),
    onSecondaryContainer = Color(0xFFFFDBCB),
    tertiary = Color(0xFFF0C64A),
    background = Color(0xFF1A1410),
    onBackground = Color(0xFFEFE0D8),
    surface = Color(0xFF1A1410),
    onSurface = Color(0xFFEFE0D8),
    surfaceVariant = Color(0xFF52443C),
    onSurfaceVariant = Color(0xFFD8C2B8),
    surfaceContainerLowest = Color(0xFF140F0B),
    surfaceContainerLow = Color(0xFF221A15),
    surfaceContainer = Color(0xFF271E19),
    surfaceContainerHigh = Color(0xFF322823),
    surfaceContainerHighest = Color(0xFF3D332D),
    outline = Color(0xFFA08D84),
    outlineVariant = Color(0xFF52443C),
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
