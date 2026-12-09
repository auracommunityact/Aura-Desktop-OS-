package com.example.win10.ui.shell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.win10.model.PointerState
import com.example.win10.model.TouchpadSettings
import com.example.win10.theme.CorexPalette

/**
 * Full-Screen Virtual Touchpad surface for COREX DESKTOP.
 *
 * CRITICAL ARCHITECTURAL DESIGN:
 * - 100% opaque full-screen matte laptop trackpad UI — completely hides the COREX desktop
 *   wallpaper, icons, windows, and taskbar underneath WITHOUT unmounting, closing, or reloading
 *   any running COREX application or browser session.
 * - Intentionally attaches ZERO pointerInput / clickable modifiers to its backdrop so that
 *   synthesized COREX desktop pointer events (TOOL_TYPE_MOUSE) pass straight through Compose's
 *   hit-tester into the real COREX desktop controls underneath, while all raw finger touches
 *   (PointerType.Touch) are intercepted at the parent shell on PointerEventPass.Initial.
 * - Exposes exact root bounds for the unobtrusive Exit Touchpad button and optional Left/Right
 *   click pad buttons so raw finger taps on those controls are handled cleanly without interfering
 *   with mouse event dispatch.
 */
@Composable
fun CorexFullScreenTouchpadOverlay(
    pointerState: PointerState,
    touchpadSettings: TouchpadSettings,
    activeTouchPoints: List<Offset>,
    activeGestureBadge: String,
    leftButtonPressed: Boolean,
    rightButtonPressed: Boolean,
    exitButtonPressed: Boolean,
    onExitBoundsChanged: (Rect) -> Unit,
    onLeftButtonBoundsChanged: (Rect) -> Unit,
    onRightButtonBoundsChanged: (Rect) -> Unit
) {
    val bgTop = Color(0xFF0A0D13)
    val bgCenter = Color(0xFF121722)
    val bgBottom = Color(0xFF080A0F)
    val padSurface = Color(0xFF141A26)
    val hairlineBorder = if (pointerState.isDragging) {
        CorexPalette.ElectricCyan.copy(alpha = 0.72f)
    } else {
        Color(0xFF283247)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(9000f)
            .background(
                Brush.verticalGradient(
                    colors = listOf(bgTop, bgCenter, bgBottom)
                )
            )
            .testTag("corex_fullscreen_touchpad_surface")
    ) {
        // Capacitive tactile micro-dot matrix + live finger touch halos (pure visual Canvas, zero pointer interception)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val spacing = 30.dp.toPx()
            val dotRadius = 0.9.dp.toPx()
            val dotColor = Color(0xFF2B3750).copy(alpha = 0.34f)

            var y = spacing
            while (y < size.height - spacing * 0.5f) {
                var x = spacing
                while (x < size.width - spacing * 0.5f) {
                    drawCircle(color = dotColor, radius = dotRadius, center = Offset(x, y))
                    x += spacing
                }
                y += spacing
            }

            // Subtle precision trackpad bezel inset
            val inset = 12.dp.toPx()
            drawRoundRect(
                color = hairlineBorder.copy(alpha = if (pointerState.isDragging) 0.75f else 0.45f),
                topLeft = Offset(inset, inset),
                size = Size((size.width - inset * 2f).coerceAtLeast(1f), (size.height - inset * 2f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                style = Stroke(width = if (pointerState.isDragging) 1.8.dp.toPx() else 1.dp.toPx())
            )

            // Subtle center orientation watermark crosshairs
            val cx = size.width * 0.5f
            val cy = size.height * 0.48f
            val arm = 16.dp.toPx()
            val markColor = Color(0xFF3A4966).copy(alpha = 0.35f)
            drawLine(markColor, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeWidth = 1.dp.toPx())
            drawLine(markColor, Offset(cx, cy - arm), Offset(cx, cy + arm), strokeWidth = 1.dp.toPx())

            // Live tactile finger touch halos
            activeTouchPoints.forEach { pt ->
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CorexPalette.ElectricCyan.copy(alpha = 0.28f),
                            CorexPalette.CoreBlue.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = pt,
                        radius = 42.dp.toPx()
                    ),
                    radius = 42.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = CorexPalette.ElectricCyan.copy(alpha = 0.60f),
                    radius = 5.dp.toPx(),
                    center = pt
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Minimal Laptop Touchpad Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(padSurface.copy(alpha = 0.92f))
                            .border(1.dp, Color(0xFF28334A), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (pointerState.isDragging) Color(0xFF34D399) else CorexPalette.ElectricCyan
                                )
                        )
                        Icon(
                            imageVector = Icons.Filled.TouchApp,
                            contentDescription = null,
                            tint = CorexPalette.ElectricCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "COREX TOUCHPAD",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE2E8F0),
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.9.sp
                        )
                    }

                    // Active Gesture & Live Pointer Coordinate Micro-Pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF101520))
                            .border(
                                1.dp,
                                if (pointerState.isDragging || activeGestureBadge != "Ready") {
                                    CorexPalette.ElectricCyan.copy(alpha = 0.55f)
                                } else {
                                    Color(0xFF222B3E)
                                },
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (pointerState.isDragging) "Drag Active" else activeGestureBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (pointerState.isDragging) Color(0xFF34D399) else CorexPalette.ElectricCyan,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${pointerState.xPx.toInt()}, ${pointerState.yPx.toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF7B8AA8)
                        )
                    }
                }

                // Unobtrusive Exit Touchpad control (48.dp min touch target height)
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (exitButtonPressed) CorexPalette.CoreBlue.copy(alpha = 0.45f)
                            else Color(0xFF161D2B)
                        )
                        .border(
                            1.dp,
                            if (exitButtonPressed) CorexPalette.ElectricCyan else Color(0xFF33415C),
                            RoundedCornerShape(12.dp)
                        )
                        .onGloballyPositioned { coords ->
                            onExitBoundsChanged(coords.boundsInRoot())
                        }
                        .padding(horizontal = 14.dp)
                        .testTag("touchpad_exit_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FullscreenExit,
                        contentDescription = "Exit Touchpad",
                        tint = Color(0xFFE2E8F0),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Exit Touchpad",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFF1F5F9),
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Expansive Center Touch Surface Hint (ultra-subtle matte engraving)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "COREX DESKTOP",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF33415C).copy(alpha = 0.60f),
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.4.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "1-finger move • Tap click • 2-finger tap right-click • 2-finger swipe scroll • Double-tap & hold drag",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF475569).copy(alpha = 0.72f)
                )
            }

            // Optional Laptop-Style Physical Left & Right Click Pad Buttons
            if (touchpadSettings.showClickButtons) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF121824))
                        .border(1.dp, Color(0xFF28344B), RoundedCornerShape(14.dp)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Click Button (tap = Left Click, hold + slide = Drag)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(
                                if (leftButtonPressed) CorexPalette.CoreBlue.copy(alpha = 0.35f)
                                else Color.Transparent
                            )
                            .onGloballyPositioned { coords ->
                                onLeftButtonBoundsChanged(coords.boundsInRoot())
                            }
                            .testTag("touchpad_left_click_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (leftButtonPressed) "LEFT CLICK (HELD)" else "Left Click",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (leftButtonPressed) CorexPalette.ElectricCyan else Color(0xFF94A3B8),
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Precision center divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight(0.62f)
                            .background(Color(0xFF2B3852))
                    )

                    // Right Click Button
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(
                                if (rightButtonPressed) CorexPalette.ElectricCyan.copy(alpha = 0.28f)
                                else Color.Transparent
                            )
                            .onGloballyPositioned { coords ->
                                onRightButtonBoundsChanged(coords.boundsInRoot())
                            }
                            .testTag("touchpad_right_click_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Right Click",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (rightButtonPressed) CorexPalette.ElectricCyan else Color(0xFF94A3B8),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                // Report empty bounds when buttons are hidden so no stale hit-rects remain
                Box(
                    modifier = Modifier
                        .size(0.dp)
                        .onGloballyPositioned {
                            onLeftButtonBoundsChanged(Rect.Zero)
                            onRightButtonBoundsChanged(Rect.Zero)
                        }
                )
            }
        }
    }
}
