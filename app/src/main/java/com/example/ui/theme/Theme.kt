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

private val AuraDarkColorScheme = darkColorScheme(
    primary = AuraViolet,
    onPrimary = Color.White,
    primaryContainer = AuraVioletDeep,
    onPrimaryContainer = AuraVioletGlow,
    secondary = AuraCyan,
    onSecondary = AuraObsidian,
    secondaryContainer = AuraCyanMuted,
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = AuraIndigo,
    onTertiary = Color.White,
    background = AuraObsidian,
    onBackground = AuraTextPrimary,
    surface = AuraSurface,
    onSurface = AuraTextPrimary,
    surfaceVariant = AuraSurfaceVariant,
    onSurfaceVariant = AuraTextSecondary,
    surfaceContainerLowest = AuraObsidian,
    surfaceContainerLow = AuraDeepNavy,
    surfaceContainer = AuraSurface,
    surfaceContainerHigh = AuraSurfaceVariant,
    surfaceContainerHighest = AuraSurfaceHigh,
    outline = AuraOutline,
    outlineVariant = Color(0xFF1E263D),
    error = AuraError,
    onError = Color.White,
    errorContainer = AuraErrorContainer,
    onErrorContainer = AuraOnErrorContainer
)

private val AuraMidnightVioletColorScheme = AuraDarkColorScheme.copy(
    background = Color(0xFF0A0614),
    surface = Color(0xFF130D24),
    surfaceVariant = Color(0xFF1E1638),
    surfaceContainerLow = Color(0xFF0E091B),
    surfaceContainer = Color(0xFF130D24),
    surfaceContainerHigh = Color(0xFF1E1638),
    surfaceContainerHighest = Color(0xFF2B204F),
    outline = Color(0xFF392B63)
)

private val AuraLightColorScheme = lightColorScheme(
    primary = AuraVioletDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF4C1D95),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF164E63),
    background = AuraLightBackground,
    onBackground = AuraLightText,
    surface = AuraLightSurface,
    onSurface = AuraLightText,
    surfaceVariant = AuraLightSurfaceVariant,
    onSurfaceVariant = AuraLightTextSecondary,
    outline = AuraLightOutline,
    error = AuraError,
    onError = Color.White
)

val AuraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class AuraThemeMode(val label: String) {
    OBSIDIAN_DARK("Obsidian Dark"),
    MIDNIGHT_VIOLET("Midnight Violet"),
    SYSTEM("Follow System");

    companion object {
        fun fromRaw(raw: String?): AuraThemeMode =
            entries.firstOrNull { it.name == raw } ?: OBSIDIAN_DARK
    }
}

@Composable
fun AuraDesktopTheme(
    themeMode: AuraThemeMode = AuraThemeMode.OBSIDIAN_DARK,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val colorScheme = when (themeMode) {
        AuraThemeMode.OBSIDIAN_DARK -> AuraDarkColorScheme
        AuraThemeMode.MIDNIGHT_VIOLET -> AuraMidnightVioletColorScheme
        AuraThemeMode.SYSTEM -> if (systemDark) AuraDarkColorScheme else AuraLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AuraTypography,
        shapes = AuraShapes,
        content = content
    )
}
