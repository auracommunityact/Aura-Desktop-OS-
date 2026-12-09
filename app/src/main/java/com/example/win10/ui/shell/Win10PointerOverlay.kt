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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.win10.model.CursorShape
import com.example.win10.model.PointerSettings
import com.example.win10.model.PointerShapeOption
import com.example.win10.model.PointerState
import com.example.win10.theme.CorexPalette
import kotlin.math.roundToInt

/**
 * Deterministic pointer sizing and hotspot mathematics for COREX Desktop.
 *
 * Sizing calibration:
 * - 1%   -> ~1.5 physical screen pixels (genuinely point-sized)
 * - 10%  -> very small pointer (~5 dp)
 * - 25%  -> small pointer (~11 dp)
 * - 50%  -> medium desktop pointer (~20 dp)
 * - 75%  -> large pointer (~29 dp)
 * - 100% -> very large pointer (~38 dp * displayScale, matching one capital letter in desktop UI)
 *
 * Hotspot coordinates remain 100% invariant at every size from 1% to 100%.
 */
object CorexPointerSizing {
    const val CAPITAL_LETTER_REF_DP = 38f

    fun computeCursorSizePx(
        sizePercent: Int,
        density: Float,
        displayScale: Float = 1.0f,
        shape: PointerShapeOption = PointerShapeOption.WINDOWS_ARROW
    ): Float {
        val pct = sizePercent.coerceIn(1, 100)
        val safeDensity = density.coerceAtLeast(0.75f)
        val safeDisplay = displayScale.coerceIn(0.75f, 1.5f)
        val capHeightPx = CAPITAL_LETTER_REF_DP * safeDensity * safeDisplay

        if (pct == 1) {
            // 1% = genuinely point-sized (~1.5 physical screen pixels)
            return 1.5f
        }

        // Smooth piecewise linear curve anchored to exact requested milestones
        val normalized = when {
            pct <= 10 -> 0.0f + ((pct - 1) / 9f) * 0.13f
            pct <= 25 -> 0.13f + ((pct - 10) / 15f) * 0.15f
            pct <= 50 -> 0.28f + ((pct - 25) / 25f) * 0.24f
            pct <= 75 -> 0.52f + ((pct - 50) / 25f) * 0.24f
            else -> 0.76f + ((pct - 75) / 25f) * 0.24f
        }
        val basePx = 1.5f + (capHeightPx - 1.5f) * normalized
        val shapeFactor = if (shape == PointerShapeOption.LARGE_ARROW) 1.22f else 1.0f
        return (basePx * shapeFactor).coerceAtLeast(1.5f)
    }

    /**
     * Returns the (offsetX, offsetY) in pixels from the logical click hotspot to the top-left of the cursor draw box.
     * Adding this offset to (pointer.xPx, pointer.yPx) guarantees the hotspot pixel sits EXACTLY on (xPx, yPx)
     * at every pointer size from 1% to 100%.
     */
    fun computeHotspotOffsetPx(
        shape: PointerShapeOption,
        cursorSizePx: Float
    ): Pair<Float, Float> {
        if (cursorSizePx <= 3.0f) {
            return (-cursorSizePx * 0.5f) to (-cursorSizePx * 0.5f)
        }
        return when (shape) {
            PointerShapeOption.CLASSIC_ARROW,
            PointerShapeOption.WINDOWS_ARROW,
            PointerShapeOption.LARGE_ARROW,
            PointerShapeOption.BLACK_ARROW,
            PointerShapeOption.WHITE_ARROW,
            PointerShapeOption.INVERTED_POINTER,
            PointerShapeOption.BUSY -> 0f to 0f

            PointerShapeOption.HAND -> (-cursorSizePx * 0.24f) to 0f

            PointerShapeOption.PRECISION_CROSSHAIR,
            PointerShapeOption.TEXT_IBEAM,
            PointerShapeOption.MOVE,
            PointerShapeOption.RESIZE_EW,
            PointerShapeOption.RESIZE_NS,
            PointerShapeOption.RESIZE_DIAGONAL -> (-cursorSizePx * 0.5f) to (-cursorSizePx * 0.5f)
        }
    }

