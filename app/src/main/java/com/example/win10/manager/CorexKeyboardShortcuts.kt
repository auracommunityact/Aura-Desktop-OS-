package com.example.win10.manager

import android.content.res.Configuration
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class CorexShortcutAction {
    ALT_TAB_NEXT,
    ALT_TAB_PREV,
    CLOSE_ACTIVE_WINDOW,
    OPEN_FILE_EXPLORER,
    TOGGLE_SHOW_DESKTOP,
    OPEN_RUN_DIALOG,
    LOCK_SESSION,
    OPEN_SETTINGS,
    OPEN_TASK_MANAGER,
    TOGGLE_START_MENU,
    REFRESH_DESKTOP,
    TOGGLE_MAXIMIZE_ACTIVE,
    DISMISS_OVERLAYS
}

data class HardwareKeySignal(
    val keyCode: Int,
    val action: Int,
    val isCtrl: Boolean,
    val isAlt: Boolean,
    val isShift: Boolean,
    val isMeta: Boolean
)

/**
 * Process-scoped event bus connecting MainActivity.dispatchKeyEvent to the active COREX Desktop shell.
 */
object CorexHardwareKeyBus {
    private val _events = MutableSharedFlow<HardwareKeySignal>(extraBufferCapacity = 32)
    val events: SharedFlow<HardwareKeySignal> = _events.asSharedFlow()

    fun emit(event: KeyEvent): Boolean {
        val signal = HardwareKeySignal(
            keyCode = event.keyCode,
            action = event.action,
            isCtrl = event.isCtrlPressed,
            isAlt = event.isAltPressed,
            isShift = event.isShiftPressed,
            isMeta = event.isMetaPressed
        )
        val matched = CorexKeyboardShortcuts.resolveAction(
            keyCode = signal.keyCode,
            isCtrl = signal.isCtrl,
            isAlt = signal.isAlt,
            isShift = signal.isShift,
            isMeta = signal.isMeta
        )
        // Always emit Alt key-up so Alt+Tab switcher commits on Alt release
        val isAltRelease = event.action == KeyEvent.ACTION_UP &&
            (event.keyCode == KeyEvent.KEYCODE_ALT_LEFT || event.keyCode == KeyEvent.KEYCODE_ALT_RIGHT)

        if (isAltRelease) {
            _events.tryEmit(signal)
            return false
        }

        if (event.action == KeyEvent.ACTION_DOWN && matched != null) {
            _events.tryEmit(signal)
            // Intercept global desktop shortcuts so Android doesn't steal them (e.g. Escape/Alt+Tab/Win+E)
            return matched != CorexShortcutAction.DISMISS_OVERLAYS
        }
        return false
    }
}

object CorexKeyboardShortcuts {
    // Pure keycode constants matching android.view.KeyEvent so unit tests run cleanly on JVM
    const val CODE_TAB = 61
    const val CODE_ESCAPE = 111
    const val CODE_E = 33
    const val CODE_D = 32
    const val CODE_R = 46
    const val CODE_L = 40
    const val CODE_I = 37
    const val CODE_F4 = 134
    const val CODE_F5 = 135
    const val CODE_F11 = 141
    const val CODE_META_LEFT = 117
    const val CODE_META_RIGHT = 118

    fun resolveAction(
        keyCode: Int,
        isCtrl: Boolean,
        isAlt: Boolean,
        isShift: Boolean,
        isMeta: Boolean
    ): CorexShortcutAction? {
        return when {
            isAlt && keyCode == CODE_TAB && !isShift -> CorexShortcutAction.ALT_TAB_NEXT
            isAlt && keyCode == CODE_TAB && isShift -> CorexShortcutAction.ALT_TAB_PREV
            isAlt && keyCode == CODE_F4 -> CorexShortcutAction.CLOSE_ACTIVE_WINDOW
            isMeta && keyCode == CODE_E -> CorexShortcutAction.OPEN_FILE_EXPLORER
            isMeta && keyCode == CODE_D -> CorexShortcutAction.TOGGLE_SHOW_DESKTOP
            isMeta && keyCode == CODE_R -> CorexShortcutAction.OPEN_RUN_DIALOG
            isMeta && keyCode == CODE_L -> CorexShortcutAction.LOCK_SESSION
            isMeta && keyCode == CODE_I -> CorexShortcutAction.OPEN_SETTINGS
            isCtrl && isShift && keyCode == CODE_ESCAPE -> CorexShortcutAction.OPEN_TASK_MANAGER
            !isCtrl && !isAlt && !isShift && (keyCode == CODE_META_LEFT || keyCode == CODE_META_RIGHT) ->
                CorexShortcutAction.TOGGLE_START_MENU
            !isCtrl && !isAlt && !isMeta && keyCode == CODE_F5 -> CorexShortcutAction.REFRESH_DESKTOP
            !isCtrl && !isAlt && !isMeta && keyCode == CODE_F11 -> CorexShortcutAction.TOGGLE_MAXIMIZE_ACTIVE
            !isCtrl && !isAlt && !isShift && !isMeta && keyCode == CODE_ESCAPE -> CorexShortcutAction.DISMISS_OVERLAYS
            else -> null
        }
    }

    fun isHardwareKeyboardConnected(configuration: Configuration): Boolean {
        return configuration.keyboard == Configuration.KEYBOARD_QWERTY &&
            configuration.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
    }
}
