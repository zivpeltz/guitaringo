package io.github.zivpeltz.guitaringo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zivpeltz.guitaringo.R

// "Sunset bedroom jam": warm cream, tangerine, with teal, plum, sunflower and berry accents.
val Tangerine = Color(0xFFE8590C)
val TangerineLip = Color(0xFFB8420A)
val Sunflower = Color(0xFFFFC23D)
val Berry = Color(0xFFE0446A)
val Teal = Color(0xFF16A394)
val Plum = Color(0xFF8B5CD6)

/** Colours Material's scheme has no slot for. */
@Immutable
data class FunColors(
    val good: Color,
    val goodLip: Color,
    val onGood: Color,
    val goodContainer: Color,
    /** Text in the "right" colour on goodContainer. */
    val goodInk: Color,
    val bad: Color,
    val badLip: Color,
    val onBad: Color,
    val badContainer: Color,
    val badInk: Color,
    val sun: Color,
    /** Text on light backgrounds in the sun colour (plain sun is too pale to read). */
    val sunInk: Color,
    val primaryLip: Color,
    /** Bottom edge of white cards and outline buttons. */
    val cardLip: Color,
    val cardBorder: Color,
    val locked: Color,
    val lockedLip: Color,
    val ink: Color,
    val inkSoft: Color,
    val cheek: Color,
)

/** Each grade has its own colour, so moving up feels like a new area. */
@Immutable
data class GradeColors(val main: Color, val lip: Color, val container: Color, val onMain: Color)

private val LightFun = FunColors(
    good = Teal, goodLip = Color(0xFF0D7A6E), onGood = Color.White, goodContainer = Color(0xFFD7F5F0), goodInk = Color(0xFF0A6359),
    bad = Berry, badLip = Color(0xFFAA2A4B), onBad = Color.White, badContainer = Color(0xFFFFE0E7), badInk = Color(0xFF9A1F3F),
    sun = Sunflower, sunInk = Color(0xFFA86400), primaryLip = TangerineLip,
    cardLip = Color(0xFFE8D9C9), cardBorder = Color(0xFFEEE1D3),
    locked = Color(0xFFE2D8CD), lockedLip = Color(0xFFC9BBAD),
    ink = Color(0xFF2B2118), inkSoft = Color(0xFF7A6A5C), cheek = Color(0xFFFF8FA3),
)

private val DarkFun = FunColors(
    good = Color(0xFF3DD1BF), goodLip = Color(0xFF1E8C7F), onGood = Color(0xFF00201C), goodContainer = Color(0xFF173B36), goodInk = Color(0xFF7FE6D8),
    bad = Color(0xFFFF6E8E), badLip = Color(0xFFB83A57), onBad = Color(0xFF3B0010), badContainer = Color(0xFF4A1E29), badInk = Color(0xFFFFA3B6),
    sun = Color(0xFFFFD166), sunInk = Color(0xFFFFD166), primaryLip = Color(0xFFC25418),
    cardLip = Color(0xFF15110E), cardBorder = Color(0xFF3A302A),
    locked = Color(0xFF3A322C), lockedLip = Color(0xFF26201C),
    ink = Color(0xFFF6EADF), inkSoft = Color(0xFFBBA999), cheek = Color(0xFFFF8FA3),
)

private val LightGrades = listOf(
    GradeColors(Tangerine, TangerineLip, Color(0xFFFFE3D2), Color.White),
    GradeColors(Teal, Color(0xFF0D7A6E), Color(0xFFD7F5F0), Color.White),
    GradeColors(Plum, Color(0xFF6439A8), Color(0xFFEDE3FF), Color.White),
)
private val DarkGrades = listOf(
    GradeColors(Color(0xFFFF8A4C), Color(0xFFC25418), Color(0xFF4A2A1A), Color(0xFF3A1400)),
    GradeColors(Color(0xFF3DD1BF), Color(0xFF1E8C7F), Color(0xFF173B36), Color(0xFF00201C)),
    GradeColors(Color(0xFFB48CF2), Color(0xFF7E55C4), Color(0xFF33264A), Color(0xFF210A45)),
)