    fun resolveEffectiveShape(
        dynamicShape: CursorShape,
        preferredShape: PointerShapeOption
    ): Pair<PointerShapeOption, Boolean> {
        return when (dynamicShape) {
            CursorShape.ARROW -> preferredShape to false
            CursorShape.HAND -> PointerShapeOption.HAND to false
            CursorShape.TEXT_IBEAM -> PointerShapeOption.TEXT_IBEAM to false
            CursorShape.MOVE -> PointerShapeOption.MOVE to false
            CursorShape.RESIZE_EW -> PointerShapeOption.RESIZE_EW to false
            CursorShape.RESIZE_NS -> PointerShapeOption.RESIZE_NS to false
            CursorShape.RESIZE_NWSE -> PointerShapeOption.RESIZE_DIAGONAL to false
            CursorShape.RESIZE_NESW -> PointerShapeOption.RESIZE_DIAGONAL to true
            CursorShape.CROSSHAIR -> PointerShapeOption.PRECISION_CROSSHAIR to false
            CursorShape.LOADING -> PointerShapeOption.BUSY to false
        }
    }
}

/**
 * Pure Real Desktop Arrow Cursor Overlay for COREX Desktop.
 *
 * No floating control ball, no virtual trackpad widget, no joystick overlay.
 * Renders the user-configured desktop cursor (1%–100% size, all 14 shapes, custom colors,
 * outline, shadow, and automatic context-aware cursor states) with pixel-accurate click hotspot.
 */
@Composable
fun Win10PointerOverlay(
    pointer: PointerState,
    pointerSettings: PointerSettings,
    displayScale: Float = 1.0f
) {
    if (!pointer.enabled) return

    val density = LocalDensity.current
    val (effectiveShape, diagonalNesw) = CorexPointerSizing.resolveEffectiveShape(
        dynamicShape = pointer.shape,
        preferredShape = pointerSettings.pointerShape
    )

    val cursorSizePx = CorexPointerSizing.computeCursorSizePx(
        sizePercent = pointerSettings.pointerSizePercent,
        density = density.density,
        displayScale = displayScale,
        shape = effectiveShape
    )
    // Add modest padding for shadow/outline so strokes never clip, while keeping exact hotspot alignment
    val shadowPadPx = if (cursorSizePx <= 3f) 2f else (cursorSizePx * 0.18f).coerceIn(2f, 8f)
    val canvasBoxPx = cursorSizePx + shadowPadPx * 2f
    val (hotOffX, hotOffY) = CorexPointerSizing.computeHotspotOffsetPx(effectiveShape, cursorSizePx)

    val clickPulseProgress = remember { Animatable(1f) }
    LaunchedEffect(pointer.clickPulseId) {
        if (pointer.clickPulseId > 0L) {
            clickPulseProgress.snapTo(0f)
            clickPulseProgress.animateTo(1f, animationSpec = tween(durationMillis = 220))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(9500f)
    ) {
        // Subtle hotspot click ripple indicator
        val p = clickPulseProgress.value
        if (p < 0.99f) {
            val rippleDp = (22f + pointerSettings.pointerSizePercent * 0.22f).dp
            val rippleRadiusPx = with(density) { (rippleDp / 2f).toPx() }
            Canvas(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (pointer.xPx - rippleRadiusPx).roundToInt(),
                            (pointer.yPx - rippleRadiusPx).roundToInt()
                        )
                    }
                    .size(rippleDp)
            ) {
                val ringColor = if (pointer.clickPulseIsRight) CorexPalette.ElectricCyan else CorexPalette.CoreBlue
                drawCircle(
                    color = ringColor.copy(alpha = (1f - p) * 0.65f),
                    radius = (size.minDimension * 0.14f) + (size.minDimension * 0.34f * p),
                    style = Stroke(width = 2.0f)
                )
            }
        }

        // Real Desktop Vector Cursor (shared renderer with Settings live preview)
        CorexCursorGraphic(
            shape = effectiveShape,
            settings = pointerSettings,
            cursorSizePx = cursorSizePx,
            shadowPadPx = shadowPadPx,
            diagonalNesw = diagonalNesw,
            isPressed = pointer.isPressed,
            isDragging = pointer.isDragging,
            modifier = Modifier
                .offset {
                    IntOffset(
                        (pointer.xPx + hotOffX - shadowPadPx).roundToInt(),
                        (pointer.yPx + hotOffY - shadowPadPx).roundToInt()
                    )
                }
                .size(with(density) { canvasBoxPx.toDp() })
                .testTag("corex_desktop_cursor")
        )
    }
}

/**
 * Shared vector renderer for all 14 COREX cursor shapes.
 * Used identically by both the real desktop cursor overlay and the Mouse Settings live preview.
 */
