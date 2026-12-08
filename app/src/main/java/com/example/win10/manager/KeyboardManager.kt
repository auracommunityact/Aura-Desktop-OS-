package com.example.win10.manager

import com.example.win10.model.KeyboardLayoutMode
import com.example.win10.model.VirtualKeyEvent
import com.example.win10.model.VirtualKeyboardState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class KeyboardManager {
    private val _state = MutableStateFlow(VirtualKeyboardState())
    val state: StateFlow<VirtualKeyboardState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<VirtualKeyEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<VirtualKeyEvent> = _events.asSharedFlow()

    fun toggleVisibility() {
        _state.update { it.copy(isVisible = !it.isVisible) }
    }

    fun show() {
        _state.update { it.copy(isVisible = true) }
    }

    fun hide() {
        _state.update { it.copy(isVisible = false) }
    }

    fun toggleShift() {
        _state.update { it.copy(isShift = !it.isShift) }
    }

    fun toggleCapsLock() {
        _state.update { it.copy(isCapsLock = !it.isCapsLock) }
    }

    fun toggleCtrl() {
        _state.update { it.copy(isCtrl = !it.isCtrl) }
    }

    fun toggleAlt() {
        _state.update { it.copy(isAlt = !it.isAlt) }
    }

    fun setLayoutMode(mode: KeyboardLayoutMode) {
        _state.update { it.copy(layoutMode = mode) }
    }

    fun cycleLanguageLayout() {
        _state.update { current ->
            val next = when (current.layoutMode) {
                KeyboardLayoutMode.QWERTY -> KeyboardLayoutMode.HINDI_QUICK
                KeyboardLayoutMode.HINDI_QUICK -> KeyboardLayoutMode.QWERTY
                else -> KeyboardLayoutMode.QWERTY
            }
            current.copy(layoutMode = next)
        }
    }

    fun dragBy(dxDp: Float, dyDp: Float) {
        _state.update { it.copy(offsetX = it.offsetX + dxDp, offsetY = it.offsetY + dyDp) }
    }

    fun resetPosition() {
        _state.update { it.copy(offsetX = 0f, offsetY = 0f) }
    }

    fun emitKey(event: VirtualKeyEvent) {
        val st = _state.value
        if (st.isCtrl && event is VirtualKeyEvent.Text) {
            when (event.value.lowercase()) {
                "a" -> _events.tryEmit(VirtualKeyEvent.SelectAll)
                "c" -> _events.tryEmit(VirtualKeyEvent.Copy)
                "v" -> _events.tryEmit(VirtualKeyEvent.Paste)
                else -> _events.tryEmit(event)
            }
            _state.update { it.copy(isCtrl = false, isShift = false) }
            return
        }
        _events.tryEmit(event)
        if (st.isShift && event is VirtualKeyEvent.Text) {
            _state.update { it.copy(isShift = false) }
        }
    }
}
