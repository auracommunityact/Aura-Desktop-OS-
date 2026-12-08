package com.example.win10.manager

import com.example.win10.model.CursorShape
import com.example.win10.model.PointerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class PointerManager {
    private val _state = MutableStateFlow(PointerState())
    val state: StateFlow<PointerState> = _state.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        _state.update { it.copy(enabled = enabled) }
    }

    fun setShowTouchpad(show: Boolean) {
        _state.update { it.copy(showTouchpad = show) }
    }

    fun moveBy(dxPx: Float, dyPx: Float, maxWidthPx: Float, maxHeightPx: Float, sensitivity: Float = 1.45f) {
        _state.update { current ->
            val nx = (current.xPx + dxPx * sensitivity).coerceIn(0f, maxWidthPx.coerceAtLeast(1f))
            val ny = (current.yPx + dyPx * sensitivity).coerceIn(0f, maxHeightPx.coerceAtLeast(1f))
            current.copy(xPx = nx, yPx = ny, isHoveringExternalMouse = false)
        }
    }

    fun setAbsolutePosition(xPx: Float, yPx: Float, maxWidthPx: Float, maxHeightPx: Float, fromExternalMouse: Boolean = true) {
        _state.update { current ->
            current.copy(
                xPx = xPx.coerceIn(0f, maxWidthPx.coerceAtLeast(1f)),
                yPx = yPx.coerceIn(0f, maxHeightPx.coerceAtLeast(1f)),
                isHoveringExternalMouse = fromExternalMouse
            )
        }
    }

    fun setPressed(pressed: Boolean) {
        _state.update { it.copy(isPressed = pressed) }
    }

    fun toggleDragLock(): Boolean {
        var next = false
        _state.update {
            next = !it.isDragLocked
            it.copy(isDragLocked = next, isPressed = next, shape = if (next) CursorShape.MOVE else CursorShape.ARROW)
        }
        return next
    }

    fun setShape(shape: CursorShape) {
        _state.update { it.copy(shape = shape) }
    }

    fun moveTouchpad(dxDp: Float, dyDp: Float) {
        _state.update { current ->
            current.copy(
                touchpadX = (current.touchpadX + dxDp).coerceAtLeast(0f),
                touchpadY = (current.touchpadY + dyDp).coerceAtLeast(0f)
            )
        }
    }
}