@Composable
fun CorexCursorGraphic(
    shape: PointerShapeOption,
    settings: PointerSettings,
    cursorSizePx: Float,
    shadowPadPx: Float = 4f,
    diagonalNesw: Boolean = false,
    isPressed: Boolean = false,
    isDragging: Boolean = false,
    modifier: Modifier = Modifier
) {
    val loadingTransition = rememberInfiniteTransition(label = "corex_cursor_busy")
    val loadingAngle by loadingTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(880, easing = LinearEasing), RepeatMode.Restart),
        label = "corex_cursor_spinner"
    )

    val chosenColor = settings.pointerColorPreset.toColor(settings.customPointerColorArgb)
    val baseFill = when {
        isDragging -> CorexPalette.ElectricCyan
        isPressed -> CorexPalette.CoreBlue
        shape == PointerShapeOption.BLACK_ARROW -> Color(0xFF0A0D14)
        shape == PointerShapeOption.WHITE_ARROW -> Color.White
        shape == PointerShapeOption.INVERTED_POINTER -> Color.Black
        else -> chosenColor
    }
    val autoStroke = when (shape) {
        PointerShapeOption.INVERTED_POINTER -> Color.White
        PointerShapeOption.BLACK_ARROW -> Color.White
        PointerShapeOption.WHITE_ARROW -> Color(0xFF0A0D14)
        else -> if (baseFill.luminance() > 0.42f) Color(0xFF0A0D14) else Color.White
    }

    Canvas(modifier = modifier) {
        val s = cursorSizePx.coerceAtLeast(1.2f)

        // 1% genuinely point-sized cursor: draw exact ~1.5px crisp dot right on hotspot
        if (s <= 3.0f) {
            val cx = shadowPadPx + s * 0.5f
            val cy = shadowPadPx + s * 0.5f
            if (settings.pointerShadowEnabled) {
                drawCircle(
                    color = Color.Black.copy(alpha = 0.40f),
                    radius = (s * 0.55f).coerceAtLeast(0.8f),
                    center = Offset(cx + 1f, cy + 1f)
                )
            }
            if (settings.pointerOutlineEnabled) {
                drawCircle(
                    color = autoStroke,
                    radius = (s * 0.65f).coerceAtLeast(0.95f),
                    center = Offset(cx, cy)
                )
            }
            drawCircle(
                color = baseFill,
                radius = (s * 0.48f).coerceAtLeast(0.75f),
                center = Offset(cx, cy)
            )
            return@Canvas
        }

        val strokeWidth = (s * 0.085f).coerceIn(1.1f, 3.2f)
        val shadowOffset = (s * 0.08f).coerceIn(1.2f, 3.8f)

        fun renderShape(fill: Color, stroke: Color, drawStroke: Boolean, drawInnerInversion: Boolean) {
            when (shape) {
                PointerShapeOption.CLASSIC_ARROW,
                PointerShapeOption.BLACK_ARROW,
                PointerShapeOption.WHITE_ARROW -> {
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(0f, s * 0.84f)
                        lineTo(s * 0.22f, s * 0.64f)
                        lineTo(s * 0.39f, s * 0.96f)
                        lineTo(s * 0.51f, s * 0.90f)
                        lineTo(s * 0.34f, s * 0.58f)
                        lineTo(s * 0.62f, s * 0.58f)
                        close()
                    }
                    drawPath(path, color = fill)
                    if (drawStroke) {
                        drawPath(path, color = stroke, style = Stroke(width = strokeWidth, join = StrokeJoin.Miter))
                    }
                }

                PointerShapeOption.WINDOWS_ARROW,
                PointerShapeOption.LARGE_ARROW,
                PointerShapeOption.INVERTED_POINTER,
                PointerShapeOption.BUSY -> {
                    // Sleek Windows 10-inspired slightly narrower angled arrow
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(0f, s * 0.88f)
                        lineTo(s * 0.21f, s * 0.68f)
                        lineTo(s * 0.36f, s * 0.98f)
                        lineTo(s * 0.47f, s * 0.93f)
                        lineTo(s * 0.32f, s * 0.63f)
                        lineTo(s * 0.59f, s * 0.63f)
                        close()
                    }
                    drawPath(path, color = fill)
                    if (drawInnerInversion && shape == PointerShapeOption.INVERTED_POINTER) {
                        // High-contrast inverted inner wedge so cursor stays visible on both black & white
                        val inner = Path().apply {
                            moveTo(s * 0.08f, s * 0.16f)
                            lineTo(s * 0.08f, s * 0.66f)
                            lineTo(s * 0.22f, s * 0.54f)
                            lineTo(s * 0.44f, s * 0.54f)
                            close()
                        }
                        drawPath(inner, color = Color.White)
                        drawPath(path, color = Color.White, style = Stroke(width = strokeWidth * 1.15f))
                        drawPath(path, color = Color.Black, style = Stroke(width = strokeWidth * 0.55f))
                    } else if (drawStroke) {
                        drawPath(path, color = stroke, style = Stroke(width = strokeWidth, join = StrokeJoin.Miter))
                    }

                    if (drawInnerInversion && shape == PointerShapeOption.BUSY) {
                        val ringD = s * 0.42f
                        drawArc(
                            color = CorexPalette.ElectricCyan,
                            startAngle = loadingAngle,
                            sweepAngle = 250f,
                            useCenter = false,
                            topLeft = Offset(s * 0.54f, s * 0.04f),
                            size = Size(ringD, ringD),
                            style = Stroke(width = (s * 0.11f).coerceIn(1.5f, 4.2f), cap = StrokeCap.Round)
                        )
                    }
                }

                PointerShapeOption.PRECISION_CROSSHAIR -> {
                    val c = s * 0.5f
                    val gap = s * 0.14f
                    val outerStroke = (s * 0.13f).coerceIn(1.8f, 4.5f)
                    val innerStroke = (s * 0.065f).coerceIn(1.0f, 2.4f)
                    if (drawStroke) {
                        drawLine(stroke, Offset(c, s * 0.04f), Offset(c, c - gap), strokeWidth = outerStroke, cap = StrokeCap.Round)
                        drawLine(stroke, Offset(c, c + gap), Offset(c, s * 0.96f), strokeWidth = outerStroke, cap = StrokeCap.Round)
                        drawLine(stroke, Offset(s * 0.04f, c), Offset(c - gap, c), strokeWidth = outerStroke, cap = StrokeCap.Round)
                        drawLine(stroke, Offset(c + gap, c), Offset(s * 0.96f, c), strokeWidth = outerStroke, cap = StrokeCap.Round)
                    }
                    drawLine(fill, Offset(c, s * 0.06f), Offset(c, c - gap), strokeWidth = innerStroke, cap = StrokeCap.Round)
                    drawLine(fill, Offset(c, c + gap), Offset(c, s * 0.94f), strokeWidth = innerStroke, cap = StrokeCap.Round)
                    drawLine(fill, Offset(s * 0.06f, c), Offset(c - gap, c), strokeWidth = innerStroke, cap = StrokeCap.Round)
                    drawLine(fill, Offset(c + gap, c), Offset(s * 0.94f, c), strokeWidth = innerStroke, cap = StrokeCap.Round)
                    drawCircle(color = fill, radius = (s * 0.055f).coerceAtLeast(1.1f), center = Offset(c, c))
                }

                PointerShapeOption.TEXT_IBEAM -> {
                    val cx = s * 0.5f
                    val outerW = (s * 0.15f).coerceIn(2.0f, 4.8f)
                    val innerW = (s * 0.075f).coerceIn(1.1f, 2.5f)
                    if (drawStroke) {
                        drawLine(stroke, Offset(cx, s * 0.08f), Offset(cx, s * 0.92f), strokeWidth = outerW)
                        drawLine(stroke, Offset(cx - s * 0.24f, s * 0.10f), Offset(cx + s * 0.24f, s * 0.10f), strokeWidth = outerW)
                        drawLine(stroke, Offset(cx - s * 0.24f, s * 0.90f), Offset(cx + s * 0.24f, s * 0.90f), strokeWidth = outerW)
                    }
                    drawLine(fill, Offset(cx, s * 0.10f), Offset(cx, s * 0.90f), strokeWidth = innerW)
                    drawLine(fill, Offset(cx - s * 0.22f, s * 0.10f), Offset(cx + s * 0.22f, s * 0.10f), strokeWidth = innerW)
                    drawLine(fill, Offset(cx - s * 0.22f, s * 0.90f), Offset(cx + s * 0.22f, s * 0.90f), strokeWidth = innerW)
                }

                PointerShapeOption.HAND -> {
                    val hand = Path().apply {
                        moveTo(s * 0.22f, 0f)
                        lineTo(s * 0.22f, s * 0.54f)
                        lineTo(s * 0.08f, s * 0.44f)
                        lineTo(s * 0.03f, s * 0.54f)
                        lineTo(s * 0.26f, s * 0.90f)
                        lineTo(s * 0.72f, s * 0.90f)
                        lineTo(s * 0.78f, s * 0.46f)
                        lineTo(s * 0.36f, s * 0.36f)
                        lineTo(s * 0.36f, 0f)
                        close()
                    }
                    drawPath(hand, color = fill)
                    if (drawStroke) {
                        drawPath(hand, color = stroke, style = Stroke(width = strokeWidth, join = StrokeJoin.Round))
                    }
                }

                PointerShapeOption.MOVE -> {
                    val c = s * 0.5f
                    drawDoubleHeadArrow(Offset(s * 0.06f, c), Offset(s * 0.94f, c), s, fill, stroke, drawStroke)
                    drawDoubleHeadArrow(Offset(c, s * 0.06f), Offset(c, s * 0.94f), s, fill, stroke, drawStroke)
                }

                PointerShapeOption.RESIZE_EW -> {
                    val c = s * 0.5f
                    drawDoubleHeadArrow(Offset(s * 0.06f, c), Offset(s * 0.94f, c), s, fill, stroke, drawStroke)
                }

                PointerShapeOption.RESIZE_NS -> {
                    val c = s * 0.5f
                    drawDoubleHeadArrow(Offset(c, s * 0.06f), Offset(c, s * 0.94f), s, fill, stroke, drawStroke)
                }

                PointerShapeOption.RESIZE_DIAGONAL -> {
                    if (diagonalNesw) {
                        drawDoubleHeadArrow(Offset(s * 0.88f, s * 0.12f), Offset(s * 0.12f, s * 0.88f), s, fill, stroke, drawStroke)
                    } else {
                        drawDoubleHeadArrow(Offset(s * 0.12f, s * 0.12f), Offset(s * 0.88f, s * 0.88f), s, fill, stroke, drawStroke)
                    }
                }
            }
        }

        // Drop Shadow pass (offset slightly right-down)
        if (settings.pointerShadowEnabled) {
            translate(left = shadowPadPx + shadowOffset, top = shadowPadPx + shadowOffset) {
                renderShape(
                    fill = Color.Black.copy(alpha = 0.34f),
                    stroke = Color.Black.copy(alpha = 0.22f),
                    drawStroke = settings.pointerOutlineEnabled,
                    drawInnerInversion = false
                )
            }
        }

        // Foreground Crisp Cursor pass
        translate(left = shadowPadPx, top = shadowPadPx) {
            renderShape(
                fill = baseFill,
                stroke = autoStroke,
                drawStroke = settings.pointerOutlineEnabled,
                drawInnerInversion = true
            )
        }
    }
}

