package com.example.win10.ui.shell

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.win10.manager.PointerManager
import com.example.win10.model.CursorShape
import com.example.win10.model.PointerState
import com.example.win10.theme.LocalWin10Colors
import kotlin.math.roundToInt

/**
 * Full PC Mouse Pointer + Veyra-style Floating Mouse Control Ball Overlay.
 *
 * Key architecture guarantees:
 * 1. Reads live pointer coordinates from [pointerManager] / [rememberUpdatedState] on every gesture
 *    so clicks, double-clicks, drags, and scrolls NEVER dispatch to stale coordinates.
 * 2. Dispatches synthetic [MotionEvent]s onto [LocalView.current] (AndroidComposeView) via `view.post`
 *    with `InputDevice.SOURCE_MOUSE` + `MotionEvent.TOOL_TYPE_MOUSE`, avoiding re-entrant touch cancellation
 *    and passing cleanly through the Mouse-Only Mode touch shield.
 * 3. Renders outside the Mouse-Only touch shield so the user can ALWAYS move the virtual mouse,
 *    click/scroll, or disable Mouse-Only Mode at any time.
 */
@Composable
fun Win10PointerOverlay(
    pointer: PointerState,
    pointerManager: PointerManager,
    cursorScale: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
    desktopOriginInView: Offset,
    onRightClickAtPointer: (xDp: Float, yDp: Float) -> Unit,
    onTogglePointerVisible: () -> Unit,
    onToggleMouseOnlyMode: () -> Unit,
    onPersistControlBallState: (expanded: Boolean, xFrac: Float, yFrac: Float) -> Unit
) {
    val targetView = LocalView.current
    val density = LocalDensity.current
    val winColors = LocalWin10Colors.current

    val latestOrigin by rememberUpdatedState(desktopOriginInView)
    val latestWidthPx by rememberUpdatedState(containerWidthPx)
    val latestHeightPx by rememberUpdatedState(containerHeightPx)
    val latestOnRightClick by rememberUpdatedState(onRightClickAtPointer)
    val latestOnPersistBall by rememberUpdatedState(onPersistControlBallState)

    var dragDownTime by remember { mutableLongStateOf(0L) }
    var scrollAccumY by remember { mutableFloatStateOf(0f) }

    fun currentViewCoords(): Pair<Float, Float> {
        val st = pointerManager.state.value
        return (latestOrigin.x + st.xPx) to (latestOrigin.y + st.yPx)
    }

    fun triggerLeftClick() {
        val (vx, vy) = currentViewCoords()
        pointerManager.setPressed(true)
        dispatchMouseClick(targetView, vx, vy) {
            pointerManager.setPressed(false)
        }
    }

    fun triggerDoubleClick() {
        val (vx, vy) = currentViewCoords()
        pointerManager.setPressed(true)
        dispatchMouseDoubleClick(targetView, vx, vy) {
            pointerManager.setPressed(false)
        }
    }

    fun triggerScroll(verticalSteps: Float) {
        val (vx, vy) = currentViewCoords()
        dispatchMouseScroll(targetView, vx, vy, verticalSteps)
    }

    fun triggerRightClick() {
        val st = pointerManager.state.value
        val (vx, vy) = currentViewCoords()
        // Dispatch secondary mouse click for apps listening to secondary button, AND notify desktop context menu
        dispatchMouseSecondaryClick(targetView, vx, vy)
        with(density) {
            latestOnRightClick(st.xPx.toDp().value, st.yPx.toDp().value)
        }
    }

    fun toggleDragMode() {
        val nowLocked = pointerManager.toggleDragLock()
        val (vx, vy) = currentViewCoords()
        if (nowLocked) {
            dragDownTime = SystemClock.uptimeMillis()
            dispatchMouseMotionEvent(
                targetView = targetView,
                downTime = dragDownTime,
                action = MotionEvent.ACTION_DOWN,
                x = vx,
                y = vy,
                buttonState = MotionEvent.BUTTON_PRIMARY
            )
        } else if (dragDownTime > 0L) {
            dispatchMouseMotionEvent(
                targetView = targetView,
                downTime = dragDownTime,
                action = MotionEvent.ACTION_UP,
                x = vx,
                y = vy,
                buttonState = 0
            )
            dragDownTime = 0L
        }
    }

    Box(modifier = Modifier.fillMaxSize().zIndex(9500f)) {
        // Accessible one-tap status pill at top-center whenever Mouse-Only Mode is active
        AnimatedVisibility(
            visible = pointer.mouseOnlyMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
                .zIndex(9600f)
        ) {
            Row(
                modifier = Modifier
                    .shadow(8.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xE8141C2B))
                    .border(1.dp, winColors.accentLight, RoundedCornerShape(18.dp))
                    .clickable(onClick = onToggleMouseOnlyMode)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
                    .testTag("mouse_only_mode_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFF4CC2FF), modifier = Modifier.size(14.dp))
                Text(
                    "PC Mouse-Only Mode (Touch Disabled) • Tap here to exit",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }

        // Veyra-style Floating Mouse Control Ball (Minimized Ball OR Expanded Controller Panel)
        if (pointer.showTouchpad) {
            val ballSizePx = with(density) { 56.dp.toPx() }
            val panelWidthPx = with(density) { 236.dp.toPx() }
            val panelHeightPx = with(density) { 216.dp.toPx() }

            val rawX = pointer.controlBallXFraction * latestWidthPx
            val rawY = pointer.controlBallYFraction * latestHeightPx

            if (!pointer.controlBallExpanded) {
                val clampedX = rawX.coerceIn(8f, (latestWidthPx - ballSizePx - 8f).coerceAtLeast(8f))
                val clampedY = rawY.coerceIn(8f, (latestHeightPx - ballSizePx - 52f).coerceAtLeast(8f))

                Box(
                    modifier = Modifier
                        .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                        .size(56.dp)
                        .shadow(10.dp, CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = if (pointer.mouseOnlyMode) {
                                    listOf(Color(0xFF0078D7), Color(0xFF0A2540))
                                } else {
                                    listOf(Color(0xFF1F2A3C), Color(0xFF0F1724))
                                }
                            )
                        )
                        .border(
                            width = 2.dp,
                            color = if (pointer.mouseOnlyMode) Color(0xFF4CC2FF) else winColors.accent.copy(alpha = 0.85f),
                            shape = CircleShape
                        )
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    val expanded = pointerManager.toggleControlBallExpanded()
                                    val st = pointerManager.state.value
                                    latestOnPersistBall(expanded, st.controlBallXFraction, st.controlBallYFraction)
                                },
                                onDoubleTap = { onToggleMouseOnlyMode() }
                            )
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    pointerManager.moveControlBallBy(
                                        dxPx = dragAmount.x,
                                        dyPx = dragAmount.y,
                                        containerWidthPx = latestWidthPx,
                                        containerHeightPx = latestHeightPx
                                    )
                                },
                                onDragEnd = {
                                    val st = pointerManager.state.value
                                    latestOnPersistBall(st.controlBallExpanded, st.controlBallXFraction, st.controlBallYFraction)
                                }
                            )
                        }
                        .testTag("floating_mouse_control_ball"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Mouse,
                            contentDescription = "Open Mouse Control Ball",
                            tint = if (pointer.enabled) Color.White else Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = if (pointer.mouseOnlyMode) "LOCK" else "PC",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (pointer.mouseOnlyMode) Color(0xFF4CC2FF) else Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            } else {
                val clampedX = rawX.coerceIn(8f, (latestWidthPx - panelWidthPx - 8f).coerceAtLeast(8f))
                val clampedY = rawY.coerceIn(8f, (latestHeightPx - panelHeightPx - 52f).coerceAtLeast(8f))

                Column(
                    modifier = Modifier
                        .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                        .width(236.dp)
                        .shadow(14.dp, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .background(winColors.flyoutBg.copy(alpha = 0.94f))
                        .border(
                            width = 1.5.dp,
                            color = if (pointer.mouseOnlyMode) Color(0xFF4CC2FF) else winColors.accent.copy(alpha = 0.8f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(8.dp)
                        .testTag("pc_touchpad_controller")
                ) {
                    // Draggable Header Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        pointerManager.moveControlBallBy(
                                            dxPx = dragAmount.x,
                                            dyPx = dragAmount.y,
                                            containerWidthPx = latestWidthPx,
                                            containerHeightPx = latestHeightPx
                                        )
                                    },
                                    onDragEnd = {
                                        val st = pointerManager.state.value
                                        latestOnPersistBall(st.controlBallExpanded, st.controlBallXFraction, st.controlBallYFraction)
                                    }
                                )
                            }
                            .padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.DragIndicator, contentDescription = "Move mouse controller", tint = winColors.textSecondary, modifier = Modifier.size(15.dp))
                            Icon(Icons.Filled.Mouse, contentDescription = null, tint = winColors.accentLight, modifier = Modifier.size(14.dp))
                            Text(
                                text = if (pointer.mouseOnlyMode) "Mouse Mode ON" else "Mouse Control",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pointer.mouseOnlyMode) Color(0xFF4CC2FF) else winColors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            // Show/Hide Pointer toggle
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (pointer.enabled) winColors.accent.copy(alpha = 0.25f) else winColors.windowSurfaceAlt)
                                    .clickable(onClick = onTogglePointerVisible)
                                    .testTag("mouse_ball_toggle_pointer"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (pointer.enabled) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = if (pointer.enabled) "Hide pointer" else "Show pointer",
                                    tint = if (pointer.enabled) winColors.accentLight else winColors.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }

                            // Mouse-Only Mode toggle
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (pointer.mouseOnlyMode) winColors.accent else winColors.windowSurfaceAlt)
                                    .clickable(onClick = onToggleMouseOnlyMode)
                                    .testTag("mouse_ball_toggle_mouse_only"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (pointer.mouseOnlyMode) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                    contentDescription = if (pointer.mouseOnlyMode) "Disable Mouse-Only Mode" else "Enable Mouse-Only Mode",
                                    tint = if (pointer.mouseOnlyMode) Color.White else winColors.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }

                            // Minimize back to circular ball
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(winColors.windowSurfaceAlt)
                                    .clickable {
                                        pointerManager.setControlBallExpanded(false)
                                        val st = pointerManager.state.value
                                        latestOnPersistBall(false, st.controlBallXFraction, st.controlBallYFraction)
                                    }
                                    .testTag("mouse_ball_minimize"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Minimize,
                                    contentDescription = "Minimize control ball",
                                    tint = winColors.textPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    // Control Surface + Scroll Rocker/Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Virtual Trackpad Surface
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (pointer.isDragLocked) winColors.accent.copy(alpha = 0.22f)
                                    else Color.Black.copy(alpha = 0.36f)
                                )
                                .border(
                                    1.dp,
                                    if (pointer.isDragLocked) Color(0xFF4CC2FF) else winColors.divider,
                                    RoundedCornerShape(6.dp)
                                )
                                .pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        if (!pointerManager.state.value.enabled) {
                                            pointerManager.setEnabled(true)
                                        }
                                        val (nx, ny) = pointerManager.moveBy(
                                            dxPx = dragAmount.x,
                                            dyPx = dragAmount.y,
                                            maxWidthPx = latestWidthPx,
                                            maxHeightPx = latestHeightPx
                                        )
                                        if (pointerManager.state.value.isDragLocked && dragDownTime > 0L) {
                                            dispatchMouseMotionEvent(
                                                targetView = targetView,
                                                downTime = dragDownTime,
                                                action = MotionEvent.ACTION_MOVE,
                                                x = latestOrigin.x + nx,
                                                y = latestOrigin.y + ny,
                                                buttonState = MotionEvent.BUTTON_PRIMARY
                                            )
                                        } else {
                                            dispatchMouseHoverMove(
                                                targetView = targetView,
                                                x = latestOrigin.x + nx,
                                                y = latestOrigin.y + ny
                                            )
                                        }
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = { triggerLeftClick() },
                                        onDoubleTap = { triggerDoubleClick() },
                                        onLongPress = { triggerRightClick() }
                                    )
                                }
                                .testTag("mouse_ball_trackpad_area"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Filled.TouchApp,
                                    contentDescription = null,
                                    tint = winColors.textSecondary.copy(alpha = 0.45f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (pointer.isDragLocked) "DRAG ACTIVE • Slide to move"
                                    else "Slide to move • Tap = Click",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (pointer.isDragLocked) Color(0xFF4CC2FF) else winColors.textSecondary.copy(alpha = 0.8f)
                                )
                            }
                        }

                        // Scroll Up / Drag-Scroll / Scroll Down column
                        Column(
                            modifier = Modifier
                                .width(32.dp)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.28f))
                                .border(1.dp, winColors.divider, RoundedCornerShape(6.dp)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clickable { triggerScroll(2.8f) }
                                    .testTag("mouse_ball_scroll_up"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Scroll Up", tint = winColors.textPrimary, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1.2f)
                                    .background(winColors.windowSurfaceAlt.copy(alpha = 0.55f))
                                    .pointerInput(Unit) {
                                        detectDragGestures(
                                            onDragStart = { scrollAccumY = 0f },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                scrollAccumY += dragAmount.y
                                                if (kotlin.math.abs(scrollAccumY) >= 14f) {
                                                    val steps = (-scrollAccumY / 18f).coerceIn(-3f, 3f)
                                                    triggerScroll(steps)
                                                    scrollAccumY = 0f
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("↕", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clickable { triggerScroll(-2.8f) }
                                    .testTag("mouse_ball_scroll_down"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Scroll Down", tint = winColors.textPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Mouse Buttons Row: LMB, 2x, Drag, RMB
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ControlBallButton(
                            label = "Left",
                            active = pointer.isPressed && !pointer.isDragLocked,
                            modifier = Modifier.weight(1f).testTag("mouse_ball_lmb"),
                            onClick = { triggerLeftClick() }
                        )
                        ControlBallButton(
                            label = "2x",
                            active = false,
                            modifier = Modifier.weight(0.75f).testTag("mouse_ball_double_click"),
                            onClick = { triggerDoubleClick() }
                        )
                        ControlBallButton(
                            label = if (pointer.isDragLocked) "Drop" else "Drag",
                            active = pointer.isDragLocked,
                            modifier = Modifier.weight(0.95f).testTag("mouse_ball_drag"),
                            onClick = { toggleDragMode() }
                        )
                        ControlBallButton(
                            label = "Right",
                            active = false,
                            modifier = Modifier.weight(1f).testTag("mouse_ball_rmb"),
                            onClick = { triggerRightClick() }
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Mode Toggle Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (pointer.mouseOnlyMode) winColors.accent.copy(alpha = 0.28f) else winColors.windowSurfaceAlt)
                            .border(1.dp, if (pointer.mouseOnlyMode) winColors.accentLight else winColors.divider, RoundedCornerShape(4.dp))
                            .clickable(onClick = onToggleMouseOnlyMode)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("mouse_ball_mode_bar"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (pointer.mouseOnlyMode) "Mouse-Only Mode: ON" else "Mouse-Only Mode: OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (pointer.mouseOnlyMode) Color(0xFF4CC2FF) else winColors.textPrimary
                        )
                        Text(
                            text = if (pointer.mouseOnlyMode) "Restore Touch" else "Lock Touch",
                            style = MaterialTheme.typography.labelSmall,
                            color = winColors.accentLight,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Windows 10 Vector Cursor Overlay (renders all cursor states cleanly at live coordinates)
        if (pointer.enabled) {
            val loadingTransition = rememberInfiniteTransition(label = "cursor_loading")
            val loadingAngle by loadingTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
                label = "cursor_spinner"
            )
            val cursorDp = (26f * cursorScale).dp
            // Center hotspot for resize/move/ibeam cursors; top-left tip (0,0) for arrow/hand
            val hotspotOffsetPx = with(density) {
                when (pointer.shape) {
                    CursorShape.ARROW, CursorShape.HAND, CursorShape.LOADING -> IntOffset.Zero
                    else -> {
                        val half = (cursorDp.toPx() * 0.45f).roundToInt()
                        IntOffset(-half, -half)
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            pointer.xPx.roundToInt() + hotspotOffsetPx.x,
                            pointer.yPx.roundToInt() + hotspotOffsetPx.y
                        )
                    }
                    .size(cursorDp)
            ) {
                val w = size.width
                val h = size.height
                when (pointer.shape) {
                    CursorShape.TEXT_IBEAM -> {
                        val cx = w * 0.5f
                        drawLine(Color.Black, Offset(cx, h * 0.1f), Offset(cx, h * 0.9f), strokeWidth = 4.5f)
                        drawLine(Color.White, Offset(cx, h * 0.12f), Offset(cx, h * 0.88f), strokeWidth = 2.2f)
                        drawLine(Color.Black, Offset(cx - w * 0.22f, h * 0.12f), Offset(cx + w * 0.22f, h * 0.12f), strokeWidth = 4f)
                        drawLine(Color.White, Offset(cx - w * 0.20f, h * 0.12f), Offset(cx + w * 0.20f, h * 0.12f), strokeWidth = 2f)
                        drawLine(Color.Black, Offset(cx - w * 0.22f, h * 0.88f), Offset(cx + w * 0.22f, h * 0.88f), strokeWidth = 4f)
                        drawLine(Color.White, Offset(cx - w * 0.20f, h * 0.88f), Offset(cx + w * 0.20f, h * 0.88f), strokeWidth = 2f)
                    }
                    CursorShape.RESIZE_EW -> {
                        val cy = h * 0.5f
                        drawDoubleArrow(Offset(w * 0.08f, cy), Offset(w * 0.92f, cy))
                    }
                    CursorShape.RESIZE_NS -> {
                        val cx = w * 0.5f
                        drawDoubleArrow(Offset(cx, h * 0.08f), Offset(cx, h * 0.92f))
                    }
                    CursorShape.RESIZE_NWSE -> {
                        drawDoubleArrow(Offset(w * 0.14f, h * 0.14f), Offset(w * 0.86f, h * 0.86f))
                    }
                    CursorShape.RESIZE_NESW -> {
                        drawDoubleArrow(Offset(w * 0.86f, h * 0.14f), Offset(w * 0.14f, h * 0.86f))
                    }
                    CursorShape.MOVE -> {
                        val cx = w * 0.5f
                        val cy = h * 0.5f
                        drawDoubleArrow(Offset(w * 0.12f, cy), Offset(w * 0.88f, cy))
                        drawDoubleArrow(Offset(cx, h * 0.12f), Offset(cx, h * 0.88f))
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
                        drawPath(hand, Color.White)
                        drawPath(hand, Color.Black, style = Stroke(width = 2.1f))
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
                            pointer.isDragLocked -> Color(0xFF4CC2FF)
                            pointer.isPressed -> Color(0xFFD6EEFF)
                            else -> Color.White
                        }
                        drawPath(path = arrow, color = fillColor)
                        drawPath(path = arrow, color = Color.Black, style = Stroke(width = 2.1f))

                        if (pointer.shape == CursorShape.LOADING) {
                            val ringDiameter = w * 0.38f
                            drawArc(
                                color = Color(0xFF0078D7),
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
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDoubleArrow(start: Offset, end: Offset) {
    drawLine(Color.Black, start, end, strokeWidth = 5.5f, cap = StrokeCap.Round)
    drawLine(Color.White, start, end, strokeWidth = 2.5f, cap = StrokeCap.Round)
    drawCircle(Color.Black, radius = 4.5f, center = start)
    drawCircle(Color.White, radius = 2.4f, center = start)
    drawCircle(Color.Black, radius = 4.5f, center = end)
    drawCircle(Color.White, radius = 2.4f, center = end)
}

@Composable
private fun ControlBallButton(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) winColors.accent else winColors.windowSurfaceAlt)
            .border(1.dp, if (active) Color(0xFF4CC2FF) else winColors.divider, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) Color.White else winColors.textPrimary,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
        )
    }
}

private fun obtainMouseEvent(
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

private fun dispatchMouseMotionEvent(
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

private fun dispatchMouseHoverMove(targetView: View, x: Float, y: Float) {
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

private fun dispatchMouseClick(targetView: View, x: Float, y: Float, onDone: () -> Unit) {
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
        }, 28L)
    }
}

private fun dispatchMouseDoubleClick(targetView: View, x: Float, y: Float, onDone: () -> Unit) {
    dispatchMouseClick(targetView, x, y) {
        targetView.postDelayed({
            dispatchMouseClick(targetView, x, y, onDone)
        }, 65L)
    }
}

private fun dispatchMouseSecondaryClick(targetView: View, x: Float, y: Float) {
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

private fun dispatchMouseScroll(targetView: View, x: Float, y: Float, vScrollDelta: Float) {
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
