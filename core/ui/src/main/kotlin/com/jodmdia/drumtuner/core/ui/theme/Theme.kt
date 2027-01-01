package com.jodmdia.drumtuner.core.ui.theme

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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jodmdia.drumtuner.core.ui.R

/** Colours of the drum itself and of the one light that falls on it. */
@Immutable
data class StageColors(
    val light: Color,
    val lightSoft: Color,
    val headCenter: Color,
    val headEdge: Color,
    val hoopBright: Color,
    val hoopDark: Color,
    val lugOff: Color,
    val mark: Color,
    val isDark: Boolean,
)

internal val NightStage = StageColors(
    light = Color(0xFFFFB347),
    lightSoft = Color(0xFFFFDDA6),
    headCenter = Color(0xFF332A1F),
    headEdge = Color(0xFF15110D),
    hoopBright = Color(0xFF6E665C),
    hoopDark = Color(0xFF26221D),
    lugOff = Color(0xFF8C8377),
    mark = Color(0xFF8A7D6C),
    isDark = true,
)

internal val DayStage = StageColors(
    light = Color(0xFFB45F00),
    lightSoft = Color(0xFF8A4B00),
    headCenter = Color(0xFFFFFFFF),
    headEdge = Color(0xFFEDE6DA),
    hoopBright = Color(0xFFD9D3C9),
    hoopDark = Color(0xFF8F877B),
    lugOff = Color(0xFF6A6155),
    mark = Color(0xFF8C8172),
    isDark = false,
)

internal val NightScheme = darkColorScheme(
    primary = Color(0xFFFFB347),
    onPrimary = Color(0xFF2A1800),
    primaryContainer = Color(0xFF4A3010),
    onPrimaryContainer = Color(0xFFFFDDA6),
    secondary = Color(0xFFD9C7AC),
    onSecondary = Color(0xFF2B2316),
    secondaryContainer = Color(0xFF3A2E1C),
    onSecondaryContainer = Color(0xFFFFE3B8),
    tertiary = Color(0xFFFFDDA6),
    onTertiary = Color(0xFF2A1800),
    background = Color(0xFF0C0A08),
    onBackground = Color(0xFFF6EEE2),
    surface = Color(0xFF0C0A08),
    onSurface = Color(0xFFF6EEE2),
    surfaceVariant = Color(0xFF241F18),
    onSurfaceVariant = Color(0xFFC0B29E),
    surfaceContainerLowest = Color(0xFF080705),
    surfaceContainerLow = Color(0xFF14110D),
    surfaceContainer = Color(0xFF191510),
    surfaceContainerHigh = Color(0xFF221D16),
    surfaceContainerHighest = Color(0xFF2C261E),
    outline = Color(0xFF8A7D6C),
    outlineVariant = Color(0xFF3D352A),
    error = Color(0xFFFFB4A2),
    onError = Color(0xFF4A1004),
    inverseSurface = Color(0xFFF6EEE2),
    inverseOnSurface = Color(0xFF211B13),
    inversePrimary = Color(0xFF8A4B00),
)

internal val DayScheme = lightColorScheme(
    primary = Color(0xFF8A4B00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDFB5),
    onPrimaryContainer = Color(0xFF331B00),
    secondary = Color(0xFF6B5B43),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6E3C6),
    onSecondaryContainer = Color(0xFF2A1F0D),
    tertiary = Color(0xFF6B4A12),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFBF8F3),
    onBackground = Color(0xFF1E1913),
    surface = Color(0xFFFBF8F3),
    onSurface = Color(0xFF1E1913),
    surfaceVariant = Color(0xFFEFE8DC),
    onSurfaceVariant = Color(0xFF5E5343),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F1E8),
    surfaceContainer = Color(0xFFF1EBE0),
    surfaceContainerHigh = Color(0xFFEBE4D8),
    surfaceContainerHighest = Color(0xFFE5DDCF),
    outline = Color(0xFF7D705E),
    outlineVariant = Color(0xFFD3C8B7),
    error = Color(0xFF9C2A12),
    onError = Color(0xFFFFFFFF),
)

val NumeralFont = FontFamily(
    Font(R.font.barlow_condensed_500, FontWeight.Medium),
    Font(R.font.barlow_condensed_600, FontWeight.SemiBold),
)

private val BodyFont = FontFamily(
    Font(R.font.barlow_400, FontWeight.Normal),
    Font(R.font.barlow_600, FontWeight.SemiBold),
)

/** Numerals of equal width, so a changing value does not shake. */
const val TABULAR = "tnum"

private fun head(size: Int, line: Int, weight: FontWeight = FontWeight.SemiBold) =
    TextStyle(fontFamily = NumeralFont, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, lineBreak = LineBreak.Heading)

private fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = BodyFont, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private val StageTypography = Typography(
    displayLarge = head(64, 64),
    displayMedium = head(48, 50),
    displaySmall = head(38, 42),
    headlineLarge = head(32, 36),
    headlineMedium = head(28, 32),
    headlineSmall = head(24, 28),
    titleLarge = head(22, 27),
    titleMedium = body(17, 23, FontWeight.SemiBold),
    titleSmall = body(15, 20, FontWeight.SemiBold),
    bodyLarge = body(17, 25),
    bodyMedium = body(15, 21),
    bodySmall = body(13, 18),
    labelLarge = body(15, 20, FontWeight.SemiBold),
    labelMedium = body(13, 17, FontWeight.SemiBold),
    labelSmall = body(12, 16, FontWeight.SemiBold),
)

private val StageShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalStageColors = staticCompositionLocalOf { NightStage }

enum class ThemeChoice { SYSTEM, DARK, LIGHT }

@Composable
fun ThemeChoice.isDark(): Boolean = when (this) {
    ThemeChoice.SYSTEM -> isSystemInDarkTheme()
    ThemeChoice.DARK -> true
    ThemeChoice.LIGHT -> false
}

@Composable
fun DrumTunerTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStageColors provides if (dark) NightStage else DayStage) {
        MaterialTheme(
            colorScheme = if (dark) NightScheme else DayScheme,
            typography = StageTypography,
            shapes = StageShapes,
            content = content,
        )
    }
}
