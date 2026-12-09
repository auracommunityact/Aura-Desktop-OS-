package com.example.win10.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.win10.model.PersonalizationState
import com.example.win10.theme.CorexPalette
import com.example.win10.theme.LocalWin10Colors
import com.example.win10.viewmodel.Win10DesktopViewModel
import java.util.Locale

/**
 * Dedicated Touchpad Settings panel inside COREX Settings.
 *
 * Configures and persists all Full-Screen Virtual Touchpad parameters:
 * - Pointer speed & sensitivity
 * - Tap-to-click, Double-tap-to-click, Right-click gesture, Drag-and-drop gesture
 * - Two-finger scrolling, Natural scrolling, Pinch-to-zoom
 * - Optional laptop-style Left / Right click buttons
 * - Clear Android event-scope distinction (COREX internal pointer events vs Android OS mouse events)
 */
@Composable
fun CorexTouchpadSettingsPanel(
    viewModel: Win10DesktopViewModel,
    personalization: PersonalizationState
) {
    val winColors = LocalWin10Colors.current
    val ts = personalization.touchpadSettings

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Launch & Overview Banner
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowSurface)
                .border(1.dp, CorexPalette.CoreBlue.copy(alpha = 0.55f))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.TouchApp,
                    contentDescription = null,
                    tint = CorexPalette.ElectricCyan,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Full-Screen Virtual Touchpad",
                        style = MaterialTheme.typography.titleMedium,
                        color = winColors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Turns your entire mobile screen into a precision laptop trackpad while keeping every running COREX window, tab, and file session intact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = winColors.textSecondary
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { viewModel.enterFullScreenTouchpad() },
                    modifier = Modifier.testTag("settings_launch_fullscreen_touchpad")
                ) {
                    Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Activate Full-Screen Touchpad")
                }
                OutlinedButton(
                    onClick = { viewModel.restoreDefaultTouchpadSettings() },
                    modifier = Modifier.testTag("settings_touchpad_restore_defaults")
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore Defaults")
                }
            }
        }

        // Section 1: Pointer Speed & Sensitivity
        TouchpadSectionCard(title = "A. Pointer Speed & Sensitivity") {
            Text(
                "Pointer Speed: ${String.format(Locale.US, "%.2fx", ts.pointerSpeed)}",
                style = MaterialTheme.typography.bodySmall,
                color = winColors.textPrimary,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = ts.pointerSpeed,
                onValueChange = { v -> viewModel.updateTouchpadSettings { it.copy(pointerSpeed = v) } },
                valueRange = 0.50f..2.50f,
                modifier = Modifier.testTag("touchpad_speed_slider")
            )

            Text(
                "Touchpad Sensitivity: ${String.format(Locale.US, "%.2fx", ts.sensitivity)}",
                style = MaterialTheme.typography.bodySmall,
                color = winColors.textPrimary,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = ts.sensitivity,
                onValueChange = { v -> viewModel.updateTouchpadSettings { it.copy(sensitivity = v) } },
                valueRange = 0.25f..3.00f,
                modifier = Modifier.testTag("touchpad_sensitivity_slider")
            )
        }

        // Section 2: Taps & Clicks
        TouchpadSectionCard(title = "B. Taps, Clicks & Dragging") {
            TouchpadToggleRow(
                title = "Tap-to-Click",
                subtitle = "Single tap anywhere on the touchpad performs a Left Click",
                checked = ts.tapToClickEnabled,
                testTag = "touchpad_toggle_tap_to_click",
                onCheckedChange = { enabled -> viewModel.updateTouchpadSettings { it.copy(tapToClickEnabled = enabled) } }
            )
            HorizontalDivider(color = winColors.divider)
            TouchpadToggleRow(
                title = "Double-Tap-to-Click",
                subtitle = "Quick double tap performs a Double Click to open desktop icons & files",
                checked = ts.doubleTapToClickEnabled,
                testTag = "touchpad_toggle_double_tap",
                onCheckedChange = { enabled -> viewModel.updateTouchpadSettings { it.copy(doubleTapToClickEnabled = enabled) } }
            )
            HorizontalDivider(color = winColors.divider)
            TouchpadToggleRow(
                title = "Right-Click Gesture (Two-Finger Tap)",
                subtitle = "Tap with two fingers simultaneously to open context menus",
                checked = ts.rightClickGestureEnabled,
                testTag = "touchpad_toggle_right_click",
                onCheckedChange = { enabled -> viewModel.updateTouchpadSettings { it.copy(rightClickGestureEnabled = enabled) } }
            )
            HorizontalDivider(color = winColors.divider)
            TouchpadToggleRow(
                title = "Drag-and-Drop Gesture (Double-Tap & Hold)",
                subtitle = "Double tap, hold on the second tap, and slide to move windows, resize edges, or drag files",
                checked = ts.dragAndDropGestureEnabled,
                testTag = "touchpad_toggle_drag_and_drop",
                onCheckedChange = { enabled -> viewModel.updateTouchpadSettings { it.copy(dragAndDropGestureEnabled = enabled) } }
            )
        }

        // Section 3: Scrolling & Zoom
        TouchpadSectionCard(title = "C. Scrolling & Zoom") {
            TouchpadToggleRow(
                title = "Two-Finger Scrolling",
                subtitle = "Swipe vertically or horizontally with two fingers to scroll windows and pages",
                checked = ts.twoFingerScrollingEnabled,
                testTag = "touchpad_toggle_two_finger_scroll",
                onCheckedChange = { enabled -> viewModel.updateTouchpadSettings { it.copy(twoFingerScrollingEnabled = enabled) } }
            )
            HorizontalDivider(color = winColors.divider)
            TouchpadToggleRow(
                title = "Natural Scrolling",
                subtitle = "Content moves in the same direction as your fingers (inverted from traditional wheel scroll)",
                checked = ts.naturalScrollingEnabled,
                testTag = "touchpad_toggle_natural_scroll",
                onCheckedChange = { enabled -> viewModel.updateTouchpadSettings { it.copy(naturalScrollingEnabled = enabled) } }
            )
            HorizontalDivider(color = winColors.divider)
            TouchpadToggleRow(
                title = "Pinch-to-Zoom",
                subtitle = "Pinch in or out with two fingers to zoom in supported COREX apps (Photos, COREX Browser)",
                checked = ts.pinchToZoomEnabled,
                testTag = "touchpad_toggle_pinch_zoom",
                onCheckedChange = { enabled -> viewModel.updateTouchpadSettings { it.copy(pinchToZoomEnabled = enabled) } }
            )
        }

        // Section 4: Touchpad Controls
        TouchpadSectionCard(title = "D. Touchpad Hardware-Style Buttons") {
            TouchpadToggleRow(
                title = "Show Left & Right Click Buttons",
                subtitle = "Display optional matte Left Click (supports hold-and-slide drag) and Right Click buttons at the bottom of the touchpad",
                checked = ts.showClickButtons,
                testTag = "touchpad_toggle_click_buttons",
                onCheckedChange = { enabled -> viewModel.updateTouchpadSettings { it.copy(showClickButtons = enabled) } }
            )
        }

        // Section 5: Android Compatibility & Event Scope Distinction
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowSurfaceAlt)
                .border(1.dp, winColors.divider)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = CorexPalette.ElectricCyan, modifier = Modifier.size(16.dp))
                Text(
                    "Android Input Scope & Compatibility",
                    style = MaterialTheme.typography.labelLarge,
                    color = winColors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                "• COREX Desktop Pointer Events: Virtual Touchpad movements, clicks, drags, scrolls, and zoom are dispatched internally as mouse events directly to COREX's desktop windows, icons, taskbar, and integrated apps.",
                style = MaterialTheme.typography.labelSmall,
                color = winColors.textSecondary
            )
            Text(
                "• Native Android System Mouse Events: Standard Android security isolates each app; simulated touchpad pointer events control the COREX Desktop environment and do not inject OS-wide mouse clicks into external Android apps.",
                style = MaterialTheme.typography.labelSmall,
                color = winColors.textSecondary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun TouchpadSectionCard(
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
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = CorexPalette.ElectricCyan,
            fontWeight = FontWeight.SemiBold
        )
        content()
    }
}

@Composable
private fun TouchpadToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val winColors = LocalWin10Colors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
