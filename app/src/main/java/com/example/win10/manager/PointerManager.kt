package com.example.win10.manager

import com.example.win10.model.CursorShape
import com.example.win10.model.PointerState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class PointerManager {
    private val _state = MutableStateFlow(PointerState())
    val state: StateFlow<PointerState> = _state.asStateFlow()

    private val _zoomEvents = MutableSharedFlow<Float>(extraBufferCapacity = 32)
    val zoomEvents: SharedFlow<Float> = _zoomEvents.asSharedFlow()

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

    /**
     * Proportionally remaps pointer coordinates whenever screen dimensions or orientation change
     * (e.g., portrait <-> landscape rotation during Full-Screen Virtual Touchpad mode) so the
     * desktop cursor stays accurately positioned on screen.
     */
    fun remapForViewportResize(
        oldWidthPx: Float,
        oldHeightPx: Float,
        newWidthPx: Float,
        newHeightPx: Float
    ) {
        if (newWidthPx <= 1f || newHeightPx <= 1f) return
        _state.update { current ->
            val nx = if (oldWidthPx > 1f) {
                ((current.xPx / oldWidthPx) * newWidthPx).coerceIn(0f, (newWidthPx - 2f).coerceAtLeast(1f))
            } else {
                current.xPx.coerceIn(0f, (newWidthPx - 2f).coerceAtLeast(1f))
            }
            val ny = if (oldHeightPx > 1f) {
                ((current.yPx / oldHeightPx) * newHeightPx).coerceIn(0f, (newHeightPx - 2f).coerceAtLeast(1f))
            } else {
                current.yPx.coerceIn(0f, (newHeightPx - 2f).coerceAtLeast(1f))
            }
            current.copy(xPx = nx, yPx = ny)
        }
    }

    fun emitPinchZoom(scaleFactor: Float) {
        if (scaleFactor.isFinite() && scaleFactor > 0f && scaleFactor != 1f) {
            _zoomEvents.tryEmit(scaleFactor)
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
