package com.example.win10.ui.shell

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.win10.model.CursorAppearance
import com.example.win10.model.CursorShape
import com.example.win10.model.PointerState
import com.example.win10.theme.CorexPalette
import kotlin.math.roundToInt

/**
 * Pure Real Desktop Arrow Cursor Overlay for COREX Desktop.
 *
 * No floating control ball, no virtual trackpad widget, no joystick overlay.
 * Renders the crisp Windows 10 / COREX desktop arrow cursor (with Classic White,
 * Midnight Dark, and Electric Cyan appearance modes) plus a subtle hotspot click
 * ripple at live pointer coordinates.
 */
@Composable
fun Win10PointerOverlay(
    pointer: PointerState,
    cursorScale: Float,
    cursorAppearance: CursorAppearance
) {
    if (!pointer.enabled) return

    val density = LocalDensity.current
    val loadingTransition = rememberInfiniteTransition(label = "cursor_loading")
    val loadingAngle by loadingTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "cursor_spinner"
    )

    val clickPulseProgress = remember { Animatable(1f) }
    LaunchedEffect(pointer.clickPulseId) {
        if (pointer.clickPulseId > 0L) {
            clickPulseProgress.snapTo(0f)
            clickPulseProgress.animateTo(1f, animationSpec = tween(durationMillis = 220))
        }
    }

    val (primaryFill, primaryStroke) = when (cursorAppearance) {
        CursorAppearance.CLASSIC_WHITE -> Color.White to Color(0xFF0A0D14)
        CursorAppearance.MIDNIGHT_DARK -> CorexPalette.MidnightBlack to Color.White
        CursorAppearance.ELECTRIC_CYAN -> CorexPalette.ElectricCyan to CorexPalette.MidnightBlack
    }

    val cursorDp = (25f * cursorScale.coerceIn(0.8f, 2.0f)).dp
    val hotspotOffsetPx = with(density) {
        when (pointer.shape) {
            CursorShape.ARROW, CursorShape.HAND, CursorShape.LOADING -> IntOffset.Zero
            else -> {
                val half = (cursorDp.toPx() * 0.45f).roundToInt()
                IntOffset(-half, -half)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(9500f)
    ) {
        // Subtle hotspot click ripple indicator (non-intrusive visual confirmation)
        val p = clickPulseProgress.value
        if (p < 0.99f) {
            val rippleRadiusPx = with(density) { (18f * cursorScale).dp.toPx() }
            Canvas(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (pointer.xPx - rippleRadiusPx).roundToInt(),
                            (pointer.yPx - rippleRadiusPx).roundToInt()
                        )
                    }
                    .size((36f * cursorScale).dp)
            ) {
                val ringColor = if (pointer.clickPulseIsRight) CorexPalette.ElectricCyan else CorexPalette.CoreBlue
                drawCircle(
                    color = ringColor.copy(alpha = (1f - p) * 0.65f),
                    radius = (size.minDimension * 0.14f) + (size.minDimension * 0.34f * p),
                    style = Stroke(width = 2.2f)
                )
            }
        }

        // Crisp Desktop Vector Cursor
        Canvas(
            modifier = Modifier
                .offset {
                    IntOffset(
                        pointer.xPx.roundToInt() + hotspotOffsetPx.x,
                        pointer.yPx.roundToInt() + hotspotOffsetPx.y
                    )
                }
                .size(cursorDp)
                .testTag("corex_desktop_cursor")
        ) {
            val w = size.width
            val h = size.height
            when (pointer.shape) {
                CursorShape.TEXT_IBEAM -> {
                    val cx = w * 0.5f
                    drawLine(primaryStroke, Offset(cx, h * 0.1f), Offset(cx, h * 0.9f), strokeWidth = 4.5f)
                    drawLine(primaryFill, Offset(cx, h * 0.12f), Offset(cx, h * 0.88f), strokeWidth = 2.2f)
                    drawLine(primaryStroke, Offset(cx - w * 0.22f, h * 0.12f), Offset(cx + w * 0.22f, h * 0.12f), strokeWidth = 4f)
                    drawLine(primaryFill, Offset(cx - w * 0.20f, h * 0.12f), Offset(cx + w * 0.20f, h * 0.12f), strokeWidth = 2f)
                    drawLine(primaryStroke, Offset(cx - w * 0.22f, h * 0.88f), Offset(cx + w * 0.22f, h * 0.88f), strokeWidth = 4f)
                    drawLine(primaryFill, Offset(cx - w * 0.20f, h * 0.88f), Offset(cx + w * 0.20f, h * 0.88f), strokeWidth = 2f)
                }
                CursorShape.RESIZE_EW -> {
                    val cy = h * 0.5f
                    drawDoubleArrow(Offset(w * 0.08f, cy), Offset(w * 0.92f, cy), primaryFill, primaryStroke)
                }
                CursorShape.RESIZE_NS -> {
                    val cx = w * 0.5f
                    drawDoubleArrow(Offset(cx, h * 0.08f), Offset(cx, h * 0.92f), primaryFill, primaryStroke)
                }
                CursorShape.RESIZE_NWSE -> {
                    drawDoubleArrow(Offset(w * 0.14f, h * 0.14f), Offset(w * 0.86f, h * 0.86f), primaryFill, primaryStroke)
                }
                CursorShape.RESIZE_NESW -> {
                    drawDoubleArrow(Offset(w * 0.86f, h * 0.14f), Offset(w * 0.14f, h * 0.86f), primaryFill, primaryStroke)
                }
                CursorShape.MOVE -> {
                    val cx = w * 0.5f
                    val cy = h * 0.5f
                    drawDoubleArrow(Offset(w * 0.12f, cy), Offset(w * 0.88f, cy), primaryFill, primaryStroke)
                    drawDoubleArrow(Offset(cx, h * 0.12f), Offset(cx, h * 0.88f), primaryFill, primaryStroke)
                }
                CursorShape.HAND -> {
                    val hand = Path().apply {
                        moveTo(w * 0.18f, 0f)
                        lineTo(w * 0.18f, h * 0.55f)
                        lineTo(w * 0.05f, h * 0.45f)
                        lineTo(w * 0.02f, h * 0.56f)
                        lineTo(w * 0.26f, h * 0.88f)
                        lineTo(w * 0.68f, h * 0.88f)
                        lineTo(w * 0.72f, h * 0.44f)
                        lineTo(w * 0.34f, h * 0.36f)
                        lineTo(w * 0.34f, 0f)
                        close()
                    }
                    drawPath(hand, primaryFill)
                    drawPath(hand, primaryStroke, style = Stroke(width = 2.1f))
                }
                CursorShape.ARROW, CursorShape.LOADING -> {
                    val arrow = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(0f, h * 0.82f)
                        lineTo(w * 0.22f, h * 0.62f)
                        lineTo(w * 0.40f, h * 0.92f)
                        lineTo(w * 0.53f, h * 0.85f)
                        lineTo(w * 0.35f, h * 0.56f)
                        lineTo(w * 0.63f, h * 0.56f)
                        close()
                    }
                    val fillColor = when {
                        pointer.isDragging -> CorexPalette.ElectricCyan
                        pointer.isPressed -> CorexPalette.CoreBlue
                        else -> primaryFill
                    }
                    drawPath(path = arrow, color = fillColor)
                    drawPath(path = arrow, color = primaryStroke, style = Stroke(width = 2.1f))

                    if (pointer.shape == CursorShape.LOADING) {
                        val ringDiameter = w * 0.38f
                        drawArc(
                            color = CorexPalette.ElectricCyan,
                            startAngle = loadingAngle,
                            sweepAngle = 250f,
                            useCenter = false,
                            topLeft = Offset(w * 0.56f, h * 0.06f),
                            size = Size(ringDiameter, ringDiameter),
                            style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDoubleArrow(
    start: Offset,
    end: Offset,
    fill: Color,
    stroke: Color
) {
    drawLine(stroke, start, end, strokeWidth = 5.5f, cap = StrokeCap.Round)
    drawLine(fill, start, end, strokeWidth = 2.5f, cap = StrokeCap.Round)
    drawCircle(stroke, radius = 4.5f, center = start)
    drawCircle(fill, radius = 2.4f, center = start)
    drawCircle(stroke, radius = 4.5f, center = end)
    drawCircle(fill, radius = 2.4f, center = end)
}

internal fun obtainMouseEvent(
    downTime: Long,
    eventTime: Long,
    action: Int,
    x: Float,
    y: Float,
    buttonState: Int
): MotionEvent {
    val props = arrayOf(
        MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_MOUSE
        }
    )
    val coords = arrayOf(
        MotionEvent.PointerCoords().apply {
            this.x = x
            this.y = y
            pressure = if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_HOVER_MOVE) 0f else 1f
            size = 1f
        }
    )
    return MotionEvent.obtain(
        downTime,
        eventTime,
        action,
        1,
        props,
        coords,
        0,
        buttonState,
        1f,
        1f,
        0,
        0,
        InputDevice.SOURCE_MOUSE,
        0
    )
}

internal fun dispatchMouseMotionEvent(
    targetView: View,
    downTime: Long,
    action: Int,
    x: Float,
    y: Float,
    buttonState: Int
) {
    targetView.post {
        val ev = obtainMouseEvent(downTime, SystemClock.uptimeMillis(), action, x, y, buttonState)
        try {
            targetView.dispatchTouchEvent(ev)
        } finally {
            ev.recycle()
        }
    }
}

internal fun dispatchMouseHoverMove(targetView: View, x: Float, y: Float) {
    targetView.post {
        val now = SystemClock.uptimeMillis()
        val ev = obtainMouseEvent(now, now, MotionEvent.ACTION_HOVER_MOVE, x, y, 0)
        try {
            targetView.dispatchGenericMotionEvent(ev)
        } finally {
            ev.recycle()
        }
    }
}

internal fun dispatchMouseClick(targetView: View, x: Float, y: Float, onDone: () -> Unit = {}) {
    targetView.post {
        val downTime = SystemClock.uptimeMillis()
        val downEv = obtainMouseEvent(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, MotionEvent.BUTTON_PRIMARY)
        try {
            targetView.dispatchTouchEvent(downEv)
        } finally {
            downEv.recycle()
        }
        targetView.postDelayed({
            val upEv = obtainMouseEvent(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x, y, 0)
            try {
                targetView.dispatchTouchEvent(upEv)
            } finally {
                upEv.recycle()
                onDone()
            }
        }, 26L)
    }
}

internal fun dispatchMouseSecondaryClick(targetView: View, x: Float, y: Float) {
    targetView.post {
        val downTime = SystemClock.uptimeMillis()
        val downEv = obtainMouseEvent(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, MotionEvent.BUTTON_SECONDARY)
        try {
            targetView.dispatchTouchEvent(downEv)
        } finally {
            downEv.recycle()
        }
        targetView.postDelayed({
            val upEv = obtainMouseEvent(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x, y, 0)
            try {
                targetView.dispatchTouchEvent(upEv)
            } finally {
                upEv.recycle()
            }
        }, 24L)
    }
}

internal fun dispatchMouseScroll(
    targetView: View,
    x: Float,
    y: Float,
    vScrollDelta: Float,
    hScrollDelta: Float = 0f
) {
    targetView.post {
        val now = SystemClock.uptimeMillis()
        val props = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = 0
                toolType = MotionEvent.TOOL_TYPE_MOUSE
            }
        )
        val coords = arrayOf(
            MotionEvent.PointerCoords().apply {
                this.x = x
                this.y = y
                setAxisValue(MotionEvent.AXIS_VSCROLL, vScrollDelta)
                setAxisValue(MotionEvent.AXIS_HSCROLL, hScrollDelta)
            }
        )
        val ev = MotionEvent.obtain(
            now,
            now,
            MotionEvent.ACTION_SCROLL,
            1,
            props,
            coords,
            0,
            0,
            1f,
            1f,
            0,
            0,
            InputDevice.SOURCE_MOUSE,
            0
        )
        try {
            targetView.dispatchGenericMotionEvent(ev)
        } finally {
            ev.recycle()
        }
    }
}
