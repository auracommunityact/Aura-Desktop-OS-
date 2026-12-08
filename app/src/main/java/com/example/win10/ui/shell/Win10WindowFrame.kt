package com.example.win10.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.win10.manager.WindowManager
import com.example.win10.model.CursorShape
import com.example.win10.model.DesktopWindowState
import com.example.win10.model.ResizeEdge
import com.example.win10.model.SnapMode
import com.example.win10.theme.LocalWin10Colors
import kotlin.math.roundToInt

@Composable
fun Win10WindowFrame(
    window: DesktopWindowState,
    isActive: Boolean,
    workspaceWidthDp: Float,
    workspaceHeightDp: Float,
    onFocus: () -> Unit,
    onMove: (dxDp: Float, dyDp: Float) -> Unit,
    onMoveEnd: () -> Unit,
    onResizeEdge: (edge: ResizeEdge, dxDp: Float, dyDp: Float) -> Unit,
    onCursorShapeChange: (CursorShape) -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onSnap: (SnapMode) -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    if (window.isMinimized) return

    val winColors = LocalWin10Colors.current
    val density = LocalDensity.current
    var showSnapMenu by remember { mutableStateOf(false) }

    val bounds = remember(window, workspaceWidthDp, workspaceHeightDp) {
        WindowManager.resolveEffectiveBounds(window, workspaceWidthDp, workspaceHeightDp)
    }

    val xPx = with(density) { bounds.xDp.dp.toPx().roundToInt() }
    val yPx = with(density) { bounds.yDp.dp.toPx().roundToInt() }

    Box(
        modifier = Modifier
            .zIndex(window.zIndex.toFloat())
            .offset { IntOffset(xPx, yPx) }
            .size(width = bounds.widthDp.dp, height = bounds.heightDp.dp)
            .shadow(if (isActive) 14.dp else 5.dp)
            .background(winColors.windowBg)
            .border(
                width = if (window.isMaximized) 0.dp else 1.dp,
                color = if (isActive) winColors.windowBorderActive else winColors.windowBorderInactive
            )
            // Bring window to front immediately whenever clicked anywhere inside (non-consuming Initial pass)
            .pointerInput(window.id) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press) {
                            onFocus()
                        }
                    }
                }
            }
            .testTag("window_frame_${window.appId.name.lowercase()}")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Classic Windows 10 Title Bar (drag to move, double-click to maximize/restore)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(if (isActive) winColors.windowTitleBarActive else winColors.windowTitleBarInactive)
                    .pointerInput(window.id) {
                        detectTapGestures(
                            onTap = { onFocus() },
                            onDoubleTap = { onToggleMaximize() }
                        )
                    }
                    .pointerInput(window.id) {
                        detectDragGestures(
                            onDragStart = {
                                onFocus()
                                onCursorShapeChange(CursorShape.MOVE)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                with(density) {
                                    onMove(dragAmount.x.toDp().value, dragAmount.y.toDp().value)
                                }
                            },
                            onDragEnd = {
                                onCursorShapeChange(CursorShape.ARROW)
                                onMoveEnd()
                            },
                            onDragCancel = {
                                onCursorShapeChange(CursorShape.ARROW)
                            }
                        )
                    }
                    .padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Win10AppBadgeIcon(appId = window.appId, size = 16.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = window.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isActive) winColors.textPrimary else winColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // Snap Layout quick menu (Left, Right, Top/Maximize, 4 Corners, Restore)
                Box {
                    WindowCaptionButton(
                        icon = Icons.Filled.GridView,
                        contentDescription = "Snap window layout",
                        tint = winColors.textSecondary,
                        hoverBg = winColors.windowSurfaceAlt,
                        onClick = {
                            onFocus()
                            showSnapMenu = true
                        },
                        modifier = Modifier.testTag("window_snap_${window.appId.name.lowercase()}")
                    )
                    DropdownMenu(
                        expanded = showSnapMenu,
                        onDismissRequest = { showSnapMenu = false }
                    ) {
                        DropdownMenuItem(text = { Text("Snap Left Half") }, onClick = { showSnapMenu = false; onSnap(SnapMode.LEFT) })
                        DropdownMenuItem(text = { Text("Snap Right Half") }, onClick = { showSnapMenu = false; onSnap(SnapMode.RIGHT) })
                        DropdownMenuItem(text = { Text("Snap Top (Maximize)") }, onClick = { showSnapMenu = false; onSnap(SnapMode.MAXIMIZED) })
                        DropdownMenuItem(text = { Text("Snap Top-Left") }, onClick = { showSnapMenu = false; onSnap(SnapMode.TOP_LEFT) })
                        DropdownMenuItem(text = { Text("Snap Top-Right") }, onClick = { showSnapMenu = false; onSnap(SnapMode.TOP_RIGHT) })
                        DropdownMenuItem(text = { Text("Snap Bottom-Left") }, onClick = { showSnapMenu = false; onSnap(SnapMode.BOTTOM_LEFT) })
                        DropdownMenuItem(text = { Text("Snap Bottom-Right") }, onClick = { showSnapMenu = false; onSnap(SnapMode.BOTTOM_RIGHT) })
                        DropdownMenuItem(text = { Text("Restore Floating") }, onClick = { showSnapMenu = false; onSnap(SnapMode.NONE) })
                    }
                }

                WindowCaptionButton(
                    icon = Icons.Filled.Minimize,
                    contentDescription = "Minimize",
                    tint = winColors.textPrimary,
                    hoverBg = winColors.windowSurfaceAlt,
                    onClick = onMinimize,
                    modifier = Modifier.testTag("window_minimize_${window.appId.name.lowercase()}")
                )
                WindowCaptionButton(
                    icon = if (window.isMaximized) Icons.Filled.FilterNone else Icons.Filled.CropSquare,
                    contentDescription = if (window.isMaximized) "Restore" else "Maximize",
                    tint = winColors.textPrimary,
                    hoverBg = winColors.windowSurfaceAlt,
                    onClick = onToggleMaximize,
                    modifier = Modifier.testTag("window_maximize_${window.appId.name.lowercase()}")
                )
                WindowCaptionButton(
                    icon = Icons.Filled.Close,
                    contentDescription = "Close",
                    tint = winColors.textPrimary,
                    hoverBg = winColors.closeButtonHover,
                    isClose = true,
                    onClick = onClose,
                    modifier = Modifier.testTag("window_close_${window.appId.name.lowercase()}")
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(winColors.divider)
            )

            // Window client body
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(winColors.windowBg)
            ) {
                content()
            }
        }

        // All 4 Edge + 4 Corner Responsive Resize Handles (when not maximized)
        if (!window.isMaximized) {
            val edgeThickness = 8.dp
            val cornerSize = 18.dp

            // TOP edge
            WindowResizeHandle(
                windowId = window.id,
                edge = ResizeEdge.TOP,
                cursorShape = CursorShape.RESIZE_NS,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = cornerSize)
                    .height(edgeThickness),
                onFocus = onFocus,
                onResizeEdge = onResizeEdge,
                onCursorShapeChange = onCursorShapeChange
            )

            // BOTTOM edge
            WindowResizeHandle(
                windowId = window.id,
                edge = ResizeEdge.BOTTOM,
                cursorShape = CursorShape.RESIZE_NS,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = cornerSize)
                    .height(edgeThickness),
                onFocus = onFocus,
                onResizeEdge = onResizeEdge,
                onCursorShapeChange = onCursorShapeChange
            )

            // LEFT edge
            WindowResizeHandle(
                windowId = window.id,
                edge = ResizeEdge.LEFT,
                cursorShape = CursorShape.RESIZE_EW,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .padding(vertical = cornerSize)
                    .width(edgeThickness),
                onFocus = onFocus,
                onResizeEdge = onResizeEdge,
                onCursorShapeChange = onCursorShapeChange
            )

            // RIGHT edge
            WindowResizeHandle(
                windowId = window.id,
                edge = ResizeEdge.RIGHT,
                cursorShape = CursorShape.RESIZE_EW,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(vertical = cornerSize)
                    .width(edgeThickness),
                onFocus = onFocus,
                onResizeEdge = onResizeEdge,
                onCursorShapeChange = onCursorShapeChange
            )

            // TOP-LEFT corner
            WindowResizeHandle(
                windowId = window.id,
                edge = ResizeEdge.TOP_LEFT,
                cursorShape = CursorShape.RESIZE_NWSE,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(cornerSize),
                onFocus = onFocus,
                onResizeEdge = onResizeEdge,
                onCursorShapeChange = onCursorShapeChange
            )

            // TOP-RIGHT corner
            WindowResizeHandle(
                windowId = window.id,
                edge = ResizeEdge.TOP_RIGHT,
                cursorShape = CursorShape.RESIZE_NESW,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(cornerSize),
                onFocus = onFocus,
                onResizeEdge = onResizeEdge,
                onCursorShapeChange = onCursorShapeChange
            )

            // BOTTOM-LEFT corner
            WindowResizeHandle(
                windowId = window.id,
                edge = ResizeEdge.BOTTOM_LEFT,
                cursorShape = CursorShape.RESIZE_NESW,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(cornerSize),
                onFocus = onFocus,
                onResizeEdge = onResizeEdge,
                onCursorShapeChange = onCursorShapeChange
            )

            // BOTTOM-RIGHT corner (with classic Windows visual resize grip)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .testTag("window_resize_br_${window.appId.name.lowercase()}"),
                contentAlignment = Alignment.BottomEnd
            ) {
                WindowResizeHandle(
                    windowId = window.id,
                    edge = ResizeEdge.BOTTOM_RIGHT,
                    cursorShape = CursorShape.RESIZE_NWSE,
                    modifier = Modifier.fillMaxSize(),
                    onFocus = onFocus,
                    onResizeEdge = onResizeEdge,
                    onCursorShapeChange = onCursorShapeChange
                )
                Box(
                    modifier = Modifier
                        .padding(3.dp)
                        .size(8.dp)
                        .border(width = 1.5.dp, color = winColors.textSecondary.copy(alpha = 0.55f))
                )
            }
        }
    }
}

