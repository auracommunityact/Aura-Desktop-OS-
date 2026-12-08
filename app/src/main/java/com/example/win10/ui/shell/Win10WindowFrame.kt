package com.example.win10.ui.shell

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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.win10.model.DesktopWindowState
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
    onResize: (dwDp: Float, dhDp: Float) -> Unit,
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

    val (effX, effY, effW, effH) = remember(window, workspaceWidthDp, workspaceHeightDp) {
        when (window.snapMode) {
            SnapMode.MAXIMIZED -> Quad(0f, 0f, workspaceWidthDp, workspaceHeightDp)
            SnapMode.LEFT -> Quad(0f, 0f, workspaceWidthDp / 2f, workspaceHeightDp)
            SnapMode.RIGHT -> Quad(workspaceWidthDp / 2f, 0f, workspaceWidthDp / 2f, workspaceHeightDp)
            SnapMode.TOP_LEFT -> Quad(0f, 0f, workspaceWidthDp / 2f, workspaceHeightDp / 2f)
            SnapMode.TOP_RIGHT -> Quad(workspaceWidthDp / 2f, 0f, workspaceWidthDp / 2f, workspaceHeightDp / 2f)
            SnapMode.BOTTOM_LEFT -> Quad(0f, workspaceHeightDp / 2f, workspaceWidthDp / 2f, workspaceHeightDp / 2f)
            SnapMode.BOTTOM_RIGHT -> Quad(workspaceWidthDp / 2f, workspaceHeightDp / 2f, workspaceWidthDp / 2f, workspaceHeightDp / 2f)
            SnapMode.NONE -> Quad(
                window.xDp.coerceIn(-window.widthDp + 80f, (workspaceWidthDp - 80f).coerceAtLeast(0f)),
                window.yDp.coerceIn(0f, (workspaceHeightDp - 44f).coerceAtLeast(0f)),
                window.widthDp.coerceAtMost(workspaceWidthDp.coerceAtLeast(300f)),
                window.heightDp.coerceAtMost(workspaceHeightDp.coerceAtLeast(220f))
            )
        }
    }

    val xPx = with(density) { effX.dp.toPx().roundToInt() }
    val yPx = with(density) { effY.dp.toPx().roundToInt() }

    Box(
        modifier = Modifier
            .zIndex(window.zIndex.toFloat())
            .offset { IntOffset(xPx, yPx) }
            .size(width = effW.dp, height = effH.dp)
            .shadow(if (isActive) 14.dp else 5.dp)
            .background(winColors.windowBg)
            .border(
                width = if (window.isMaximized) 0.dp else 1.dp,
                color = if (isActive) winColors.windowBorderActive else winColors.windowBorderInactive
            )
            .pointerInput(window.id) {
                detectTapGestures(onPress = { onFocus() })
            }
            .testTag("window_frame_${window.appId.name.lowercase()}")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Classic Windows 10 Title Bar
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
                            onDragStart = { onFocus() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                with(density) {
                                    onMove(dragAmount.x.toDp().value, dragAmount.y.toDp().value)
                                }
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

                // Snap Layout quick menu (Left, Right, 4 Corners, Restore)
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

        // Bottom-right diagonal resize grip (when floating)
        if (!window.isMaximized) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .pointerInput(window.id) {
                        detectDragGestures(
                            onDragStart = { onFocus() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                with(density) {
                                    onResize(dragAmount.x.toDp().value, dragAmount.y.toDp().value)
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.BottomEnd
            ) {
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

private data class Quad(val x: Float, val y: Float, val w: Float, val h: Float)
