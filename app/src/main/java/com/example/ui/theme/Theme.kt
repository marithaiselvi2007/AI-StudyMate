package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    LIGHT("Light Mode"),
    DARK("Dark Mode"),
    SYSTEM("System Default"),
}

val StudyMateShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AIStudyMateTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPalette: AccentPalette = AccentPalette.BLUE,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accentPalette.primaryDark,
            onPrimary = accentPalette.onPrimaryDark,
            primaryContainer = accentPalette.primaryContainerDark,
            onPrimaryContainer = accentPalette.onPrimaryContainerDark,
            secondary = accentPalette.secondaryDark,
            onSecondary = Color(0xFF00201C),
            secondaryContainer = Color(0xFF123B38),
            onSecondaryContainer = Color(0xFFCCFBF1),
            tertiary = accentPalette.tertiaryDark,
            onTertiary = Color(0xFF2D1900),
            tertiaryContainer = Color(0xFF4F3005),
            onTertiaryContainer = Color(0xFFFEF3C7),
            background = DarkBackground,
            onBackground = DarkOnSurface,
            surface = DarkSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = DarkOnSurfaceVariant,
            surfaceContainerLowest = Color(0xFF0A0D16),
            surfaceContainerLow = Color(0xFF111624),
            surfaceContainer = DarkSurface,
            surfaceContainerHigh = Color(0xFF1E263B),
            surfaceContainerHighest = Color(0xFF263049),
            outline = DarkOutline,
            error = Color(0xFFFCA5A5),
            onError = Color(0xFF450A0A),
        )
    } else {
        lightColorScheme(
            primary = accentPalette.primaryLight,
            onPrimary = accentPalette.onPrimaryLight,
            primaryContainer = accentPalette.primaryContainerLight,
            onPrimaryContainer = accentPalette.onPrimaryContainerLight,
            secondary = accentPalette.secondaryLight,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFCCFBF1),
            onSecondaryContainer = Color(0xFF00201C),
            tertiary = accentPalette.tertiaryLight,
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFEF3C7),
            onTertiaryContainer = Color(0xFF331400),
            background = LightBackground,
            onBackground = LightOnSurface,
            surface = LightSurface,
            onSurface = LightOnSurface,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightOnSurfaceVariant,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF2F4FA),
            surfaceContainer = Color(0xFFEDF0F7),
            surfaceContainerHigh = Color(0xFFE6EBF5),
            surfaceContainerHighest = Color(0xFFDDE3F0),
            outline = LightOutline,
            error = ErrorCrimson,
            onError = Color.White,
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StudyMateShapes,
        content = content,
    )
}
