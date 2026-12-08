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

    fun restorePersistedState(
        enabled: Boolean,
        touchPointerModeEnabled: Boolean
    ) {
        _state.update { current ->
            current.copy(
                enabled = enabled || touchPointerModeEnabled,
                touchPointerModeEnabled = touchPointerModeEnabled
            )
        }
    }

    fun setEnabled(enabled: Boolean) {
        _state.update { current ->
            current.copy(
                enabled = enabled,
                touchPointerModeEnabled = if (!enabled) false else current.touchPointerModeEnabled
            )
        }
    }

    fun setTouchPointerModeEnabled(enabled: Boolean) {
        _state.update { current ->
            current.copy(
                touchPointerModeEnabled = enabled,
                enabled = if (enabled) true else current.enabled
            )
        }
    }

    fun moveByRawDelta(
        dxPx: Float,
        dyPx: Float,
        maxWidthPx: Float,
        maxHeightPx: Float
    ): Pair<Float, Float> {
        var nextPos = 0f to 0f
        _state.update { current ->
            val nx = (current.xPx + dxPx).coerceIn(0f, (maxWidthPx - 2f).coerceAtLeast(1f))
            val ny = (current.yPx + dyPx).coerceIn(0f, (maxHeightPx - 2f).coerceAtLeast(1f))
            nextPos = nx to ny
            current.copy(enabled = true, xPx = nx, yPx = ny, isHoveringExternalMouse = false)
        }
        return nextPos
    }

    fun moveBy(
        dxPx: Float,
        dyPx: Float,
        maxWidthPx: Float,
        maxHeightPx: Float,
        sensitivity: Float = 1.35f
    ): Pair<Float, Float> {
        return moveByRawDelta(
            dxPx = dxPx * sensitivity,
            dyPx = dyPx * sensitivity,
            maxWidthPx = maxWidthPx,
            maxHeightPx = maxHeightPx
        )
    }

    fun setAbsolutePosition(
        xPx: Float,
        yPx: Float,
        maxWidthPx: Float,
        maxHeightPx: Float,
        fromExternalMouse: Boolean = true
    ) {
        _state.update { current ->
            current.copy(
                enabled = if (fromExternalMouse) true else current.enabled,
                xPx = xPx.coerceIn(0f, (maxWidthPx - 2f).coerceAtLeast(1f)),
                yPx = yPx.coerceIn(0f, (maxHeightPx - 2f).coerceAtLeast(1f)),
                isHoveringExternalMouse = fromExternalMouse
            )
        }
    }

    fun setPressed(pressed: Boolean) {
        _state.update { it.copy(isPressed = pressed) }
    }

    fun setDragging(dragging: Boolean) {
        _state.update {
            it.copy(
                isDragging = dragging,
                isPressed = dragging,
                shape = if (dragging) CursorShape.MOVE else CursorShape.ARROW
            )
        }
    }

    fun emitClickPulse(isRightClick: Boolean) {
        _state.update {
            it.copy(
                clickPulseId = System.nanoTime(),
                clickPulseIsRight = isRightClick
            )
        }
    }

    fun setShape(shape: CursorShape) {
        _state.update { it.copy(shape = shape) }
    }
}
