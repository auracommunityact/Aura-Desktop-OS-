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

data class Win10Colors(
    val isDark: Boolean,
    val accent: Color,
    val accentLight: Color,
    val accentDark: Color,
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
    buildWin10Colors(isDark = true, accent = Color(0xFF0078D7))
}

fun buildWin10Colors(isDark: Boolean, accent: Color): Win10Colors {
    val accentLight = Color(
        red = (accent.red + 0.18f).coerceAtMost(1f),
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
            taskbarBg = Color(0xEB101010),
            taskbarBorder = Color(0xFF2B2B2B),
            startMenuBg = Color(0xF21B1B1B),
            flyoutBg = Color(0xF21F1F1F),
            windowBg = Color(0xFF191919),
            windowSurface = Color(0xFF202020),
            windowSurfaceAlt = Color(0xFF2B2B2B),
            windowTitleBarActive = Color(0xFF141414),
            windowTitleBarInactive = Color(0xFF242424),
            windowBorderActive = accent.copy(alpha = 0.85f),
            windowBorderInactive = Color(0xFF3E3E3E),
            closeButtonHover = Color(0xFFE81123),
            textPrimary = Color(0xFFF3F3F3),
            textSecondary = Color(0xFFA8A8A8),
            divider = Color(0xFF333333),
            tileSurface = accent.copy(alpha = 0.88f),
            selectionBg = accent.copy(alpha = 0.32f)
        )
    } else {
        Win10Colors(
            isDark = false,
            accent = accent,
            accentLight = accentLight,
            accentDark = accentDark,
            taskbarBg = Color(0xF0E6E9EE),
            taskbarBorder = Color(0xFFC5CCD6),
            startMenuBg = Color(0xF5EFEFEF),
            flyoutBg = Color(0xF5F3F3F3),
            windowBg = Color(0xFFFFFFFF),
            windowSurface = Color(0xFFF3F3F3),
            windowSurfaceAlt = Color(0xFFE5E5E5),
            windowTitleBarActive = Color(0xFFFFFFFF),
            windowTitleBarInactive = Color(0xFFF0F0F0),
            windowBorderActive = accent,
            windowBorderInactive = Color(0xFFB8B8B8),
            closeButtonHover = Color(0xFFE81123),
            textPrimary = Color(0xFF111111),
            textSecondary = Color(0xFF555555),
            divider = Color(0xFFD6D6D6),
            tileSurface = accent,
            selectionBg = accent.copy(alpha = 0.22f)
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
            secondary = win10Colors.accentLight,
            onSecondary = Color.Black,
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
