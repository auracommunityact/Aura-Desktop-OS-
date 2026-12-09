package com.example.win10.manager

import com.example.win10.model.TouchpadSettings
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Actions emitted by the Full-Screen Virtual Touchpad multi-touch gesture engine.
 * Each action maps directly to a real COREX desktop pointer event dispatched to
 * the underlying COREX desktop windows, icons, menus, and applications.
 */
sealed interface TouchpadGestureAction {
    data class MoveCursor(val dxPx: Float, val dyPx: Float) : TouchpadGestureAction
    data object LeftClick : TouchpadGestureAction
    data class DoubleClick(val dispatchFullPair: Boolean = false) : TouchpadGestureAction
    data object RightClick : TouchpadGestureAction
    data class Scroll(val vScrollSteps: Float, val hScrollSteps: Float) : TouchpadGestureAction
    data object DragStart : TouchpadGestureAction
    data class DragMove(val dxPx: Float, val dyPx: Float) : TouchpadGestureAction
    data object DragEnd : TouchpadGestureAction
    data class PinchZoom(val scaleFactor: Float) : TouchpadGestureAction
}

/**
 * Laptop-style precision multi-touch gesture state machine for COREX Full-Screen Virtual Touchpad.
 *
 * Strictly separates raw touch coordinates from desktop pointer coordinates and resolves
 * multi-touch gesture conflicts cleanly:
 * - 1-finger movement         -> Relative pointer movement (configurable speed + sensitivity + acceleration)
 * - Single tap                -> Left click (when tapToClickEnabled)
 * - Double tap                -> Double click (when doubleTapToClickEnabled)
 * - Double tap and hold       -> Drag and drop (when dragAndDropGestureEnabled)
 * - Two-finger tap            -> Right click (when rightClickGestureEnabled)
 * - Two-finger vertical swipe -> Vertical scroll (when twoFingerScrollingEnabled)
 * - Two-finger horizontal swipe -> Horizontal scroll (when twoFingerScrollingEnabled)
 * - Two-finger pinch          -> Zoom (when pinchToZoomEnabled)
 */
