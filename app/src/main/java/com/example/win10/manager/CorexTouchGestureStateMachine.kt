package com.example.win10.manager

import com.example.win10.model.PointerSettings
import kotlin.math.hypot

/**
 * Actions emitted by [CorexTouchGestureStateMachine] for direct-touch control
 * of the COREX Desktop arrow cursor.
 */
sealed interface PointerGestureAction {
    data class MoveCursor(val dxPx: Float, val dyPx: Float) : PointerGestureAction
    data object LeftClick : PointerGestureAction
    data object DoubleClick : PointerGestureAction
    data object RightClick : PointerGestureAction
    /**
     * Scroll action following Android MotionEvent.AXIS_VSCROLL / AXIS_HSCROLL semantics:
     * - Positive [vScrollSteps] scrolls UP (produced by upward finger movement, dy < 0).
     * - Negative [vScrollSteps] scrolls DOWN (produced by downward finger movement, dy > 0).
     */
    data class Scroll(val vScrollSteps: Float, val hScrollSteps: Float) : PointerGestureAction
    data object DragStart : PointerGestureAction
    data class DragMove(val dxPx: Float, val dyPx: Float) : PointerGestureAction
    data object DragEnd : PointerGestureAction
}

/**
 * Deterministic multi-touch gesture recognizer that turns full-screen touch input into
 * direct desktop arrow cursor movement, clicks, double-clicks, right-clicks, scrolling,
 * and press-and-hold drag-and-drop — with zero floating trackpad or control-ball UI.
 *
 * Supported gesture vocabulary:
 * 1. 1-finger move                  -> Move desktop arrow cursor smoothly (no accidental click)
 * 2. Single tap                     -> Left click at current cursor position
 * 3. Two quick taps                 -> Double click at current cursor position
 * 4. Finger 1 held + Finger 2 tap   -> Right click (context menu) at current cursor position
 * 5. Finger 1 held + Finger 2 drag  -> Vertical & horizontal scrolling at current cursor position
 * 6. Press-and-hold + move + lift   -> Drag and drop (windows, icons, resizing, text selection)
 */
