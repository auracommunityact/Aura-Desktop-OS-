package com.example.win10.ui.shell

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.win10.model.CursorShape
import com.example.win10.model.PointerState
import com.example.win10.theme.LocalWin10Colors
import kotlin.math.roundToInt

@Composable
fun Win10PointerOverlay(
    pointer: PointerState,
    cursorScale: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
    onMovePointer: (dxPx: Float, dyPx: Float) -> Unit,
    onRightClickAtPointer: (xDp: Float, yDp: Float) -> Unit,
    onToggleDragLock: () -> Boolean,
    onMoveTouchpad: (dxDp: Float, dyDp: Float) -> Unit,
    onHideTouchpad: () -> Unit
) {
    if (!pointer.enabled) return

    val rootView = LocalView.current.rootView
    val density = LocalDensity.current
    val winColors = LocalWin10Colors.current
    var dragDownTime by remember { mutableLongStateOf(0L) }
    var scrollDownTime by remember { mutableLongStateOf(0L) }
    var scrollAnchorY by remember { mutableStateOf(0f) }

    Box(modifier = Modifier.fillMaxSize().zIndex(9000f)) {
        // Optional draggable Veyra-style on-screen Touchpad Controller
        if (pointer.showTouchpad) {
            val padOffsetX = with(density) { pointer.touchpadX.dp.toPx().roundToInt() }
            val padOffsetY = with(density) { pointer.touchpadY.dp.toPx().roundToInt() }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 60.dp)
                    .offset { IntOffset(-padOffsetX, -padOffsetY) }
                    .width(214.dp)
                    .background(winColors.flyoutBg.copy(alpha = 0.92f))
                    .border(1.dp, winColors.accent.copy(alpha = 0.7f))
                    .padding(6.dp)
                    .testTag("pc_touchpad_controller")
            ) {
                // Touchpad header / drag handle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                with(density) {
                                    onMoveTouchpad(-dragAmount.x.toDp().value, -dragAmount.y.toDp().value)
                                }
                            }
                        }
                        .padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.DragIndicator, contentDescription = "Move touchpad", tint = winColors.textSecondary, modifier = Modifier.size(14.dp))
                        Icon(Icons.Filled.Mouse, contentDescription = null, tint = winColors.accentLight, modifier = Modifier.size(13.dp))
                        Text("PC Touchpad", style = MaterialTheme.typography.labelSmall, color = winColors.textPrimary)
                    }
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Hide touchpad",
                        tint = winColors.textSecondary,
                        modifier = Modifier
                            .size(15.dp)
                            .clickable(onClick = onHideTouchpad)
                    )
                }

                // Trackpad gesture surface + right scroll wheel strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f))
                            .border(1.dp, winColors.divider)
                            .pointerInput(pointer.isDragLocked) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    onMovePointer(dragAmount.x, dragAmount.y)
                                    if (pointer.isDragLocked && dragDownTime > 0L) {
                                        dispatchSyntheticEvent(
                                            rootView,
                                            dragDownTime,
                                            MotionEvent.ACTION_MOVE,
                                            pointer.xPx,
                                            pointer.yPx
                                        )
                                    }
                                }
                            }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        dispatchSyntheticClick(rootView, pointer.xPx, pointer.yPx)
                                    },
                                    onDoubleTap = {
                                        dispatchSyntheticClick(rootView, pointer.xPx, pointer.yPx)
                                        dispatchSyntheticClick(rootView, pointer.xPx, pointer.yPx)
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (pointer.isDragLocked) "DRAGGING..." else "Slide to move • Tap to click",
                            style = MaterialTheme.typography.labelSmall,
                            color = winColors.textSecondary.copy(alpha = 0.75f)
                        )
                    }

                    // Scroll strip
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.25f))
                            .border(1.dp, winColors.divider)
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = {
                                        scrollDownTime = SystemClock.uptimeMillis()
                                        scrollAnchorY = pointer.yPx
                                        dispatchSyntheticEvent(rootView, scrollDownTime, MotionEvent.ACTION_DOWN, pointer.xPx, scrollAnchorY)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        scrollAnchorY = (scrollAnchorY - dragAmount.y * 1.4f).coerceIn(0f, containerHeightPx)
                                        dispatchSyntheticEvent(rootView, scrollDownTime, MotionEvent.ACTION_MOVE, pointer.xPx, scrollAnchorY)
                                    },
                                    onDragEnd = {
                                        dispatchSyntheticEvent(rootView, scrollDownTime, MotionEvent.ACTION_UP, pointer.xPx, scrollAnchorY)
                                        scrollDownTime = 0L
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.UnfoldMore, contentDescription = "Scroll wheel", tint = winColors.textSecondary, modifier = Modifier.size(16.dp))
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                // Mouse buttons row: L-Click, 2x, Drag, R-Click
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TouchpadMouseButton("LMB", Modifier.weight(1f), active = false) {
                        dispatchSyntheticClick(rootView, pointer.xPx, pointer.yPx)
                    }
                    TouchpadMouseButton("2x", Modifier.weight(0.8f), active = false) {
                        dispatchSyntheticClick(rootView, pointer.xPx, pointer.yPx)
                        dispatchSyntheticClick(rootView, pointer.xPx, pointer.yPx)
                    }
                    TouchpadMouseButton("Drag", Modifier.weight(1f), active = pointer.isDragLocked) {
                        val nowLocked = onToggleDragLock()
                        if (nowLocked) {
                            dragDownTime = SystemClock.uptimeMillis()
                            dispatchSyntheticEvent(rootView, dragDownTime, MotionEvent.ACTION_DOWN, pointer.xPx, pointer.yPx)
                        } else if (dragDownTime > 0L) {
                            dispatchSyntheticEvent(rootView, dragDownTime, MotionEvent.ACTION_UP, pointer.xPx, pointer.yPx)
                            dragDownTime = 0L
                        }
                    }
                    TouchpadMouseButton("RMB", Modifier.weight(1f), active = false) {
                        with(density) {
                            onRightClickAtPointer(pointer.xPx.toDp().value, pointer.yPx.toDp().value)
                        }
                    }
                }
            }
        }

        // Classic Windows 10 Mouse Arrow Cursor drawn at live coordinates
        val cursorDp = (24f * cursorScale).dp
        Canvas(
            modifier = Modifier
                .offset { IntOffset(pointer.xPx.roundToInt(), pointer.yPx.roundToInt()) }
                .size(cursorDp)
        ) {
            val w = size.width
            val h = size.height
            when (pointer.shape) {
                CursorShape.TEXT_IBEAM -> {
                    val cx = w * 0.35f
                    drawLine(Color.Black, Offset(cx, 0f), Offset(cx, h * 0.85f), strokeWidth = 4f)
                    drawLine(Color.White, Offset(cx, 1f), Offset(cx, h * 0.83f), strokeWidth = 2f)
                    drawLine(Color.White, Offset(cx - w * 0.2f, 2f), Offset(cx + w * 0.2f, 2f), strokeWidth = 2f)
                    drawLine(Color.White, Offset(cx - w * 0.2f, h * 0.83f), Offset(cx + w * 0.2f, h * 0.83f), strokeWidth = 2f)
                }
                else -> {
                    val arrow = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(0f, h * 0.88f)
                        lineTo(w * 0.24f, h * 0.66f)
                        lineTo(w * 0.44f, h * 0.98f)
                        lineTo(w * 0.58f, h * 0.90f)
                        lineTo(w * 0.38f, h * 0.60f)
                        lineTo(w * 0.68f, h * 0.60f)
                        close()
                    }
                    val fillColor = if (pointer.isDragLocked) Color(0xFF4CC2FF) else Color.White
                    drawPath(path = arrow, color = fillColor)
                    drawPath(path = arrow, color = Color.Black, style = Stroke(width = 2.2f))
                }
            }
        }
    }
}

@Composable
private fun TouchpadMouseButton(
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean,
    onClick: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    Box(
        modifier = modifier
            .height(30.dp)
            .background(if (active) winColors.accent else winColors.windowSurfaceAlt)
            .border(1.dp, winColors.divider)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) Color.White else winColors.textPrimary
        )
    }
}

private fun dispatchSyntheticClick(rootView: View, x: Float, y: Float) {
    val downTime = SystemClock.uptimeMillis()
    dispatchSyntheticEvent(rootView, downTime, MotionEvent.ACTION_DOWN, x, y)
    dispatchSyntheticEvent(rootView, downTime, MotionEvent.ACTION_UP, x, y)
}

private fun dispatchSyntheticEvent(rootView: View, downTime: Long, action: Int, x: Float, y: Float) {
    val eventTime = SystemClock.uptimeMillis()
    val ev = MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
    try {
        rootView.dispatchTouchEvent(ev)
    } finally {
        ev.recycle()
    }
}