private fun DrawScope.drawDoubleHeadArrow(
    start: Offset,
    end: Offset,
    sizePx: Float,
    fill: Color,
    stroke: Color,
    drawOutline: Boolean
) {
    val outerW = (sizePx * 0.16f).coerceIn(2.2f, 5.4f)
    val innerW = (sizePx * 0.078f).coerceIn(1.1f, 2.8f)
    val headR = (sizePx * 0.12f).coerceIn(1.8f, 4.8f)
    if (drawOutline) {
        drawLine(stroke, start, end, strokeWidth = outerW, cap = StrokeCap.Round)
        drawCircle(stroke, radius = headR * 1.25f, center = start)
        drawCircle(stroke, radius = headR * 1.25f, center = end)
    }
    drawLine(fill, start, end, strokeWidth = innerW, cap = StrokeCap.Round)
    drawCircle(fill, radius = headR * 0.72f, center = start)
    drawCircle(fill, radius = headR * 0.72f, center = end)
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

internal fun dispatchMouseDoubleClick(
    targetView: View,
    x: Float,
    y: Float,
    onDone: () -> Unit = {}
) {
    dispatchMouseClick(targetView, x, y) {
        targetView.postDelayed({
            dispatchMouseClick(targetView, x, y, onDone)
        }, 42L)
    }
}

internal fun dispatchMouseCtrlWheelZoom(
    targetView: View,
    x: Float,
    y: Float,
    zoomDelta: Float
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
                setAxisValue(MotionEvent.AXIS_VSCROLL, zoomDelta)
            }
        )
        val ev = MotionEvent.obtain(
            now,
            now,
            MotionEvent.ACTION_SCROLL,
            1,
            props,
            coords,
            android.view.KeyEvent.META_CTRL_ON,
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
