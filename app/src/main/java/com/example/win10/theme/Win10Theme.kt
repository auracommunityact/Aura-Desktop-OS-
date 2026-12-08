package com.example.win10.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.win10.model.PersonalizationState

/**
 * Official COREX Desktop Brand Palette:
 * - Midnight Black: #10131C
 * - Core Blue: #3478F6
 * - Silver: #C5CBD5
 * - Pure White: #FFFFFF
 * - Electric Cyan: #00D9FF
 */
object CorexPalette {
    val MidnightBlack = Color(0xFF10131C)
    val MidnightSurface = Color(0xFF171B26)
    val MidnightElevated = Color(0xFF1F2534)
    val CoreBlue = Color(0xFF3478F6)
    val Silver = Color(0xFFC5CBD5)
    val PureWhite = Color(0xFFFFFFFF)
    val ElectricCyan = Color(0xFF00D9FF)
    val MidnightBorder = Color(0xFF2B3245)
}

data class Win10Colors(
    val isDark: Boolean,
    val accent: Color,
    val accentLight: Color,
    val accentDark: Color,
    val electricCyan: Color,
    val taskbarBg: Color,
    val taskbarBorder: Color,
    val startMenuBg: Color,
    val flyoutBg: Color,
    val windowBg: Color,
    val windowSurface: Color,
    val windowSurfaceAlt: Color,
    val windowTitleBarActive: Color,
    val windowTitleBarInactive: Color,
    val windowBorderActive: Color,
    val windowBorderInactive: Color,
    val closeButtonHover: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color,
    val tileSurface: Color,
    val selectionBg: Color
)

val LocalWin10Colors = staticCompositionLocalOf {
    buildWin10Colors(isDark = true, accent = CorexPalette.CoreBlue)
}

fun buildWin10Colors(isDark: Boolean, accent: Color): Win10Colors {
    val accentLight = Color(
        red = (accent.red + 0.16f).coerceAtMost(1f),
        green = (accent.green + 0.18f).coerceAtMost(1f),
        blue = (accent.blue + 0.18f).coerceAtMost(1f),
        alpha = 1f
    )
    val accentDark = Color(
        red = (accent.red * 0.72f),
        green = (accent.green * 0.72f),
        blue = (accent.blue * 0.72f),
        alpha = 1f
    )
    return if (isDark) {
        Win10Colors(
            isDark = true,
            accent = accent,
            accentLight = accentLight,
            accentDark = accentDark,
            electricCyan = CorexPalette.ElectricCyan,
            taskbarBg = Color(0xF010131C),
            taskbarBorder = CorexPalette.MidnightBorder,
            startMenuBg = Color(0xF5141824),
            flyoutBg = Color(0xF5171C29),
            windowBg = CorexPalette.MidnightBlack,
            windowSurface = CorexPalette.MidnightSurface,
            windowSurfaceAlt = CorexPalette.MidnightElevated,
            windowTitleBarActive = Color(0xFF0D1018),
            windowTitleBarInactive = Color(0xFF1A1F2C),
            windowBorderActive = accent.copy(alpha = 0.90f),
            windowBorderInactive = CorexPalette.MidnightBorder,
            closeButtonHover = Color(0xFFE81123),
            textPrimary = CorexPalette.PureWhite,
            textSecondary = CorexPalette.Silver,
            divider = CorexPalette.MidnightBorder,
            tileSurface = accent.copy(alpha = 0.90f),
            selectionBg = accent.copy(alpha = 0.32f)
        )
    } else {
        Win10Colors(
            isDark = false,
            accent = accent,
            accentLight = accentLight,
            accentDark = accentDark,
            electricCyan = Color(0xFF0099C2),
            taskbarBg = Color(0xF2E8ECF2),
            taskbarBorder = Color(0xFFC5CBD5),
            startMenuBg = Color(0xF7F1F4F8),
            flyoutBg = Color(0xF7F5F7FA),
            windowBg = CorexPalette.PureWhite,
            windowSurface = Color(0xFFF3F5F9),
            windowSurfaceAlt = Color(0xFFE5EAF2),
            windowTitleBarActive = CorexPalette.PureWhite,
            windowTitleBarInactive = Color(0xFFEEF1F6),
            windowBorderActive = accent,
            windowBorderInactive = Color(0xFFB8C0CC),
            closeButtonHover = Color(0xFFE81123),
            textPrimary = CorexPalette.MidnightBlack,
            textSecondary = Color(0xFF4B5565),
            divider = Color(0xFFD2D8E2),
            tileSurface = accent,
            selectionBg = accent.copy(alpha = 0.20f)
        )
    }
}

private val Win10Shapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp)
)

val Win10Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Light,
        fontSize = 44.sp,
        lineHeight = 50.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.5.sp,
        lineHeight = 13.sp
    )
)

@Composable
fun Win10DesktopTheme(
    personalization: PersonalizationState,
    content: @Composable () -> Unit
) {
    val accent = personalization.accentColor.toColor()
    val win10Colors = buildWin10Colors(isDark = personalization.isDarkMode, accent = accent)
    val m3Scheme = if (personalization.isDarkMode) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = CorexPalette.ElectricCyan,
            onSecondary = CorexPalette.MidnightBlack,
            background = win10Colors.windowBg,
            onBackground = win10Colors.textPrimary,
            surface = win10Colors.windowSurface,
            onSurface = win10Colors.textPrimary,
            surfaceVariant = win10Colors.windowSurfaceAlt,
            onSurfaceVariant = win10Colors.textSecondary,
            outline = win10Colors.divider,
            error = Color(0xFFE81123),
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = win10Colors.accentDark,
            onSecondary = Color.White,
            background = win10Colors.windowBg,
            onBackground = win10Colors.textPrimary,
            surface = win10Colors.windowSurface,
            onSurface = win10Colors.textPrimary,
            surfaceVariant = win10Colors.windowSurfaceAlt,
            onSurfaceVariant = win10Colors.textSecondary,
            outline = win10Colors.divider,
            error = Color(0xFFE81123),
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalWin10Colors provides win10Colors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = Win10Typography,
            shapes = Win10Shapes,
            content = content
        )
    }
}
