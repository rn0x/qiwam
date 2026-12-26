package me.rn0x.qiwam.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import me.rn0x.qiwam.data.preferences.ThemeMode

// ===== ألوان الهوية =====
val QiwamEmerald = Color(0xFF0E8F72)
val QiwamEmeraldDark = Color(0xFF0A6B56)
val QiwamLime = Color(0xFFC7F36B)
val QiwamCream = Color(0xFFF4F7F2)
val QiwamInk = Color(0xFF0B1F1A)
val QiwamNight = Color(0xFF071613)
val QiwamNightSurface = Color(0xFF0F2420)

@Immutable
data class QiwamExtraColors(
    val lime: Color,
    val onLime: Color,
    val calorie: Color,
    val onCalorie: Color,
    val water: Color,
    val carbs: Color,
    val fat: Color,
    val protein: Color,
    val success: Color,
    val heart: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroContent: Color,
    val cardBorder: Color,
    val softSurface: Color,
    val softSurfaceAlt: Color,
    val muted: Color,
    val warning: Color,
    val gold: Color
)

private val LightExtra = QiwamExtraColors(
    lime = Color(0xFFC7F36B), onLime = Color(0xFF1E3300),
    calorie = Color(0xFFFF8A5B), onCalorie = Color(0xFF3E1405),
    water = Color(0xFF3D9BE9), carbs = Color(0xFFF2B84B), fat = Color(0xFF8E7CF5),
    protein = Color(0xFF0E8F72), success = Color(0xFF1F9D6B), heart = Color(0xFFFF5D73),
    heroStart = Color(0xFF0E8F72), heroEnd = Color(0xFF075445), heroContent = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFE1EBE4), softSurface = Color(0xFFEAF4EE), softSurfaceAlt = Color(0xFFF7FAF5),
    muted = Color(0xFF6E857B), warning = Color(0xFFE3942B), gold = Color(0xFFE6B422)
)

private val DarkExtra = QiwamExtraColors(
    lime = Color(0xFFC8F26A), onLime = Color(0xFF1B3000),
    calorie = Color(0xFFFF9F7A), onCalorie = Color(0xFF4A1D0A),
    water = Color(0xFF6BB8F5), carbs = Color(0xFFF6C76B), fat = Color(0xFFA99BFF),
    protein = Color(0xFF56DDB8), success = Color(0xFF5CDBAE), heart = Color(0xFFFF8597),
    heroStart = Color(0xFF12866F), heroEnd = Color(0xFF0B3D33), heroContent = Color(0xFFFFFFFF),
    cardBorder = Color(0xFF234139), softSurface = Color(0xFF142E28), softSurfaceAlt = Color(0xFF122924),
    muted = Color(0xFF8FA9A0), warning = Color(0xFFF4B45A), gold = Color(0xFFF2C94C)
)

val LocalQiwamColors = staticCompositionLocalOf { LightExtra }

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E8F72), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC9F2E2), onPrimaryContainer = Color(0xFF043B2F),
    secondary = Color(0xFF48645B), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5EFE4), onSecondaryContainer = Color(0xFF18352C),
    tertiary = Color(0xFF5E7A12), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDDF6A3), onTertiaryContainer = Color(0xFF1B2A00),
    background = Color(0xFFF4F7F2), onBackground = Color(0xFF0B1F1A),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF0B1F1A),
    surfaceVariant = Color(0xFFE9F1EA), onSurfaceVariant = Color(0xFF40564E),
    outline = Color(0xFF7B9188), outlineVariant = Color(0xFFD8E5DD),
    error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF7FAF6),
    surfaceContainer = Color(0xFFF0F5F0), surfaceContainerHigh = Color(0xFFEAF1EB),
    surfaceContainerHighest = Color(0xFFE4ECE6),
    surfaceDim = Color(0xFFD9E2DB), surfaceBright = Color(0xFFFFFFFF),
    inverseSurface = Color(0xFF20302B), inverseOnSurface = Color(0xFFECF4EF), inversePrimary = Color(0xFF7BD9BE),
    scrim = Color(0xFF000000)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF56DDB8), onPrimary = Color(0xFF00382C),
    primaryContainer = Color(0xFF0A4E3F), onPrimaryContainer = Color(0xFFB6F5E1),
    secondary = Color(0xFFAFCBC1), onSecondary = Color(0xFF1B352E),
    secondaryContainer = Color(0xFF2C4A41), onSecondaryContainer = Color(0xFFCBE9DF),
    tertiary = Color(0xFFC8F26A), onTertiary = Color(0xFF263500),
    tertiaryContainer = Color(0xFF3A4F00), onTertiaryContainer = Color(0xFFDDF6A3),
    background = Color(0xFF071613), onBackground = Color(0xFFE4F3ED),
    surface = Color(0xFF0F2420), onSurface = Color(0xFFE4F3ED),
    surfaceVariant = Color(0xFF17332D), onSurfaceVariant = Color(0xFFB3CBC1),
    outline = Color(0xFF7E978D), outlineVariant = Color(0xFF2A463F),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    surfaceContainerLowest = Color(0xFF071613), surfaceContainerLow = Color(0xFF0C1F1B),
    surfaceContainer = Color(0xFF112823), surfaceContainerHigh = Color(0xFF19342E),
    surfaceContainerHighest = Color(0xFF203D36),
    surfaceDim = Color(0xFF071613), surfaceBright = Color(0xFF23423A),
    inverseSurface = Color(0xFFE4F3ED), inverseOnSurface = Color(0xFF17332D), inversePrimary = Color(0xFF0E8F72),
    scrim = Color(0xFF000000)
)

val QiwamShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun QiwamTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkColors else LightColors
    val extra = if (dark) DarkExtra else LightExtra
    CompositionLocalProvider(
        LocalQiwamColors provides extra,
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = QiwamTypography,
            shapes = QiwamShapes,
            content = content
        )
    }
}

object QiwamColors {
    val extra: QiwamExtraColors
        @Composable get() = LocalQiwamColors.current
}