class CorexFullScreenTouchpadEngine(
    private val tapSlopPx: Float = 11f,
    private val twoFingerTapSlopPx: Float = 26f,
    private val scrollSlopPx: Float = 10f,
    private val pinchSlopPx: Float = 22f,
    private val tapMaxDurationMs: Long = 240L,
    private val twoFingerTapMaxDurationMs: Long = 320L,
    private val doubleTapWindowMs: Long = 310L,
    private val doubleTapHoldThresholdMs: Long = 185L
) {
    enum class Phase {
        IDLE,
        ONE_FINGER_DOWN,
        ONE_FINGER_MOVE,
        DOUBLE_TAP_CANDIDATE,
        DRAGGING,
        TWO_FINGER_DOWN,
        TWO_FINGER_SCROLL,
        TWO_FINGER_PINCH,
        WAIT_ALL_UP
    }

    private data class FingerPoint(
        val id: Long,
        val downX: Float,
        val downY: Float,
        var lastX: Float,
        var lastY: Float,
        val downTimeMs: Long,
        var lastTimeMs: Long
    )

    private var phase: Phase = Phase.IDLE
    private val fingers = LinkedHashMap<Long, FingerPoint>()

    // Double-tap tracking
    private var lastSingleTapUpMs: Long = 0L
    private var lastSingleTapEmittedClick: Boolean = false
    private var cursorMovedSinceLastTapPx: Float = 0f

    // Two-finger gesture reference tracking
    private var twoFingerStartMs: Long = 0L
    private var twoFingerInitialCentroidX: Float = 0f
    private var twoFingerInitialCentroidY: Float = 0f
    private var twoFingerLastCentroidX: Float = 0f
    private var twoFingerLastCentroidY: Float = 0f
    private var twoFingerInitialSpan: Float = 0f
    private var twoFingerLastSpan: Float = 0f

    val currentPhase: Phase get() = phase
    val isDragging: Boolean get() = phase == Phase.DRAGGING
    val isWaitingForDoubleTapHold: Boolean get() = phase == Phase.DOUBLE_TAP_CANDIDATE
    val doubleTapHoldWaitMs: Long get() = doubleTapHoldThresholdMs

    fun reset(): List<TouchpadGestureAction> {
        val cleanup = if (phase == Phase.DRAGGING) listOf(TouchpadGestureAction.DragEnd) else emptyList()
        phase = Phase.IDLE
        fingers.clear()
        lastSingleTapUpMs = 0L
        lastSingleTapEmittedClick = false
        cursorMovedSinceLastTapPx = 0f
        return cleanup
    }

    fun onPointerDown(
        pointerId: Long,
        x: Float,
        y: Float,
        timeMs: Long,
        settings: TouchpadSettings,
        buttonDragActive: Boolean = false
    ): List<TouchpadGestureAction> {
        fingers[pointerId] = FingerPoint(
            id = pointerId,
            downX = x,
            downY = y,
            lastX = x,
            lastY = y,
            downTimeMs = timeMs,
            lastTimeMs = timeMs
        )

        // If user is holding the dedicated Left-Click button while touching the pad,
        // move immediately as a button-held drag without interfering with tap states.
        if (buttonDragActive) {
            phase = Phase.ONE_FINGER_MOVE
            return emptyList()
        }

        return when (fingers.size) {
            1 -> {
                val withinDoubleTapWindow = lastSingleTapUpMs > 0L &&
                    (timeMs - lastSingleTapUpMs) <= doubleTapWindowMs &&
                    cursorMovedSinceLastTapPx < 28f &&
                    (settings.doubleTapToClickEnabled || settings.dragAndDropGestureEnabled)

                phase = if (withinDoubleTapWindow) {
                    Phase.DOUBLE_TAP_CANDIDATE
                } else {
                    Phase.ONE_FINGER_DOWN
                }
                emptyList()
            }

            2 -> {
                val pair = fingers.values.toList()
                val f1 = pair[0]
                val f2 = pair[1]
                // Allow seamless transition into 2-finger gesture if we weren't already mid-drag
                if (phase != Phase.DRAGGING) {
                    twoFingerStartMs = timeMs
                    twoFingerInitialCentroidX = (f1.lastX + f2.lastX) * 0.5f
                    twoFingerInitialCentroidY = (f1.lastY + f2.lastY) * 0.5f
                    twoFingerLastCentroidX = twoFingerInitialCentroidX
                    twoFingerLastCentroidY = twoFingerInitialCentroidY
                    twoFingerInitialSpan = hypot(f2.lastX - f1.lastX, f2.lastY - f1.lastY)
                    twoFingerLastSpan = twoFingerInitialSpan
                    phase = Phase.TWO_FINGER_DOWN
                }
                emptyList()
            }

            else -> {
                // 3+ fingers -> ignore without firing stray taps
                if (phase != Phase.DRAGGING) {
                    phase = Phase.WAIT_ALL_UP
                }
                emptyList()
            }
        }
    }

    /**
     * Triggered after [doubleTapHoldThresholdMs] while the second tap of a double-tap remains held down.
     */
    fun onDoubleTapHoldTimeout(
        timeMs: Long,
        settings: TouchpadSettings
    ): List<TouchpadGestureAction> {
        if (phase != Phase.DOUBLE_TAP_CANDIDATE || !settings.dragAndDropGestureEnabled) return emptyList()
        val f1 = fingers.values.firstOrNull() ?: return emptyList()
        if ((timeMs - f1.downTimeMs) >= doubleTapHoldThresholdMs) {
            phase = Phase.DRAGGING
            lastSingleTapUpMs = 0L
            return listOf(TouchpadGestureAction.DragStart)
        }
        return emptyList()
    }

    fun onPointerMove(
        pointerId: Long,
        x: Float,
        y: Float,
        timeMs: Long,
        settings: TouchpadSettings,
        accelerationEnabled: Boolean = true,
        buttonDragActive: Boolean = false
    ): List<TouchpadGestureAction> {
        val finger = fingers[pointerId] ?: return emptyList()
        val dx = x - finger.lastX
        val dy = y - finger.lastY
        val dtMs = (timeMs - finger.lastTimeMs).coerceAtLeast(1L)
        finger.lastX = x
        finger.lastY = y
        finger.lastTimeMs = timeMs

        if (buttonDragActive) {
            val (sdx, sdy) = scaleDelta(dx, dy, dtMs, settings, accelerationEnabled)
            return if (sdx != 0f || sdy != 0f) listOf(TouchpadGestureAction.DragMove(sdx, sdy)) else emptyList()
        }

        return when (phase) {
            Phase.ONE_FINGER_DOWN -> {
                val distFromDown = hypot(x - finger.downX, y - finger.downY)
                if (distFromDown >= tapSlopPx) {
                    phase = Phase.ONE_FINGER_MOVE
                    val (sdx, sdy) = scaleDelta(dx, dy, dtMs, settings, accelerationEnabled)
                    cursorMovedSinceLastTapPx += hypot(sdx, sdy)
                    if (sdx != 0f || sdy != 0f) listOf(TouchpadGestureAction.MoveCursor(sdx, sdy)) else emptyList()
                } else {
                    emptyList()
                }
            }

            Phase.ONE_FINGER_MOVE -> {
                if (fingers.size != 1) return emptyList()
                val (sdx, sdy) = scaleDelta(dx, dy, dtMs, settings, accelerationEnabled)
                cursorMovedSinceLastTapPx += hypot(sdx, sdy)
                if (sdx != 0f || sdy != 0f) listOf(TouchpadGestureAction.MoveCursor(sdx, sdy)) else emptyList()
            }

            Phase.DOUBLE_TAP_CANDIDATE -> {
                val distFromDown = hypot(x - finger.downX, y - finger.downY)
                if (distFromDown >= tapSlopPx) {
                    if (settings.dragAndDropGestureEnabled) {
                        // Immediate double-tap-and-drag: start dragging right away!
                        phase = Phase.DRAGGING
                        lastSingleTapUpMs = 0L
                        val (sdx, sdy) = scaleDelta(dx, dy, dtMs, settings, accelerationEnabled)
                        buildList {
                            add(TouchpadGestureAction.DragStart)
                            if (sdx != 0f || sdy != 0f) add(TouchpadGestureAction.DragMove(sdx, sdy))
                        }
                    } else {
                        phase = Phase.ONE_FINGER_MOVE
                        val (sdx, sdy) = scaleDelta(dx, dy, dtMs, settings, accelerationEnabled)
                        cursorMovedSinceLastTapPx += hypot(sdx, sdy)
                        if (sdx != 0f || sdy != 0f) listOf(TouchpadGestureAction.MoveCursor(sdx, sdy)) else emptyList()
                    }
                } else {
                    emptyList()
                }
            }

            Phase.DRAGGING -> {
                val primary = fingers.values.firstOrNull()
                if (primary?.id != pointerId) return emptyList()
                val (sdx, sdy) = scaleDelta(dx, dy, dtMs, settings, accelerationEnabled)
                if (sdx != 0f || sdy != 0f) listOf(TouchpadGestureAction.DragMove(sdx, sdy)) else emptyList()
            }

            Phase.TWO_FINGER_DOWN -> {
                if (fingers.size < 2) return emptyList()
                val pair = fingers.values.toList()
                val f1 = pair[0]
                val f2 = pair[1]
                val cx = (f1.lastX + f2.lastX) * 0.5f
                val cy = (f1.lastY + f2.lastY) * 0.5f
                val span = hypot(f2.lastX - f1.lastX, f2.lastY - f1.lastY)

                val centroidDisp = hypot(cx - twoFingerInitialCentroidX, cy - twoFingerInitialCentroidY)
                val spanDelta = abs(span - twoFingerInitialSpan)

                if (settings.pinchToZoomEnabled &&
                    twoFingerInitialSpan >= 36f &&
                    spanDelta >= pinchSlopPx &&
                    spanDelta > centroidDisp * 1.15f
                ) {
                    phase = Phase.TWO_FINGER_PINCH
                    val prevSpan = twoFingerLastSpan.coerceAtLeast(1f)
                    twoFingerLastSpan = span
                    twoFingerLastCentroidX = cx
                    twoFingerLastCentroidY = cy
                    val ratio = (span / prevSpan).coerceIn(0.70f, 1.40f)
                    if (abs(ratio - 1f) >= 0.01f) listOf(TouchpadGestureAction.PinchZoom(ratio)) else emptyList()
                } else if (centroidDisp >= scrollSlopPx) {
                    phase = Phase.TWO_FINGER_SCROLL
                    val stepDx = cx - twoFingerLastCentroidX
                    val stepDy = cy - twoFingerLastCentroidY
                    twoFingerLastCentroidX = cx
                    twoFingerLastCentroidY = cy
                    twoFingerLastSpan = span
                    if (settings.twoFingerScrollingEnabled) {
                        val action = buildScrollAction(stepDx, stepDy, settings)
                        if (action != null) listOf(action) else emptyList()
                    } else {
                        emptyList()
                    }
                } else {
                    emptyList()
                }
            }

            Phase.TWO_FINGER_SCROLL -> {
                if (fingers.size < 2) return emptyList()
                val pair = fingers.values.toList()
                val f1 = pair[0]
                val f2 = pair[1]
                val cx = (f1.lastX + f2.lastX) * 0.5f
                val cy = (f1.lastY + f2.lastY) * 0.5f
                val stepDx = cx - twoFingerLastCentroidX
                val stepDy = cy - twoFingerLastCentroidY
                twoFingerLastCentroidX = cx
                twoFingerLastCentroidY = cy
                if (!settings.twoFingerScrollingEnabled) return emptyList()
                val action = buildScrollAction(stepDx, stepDy, settings)
                if (action != null) listOf(action) else emptyList()
            }

            Phase.TWO_FINGER_PINCH -> {
                if (fingers.size < 2) return emptyList()
                val pair = fingers.values.toList()
                val f1 = pair[0]
                val f2 = pair[1]
                val span = hypot(f2.lastX - f1.lastX, f2.lastY - f1.lastY)
                val prevSpan = twoFingerLastSpan.coerceAtLeast(1f)
                val ratio = (span / prevSpan).coerceIn(0.70f, 1.40f)
                if (abs(ratio - 1f) >= 0.012f) {
                    twoFingerLastSpan = span
                    if (settings.pinchToZoomEnabled) listOf(TouchpadGestureAction.PinchZoom(ratio)) else emptyList()
                } else {
                    emptyList()
                }
            }

            Phase.IDLE, Phase.WAIT_ALL_UP -> emptyList()
        }
    }

    fun onPointerUp(
        pointerId: Long,
        timeMs: Long,
        settings: TouchpadSettings,
        buttonDragActive: Boolean = false
    ): List<TouchpadGestureAction> {
        val removed = fingers.remove(pointerId)
        val remaining = fingers.size
        val actions = mutableListOf<TouchpadGestureAction>()

        if (buttonDragActive) {
            if (remaining == 0) phase = Phase.IDLE
            return emptyList()
        }

        when (phase) {
            Phase.ONE_FINGER_DOWN -> {
                if (removed != null && remaining == 0) {
                    val elapsed = timeMs - removed.downTimeMs
                    val moved = hypot(removed.lastX - removed.downX, removed.lastY - removed.downY)
                    if (elapsed <= tapMaxDurationMs && moved < tapSlopPx) {
                        lastSingleTapUpMs = timeMs
                        cursorMovedSinceLastTapPx = 0f
                        lastSingleTapEmittedClick = settings.tapToClickEnabled
                        if (settings.tapToClickEnabled) {
                            actions += TouchpadGestureAction.LeftClick
                        }
                    }
                }
                if (remaining == 0) phase = Phase.IDLE
            }

            Phase.DOUBLE_TAP_CANDIDATE -> {
                if (removed != null && remaining == 0) {
                    val elapsed = timeMs - removed.downTimeMs
                    val moved = hypot(removed.lastX - removed.downX, removed.lastY - removed.downY)
                    lastSingleTapUpMs = 0L
                    if (elapsed <= tapMaxDurationMs && moved < tapSlopPx && settings.doubleTapToClickEnabled) {
                        actions += TouchpadGestureAction.DoubleClick(dispatchFullPair = !lastSingleTapEmittedClick)
                    }
                }
                if (remaining == 0) phase = Phase.IDLE
            }

            Phase.DRAGGING -> {
                if (remaining == 0) {
                    actions += TouchpadGestureAction.DragEnd
                    phase = Phase.IDLE
                }
            }

            Phase.TWO_FINGER_DOWN -> {
                val elapsed = timeMs - twoFingerStartMs
                val removedDisp = if (removed != null) hypot(removed.lastX - removed.downX, removed.lastY - removed.downY) else 0f
                val other = fingers.values.firstOrNull()
                val otherDisp = if (other != null) hypot(other.lastX - other.downX, other.lastY - other.downY) else 0f
                if (elapsed <= twoFingerTapMaxDurationMs &&
                    removedDisp < twoFingerTapSlopPx &&
                    otherDisp < twoFingerTapSlopPx
                ) {
                    lastSingleTapUpMs = 0L
                    if (settings.rightClickGestureEnabled) {
                        actions += TouchpadGestureAction.RightClick
                    }
                }
                phase = if (remaining > 0) Phase.WAIT_ALL_UP else Phase.IDLE
            }

            Phase.TWO_FINGER_SCROLL, Phase.TWO_FINGER_PINCH -> {
                phase = if (remaining > 0) Phase.WAIT_ALL_UP else Phase.IDLE
            }

            Phase.ONE_FINGER_MOVE, Phase.WAIT_ALL_UP -> {
                if (remaining == 0) phase = Phase.IDLE
            }

            Phase.IDLE -> Unit
        }

        return actions
    }

    private fun buildScrollAction(
        dxPx: Float,
        dyPx: Float,
        settings: TouchpadSettings
    ): TouchpadGestureAction.Scroll? {
        val speed = settings.pointerSpeed.coerceIn(0.5f, 2.5f)
        // Standard laptop touchpad: dragging fingers down -> scroll down (negative AXIS_VSCROLL);
        // Natural scrolling ON: content follows finger direction (inverted sign).
        val dirMultiplier = if (settings.naturalScrollingEnabled) -1f else 1f
        val absX = abs(dxPx)
        val absY = abs(dyPx)
        // Subtle axis stabilization so straight vertical scrolling stays crisp while horizontal/2D works freely
        val effectiveDx = if (absY > absX * 2.6f) 0f else dxPx
        val effectiveDy = if (absX > absY * 2.6f) 0f else dyPx

        val vSteps = ((-effectiveDy / 16f) * speed) * dirMultiplier
        val hSteps = ((effectiveDx / 16f) * speed) * dirMultiplier
        if (abs(vSteps) < 0.02f && abs(hSteps) < 0.02f) return null
        return TouchpadGestureAction.Scroll(
            vScrollSteps = vSteps.coerceIn(-4.5f, 4.5f),
            hScrollSteps = hSteps.coerceIn(-4.5f, 4.5f)
        )
    }

    companion object {
        fun scaleDelta(
            dx: Float,
            dy: Float,
            dtMs: Long,
            settings: TouchpadSettings,
            accelerationEnabled: Boolean = true
        ): Pair<Float, Float> {
            val baseGain = 1.45f *
                settings.sensitivity.coerceIn(0.25f, 3.0f) *
                settings.pointerSpeed.coerceIn(0.5f, 2.5f)

            val accelFactor = if (accelerationEnabled) {
                val velocityPxPerMs = hypot(dx, dy) / dtMs.coerceAtLeast(1L).toFloat()
                when {
                    velocityPxPerMs < 0.22f -> 0.82f // pixel-accurate fine targeting
                    velocityPxPerMs < 0.85f -> 1.0f + (velocityPxPerMs - 0.22f) * 0.50f
                    else -> (1.32f + (velocityPxPerMs - 0.85f) * 0.38f).coerceAtMost(2.20f)
                }
            } else {
                1.0f
            }

            val total = baseGain * accelFactor
            return (dx * total) to (dy * total)
        }
    }
}
