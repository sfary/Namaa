package com.sfary.namaa.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.sfary.namaa.data.settings.ThemeMode

object Brand {
    val Blue = Color(0xFF1E6BFF)
    val Navy = Color(0xFF0B1F3A)
    val Green = Color(0xFF2E9E6B)
    val Red = Color(0xFFD64545)
    val Amber = Color(0xFFE0A100)
}

private val LightColors = lightColorScheme(
    primary = Brand.Blue, onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF), onPrimaryContainer = Color(0xFF001A4D),
    secondary = Brand.Navy, onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE3EE), onSecondaryContainer = Brand.Navy,
    tertiary = Brand.Green, onTertiary = Color.White,
    background = Color(0xFFF6F8FB), onBackground = Color(0xFF111827),
    surface = Color.White, onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFEBEFF5), onSurfaceVariant = Color(0xFF4A5568),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF9FAFC),
    surfaceContainer = Color(0xFFF1F4F9), surfaceContainerHigh = Color(0xFFEBEFF5), surfaceContainerHighest = Color(0xFFE4E9F1),
    outline = Color(0xFFC3CAD6), outlineVariant = Color(0xFFDDE2EA),
    error = Brand.Red, onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB4FF), onPrimary = Color(0xFF00285F),
    primaryContainer = Color(0xFF14408F), onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFFC9D6EA), onSecondary = Color(0xFF1B2B44),
    secondaryContainer = Color(0xFF26354D), onSecondaryContainer = Color(0xFFDDE3EE),
    tertiary = Color(0xFF5FD19A), onTertiary = Color(0xFF003920),
    background = Color(0xFF0A1220), onBackground = Color(0xFFE5E9F0),
    surface = Color(0xFF111B2C), onSurface = Color(0xFFE5E9F0),
    surfaceVariant = Color(0xFF1B2638), onSurfaceVariant = Color(0xFFB4BFCF),
    surfaceContainerLowest = Color(0xFF0C1524), surfaceContainerLow = Color(0xFF111B2C),
    surfaceContainer = Color(0xFF152032), surfaceContainerHigh = Color(0xFF1B2638), surfaceContainerHighest = Color(0xFF223047),
    outline = Color(0xFF3A475C), outlineVariant = Color(0xFF2A3548),
    error = Color(0xFFFF8A80), onError = Color(0xFF5F1412),
)

/** Semantic colours not covered by Material roles. */
@Immutable
data class ExtendedColors(val positive: Color, val negative: Color, val warning: Color)

val LocalExtendedColors = staticCompositionLocalOf { ExtendedColors(Brand.Green, Brand.Red, Brand.Amber) }

private val NamaaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun NamaaTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val extended = if (dark) ExtendedColors(Color(0xFF5FD19A), Color(0xFFFF8A80), Color(0xFFFFD166))
    else ExtendedColors(Brand.Green, Brand.Red, Brand.Amber)
    val base = Typography()
    // Tabular figures keep amounts aligned in lists.
    val typography = base.copy(
        titleLarge = base.titleLarge.tnum(), titleMedium = base.titleMedium.tnum(),
        headlineSmall = base.headlineSmall.tnum(), headlineMedium = base.headlineMedium.tnum(),
        bodyLarge = base.bodyLarge.tnum(), bodyMedium = base.bodyMedium.tnum(),
    )
    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, typography = typography, shapes = NamaaShapes, content = content)
    }
}

private fun TextStyle.tnum() = copy(fontFeatureSettings = "tnum")

object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}