class CorexTouchGestureStateMachine(
    private val baseTapSlopPx: Float = 11f,
    private val baseScrollSlopPx: Float = 9f,
    private val dragHoldThresholdMs: Long = 380L,
    private val secondFingerTapMaxMs: Long = 320L
) {
    private enum class Phase {
        IDLE,
        PRIMARY_DOWN,
        MOVING_CURSOR,
        DRAGGING,
        TWO_FINGER_DOWN,
        TWO_FINGER_SCROLL,
        CONSUMED_WAIT_ALL_UP
    }

    private var phase: Phase = Phase.IDLE

    private var primaryId: Long = -1L
    private var primaryDownX: Float = 0f
    private var primaryDownY: Float = 0f
    private var primaryLastX: Float = 0f
    private var primaryLastY: Float = 0f
    private var primaryDownTimeMs: Long = 0L
    private var primaryLastTimeMs: Long = 0L

    private var secondaryId: Long = -1L
    private var secondaryDownX: Float = 0f
    private var secondaryDownY: Float = 0f
    private var secondaryLastX: Float = 0f
    private var secondaryLastY: Float = 0f
    private var secondaryDownTimeMs: Long = 0L

    private var lastTapCompletedMs: Long = 0L
    private var cursorMovedSinceLastTapPx: Float = 0f

    val isDragging: Boolean get() = phase == Phase.DRAGGING
    val isPrimaryWaitingForHold: Boolean get() = phase == Phase.PRIMARY_DOWN

    fun reset() {
        phase = Phase.IDLE
        primaryId = -1L
        secondaryId = -1L
    }

    fun onPointerDown(
        pointerId: Long,
        x: Float,
        y: Float,
        timeMs: Long
    ): List<PointerGestureAction> {
        return when (phase) {
            Phase.IDLE -> {
                primaryId = pointerId
                primaryDownX = x
                primaryDownY = y
                primaryLastX = x
                primaryLastY = y
                primaryDownTimeMs = timeMs
                primaryLastTimeMs = timeMs
                phase = Phase.PRIMARY_DOWN
                emptyList()
            }

            Phase.PRIMARY_DOWN, Phase.MOVING_CURSOR -> {
                if (secondaryId == -1L && pointerId != primaryId) {
                    secondaryId = pointerId
                    secondaryDownX = x
                    secondaryDownY = y
                    secondaryLastX = x
                    secondaryLastY = y
                    secondaryDownTimeMs = timeMs
                    phase = Phase.TWO_FINGER_DOWN
                }
                emptyList()
            }

            Phase.DRAGGING -> {
                // Ignore extra fingers while actively dragging
                emptyList()
            }

            else -> emptyList()
        }
    }

    fun effectiveDragHoldThresholdMs(settings: PointerSettings): Long {
        val dragSens = settings.dragSensitivity.coerceIn(0.5f, 2.0f)
        // Higher drag sensitivity -> shorter hold needed to grab windows/icons
        return (dragHoldThresholdMs / dragSens).toLong().coerceIn(190L, 650L)
    }

    /**
     * Call from a scheduled hold timer after [effectiveDragHoldThresholdMs] while Finger 1 remains stationary.
     */
    fun onHoldTimeout(timeMs: Long, settings: PointerSettings = PointerSettings()): List<PointerGestureAction> {
        val threshold = effectiveDragHoldThresholdMs(settings)
        if (phase == Phase.PRIMARY_DOWN && (timeMs - primaryDownTimeMs) >= threshold) {
            phase = Phase.DRAGGING
            return listOf(PointerGestureAction.DragStart)
        }
        return emptyList()
    }

    fun onPointerMove(
        pointerId: Long,
        x: Float,
        y: Float,
        timeMs: Long,
        settings: PointerSettings
    ): List<PointerGestureAction> {
        val actions = mutableListOf<PointerGestureAction>()
        val gestureScale = settings.gestureSensitivity.coerceIn(0.5f, 2.0f)
        val dragScale = settings.dragSensitivity.coerceIn(0.5f, 2.0f)
        val tapSlop = (baseTapSlopPx / (gestureScale * dragScale).coerceIn(0.5f, 2.5f)).coerceIn(4f, 22f)
        val scrollSlop = (baseScrollSlopPx / gestureScale).coerceIn(4f, 18f)
        val holdThreshold = effectiveDragHoldThresholdMs(settings)

        when (phase) {
            Phase.PRIMARY_DOWN -> {
                if (pointerId != primaryId) return emptyList()
                val distFromDown = hypot(x - primaryDownX, y - primaryDownY)
                if (distFromDown >= tapSlop) {
                    // If the user already held finger down longer than threshold before dragging, enter drag mode
                    if ((timeMs - primaryDownTimeMs) >= holdThreshold) {
                        phase = Phase.DRAGGING
                        actions += PointerGestureAction.DragStart
                        val (sdx, sdy) = scaleDelta(
                            dx = x - primaryLastX,
                            dy = y - primaryLastY,
                            dtMs = (timeMs - primaryLastTimeMs).coerceAtLeast(1L),
                            settings = settings
                        )
                        if (sdx != 0f || sdy != 0f) {
                            actions += PointerGestureAction.DragMove(sdx, sdy)
                        }
                    } else {
                        phase = Phase.MOVING_CURSOR
                        val (sdx, sdy) = scaleDelta(
                            dx = x - primaryLastX,
                            dy = y - primaryLastY,
                            dtMs = (timeMs - primaryLastTimeMs).coerceAtLeast(1L),
                            settings = settings
                        )
                        cursorMovedSinceLastTapPx += hypot(sdx, sdy)
                        if (sdx != 0f || sdy != 0f) {
                            actions += PointerGestureAction.MoveCursor(sdx, sdy)
                        }
                    }
                    primaryLastX = x
                    primaryLastY = y
                    primaryLastTimeMs = timeMs
                }
            }

            Phase.MOVING_CURSOR -> {
                if (pointerId != primaryId) return emptyList()
                val dx = x - primaryLastX
                val dy = y - primaryLastY
                val dt = (timeMs - primaryLastTimeMs).coerceAtLeast(1L)
                primaryLastX = x
                primaryLastY = y
                primaryLastTimeMs = timeMs
                val (sdx, sdy) = scaleDelta(dx, dy, dt, settings)
                cursorMovedSinceLastTapPx += hypot(sdx, sdy)
                if (sdx != 0f || sdy != 0f) {
                    actions += PointerGestureAction.MoveCursor(sdx, sdy)
                }
            }

            Phase.DRAGGING -> {
                if (pointerId != primaryId) return emptyList()
                val dx = x - primaryLastX
                val dy = y - primaryLastY
                val dt = (timeMs - primaryLastTimeMs).coerceAtLeast(1L)
                primaryLastX = x
                primaryLastY = y
                primaryLastTimeMs = timeMs
                val (sdx, sdy) = scaleDelta(dx, dy, dt, settings)
                if (sdx != 0f || sdy != 0f) {
                    actions += PointerGestureAction.DragMove(sdx, sdy)
                }
            }

            Phase.TWO_FINGER_DOWN -> {
                if (pointerId == secondaryId) {
                    val dist = hypot(x - secondaryDownX, y - secondaryDownY)
                    if (dist >= scrollSlop) {
                        phase = Phase.TWO_FINGER_SCROLL
                        val stepDx = x - secondaryLastX
                        val stepDy = y - secondaryLastY
                        secondaryLastX = x
                        secondaryLastY = y
                        if (settings.scrollGestureEnabled) {
                            val scrollAction = buildScrollAction(stepDx, stepDy, settings)
                            if (scrollAction != null) actions += scrollAction
                        }
                    }
                } else if (pointerId == primaryId) {
                    primaryLastX = x
                    primaryLastY = y
                    primaryLastTimeMs = timeMs
                }
            }

            Phase.TWO_FINGER_SCROLL -> {
                if (pointerId == secondaryId) {
                    val stepDx = x - secondaryLastX
                    val stepDy = y - secondaryLastY
                    secondaryLastX = x
                    secondaryLastY = y
                    if (settings.scrollGestureEnabled) {
                        val scrollAction = buildScrollAction(stepDx, stepDy, settings)
                        if (scrollAction != null) actions += scrollAction
                    }
                } else if (pointerId == primaryId) {
                    primaryLastX = x
                    primaryLastY = y
                    primaryLastTimeMs = timeMs
                }
            }

            else -> Unit
        }
        return actions
    }

    fun onPointerUp(
        pointerId: Long,
        timeMs: Long,
        settings: PointerSettings,
        remainingPressedCount: Int
    ): List<PointerGestureAction> {
        val actions = mutableListOf<PointerGestureAction>()
        val swapped = settings.leftClickBehavior == com.example.win10.model.LeftClickBehavior.SWAPPED
        val holdThreshold = effectiveDragHoldThresholdMs(settings)

        when (phase) {
            Phase.PRIMARY_DOWN -> {
                if (pointerId == primaryId) {
                    val elapsed = timeMs - primaryDownTimeMs
                    if (elapsed < holdThreshold) {
                        if (swapped) {
                            actions += PointerGestureAction.RightClick
                            lastTapCompletedMs = 0L
                        } else {
                            val isDouble = lastTapCompletedMs > 0L &&
                                (timeMs - lastTapCompletedMs) <= settings.doubleClickSpeedMs &&
                                cursorMovedSinceLastTapPx < 24f
                            if (isDouble) {
                                actions += PointerGestureAction.DoubleClick
                                lastTapCompletedMs = 0L
                            } else {
                                actions += PointerGestureAction.LeftClick
                                lastTapCompletedMs = timeMs
                            }
                        }
                        cursorMovedSinceLastTapPx = 0f
                    }
                    reset()
                }
            }

            Phase.MOVING_CURSOR -> {
                if (pointerId == primaryId || remainingPressedCount == 0) {
                    // Explicitly do NOT emit a click after moving the cursor
                    reset()
                }
            }

            Phase.DRAGGING -> {
                if (pointerId == primaryId || remainingPressedCount == 0) {
                    actions += PointerGestureAction.DragEnd
                    reset()
                }
            }

            Phase.TWO_FINGER_DOWN -> {
                if (pointerId == secondaryId) {
                    val dt = timeMs - secondaryDownTimeMs
                    val moved = hypot(secondaryLastX - secondaryDownX, secondaryLastY - secondaryDownY)
                    val tapSlop = (baseScrollSlopPx / settings.gestureSensitivity.coerceIn(0.5f, 2.0f)).coerceIn(5f, 20f)
                    if (settings.rightClickGestureEnabled && dt <= secondFingerTapMaxMs && moved < tapSlop) {
                        actions += if (swapped) PointerGestureAction.LeftClick else PointerGestureAction.RightClick
                    }
                    secondaryId = -1L
                    phase = if (remainingPressedCount > 0) Phase.CONSUMED_WAIT_ALL_UP else Phase.IDLE
                } else if (pointerId == primaryId) {
                    primaryId = -1L
                    phase = if (remainingPressedCount > 0) Phase.CONSUMED_WAIT_ALL_UP else Phase.IDLE
                }
            }

            Phase.TWO_FINGER_SCROLL -> {
                if (pointerId == secondaryId) {
                    secondaryId = -1L
                    phase = if (remainingPressedCount > 0) Phase.CONSUMED_WAIT_ALL_UP else Phase.IDLE
                } else if (pointerId == primaryId) {
                    primaryId = -1L
                    phase = if (remainingPressedCount > 0) Phase.CONSUMED_WAIT_ALL_UP else Phase.IDLE
                }
            }

            Phase.CONSUMED_WAIT_ALL_UP -> {
                if (remainingPressedCount == 0) {
                    reset()
                }
            }

            Phase.IDLE -> Unit
        }

        if (remainingPressedCount == 0 && phase != Phase.IDLE) {
            if (phase == Phase.DRAGGING) {
                actions += PointerGestureAction.DragEnd
            }
            reset()
        }

        return actions
    }

    private fun buildScrollAction(
        dxPx: Float,
        dyPx: Float,
        settings: PointerSettings
    ): PointerGestureAction.Scroll? {
        val speed = settings.scrollSpeed.coerceIn(0.5f, 3.0f)
        val dirMultiplier = if (settings.naturalScrollDirection) -1f else 1f
        // Standard: Upward finger drag (dy < 0) -> positive AXIS_VSCROLL (scroll up)
        // Natural: inverted direction
        val vSteps = ((-dyPx / 18f) * speed) * dirMultiplier
        val hSteps = if (settings.horizontalScrollEnabled) ((dxPx / 18f) * speed) * dirMultiplier else 0f
        if (kotlin.math.abs(vSteps) < 0.02f && kotlin.math.abs(hSteps) < 0.02f) return null
        return PointerGestureAction.Scroll(
            vScrollSteps = vSteps.coerceIn(-4.5f, 4.5f),
            hScrollSteps = hSteps.coerceIn(-4.5f, 4.5f)
        )
    }

    companion object {
        fun scaleDelta(
            dx: Float,
            dy: Float,
            dtMs: Long,
            settings: PointerSettings
        ): Pair<Float, Float> {
            val baseGain = 1.35f *
                settings.cursorSensitivity.coerceIn(0.25f, 3.0f) *
                settings.pointerSpeed.coerceIn(0.5f, 2.5f)

            val accelFactor = if (settings.pointerAcceleration) {
                val velocityPxPerMs = hypot(dx, dy) / dtMs.coerceAtLeast(1L).toFloat()
                when {
                    velocityPxPerMs < 0.25f -> 0.85f // precision fine control
                    velocityPxPerMs < 0.85f -> 1.0f + (velocityPxPerMs - 0.25f) * 0.45f
                    else -> (1.27f + (velocityPxPerMs - 0.85f) * 0.35f).coerceAtMost(2.05f)
                }
            } else {
                1.0f
            }

            val total = baseGain * accelFactor
            return (dx * total) to (dy * total)
        }
    }
}
