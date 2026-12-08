package com.example.win10.manager

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.win10.model.PersonalizationState
import com.example.win10.model.ScreenOrientationPref
import com.example.win10.model.TaskbarSearchMode
import com.example.win10.model.WallpaperFitMode
import com.example.win10.model.Win10AccentColor
import com.example.win10.model.Win10Wallpaper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

private val Context.win10ThemeStore by preferencesDataStore(name = "win10_personalization")

class ThemeManager(private val context: Context) {
    private val keyDarkMode = booleanPreferencesKey("is_dark_mode")
    private val keyAccent = stringPreferencesKey("accent_color")
    private val keyWallpaper = stringPreferencesKey("wallpaper")
    private val keyCustomWallpaperUri = stringPreferencesKey("custom_wallpaper_uri")
    private val keyWallpaperFitMode = stringPreferencesKey("wallpaper_fit_mode")
    private val keyShowDesktopIcons = booleanPreferencesKey("show_desktop_icons")
    private val keySearchMode = stringPreferencesKey("taskbar_search_mode")
    private val keyTaskbarCompact = booleanPreferencesKey("taskbar_compact")
    private val keyCursorScale = floatPreferencesKey("cursor_scale")
    private val keyDisplayScale = floatPreferencesKey("display_scale")
    private val keyOrientation = stringPreferencesKey("orientation_pref")
    private val keyShowTouchpad = booleanPreferencesKey("show_touchpad")
    private val keyPointerEnabled = booleanPreferencesKey("pointer_enabled")
    private val keyMouseOnlyMode = booleanPreferencesKey("mouse_only_mode")
    private val keyControlBallExpanded = booleanPreferencesKey("control_ball_expanded")
    private val keyControlBallX = floatPreferencesKey("control_ball_x_fraction")
    private val keyControlBallY = floatPreferencesKey("control_ball_y_fraction")
    private val keyNativeKeyboardFallback = booleanPreferencesKey("native_keyboard_fallback")

    private val _state = MutableStateFlow(PersonalizationState())
    val state: StateFlow<PersonalizationState> = _state.asStateFlow()

    suspend fun initialize() {
        val prefs = context.win10ThemeStore.data.first()
        _state.value = PersonalizationState(
            isDarkMode = prefs[keyDarkMode] ?: true,
            accentColor = Win10AccentColor.entries.firstOrNull { it.id == prefs[keyAccent] }
                ?: Win10AccentColor.WINDOWS_BLUE,
            wallpaper = Win10Wallpaper.entries.firstOrNull { it.id == prefs[keyWallpaper] }
                ?: Win10Wallpaper.WIN10_BLUE,
            customWallpaperUri = prefs[keyCustomWallpaperUri],
            wallpaperFitMode = WallpaperFitMode.entries.firstOrNull { it.id == prefs[keyWallpaperFitMode] }
                ?: WallpaperFitMode.FILL,
            showDesktopIcons = prefs[keyShowDesktopIcons] ?: true,
            taskbarSearchMode = TaskbarSearchMode.entries.firstOrNull { it.name == prefs[keySearchMode] }
                ?: TaskbarSearchMode.BOX,
            taskbarCompact = prefs[keyTaskbarCompact] ?: false,
            cursorScale = (prefs[keyCursorScale] ?: 1.0f).coerceIn(0.8f, 2.0f),
            displayScale = (prefs[keyDisplayScale] ?: 1.0f).coerceIn(0.85f, 1.35f),
            orientationPref = ScreenOrientationPref.entries.firstOrNull { it.name == prefs[keyOrientation] }
                ?: ScreenOrientationPref.LANDSCAPE,
            showOnScreenTouchpad = prefs[keyShowTouchpad] ?: true,
            pointerEnabled = prefs[keyPointerEnabled] ?: true,
            mouseOnlyMode = prefs[keyMouseOnlyMode] ?: false,
            controlBallExpanded = prefs[keyControlBallExpanded] ?: false,
            controlBallXFraction = (prefs[keyControlBallX] ?: 0.88f).coerceIn(0.02f, 0.94f),
            controlBallYFraction = (prefs[keyControlBallY] ?: 0.72f).coerceIn(0.04f, 0.84f),
            useNativeKeyboardFallback = prefs[keyNativeKeyboardFallback] ?: false
        )
    }

    suspend fun update(transform: (PersonalizationState) -> PersonalizationState) {
        val next = transform(_state.value)
        _state.value = next
        context.win10ThemeStore.edit { prefs ->
            prefs[keyDarkMode] = next.isDarkMode
            prefs[keyAccent] = next.accentColor.id
            prefs[keyWallpaper] = next.wallpaper.id
            if (next.customWallpaperUri != null) {
                prefs[keyCustomWallpaperUri] = next.customWallpaperUri
            } else {
                prefs.remove(keyCustomWallpaperUri)
            }
            prefs[keyWallpaperFitMode] = next.wallpaperFitMode.id
            prefs[keyShowDesktopIcons] = next.showDesktopIcons
            prefs[keySearchMode] = next.taskbarSearchMode.name
            prefs[keyTaskbarCompact] = next.taskbarCompact
            prefs[keyCursorScale] = next.cursorScale
            prefs[keyDisplayScale] = next.displayScale
            prefs[keyOrientation] = next.orientationPref.name
            prefs[keyShowTouchpad] = next.showOnScreenTouchpad
            prefs[keyPointerEnabled] = next.pointerEnabled
            prefs[keyMouseOnlyMode] = next.mouseOnlyMode
            prefs[keyControlBallExpanded] = next.controlBallExpanded
            prefs[keyControlBallX] = next.controlBallXFraction.coerceIn(0.02f, 0.94f)
            prefs[keyControlBallY] = next.controlBallYFraction.coerceIn(0.04f, 0.84f)
            prefs[keyNativeKeyboardFallback] = next.useNativeKeyboardFallback
        }
    }
}
