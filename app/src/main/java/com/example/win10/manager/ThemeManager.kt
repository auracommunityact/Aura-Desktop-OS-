package com.example.win10.manager

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.win10.model.CursorAppearance
import com.example.win10.model.PersonalizationState
import com.example.win10.model.PointerSettings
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
    private val keyPointerEnabled = booleanPreferencesKey("pointer_enabled")
    private val keyNativeKeyboardFallback = booleanPreferencesKey("native_keyboard_fallback")

    // COREX Pointer & Multi-Touch Gesture Settings
    private val keyCursorSensitivity = floatPreferencesKey("cursor_sensitivity")
    private val keyPointerSpeed = floatPreferencesKey("pointer_speed")
    private val keyCursorAppearance = stringPreferencesKey("cursor_appearance")
    private val keyPointerAcceleration = booleanPreferencesKey("pointer_acceleration")
    private val keyGestureSensitivity = floatPreferencesKey("gesture_sensitivity")
    private val keyScrollSpeed = floatPreferencesKey("scroll_speed")
    private val keyDoubleClickSpeedMs = longPreferencesKey("double_click_speed_ms")
    private val keyTouchPointerMode = booleanPreferencesKey("touch_pointer_mode")

    private val _state = MutableStateFlow(PersonalizationState())
    val state: StateFlow<PersonalizationState> = _state.asStateFlow()

    suspend fun initialize() {
        val prefs = context.win10ThemeStore.data.first()
        val cursorScale = (prefs[keyCursorScale] ?: 1.0f).coerceIn(0.8f, 2.0f)
        val pointerSettings = PointerSettings(
            cursorSensitivity = (prefs[keyCursorSensitivity] ?: 1.0f).coerceIn(0.25f, 3.0f),
            pointerSpeed = (prefs[keyPointerSpeed] ?: 1.0f).coerceIn(0.5f, 2.5f),
            cursorScale = cursorScale,
            cursorAppearance = CursorAppearance.entries.firstOrNull { it.id == prefs[keyCursorAppearance] }
                ?: CursorAppearance.CLASSIC_WHITE,
            pointerAcceleration = prefs[keyPointerAcceleration] ?: true,
            gestureSensitivity = (prefs[keyGestureSensitivity] ?: 1.0f).coerceIn(0.5f, 2.0f),
            scrollSpeed = (prefs[keyScrollSpeed] ?: 1.0f).coerceIn(0.5f, 3.0f),
            doubleClickSpeedMs = (prefs[keyDoubleClickSpeedMs] ?: 320L).coerceIn(180L, 500L),
            touchPointerModeEnabled = prefs[keyTouchPointerMode] ?: true
        )

        _state.value = PersonalizationState(
            isDarkMode = prefs[keyDarkMode] ?: true,
            accentColor = Win10AccentColor.entries.firstOrNull { it.id == prefs[keyAccent] }
                ?: Win10AccentColor.CORE_BLUE,
            wallpaper = Win10Wallpaper.entries.firstOrNull { it.id == prefs[keyWallpaper] }
                ?: Win10Wallpaper.WIN10_BLUE,
            customWallpaperUri = prefs[keyCustomWallpaperUri],
            wallpaperFitMode = WallpaperFitMode.entries.firstOrNull { it.id == prefs[keyWallpaperFitMode] }
                ?: WallpaperFitMode.FILL,
            showDesktopIcons = prefs[keyShowDesktopIcons] ?: true,
            taskbarSearchMode = TaskbarSearchMode.entries.firstOrNull { it.name == prefs[keySearchMode] }
                ?: TaskbarSearchMode.BOX,
            taskbarCompact = prefs[keyTaskbarCompact] ?: false,
            cursorScale = cursorScale,
            displayScale = (prefs[keyDisplayScale] ?: 1.0f).coerceIn(0.85f, 1.35f),
            orientationPref = ScreenOrientationPref.entries.firstOrNull { it.name == prefs[keyOrientation] }
                ?: ScreenOrientationPref.LANDSCAPE,
            pointerEnabled = prefs[keyPointerEnabled] ?: true,
            pointerSettings = pointerSettings,
            useNativeKeyboardFallback = prefs[keyNativeKeyboardFallback] ?: false
        )
    }

    suspend fun update(transform: (PersonalizationState) -> PersonalizationState) {
        val rawNext = transform(_state.value)
        val syncedCursorScale = rawNext.pointerSettings.cursorScale.coerceIn(0.8f, 2.0f)
        val next = rawNext.copy(
            cursorScale = syncedCursorScale,
            pointerSettings = rawNext.pointerSettings.copy(
                cursorSensitivity = rawNext.pointerSettings.cursorSensitivity.coerceIn(0.25f, 3.0f),
                pointerSpeed = rawNext.pointerSettings.pointerSpeed.coerceIn(0.5f, 2.5f),
                cursorScale = syncedCursorScale,
                gestureSensitivity = rawNext.pointerSettings.gestureSensitivity.coerceIn(0.5f, 2.0f),
                scrollSpeed = rawNext.pointerSettings.scrollSpeed.coerceIn(0.5f, 3.0f),
                doubleClickSpeedMs = rawNext.pointerSettings.doubleClickSpeedMs.coerceIn(180L, 500L)
            )
        )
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
            prefs[keyPointerEnabled] = next.pointerEnabled
            prefs[keyNativeKeyboardFallback] = next.useNativeKeyboardFallback

            val ps = next.pointerSettings
            prefs[keyCursorSensitivity] = ps.cursorSensitivity
            prefs[keyPointerSpeed] = ps.pointerSpeed
            prefs[keyCursorAppearance] = ps.cursorAppearance.id
            prefs[keyPointerAcceleration] = ps.pointerAcceleration
            prefs[keyGestureSensitivity] = ps.gestureSensitivity
            prefs[keyScrollSpeed] = ps.scrollSpeed
            prefs[keyDoubleClickSpeedMs] = ps.doubleClickSpeedMs
            prefs[keyTouchPointerMode] = ps.touchPointerModeEnabled
        }
    }
}
