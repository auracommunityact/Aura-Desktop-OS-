package com.example.win10.ui.apps

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.win10.manager.CorexKeyboardShortcuts
import com.example.win10.model.CursorShape
import com.example.win10.model.LeftClickBehavior
import com.example.win10.model.PersonalizationState
import com.example.win10.model.PointerColorPreset
import com.example.win10.model.PointerShapeOption
import com.example.win10.theme.CorexPalette
import com.example.win10.theme.LocalWin10Colors
import com.example.win10.ui.shell.CorexCursorGraphic
import com.example.win10.ui.shell.CorexPointerSizing
import com.example.win10.viewmodel.Win10DesktopViewModel
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Windows 10-inspired Mouse, Pointer, Gesture & Scroll Settings interface for COREX Desktop.
 *
 * Includes:
 * - Real-time Live Cursor Preview Stage (uses the identical CorexCursorGraphic renderer as the desktop cursor)
 * - Section A: Pointer (1%-100% size, color presets + custom RGB, all 14 cursor shapes, outline, shadow)
 * - Section B: Movement (sensitivity, speed, acceleration)
 * - Section C: Gestures (left-click behavior, right-click gesture, scroll gesture, double-click speed, drag sensitivity)
 * - Section D: Scrolling (vertical scroll speed, horizontal scroll support, scroll direction)
 * - Restore Defaults button & Hardware Mouse / Keyboard diagnostics
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CorexMouseSettingsPanel(
    viewModel: Win10DesktopViewModel,
    personalization: PersonalizationState
) {
    val winColors = LocalWin10Colors.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val hwKeyboardConnected = CorexKeyboardShortcuts.isHardwareKeyboardConnected(configuration)
    val ps = personalization.pointerSettings

    var previewOverrideShape by remember { mutableStateOf<PointerShapeOption?>(null) }
    val activePreviewShape = previewOverrideShape ?: ps.pointerShape
    val previewSizePx = CorexPointerSizing.computeCursorSizePx(
        sizePercent = ps.pointerSizePercent,
        density = density.density,
        displayScale = personalization.displayScale,
        shape = activePreviewShape
    )
    val previewPadPx = if (previewSizePx <= 3f) 2f else (previewSizePx * 0.18f).coerceIn(2f, 8f)
    val previewBoxDp = with(density) { (previewSizePx + previewPadPx * 2f).toDp() }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // LIVE CURSOR PREVIEW STAGE
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CorexPalette.MidnightBlack)
                .border(1.dp, CorexPalette.CoreBlue.copy(alpha = 0.65f))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        "Live Cursor Preview",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        "${activePreviewShape.label} • Size ${ps.pointerSizePercent}% (${previewSizePx.roundToInt()} px) • Real renderer",
                        style = MaterialTheme.typography.labelSmall,
                        color = CorexPalette.Silver
                    )
                }
                if (previewOverrideShape != null) {
                    OutlinedButton(onClick = { previewOverrideShape = null }) {
                        Text("Show Selected", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Dual dark/light preview canvas with Capital Letter "A" reference
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(94.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.16f)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Dark desktop preview half
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(94.dp)
                        .background(Color(0xFF14213D))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(56.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CorexCursorGraphic(
                                shape = activePreviewShape,
                                settings = ps,
                                cursorSizePx = previewSizePx,
                                shadowPadPx = previewPadPx,
                                modifier = Modifier.size(previewBoxDp).testTag("live_cursor_preview_dark")
                            )
                        }
                        // Capital-letter reference height for 100% calibration
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "A",
                                fontSize = (36f * personalization.displayScale).sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.55f)
                            )
                            Text(
                                text = "Cap Ref",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.45f)
                            )
                        }
                    }
                }

                // Light window preview half (verifies outline, shadow, and inverted contrast)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(94.dp)
                        .background(Color(0xFFF1F5F9))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier.size(56.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CorexCursorGraphic(
                            shape = activePreviewShape,
                            settings = ps,
                            cursorSizePx = previewSizePx,
                            shadowPadPx = previewPadPx,
                            modifier = Modifier.size(previewBoxDp).testTag("live_cursor_preview_light")
                        )
                    }
                }
            }

            // Interactive Automatic State Test Strip (hover changes the REAL desktop cursor too!)
            Text(
                "Test Automatic Context States (hover or tap):",
                style = MaterialTheme.typography.labelSmall,
                color = CorexPalette.Silver
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val testStates = listOf(
                    "Link (Hand)" to (PointerShapeOption.HAND to CursorShape.HAND),
                    "Text (I-Beam)" to (PointerShapeOption.TEXT_IBEAM to CursorShape.TEXT_IBEAM),
                    "Move" to (PointerShapeOption.MOVE to CursorShape.MOVE),
                    "Resize ↔" to (PointerShapeOption.RESIZE_EW to CursorShape.RESIZE_EW),
                    "Resize ↕" to (PointerShapeOption.RESIZE_NS to CursorShape.RESIZE_NS),
                    "Resize ⤢" to (PointerShapeOption.RESIZE_DIAGONAL to CursorShape.RESIZE_NWSE),
                    "Busy" to (PointerShapeOption.BUSY to CursorShape.LOADING)
                )
                testStates.forEach { (label, pair) ->
                    val (optShape, liveShape) = pair
                    Box(
                        modifier = Modifier
                            .background(
                                if (previewOverrideShape == optShape) CorexPalette.CoreBlue else Color(0xFF1D2433)
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.18f))
                            .pointerInput(liveShape) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        if (ev.type == PointerEventType.Enter) {
                                            viewModel.pointerManager.setShape(liveShape)
                                        } else if (ev.type == PointerEventType.Exit) {
                                            viewModel.pointerManager.setShape(CursorShape.ARROW)
                                        }
                                    }
                                }
                            }
                            .clickable {
                                previewOverrideShape = if (previewOverrideShape == optShape) null else optShape
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
        }

        // Core Enable Toggles
        MouseSectionCard(title = "Direct-Touch Desktop Arrow Cursor Engine") {
            MouseSwitchRow(
                label = "Direct-Touch Desktop Arrow Cursor Mode (No floating ball)",
                checked = ps.touchPointerModeEnabled,
                testTag = "mouse_touch_pointer_toggle"
            ) { enabled ->
                viewModel.updatePointerSettings { it.copy(touchPointerModeEnabled = enabled) }
            }
            MouseSwitchRow(
                label = "Show Desktop Arrow Cursor",
                checked = personalization.pointerEnabled,
                testTag = "mouse_show_cursor_toggle"
            ) { enabled ->
                viewModel.pointerManager.setEnabled(enabled)
                scope.launch {
                    viewModel.themeManager.update {
                        it.copy(
                            pointerEnabled = enabled,
                            pointerSettings = it.pointerSettings.copy(
                                touchPointerModeEnabled = if (!enabled) false else it.pointerSettings.touchPointerModeEnabled
                            )
                        )
                    }
                }
            }
        }

        // SECTION A: POINTER (Size 1%-100%, Color, Shape (14), Outline, Shadow)
        MouseSectionCard(title = "A. Pointer Appearance & Size") {
            val sizeDesc = when {
                ps.pointerSizePercent <= 1 -> "1% (Point / ~1 px)"
                ps.pointerSizePercent <= 12 -> "${ps.pointerSizePercent}% (Very Small)"
                ps.pointerSizePercent <= 30 -> "${ps.pointerSizePercent}% (Small)"
                ps.pointerSizePercent <= 60 -> "${ps.pointerSizePercent}% (Medium)"
                ps.pointerSizePercent <= 85 -> "${ps.pointerSizePercent}% (Large)"
                else -> "${ps.pointerSizePercent}% (Capital Letter Height)"
            }
            MouseSliderRow(
                title = "Pointer Size (1% – 100%)",
                valueLabel = sizeDesc,
                value = ps.pointerSizePercent.toFloat(),
                valueRange = 1f..100f,
                testTag = "pointer_size_percent_slider",
                onValueChange = { v ->
                    viewModel.updatePointerSettings { it.copy(pointerSizePercent = v.roundToInt().coerceIn(1, 100)) }
                }
            )

            // Quick benchmark size presets (1%, 10%, 25%, 50%, 75%, 100%)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(1, 10, 25, 50, 75, 100).forEach { pct ->
                    val active = ps.pointerSizePercent == pct
                    OutlinedButton(
                        onClick = { viewModel.updatePointerSettings { it.copy(pointerSizePercent = pct) } },
                        modifier = Modifier.testTag("pointer_size_preset_$pct")
                    ) {
                        Text(if (active) "✓ $pct%" else "$pct%", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            HorizontalDivider(color = winColors.divider)

            // Pointer Color Presets + Custom RGB
            Text("Pointer Color", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PointerColorPreset.entries.forEach { preset ->
                    val active = ps.pointerColorPreset == preset
                    val swatchColor = preset.toColor(ps.customPointerColorArgb)
                    Row(
                        modifier = Modifier
                            .background(if (active) winColors.accent.copy(alpha = 0.22f) else winColors.windowSurfaceAlt)
                            .border(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) winColors.accent else winColors.divider
                            )
                            .clickable {
                                viewModel.updatePointerSettings { current ->
                                    // If user was on forced BLACK_ARROW / WHITE_ARROW, switch to WINDOWS_ARROW so color shows immediately
                                    val nextShape = if (current.pointerShape == PointerShapeOption.BLACK_ARROW ||
                                        current.pointerShape == PointerShapeOption.WHITE_ARROW
                                    ) PointerShapeOption.WINDOWS_ARROW else current.pointerShape
                                    current.copy(pointerColorPreset = preset, pointerShape = nextShape)
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("pointer_color_${preset.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(1.dp, Color.Gray, CircleShape)
                        )
                        Text(preset.label, style = MaterialTheme.typography.labelSmall, color = winColors.textPrimary)
                    }
                }
            }

            if (ps.pointerColorPreset == PointerColorPreset.CUSTOM) {
                val currentColor = Color(ps.customPointerColorArgb)
                val r = (currentColor.red * 255).roundToInt()
                val g = (currentColor.green * 255).roundToInt()
                val b = (currentColor.blue * 255).roundToInt()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(winColors.windowSurfaceAlt)
                        .border(1.dp, winColors.divider)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "Custom Pointer RGB (#${String.format(Locale.US, "%02X%02X%02X", r, g, b)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = winColors.textPrimary
                    )
                    RgbChannelSlider("R", r, Color(0xFFEF4444)) { nr ->
                        val nextArgb = Color(nr / 255f, g / 255f, b / 255f, 1f).toArgb().toLong() and 0xFFFFFFFFL
                        viewModel.updatePointerSettings { it.copy(customPointerColorArgb = nextArgb) }
                    }
                    RgbChannelSlider("G", g, Color(0xFF22C55E)) { ng ->
                        val nextArgb = Color(r / 255f, ng / 255f, b / 255f, 1f).toArgb().toLong() and 0xFFFFFFFFL
                        viewModel.updatePointerSettings { it.copy(customPointerColorArgb = nextArgb) }
                    }
                    RgbChannelSlider("B", b, Color(0xFF3B82F6)) { nb ->
                        val nextArgb = Color(r / 255f, g / 255f, nb / 255f, 1f).toArgb().toLong() and 0xFFFFFFFFL
                        viewModel.updatePointerSettings { it.copy(customPointerColorArgb = nextArgb) }
                    }
                }
            }

            MouseSwitchRow(
                label = "Pointer Outline (Contrasting border for visibility)",
                checked = ps.pointerOutlineEnabled,
                testTag = "pointer_outline_toggle"
            ) { enabled ->
                viewModel.updatePointerSettings { it.copy(pointerOutlineEnabled = enabled) }
            }
            MouseSwitchRow(
                label = "Pointer Drop Shadow (Windows 10 depth shadow)",
                checked = ps.pointerShadowEnabled,
                testTag = "pointer_shadow_toggle"
            ) { enabled ->
                viewModel.updatePointerSettings { it.copy(pointerShadowEnabled = enabled) }
            }

            HorizontalDivider(color = winColors.divider)

            // Cursor Appearance — ALL 14 Pointer Shapes
            Text(
                "Cursor Appearance — Pointer Shapes (14 Styles)",
                style = MaterialTheme.typography.labelLarge,
                color = winColors.textPrimary
            )
            Text(
                "Select your primary cursor style. Interactive states (Hand, I-Beam, Resize, Move, Busy) also activate automatically across COREX.",
                style = MaterialTheme.typography.labelSmall,
                color = winColors.textSecondary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PointerShapeOption.entries.forEach { shapeOpt ->
                    val selected = ps.pointerShape == shapeOpt
                    Row(
                        modifier = Modifier
                            .width(176.dp)
                            .background(if (selected) winColors.accent.copy(alpha = 0.22f) else winColors.windowSurfaceAlt)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) winColors.accent else winColors.divider
                            )
                            .clickable {
                                previewOverrideShape = null
                                viewModel.updatePointerSettings { current ->
                                    val nextColor = when (shapeOpt) {
                                        PointerShapeOption.BLACK_ARROW -> PointerColorPreset.BLACK
                                        PointerShapeOption.WHITE_ARROW -> PointerColorPreset.WHITE
                                        else -> current.pointerColorPreset
                                    }
                                    current.copy(pointerShape = shapeOpt, pointerColorPreset = nextColor)
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                            .testTag("pointer_shape_${shapeOpt.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(Color(0xFF182235))
                                .border(1.dp, Color.White.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CorexCursorGraphic(
                                shape = shapeOpt,
                                settings = ps.copy(pointerSizePercent = 55),
                                cursorSizePx = with(density) { 18.dp.toPx() },
                                shadowPadPx = 3f,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = shapeOpt.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = winColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = shapeOpt.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = winColors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // SECTION B: MOVEMENT
        MouseSectionCard(title = "B. Movement") {
            MouseSliderRow(
                title = "Cursor Sensitivity",
                valueLabel = String.format(Locale.US, "%.2fx", ps.cursorSensitivity),
                value = ps.cursorSensitivity,
                valueRange = 0.25f..3.0f,
                testTag = "pointer_sensitivity_slider",
                onValueChange = { v -> viewModel.updatePointerSettings { it.copy(cursorSensitivity = v) } }
            )
            MouseSliderRow(
                title = "Pointer Speed",
                valueLabel = String.format(Locale.US, "%.2fx", ps.pointerSpeed),
                value = ps.pointerSpeed,
                valueRange = 0.5f..2.5f,
                testTag = "pointer_speed_slider",
                onValueChange = { v -> viewModel.updatePointerSettings { it.copy(pointerSpeed = v) } }
            )
            MouseSwitchRow(
                label = "Enhance Pointer Precision (Pointer Acceleration)",
                checked = ps.pointerAcceleration,
                testTag = "pointer_acceleration_toggle"
            ) { enabled ->
                viewModel.updatePointerSettings { it.copy(pointerAcceleration = enabled) }
            }
        }

        // SECTION C: GESTURES
        MouseSectionCard(title = "C. Gestures") {
            Text("Left-Click Behavior", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LeftClickBehavior.entries.forEach { behavior ->
                    val active = ps.leftClickBehavior == behavior
                    OutlinedButton(
                        onClick = { viewModel.updatePointerSettings { it.copy(leftClickBehavior = behavior) } },
                        modifier = Modifier.testTag("left_click_behavior_${behavior.id}")
                    ) {
                        Text(if (active) "✓ ${behavior.label}" else behavior.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            MouseSwitchRow(
                label = "Right-Click Gesture (Hold 1st finger + tap 2nd finger)",
                checked = ps.rightClickGestureEnabled,
                testTag = "right_click_gesture_toggle"
            ) { enabled ->
                viewModel.updatePointerSettings { it.copy(rightClickGestureEnabled = enabled) }
            }
            MouseSwitchRow(
                label = "Scroll Gesture (Hold 1st finger + drag 2nd finger)",
                checked = ps.scrollGestureEnabled,
                testTag = "scroll_gesture_toggle"
            ) { enabled ->
                viewModel.updatePointerSettings { it.copy(scrollGestureEnabled = enabled) }
            }
            MouseSliderRow(
                title = "Double-Click Speed",
                valueLabel = "${ps.doubleClickSpeedMs} ms",
                value = ps.doubleClickSpeedMs.toFloat(),
                valueRange = 180f..500f,
                testTag = "double_click_speed_slider",
                onValueChange = { v -> viewModel.updatePointerSettings { it.copy(doubleClickSpeedMs = v.toLong()) } }
            )
            MouseSliderRow(
                title = "Drag Sensitivity (Press-and-hold grab responsiveness)",
                valueLabel = String.format(Locale.US, "%.2fx", ps.dragSensitivity),
                value = ps.dragSensitivity,
                valueRange = 0.5f..2.0f,
                testTag = "drag_sensitivity_slider",
                onValueChange = { v ->
                    viewModel.updatePointerSettings { it.copy(dragSensitivity = v, gestureSensitivity = v) }
                }
            )
        }

        // SECTION D: SCROLLING
        MouseSectionCard(title = "D. Scrolling") {
            MouseSliderRow(
                title = "Vertical Scroll Speed",
                valueLabel = String.format(Locale.US, "%.2fx", ps.scrollSpeed),
                value = ps.scrollSpeed,
                valueRange = 0.5f..3.0f,
                testTag = "scroll_speed_slider",
                onValueChange = { v -> viewModel.updatePointerSettings { it.copy(scrollSpeed = v) } }
            )
            MouseSwitchRow(
                label = "Horizontal Scroll Support",
                checked = ps.horizontalScrollEnabled,
                testTag = "horizontal_scroll_toggle"
            ) { enabled ->
                viewModel.updatePointerSettings { it.copy(horizontalScrollEnabled = enabled) }
            }
            MouseSwitchRow(
                label = "Scroll Direction: ${if (ps.naturalScrollDirection) "Natural (Reversed)" else "Standard PC"}",
                checked = ps.naturalScrollDirection,
                testTag = "scroll_direction_toggle"
            ) { natural ->
                viewModel.updatePointerSettings { it.copy(naturalScrollDirection = natural) }
            }
        }

        // Restore Defaults & Hardware Peripherals
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    previewOverrideShape = null
                    viewModel.restoreDefaultPointerSettings()
                },
                modifier = Modifier.testTag("pointer_restore_defaults_button")
            ) {
                Text("Restore Defaults")
            }
            OutlinedButton(onClick = { viewModel.notificationManager.openAndroidSystemSetting(Settings.ACTION_BLUETOOTH_SETTINGS) }) {
                Text("Bluetooth Mouse / Keyboard")
            }
        }

        Text(
            "Hardware Keyboard: " + if (hwKeyboardConnected) {
                "Connected (Virtual keyboard auto-hidden)"
            } else {
                "Not detected (On-screen keyboard available)"
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (hwKeyboardConnected) Color(0xFF4ADE80) else winColors.textSecondary
        )
    }
}

@Composable
private fun MouseSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val winColors = LocalWin10Colors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(winColors.windowSurface)
            .border(1.dp, winColors.divider)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = winColors.textPrimary)
        content()
    }
}

@Composable
private fun MouseSwitchRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val winColors = LocalWin10Colors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = winColors.textPrimary,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun MouseSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    val winColors = LocalWin10Colors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = CorexPalette.ElectricCyan)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun RgbChannelSlider(
    channel: String,
    value: Int,
    tint: Color,
    onChange: (Int) -> Unit
) {
    val winColors = LocalWin10Colors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(channel, style = MaterialTheme.typography.labelSmall, color = tint, modifier = Modifier.width(16.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f)
        )
        Text("$value", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.width(30.dp))
    }
}
