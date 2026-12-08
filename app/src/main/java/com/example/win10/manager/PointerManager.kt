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
        mouseOnlyMode: Boolean,
        showControlBall: Boolean,
        expanded: Boolean,
        xFraction: Float,
        yFraction: Float
    ) {
        _state.update { current ->
            current.copy(
                enabled = enabled || mouseOnlyMode,
                mouseOnlyMode = mouseOnlyMode,
                showTouchpad = showControlBall || mouseOnlyMode,
                controlBallExpanded = expanded,
                controlBallXFraction = xFraction.coerceIn(0.02f, 0.94f),
                controlBallYFraction = yFraction.coerceIn(0.04f, 0.84f)
            )
        }
    }

    fun setEnabled(enabled: Boolean) {
        _state.update { current ->
            // If disabling pointer while Mouse-Only Mode is active, also exit Mouse-Only Mode safely
            val nextMouseOnly = if (!enabled) false else current.mouseOnlyMode
            current.copy(enabled = enabled, mouseOnlyMode = nextMouseOnly)
        }
    }

    fun setMouseOnlyMode(enabled: Boolean) {
        _state.update { current ->
            current.copy(
                mouseOnlyMode = enabled,
                enabled = if (enabled) true else current.enabled,
                showTouchpad = if (enabled) true else current.showTouchpad
            )
        }
    }

    fun setShowTouchpad(show: Boolean) {
        _state.update { it.copy(showTouchpad = show) }
    }

    fun setControlBallExpanded(expanded: Boolean) {
        _state.update { it.copy(controlBallExpanded = expanded) }
    }

    fun toggleControlBallExpanded(): Boolean {
        var next = false
        _state.update {
            next = !it.controlBallExpanded
            it.copy(controlBallExpanded = next)
        }
        return next
    }

    fun moveControlBallBy(
        dxPx: Float,
        dyPx: Float,
        containerWidthPx: Float,
        containerHeightPx: Float
    ): Pair<Float, Float> {
        val safeW = containerWidthPx.coerceAtLeast(1f)
        val safeH = containerHeightPx.coerceAtLeast(1f)
        var result = 0.88f to 0.72f
        _state.update { current ->
            val nx = (current.controlBallXFraction + dxPx / safeW).coerceIn(0.02f, 0.92f)
            val ny = (current.controlBallYFraction + dyPx / safeH).coerceIn(0.04f, 0.82f)
            result = nx to ny
            current.copy(controlBallXFraction = nx, controlBallYFraction = ny)
        }
        return result
    }

    fun moveBy(
        dxPx: Float,
        dyPx: Float,
        maxWidthPx: Float,
        maxHeightPx: Float,
        sensitivity: Float = 1.55f
    ): Pair<Float, Float> {
        var nextPos = 0f to 0f
        _state.update { current ->
            val nx = (current.xPx + dxPx * sensitivity).coerceIn(0f, (maxWidthPx - 2f).coerceAtLeast(1f))
            val ny = (current.yPx + dyPx * sensitivity).coerceIn(0f, (maxHeightPx - 2f).coerceAtLeast(1f))
            nextPos = nx to ny
            current.copy(xPx = nx, yPx = ny, isHoveringExternalMouse = false)
        }
        return nextPos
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

    fun toggleDragLock(): Boolean {
        var next = false
        _state.update {
            next = !it.isDragLocked
            it.copy(
                isDragLocked = next,
                isPressed = next,
                shape = if (next) CursorShape.MOVE else CursorShape.ARROW
            )
        }
        return next
    }

    fun releaseDragLock() {
        _state.update {
            if (it.isDragLocked) it.copy(isDragLocked = false, isPressed = false, shape = CursorShape.ARROW)
            else it
        }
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