@Composable
private fun WindowResizeHandle(
    windowId: String,
    edge: ResizeEdge,
    cursorShape: CursorShape,
    modifier: Modifier,
    onFocus: () -> Unit,
    onResizeEdge: (ResizeEdge, Float, Float) -> Unit,
    onCursorShapeChange: (CursorShape) -> Unit
) {
    val density = LocalDensity.current
    Box(
        modifier = modifier
            .pointerInput(windowId, edge) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        when (ev.type) {
                            PointerEventType.Enter -> onCursorShapeChange(cursorShape)
                            PointerEventType.Exit -> onCursorShapeChange(CursorShape.ARROW)
                            else -> Unit
                        }
                    }
                }
            }
            .pointerInput(windowId, edge) {
                detectDragGestures(
                    onDragStart = {
                        onFocus()
                        onCursorShapeChange(cursorShape)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        with(density) {
                            onResizeEdge(edge, dragAmount.x.toDp().value, dragAmount.y.toDp().value)
                        }
                    },
                    onDragEnd = { onCursorShapeChange(CursorShape.ARROW) },
                    onDragCancel = { onCursorShapeChange(CursorShape.ARROW) }
                )
            }
    )
}

@Composable
private fun WindowCaptionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    hoverBg: Color,
    isClose: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(width = 38.dp, height = 34.dp)
            .clickable(onClick = onClick)
            .background(if (isClose) hoverBg.copy(alpha = 0.14f) else Color.Transparent),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isClose) Color(0xFFFF5C67) else tint,
            modifier = Modifier.size(15.dp)
        )
    }
}