private val LightColors = lightColorScheme(
    primary = Tangerine,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE3D2),
    onPrimaryContainer = Color(0xFF3A1400),
    secondary = Teal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7F5F0),
    onSecondaryContainer = Color(0xFF00201C),
    tertiary = Plum,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE3FF),
    onTertiaryContainer = Color(0xFF210A45),
    error = Berry,
    onError = Color.White,
    errorContainer = Color(0xFFFFE0E7),
    onErrorContainer = Color(0xFF3B0010),
    background = Color(0xFFFFF8EE),
    onBackground = Color(0xFF2B2118),
    surface = Color(0xFFFFF8EE),
    onSurface = Color(0xFF2B2118),
    surfaceVariant = Color(0xFFF5E8DA),
    onSurfaceVariant = Color(0xFF6B5B4E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFCF7),
    surfaceContainer = Color(0xFFFFF3E6),
    surfaceContainerHigh = Color(0xFFFBEEE0),
    surfaceContainerHighest = Color(0xFFF6E7D7),
    outline = Color(0xFF9C8B7D),
    outlineVariant = Color(0xFFEADBCB),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF8A4C),
    onPrimary = Color(0xFF3A1400),
    primaryContainer = Color(0xFF4A2A1A),
    onPrimaryContainer = Color(0xFFFFDBCB),
    secondary = Color(0xFF3DD1BF),
    onSecondary = Color(0xFF00201C),
    secondaryContainer = Color(0xFF173B36),
    onSecondaryContainer = Color(0xFFC8F5EE),
    tertiary = Color(0xFFB48CF2),
    onTertiary = Color(0xFF210A45),
    tertiaryContainer = Color(0xFF33264A),
    onTertiaryContainer = Color(0xFFEDE3FF),
    error = Color(0xFFFF6E8E),
    onError = Color(0xFF3B0010),
    errorContainer = Color(0xFF4A1E29),
    onErrorContainer = Color(0xFFFFD9E0),
    background = Color(0xFF1C1714),
    onBackground = Color(0xFFF6EADF),
    surface = Color(0xFF1C1714),
    onSurface = Color(0xFFF6EADF),
    surfaceVariant = Color(0xFF3A302A),
    onSurfaceVariant = Color(0xFFCDBBAB),
    surfaceContainerLowest = Color(0xFF282019),
    surfaceContainerLow = Color(0xFF221B17),
    surfaceContainer = Color(0xFF2B231E),
    surfaceContainerHigh = Color(0xFF332A24),
    surfaceContainerHighest = Color(0xFF3C322B),
    outline = Color(0xFF9C8B7D),
    outlineVariant = Color(0xFF3A302A),
)

private fun fredoka(weight: Int) = Font(
    R.font.fredoka,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

private fun nunito(weight: Int) = Font(
    R.font.nunito,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Rounded, friendly headings. */
val Fredoka = FontFamily(fredoka(400), fredoka(500), fredoka(600), fredoka(700))
/** Soft, very readable body text. */
val Nunito = FontFamily(nunito(400), nunito(500), nunito(600), nunito(700), nunito(800), nunito(900))

private val Base = Typography()
private fun TextStyle.heading(weight: Int = 600) = copy(fontFamily = Fredoka, fontWeight = FontWeight(weight))
private fun TextStyle.body(weight: Int = 500) = copy(fontFamily = Nunito, fontWeight = FontWeight(weight))

val GuitaringoTypography = Typography(
    displayLarge = Base.displayLarge.heading(),
    displayMedium = Base.displayMedium.heading(),
    displaySmall = Base.displaySmall.heading(),
    headlineLarge = Base.headlineLarge.heading(),
    headlineMedium = Base.headlineMedium.heading(),
    headlineSmall = Base.headlineSmall.heading(),
    titleLarge = Base.titleLarge.heading(),
    titleMedium = Base.titleMedium.heading(500).copy(fontSize = 18.sp),
    titleSmall = Base.titleSmall.heading(500),
    bodyLarge = Base.bodyLarge.body().copy(fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = Base.bodyMedium.body().copy(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = Base.bodySmall.body().copy(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = Base.labelLarge.body(800).copy(fontSize = 15.sp),
    labelMedium = Base.labelMedium.body(800),
    labelSmall = Base.labelSmall.body(800),
)

val GuitaringoShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

private val LocalFunColors = staticCompositionLocalOf { LightFun }
private val LocalGradeColors = staticCompositionLocalOf { LightGrades }
private val LocalDark = staticCompositionLocalOf { false }
/** True when decorative animation should stay still (setting, or system animations off). */
val LocalReduceMotion = staticCompositionLocalOf { false }

object Fun {
    val colors: FunColors
        @Composable @ReadOnlyComposable get() = LocalFunColors.current
    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalDark.current
    val reduceMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReduceMotion.current

    /** Colours for grade 1–3 (anything else uses grade 1's). */
    @Composable @ReadOnlyComposable
    fun grade(grade: Int): GradeColors = LocalGradeColors.current[(grade - 1).coerceIn(0, 2)]
}

@Composable
fun GuitaringoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalFunColors provides if (darkTheme) DarkFun else LightFun,
        LocalGradeColors provides if (darkTheme) DarkGrades else LightGrades,
        LocalDark provides darkTheme,
        LocalReduceMotion provides reduceMotion,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = GuitaringoTypography,
            shapes = GuitaringoShapes,
            content = content,
        )
    }
}
