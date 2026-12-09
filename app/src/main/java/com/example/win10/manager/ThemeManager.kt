package com.example.win10.manager

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.win10.model.CursorAppearance
import com.example.win10.model.DesktopIconSizePreset
import com.example.win10.model.LeftClickBehavior
import com.example.win10.model.PersonalizationState
import com.example.win10.model.PointerColorPreset
import com.example.win10.model.PointerSettings
import com.example.win10.model.PointerShapeOption
import com.example.win10.model.ScreenOrientationPref
import com.example.win10.model.TaskbarSearchMode
import com.example.win10.model.TouchpadSettings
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
    private val keyDesktopIconScale = floatPreferencesKey("desktop_icon_scale")
    private val keyDesktopIconPreset = stringPreferencesKey("desktop_icon_preset")
    private val keySearchMode = stringPreferencesKey("taskbar_search_mode")
    private val keyTaskbarCompact = booleanPreferencesKey("taskbar_compact")
    private val keyCursorScale = floatPreferencesKey("cursor_scale")
    private val keyDisplayScale = floatPreferencesKey("display_scale")
    private val keyOrientation = stringPreferencesKey("orientation_pref")
    private val keyPointerEnabled = booleanPreferencesKey("pointer_enabled")
    private val keyNativeKeyboardFallback = booleanPreferencesKey("native_keyboard_fallback")

    // Advanced COREX Pointer, Appearance, Gesture & Scroll Settings
    private val keyPointerSizePercent = intPreferencesKey("pointer_size_percent")
    private val keyPointerShape = stringPreferencesKey("pointer_shape_option")
    private val keyPointerColorPreset = stringPreferencesKey("pointer_color_preset")
    private val keyCustomPointerColor = longPreferencesKey("custom_pointer_color_argb")
    private val keyPointerOutline = booleanPreferencesKey("pointer_outline_enabled")
    private val keyPointerShadow = booleanPreferencesKey("pointer_shadow_enabled")
    private val keyCursorSensitivity = floatPreferencesKey("cursor_sensitivity")
    private val keyPointerSpeed = floatPreferencesKey("pointer_speed")
    private val keyCursorAppearance = stringPreferencesKey("cursor_appearance")
    private val keyPointerAcceleration = booleanPreferencesKey("pointer_acceleration")
    private val keyLeftClickBehavior = stringPreferencesKey("left_click_behavior")
    private val keyRightClickGesture = booleanPreferencesKey("right_click_gesture_enabled")
    private val keyScrollGesture = booleanPreferencesKey("scroll_gesture_enabled")
    private val keyGestureSensitivity = floatPreferencesKey("gesture_sensitivity")
    private val keyDragSensitivity = floatPreferencesKey("drag_sensitivity")
    private val keyScrollSpeed = floatPreferencesKey("scroll_speed")
    private val keyHorizontalScroll = booleanPreferencesKey("horizontal_scroll_enabled")
    private val keyNaturalScroll = booleanPreferencesKey("natural_scroll_direction")
    private val keyDoubleClickSpeedMs = longPreferencesKey("double_click_speed_ms")
    private val keyTouchPointerMode = booleanPreferencesKey("touch_pointer_mode")

    // Full-Screen Virtual Touchpad Settings
    private val keyTouchpadPointerSpeed = floatPreferencesKey("touchpad_pointer_speed")
    private val keyTouchpadSensitivity = floatPreferencesKey("touchpad_sensitivity")
    private val keyTouchpadTapToClick = booleanPreferencesKey("touchpad_tap_to_click")
    private val keyTouchpadDoubleTapToClick = booleanPreferencesKey("touchpad_double_tap_to_click")
    private val keyTouchpadNaturalScroll = booleanPreferencesKey("touchpad_natural_scroll")
    private val keyTouchpadTwoFingerScroll = booleanPreferencesKey("touchpad_two_finger_scroll")
    private val keyTouchpadRightClickGesture = booleanPreferencesKey("touchpad_right_click_gesture")
    private val keyTouchpadDragAndDrop = booleanPreferencesKey("touchpad_drag_and_drop")
    private val keyTouchpadPinchToZoom = booleanPreferencesKey("touchpad_pinch_to_zoom")
    private val keyTouchpadShowClickButtons = booleanPreferencesKey("touchpad_show_click_buttons")

    private val _state = MutableStateFlow(PersonalizationState())
    val state: StateFlow<PersonalizationState> = _state.asStateFlow()

    suspend fun initialize() {
        val prefs = context.win10ThemeStore.data.first()
        val pointerSizePercent = (prefs[keyPointerSizePercent] ?: 50).coerceIn(1, 100)
        val cursorScale = (prefs[keyCursorScale] ?: 1.0f).coerceIn(0.8f, 2.0f)
        val pointerSettings = PointerSettings(
            pointerSizePercent = pointerSizePercent,
            pointerShape = PointerShapeOption.entries.firstOrNull { it.id == prefs[keyPointerShape] }
                ?: PointerShapeOption.WINDOWS_ARROW,
            pointerColorPreset = PointerColorPreset.entries.firstOrNull { it.id == prefs[keyPointerColorPreset] }
                ?: PointerColorPreset.WHITE,
            customPointerColorArgb = prefs[keyCustomPointerColor] ?: 0xFFFF4D8D,
            pointerOutlineEnabled = prefs[keyPointerOutline] ?: true,
            pointerShadowEnabled = prefs[keyPointerShadow] ?: true,
            cursorSensitivity = (prefs[keyCursorSensitivity] ?: 1.0f).coerceIn(0.25f, 3.0f),
            pointerSpeed = (prefs[keyPointerSpeed] ?: 1.0f).coerceIn(0.5f, 2.5f),
            cursorScale = cursorScale,
            cursorAppearance = CursorAppearance.entries.firstOrNull { it.id == prefs[keyCursorAppearance] }
                ?: CursorAppearance.CLASSIC_WHITE,
            pointerAcceleration = prefs[keyPointerAcceleration] ?: true,
            leftClickBehavior = LeftClickBehavior.entries.firstOrNull { it.id == prefs[keyLeftClickBehavior] }
                ?: LeftClickBehavior.STANDARD,
            rightClickGestureEnabled = prefs[keyRightClickGesture] ?: true,
            scrollGestureEnabled = prefs[keyScrollGesture] ?: true,
            gestureSensitivity = (prefs[keyGestureSensitivity] ?: 1.0f).coerceIn(0.5f, 2.0f),
            dragSensitivity = (prefs[keyDragSensitivity] ?: 1.0f).coerceIn(0.5f, 2.0f),
            scrollSpeed = (prefs[keyScrollSpeed] ?: 1.0f).coerceIn(0.5f, 3.0f),
            horizontalScrollEnabled = prefs[keyHorizontalScroll] ?: true,
            naturalScrollDirection = prefs[keyNaturalScroll] ?: false,
            doubleClickSpeedMs = (prefs[keyDoubleClickSpeedMs] ?: 320L).coerceIn(180L, 500L),
            touchPointerModeEnabled = prefs[keyTouchPointerMode] ?: true
        )

        val desktopIconScale = (prefs[keyDesktopIconScale] ?: 1.0f).coerceIn(0.50f, 2.00f)
        val desktopIconPreset = DesktopIconSizePreset.entries.firstOrNull { it.id == prefs[keyDesktopIconPreset] }
            ?: inferDesktopIconPreset(desktopIconScale)

        val touchpadSettings = TouchpadSettings(
            pointerSpeed = (prefs[keyTouchpadPointerSpeed] ?: 1.0f).coerceIn(0.5f, 2.5f),
            sensitivity = (prefs[keyTouchpadSensitivity] ?: 1.0f).coerceIn(0.25f, 3.0f),
            tapToClickEnabled = prefs[keyTouchpadTapToClick] ?: true,
            doubleTapToClickEnabled = prefs[keyTouchpadDoubleTapToClick] ?: true,
            naturalScrollingEnabled = prefs[keyTouchpadNaturalScroll] ?: false,
            twoFingerScrollingEnabled = prefs[keyTouchpadTwoFingerScroll] ?: true,
            rightClickGestureEnabled = prefs[keyTouchpadRightClickGesture] ?: true,
            dragAndDropGestureEnabled = prefs[keyTouchpadDragAndDrop] ?: true,
            pinchToZoomEnabled = prefs[keyTouchpadPinchToZoom] ?: true,
            showClickButtons = prefs[keyTouchpadShowClickButtons] ?: true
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
            desktopIconScale = desktopIconScale,
            desktopIconSizePreset = desktopIconPreset,
            taskbarSearchMode = TaskbarSearchMode.entries.firstOrNull { it.name == prefs[keySearchMode] }
                ?: TaskbarSearchMode.BOX,
            taskbarCompact = prefs[keyTaskbarCompact] ?: false,
            cursorScale = cursorScale,
            displayScale = (prefs[keyDisplayScale] ?: 1.0f).coerceIn(0.85f, 1.35f),
            orientationPref = ScreenOrientationPref.entries.firstOrNull { it.name == prefs[keyOrientation] }
                ?: ScreenOrientationPref.LANDSCAPE,
            pointerEnabled = prefs[keyPointerEnabled] ?: true,
            pointerSettings = pointerSettings,
            touchpadSettings = touchpadSettings,
            useNativeKeyboardFallback = prefs[keyNativeKeyboardFallback] ?: false
        )
    }

    suspend fun update(transform: (PersonalizationState) -> PersonalizationState) {
        val rawNext = transform(_state.value)
        val clampedIconScale = rawNext.desktopIconScale.coerceIn(0.50f, 2.00f)
        val syncedCursorScale = rawNext.pointerSettings.cursorScale.coerceIn(0.8f, 2.0f)
        val ps = rawNext.pointerSettings.copy(
            pointerSizePercent = rawNext.pointerSettings.pointerSizePercent.coerceIn(1, 100),
            cursorSensitivity = rawNext.pointerSettings.cursorSensitivity.coerceIn(0.25f, 3.0f),
            pointerSpeed = rawNext.pointerSettings.pointerSpeed.coerceIn(0.5f, 2.5f),
            cursorScale = syncedCursorScale,
            gestureSensitivity = rawNext.pointerSettings.gestureSensitivity.coerceIn(0.5f, 2.0f),
            dragSensitivity = rawNext.pointerSettings.dragSensitivity.coerceIn(0.5f, 2.0f),
            scrollSpeed = rawNext.pointerSettings.scrollSpeed.coerceIn(0.5f, 3.0f),
            doubleClickSpeedMs = rawNext.pointerSettings.doubleClickSpeedMs.coerceIn(180L, 500L)
        )
        val ts = rawNext.touchpadSettings.copy(
            pointerSpeed = rawNext.touchpadSettings.pointerSpeed.coerceIn(0.5f, 2.5f),
            sensitivity = rawNext.touchpadSettings.sensitivity.coerceIn(0.25f, 3.0f)
        )
        val next = rawNext.copy(
            desktopIconScale = clampedIconScale,
            cursorScale = syncedCursorScale,
            pointerSettings = ps,
            touchpadSettings = ts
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
            prefs[keyDesktopIconScale] = next.desktopIconScale
            prefs[keyDesktopIconPreset] = next.desktopIconSizePreset.id
            prefs[keySearchMode] = next.taskbarSearchMode.name
            prefs[keyTaskbarCompact] = next.taskbarCompact
            prefs[keyCursorScale] = next.cursorScale
            prefs[keyDisplayScale] = next.displayScale
            prefs[keyOrientation] = next.orientationPref.name
            prefs[keyPointerEnabled] = next.pointerEnabled
            prefs[keyNativeKeyboardFallback] = next.useNativeKeyboardFallback

            prefs[keyPointerSizePercent] = ps.pointerSizePercent
            prefs[keyPointerShape] = ps.pointerShape.id
            prefs[keyPointerColorPreset] = ps.pointerColorPreset.id
            prefs[keyCustomPointerColor] = ps.customPointerColorArgb
            prefs[keyPointerOutline] = ps.pointerOutlineEnabled
            prefs[keyPointerShadow] = ps.pointerShadowEnabled
            prefs[keyCursorSensitivity] = ps.cursorSensitivity
            prefs[keyPointerSpeed] = ps.pointerSpeed
            prefs[keyCursorAppearance] = ps.cursorAppearance.id
            prefs[keyPointerAcceleration] = ps.pointerAcceleration
            prefs[keyLeftClickBehavior] = ps.leftClickBehavior.id
            prefs[keyRightClickGesture] = ps.rightClickGestureEnabled
            prefs[keyScrollGesture] = ps.scrollGestureEnabled
            prefs[keyGestureSensitivity] = ps.gestureSensitivity
            prefs[keyDragSensitivity] = ps.dragSensitivity
            prefs[keyScrollSpeed] = ps.scrollSpeed
            prefs[keyHorizontalScroll] = ps.horizontalScrollEnabled
            prefs[keyNaturalScroll] = ps.naturalScrollDirection
            prefs[keyDoubleClickSpeedMs] = ps.doubleClickSpeedMs
            prefs[keyTouchPointerMode] = ps.touchPointerModeEnabled

            prefs[keyTouchpadPointerSpeed] = ts.pointerSpeed
            prefs[keyTouchpadSensitivity] = ts.sensitivity
            prefs[keyTouchpadTapToClick] = ts.tapToClickEnabled
            prefs[keyTouchpadDoubleTapToClick] = ts.doubleTapToClickEnabled
            prefs[keyTouchpadNaturalScroll] = ts.naturalScrollingEnabled
            prefs[keyTouchpadTwoFingerScroll] = ts.twoFingerScrollingEnabled
            prefs[keyTouchpadRightClickGesture] = ts.rightClickGestureEnabled
            prefs[keyTouchpadDragAndDrop] = ts.dragAndDropGestureEnabled
            prefs[keyTouchpadPinchToZoom] = ts.pinchToZoomEnabled
            prefs[keyTouchpadShowClickButtons] = ts.showClickButtons
        }
    }

    companion object {
        fun inferDesktopIconPreset(scale: Float): DesktopIconSizePreset = when {
            kotlin.math.abs(scale - DesktopIconSizePreset.SMALL.scale) < 0.02f -> DesktopIconSizePreset.SMALL
            kotlin.math.abs(scale - DesktopIconSizePreset.MEDIUM.scale) < 0.02f -> DesktopIconSizePreset.MEDIUM
            kotlin.math.abs(scale - DesktopIconSizePreset.LARGE.scale) < 0.02f -> DesktopIconSizePreset.LARGE
            else -> DesktopIconSizePreset.CUSTOM
        }
    }
}
