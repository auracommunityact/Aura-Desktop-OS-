package com.example.win10.ui.apps

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.win10.manager.ApplicationRegistry
import com.example.win10.manager.CorexKeyboardShortcuts
import com.example.win10.manager.FileSystemManager
import com.example.win10.model.CursorAppearance
import com.example.win10.model.PointerSettings
import com.example.win10.model.ScreenOrientationPref
import com.example.win10.model.TaskbarSearchMode
import com.example.win10.model.WallpaperFitMode
import com.example.win10.model.Win10AccentColor
import com.example.win10.model.Win10Wallpaper
import com.example.win10.theme.CorexPalette
import com.example.win10.theme.LocalWin10Colors
import com.example.win10.ui.shell.CorexBrandMark
import com.example.win10.ui.shell.UserAccountAvatar
import com.example.win10.ui.shell.Win10AppBadgeIcon
import com.example.win10.ui.shell.Win10WallpaperRenderer
import com.example.win10.viewmodel.Win10DesktopViewModel
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.TimeZone

enum class Win10SettingsCategory(val label: String, val icon: ImageVector) {
    SYSTEM("System", Icons.Filled.Computer),
    DEVICES("Mouse, Pointer & Keyboard", Icons.Filled.Devices),
    NETWORK("Network & Internet", Icons.Filled.Wifi),
    PERSONALIZATION("Personalization", Icons.Filled.Brush),
    APPS("Apps", Icons.Filled.Apps),
    ACCOUNTS("Accounts", Icons.Filled.Person),
    TIME_LANGUAGE("Time & Language", Icons.Filled.Language),
    GAMING("Gaming & Focus", Icons.Filled.SportsEsports),
    EASE_OF_ACCESS("Ease of Access", Icons.Filled.AccessibilityNew),
    PRIVACY("Privacy", Icons.Filled.Lock),
    UPDATE_SECURITY("About COREX", Icons.Filled.Info)
}

@Composable
fun SettingsApp(
    viewModel: Win10DesktopViewModel,
    initialCategoryRaw: String?,
    onRequestCustomWallpaper: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val personalization by viewModel.themeManager.state.collectAsState()
    val accountState by viewModel.accountManager.state.collectAsState()
    val telemetry by viewModel.notificationManager.telemetry.collectAsState()

    var selectedCategory by remember(initialCategoryRaw) {
        mutableStateOf(
            Win10SettingsCategory.entries.firstOrNull { it.name.equals(initialCategoryRaw, ignoreCase = true) }
                ?: Win10SettingsCategory.DEVICES
        )
    }

    Row(modifier = Modifier.fillMaxSize().background(winColors.windowBg)) {
        // Left category navigation
        LazyColumn(
            modifier = Modifier
                .width(214.dp)
                .fillMaxHeight()
                .background(winColors.windowSurface)
                .border(1.dp, winColors.divider)
                .padding(vertical = 8.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CorexBrandMark(size = 20.dp)
                    Text(
                        "COREX Settings",
                        style = MaterialTheme.typography.titleMedium,
                        color = winColors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            items(Win10SettingsCategory.entries) { cat ->
                val isSelected = cat == selectedCategory
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isSelected) winColors.selectionBg else Color.Transparent)
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("settings_cat_${cat.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        cat.icon,
                        contentDescription = cat.label,
                        tint = if (isSelected) CorexPalette.ElectricCyan else winColors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(cat.label, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                }
            }
        }

        // Right detail pane
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(selectedCategory.label, style = MaterialTheme.typography.headlineMedium, color = winColors.textPrimary)
            HorizontalDivider(color = winColors.divider)

            when (selectedCategory) {
                Win10SettingsCategory.SYSTEM -> {
                    SettingsBadgeHeader("COREX Display & Orientation", isAndroidNative = false)
                    Text("Display Scale: ${(personalization.displayScale * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                    Slider(
                        value = personalization.displayScale,
                        onValueChange = { v -> scope.launch { viewModel.themeManager.update { it.copy(displayScale = v) } } },
                        valueRange = 0.85f..1.35f
                    )
                    Text("Screen Orientation", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScreenOrientationPref.entries.forEach { pref ->
                            val active = personalization.orientationPref == pref
                            OutlinedButton(onClick = {
                                scope.launch { viewModel.themeManager.update { it.copy(orientationPref = pref) } }
                            }) {
                                Text(if (active) "✓ ${pref.label}" else pref.label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    SettingsBadgeHeader("Android Host Device Info", isAndroidNative = true)
                    Text("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})", style = MaterialTheme.typography.bodySmall, color = winColors.textSecondary)
                    Text("Storage: ${FileSystemManager.formatBytes(telemetry.internalFreeBytes)} free of ${FileSystemManager.formatBytes(telemetry.internalTotalBytes)}", style = MaterialTheme.typography.bodySmall, color = winColors.textSecondary)
                    Text("Memory: ${FileSystemManager.formatBytes(telemetry.availableRamBytes)} available of ${FileSystemManager.formatBytes(telemetry.totalRamBytes)}", style = MaterialTheme.typography.bodySmall, color = winColors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.notificationManager.openAndroidSystemSetting(Settings.ACTION_DISPLAY_SETTINGS) }) {
                            Text("Android Display Settings")
                        }
                        OutlinedButton(onClick = { viewModel.notificationManager.openAndroidSystemSetting(Settings.ACTION_SOUND_SETTINGS) }) {
                            Text("Android Sound Settings")
                        }
                    }
                }

                Win10SettingsCategory.DEVICES -> {
                    val ps = personalization.pointerSettings
                    val pointerState by viewModel.pointerManager.state.collectAsState()
                    val hwKeyboardConnected = CorexKeyboardShortcuts.isHardwareKeyboardConnected(configuration)

                    SettingsBadgeHeader("Direct-Touch Desktop Cursor & Pointer Settings", isAndroidNative = false)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(winColors.windowSurface)
                            .border(1.dp, CorexPalette.CoreBlue.copy(alpha = 0.6f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Multi-Touch Desktop Cursor Gestures", style = MaterialTheme.typography.labelLarge, color = CorexPalette.ElectricCyan)
                        Text("• 1-finger drag anywhere: Move arrow cursor smoothly", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
                        Text("• Single tap: Left click  •  2 quick taps: Double click", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
                        Text("• Hold Finger 1 + tap Finger 2: Right click (context menu)", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
                        Text("• Hold Finger 1 + slide Finger 2: Scroll vertically & horizontally", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
                        Text("• Press & hold + drag: Drag windows, resize edges, move desktop icons", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
                    }

                    SettingSwitchRow(
                        label = "Direct-Touch Desktop Arrow Cursor Mode",
                        checked = ps.touchPointerModeEnabled
                    ) { enabled ->
                        viewModel.updatePointerSettings { it.copy(touchPointerModeEnabled = enabled) }
                    }

                    SettingSwitchRow(
                        label = "Show Desktop Arrow Cursor",
                        checked = pointerState.enabled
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

                    // 1. Cursor Sensitivity (0.25x - 3.0x, default 1.0x)
                    PointerSliderSetting(
                        title = "Cursor Sensitivity",
                        valueLabel = String.format(Locale.US, "%.2fx", ps.cursorSensitivity),
                        value = ps.cursorSensitivity,
                        valueRange = 0.25f..3.0f,
                        testTag = "pointer_sensitivity_slider",
                        onValueChange = { v -> viewModel.updatePointerSettings { it.copy(cursorSensitivity = v) } }
                    )

                    // 2. Pointer Speed (0.5x - 2.5x)
                    PointerSliderSetting(
                        title = "Pointer Speed",
                        valueLabel = String.format(Locale.US, "%.2fx", ps.pointerSpeed),
                        value = ps.pointerSpeed,
                        valueRange = 0.5f..2.5f,
                        testTag = "pointer_speed_slider",
                        onValueChange = { v -> viewModel.updatePointerSettings { it.copy(pointerSpeed = v) } }
                    )

                    // 3. Cursor Size (0.8x - 2.0x)
                    PointerSliderSetting(
                        title = "Cursor Size",
                        valueLabel = "${(ps.cursorScale * 100).toInt()}%",
                        value = ps.cursorScale,
                        valueRange = 0.8f..2.0f,
                        testTag = "pointer_size_slider",
                        onValueChange = { v -> viewModel.updatePointerSettings { it.copy(cursorScale = v) } }
                    )

                    // 4. Cursor Appearance
                    Text("Cursor Appearance", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CursorAppearance.entries.forEach { appearance ->
                            val active = ps.cursorAppearance == appearance
                            OutlinedButton(
                                onClick = { viewModel.updatePointerSettings { it.copy(cursorAppearance = appearance) } },
                                modifier = Modifier.testTag("cursor_appearance_${appearance.id}")
                            ) {
                                Text(if (active) "✓ ${appearance.label}" else appearance.label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    // 5. Pointer Acceleration
                    SettingSwitchRow(
                        label = "Pointer Acceleration (Dynamic precision & fast sweep)",
                        checked = ps.pointerAcceleration
                    ) { enabled ->
                        viewModel.updatePointerSettings { it.copy(pointerAcceleration = enabled) }
                    }

                    // 6. Gesture Sensitivity
                    PointerSliderSetting(
                        title = "Gesture Sensitivity",
                        valueLabel = String.format(Locale.US, "%.2fx", ps.gestureSensitivity),
                        value = ps.gestureSensitivity,
                        valueRange = 0.5f..2.0f,
                        testTag = "gesture_sensitivity_slider",
                        onValueChange = { v -> viewModel.updatePointerSettings { it.copy(gestureSensitivity = v) } }
                    )

                    // 7. Scroll Speed
                    PointerSliderSetting(
                        title = "Scroll Speed",
                        valueLabel = String.format(Locale.US, "%.2fx", ps.scrollSpeed),
                        value = ps.scrollSpeed,
                        valueRange = 0.5f..3.0f,
                        testTag = "scroll_speed_slider",
                        onValueChange = { v -> viewModel.updatePointerSettings { it.copy(scrollSpeed = v) } }
                    )

                    // 8. Double-Click Speed (180ms - 500ms)
                    PointerSliderSetting(
                        title = "Double-Click Speed Window",
                        valueLabel = "${ps.doubleClickSpeedMs} ms",
                        value = ps.doubleClickSpeedMs.toFloat(),
                        valueRange = 180f..500f,
                        testTag = "double_click_speed_slider",
                        onValueChange = { v -> viewModel.updatePointerSettings { it.copy(doubleClickSpeedMs = v.toLong()) } }
                    )

                    OutlinedButton(
                        onClick = {
                            viewModel.updatePointerSettings { PointerSettings() }
                            viewModel.showToast("Pointer & gesture settings reset to defaults")
                        },
                        modifier = Modifier.testTag("pointer_reset_defaults")
                    ) {
                        Text("Reset Pointer Settings to Default")
                    }

                    HorizontalDivider(color = winColors.divider)
                    SettingsBadgeHeader("Physical Mouse & Hardware Keyboard", isAndroidNative = true)
                    Text(
                        "Hardware Keyboard Status: " + if (hwKeyboardConnected) "Connected (Virtual keyboard auto-hidden)" else "Not detected (Virtual keyboard available)",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hwKeyboardConnected) Color(0xFF4ADE80) else winColors.textSecondary
                    )
                    Text(
                        "Supported Shortcuts: Alt+Tab, Alt+F4, Win+E, Win+D, Win+R, Win+I, Win+L, Ctrl+Shift+Esc, F5, F11, Ctrl+C/V/X/A/Z/S.",
                        style = MaterialTheme.typography.labelSmall,
                        color = winColors.textSecondary
                    )
                    OutlinedButton(onClick = { viewModel.notificationManager.openAndroidSystemSetting(Settings.ACTION_BLUETOOTH_SETTINGS) }) {
                        Text("Open Android Bluetooth Settings")
                    }
                }

                Win10SettingsCategory.NETWORK -> {
                    SettingsBadgeHeader("Android Network Status", isAndroidNative = true)
                    Text("Current Status: ${telemetry.networkLabel}", style = MaterialTheme.typography.titleMedium, color = CorexPalette.ElectricCyan)
                    Text("Android security policy requires system Settings to switch Wi-Fi networks or VPNs.", style = MaterialTheme.typography.bodySmall, color = winColors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.notificationManager.openAndroidSystemSetting(Settings.ACTION_WIFI_SETTINGS) }) {
                            Text("Android Wi-Fi Settings")
                        }
                        OutlinedButton(onClick = { viewModel.notificationManager.openAndroidSystemSetting(Settings.ACTION_WIRELESS_SETTINGS) }) {
                            Text("Network & VPN Settings")
                        }
                    }
                }

                Win10SettingsCategory.PERSONALIZATION -> {
                    SettingsBadgeHeader("COREX Theme, Accent & Wallpaper", isAndroidNative = false)
                    SettingSwitchRow("Dark Mode (COREX Midnight Black Theme)", personalization.isDarkMode) { dark ->
                        scope.launch { viewModel.themeManager.update { it.copy(isDarkMode = dark) } }
                    }
                    SettingSwitchRow("Show Desktop Icons", personalization.showDesktopIcons) { show ->
                        scope.launch { viewModel.themeManager.update { it.copy(showDesktopIcons = show) } }
                    }
                    SettingSwitchRow("Compact Taskbar", personalization.taskbarCompact) { compact ->
                        scope.launch { viewModel.themeManager.update { it.copy(taskbarCompact = compact) } }
                    }

                    Text("Accent Color", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Win10AccentColor.entries.forEach { colorOpt ->
                            val active = personalization.accentColor == colorOpt
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(colorOpt.toColor())
                                    .border(if (active) 3.dp else 1.dp, if (active) Color.White else Color.Black.copy(alpha = 0.4f))
                                    .clickable {
                                        scope.launch { viewModel.themeManager.update { it.copy(accentColor = colorOpt) } }
                                    }
                                    .testTag("settings_accent_${colorOpt.id}")
                            )
                        }
                    }

                    val stagedCustomUri by viewModel.stagedWallpaperUri.collectAsState()
                    var previewWallpaper by remember(personalization.wallpaper) { mutableStateOf(personalization.wallpaper) }
                    var previewFitMode by remember(personalization.wallpaperFitMode) { mutableStateOf(personalization.wallpaperFitMode) }
                    var previewCustomUri by remember(personalization.customWallpaperUri) { mutableStateOf(personalization.customWallpaperUri) }

                    LaunchedEffect(stagedCustomUri) {
                        if (!stagedCustomUri.isNullOrBlank()) {
                            previewCustomUri = stagedCustomUri
                            previewWallpaper = Win10Wallpaper.CUSTOM_URI
                        }
                    }

                    Text("Desktop Background Preview", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .border(2.dp, winColors.accent)
                            .testTag("wallpaper_preview_box")
                    ) {
                        Win10WallpaperRenderer(
                            wallpaper = previewWallpaper,
                            customWallpaperUri = previewCustomUri,
                            fitMode = previewFitMode,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(16.dp)
                                .background(CorexPalette.MidnightBlack.copy(alpha = 0.9f))
                        )
                        Text(
                            text = "${previewWallpaper.label} • ${previewFitMode.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .background(Color(0xB3000000))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Text("Built-in Wallpapers", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Win10Wallpaper.entries.filter { it != Win10Wallpaper.CUSTOM_URI }.forEach { wp ->
                            val active = previewWallpaper == wp
                            OutlinedButton(onClick = { previewWallpaper = wp }) {
                                Text(if (active) "✓ ${wp.label}" else wp.label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Text("Choose a Fit", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WallpaperFitMode.entries.forEach { mode ->
                            val active = previewFitMode == mode
                            OutlinedButton(
                                onClick = { previewFitMode = mode },
                                modifier = Modifier.testTag("wallpaper_fit_${mode.id}")
                            ) {
                                Text(if (active) "✓ ${mode.label}" else mode.label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onRequestCustomWallpaper,
                            modifier = Modifier.testTag("wallpaper_browse_button")
                        ) {
                            Text("Browse Device Image (JPG/PNG/WEBP)")
                        }
                        Button(
                            onClick = {
                                viewModel.applyWallpaperCustomization(previewWallpaper, previewFitMode, previewCustomUri)
                            },
                            modifier = Modifier.testTag("wallpaper_apply_button")
                        ) {
                            Text("Apply Wallpaper")
                        }
                    }

                    Text("Taskbar Search Bar", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TaskbarSearchMode.entries.forEach { mode ->
                            val active = personalization.taskbarSearchMode == mode
                            OutlinedButton(onClick = {
                                scope.launch { viewModel.themeManager.update { it.copy(taskbarSearchMode = mode) } }
                            }) {
                                Text(if (active) "✓ ${mode.label}" else mode.label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Win10SettingsCategory.APPS -> {
                    SettingsBadgeHeader("COREX Desktop Applications (${ApplicationRegistry.allApps.size})", isAndroidNative = false)
                    ApplicationRegistry.allApps.forEach { reg ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(winColors.windowSurface)
                                .border(1.dp, winColors.divider)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Win10AppBadgeIcon(appId = reg.appId, size = 26.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(reg.displayName, style = MaterialTheme.typography.bodyMedium, color = winColors.textPrimary)
                                Text(reg.description, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
                            }
                            OutlinedButton(onClick = { viewModel.launchApp(reg.appId) }) {
                                Text("Open")
                            }
                        }
                    }
                }

                Win10SettingsCategory.ACCOUNTS -> {
                    val activeAcc = accountState.activeAccount
                    SettingsBadgeHeader("Local COREX Account (Offline PBKDF2-SHA256)", isAndroidNative = false)
                    if (activeAcc != null) {
                        var editName by remember(activeAcc.id) { mutableStateOf(activeAcc.displayName) }
                        var editAvatar by remember(activeAcc.id) { mutableIntStateOf(activeAcc.avatarIndex) }
                        var newPin by remember { mutableStateOf("") }
                        var newUserName by remember { mutableStateOf("") }
                        var newUserPwd by remember { mutableStateOf("") }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            UserAccountAvatar(avatarIndex = editAvatar, size = 56.dp)
                            Column {
                                Text(activeAcc.displayName, style = MaterialTheme.typography.titleLarge, color = winColors.textPrimary)
                                Text("${if (activeAcc.isAdmin) "Administrator" else "Standard User"} • Local Offline Account", style = MaterialTheme.typography.bodySmall, color = winColors.textSecondary)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (i in 0..5) {
                                Box(
                                    modifier = Modifier
                                        .clickable { editAvatar = i }
                                        .border(if (editAvatar == i) 2.dp else 0.dp, CorexPalette.ElectricCyan)
                                        .padding(2.dp)
                                ) { UserAccountAvatar(avatarIndex = i, size = 34.dp) }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.weight(1f))
                            Button(onClick = {
                                scope.launch {
                                    viewModel.accountManager.updateProfile(activeAcc.id, editName, editAvatar)
                                        .onSuccess { viewModel.showToast("Profile updated") }
                                }
                            }) { Text("Save Profile") }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newPin,
                                onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 8) newPin = it },
                                label = { Text("Update Quick PIN (leave blank to remove)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = {
                                scope.launch {
                                    viewModel.accountManager.updatePin(activeAcc.id, newPin.ifBlank { null })
                                        .onSuccess { newPin = ""; viewModel.showToast("PIN updated") }
                                        .onFailure { viewModel.showToast(it.localizedMessage ?: "Invalid PIN") }
                                }
                            }) { Text("Set PIN") }
                        }

                        HorizontalDivider(color = winColors.divider)
                        Text("Add Another Local User (Switch User)", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = newUserName, onValueChange = { newUserName = it }, label = { Text("New User Name") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = newUserPwd, onValueChange = { newUserPwd = it }, label = { Text("Password (4+)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.weight(1f))
                            Button(onClick = {
                                scope.launch {
                                    viewModel.accountManager.createAccount(newUserName, newUserPwd, newUserPwd, null, (accountState.accounts.size % 6), autoSignIn = false)
                                        .onSuccess {
                                            newUserName = ""
                                            newUserPwd = ""
                                            viewModel.showToast("Added local account ${it.displayName}")
                                        }
                                        .onFailure { viewModel.showToast(it.localizedMessage ?: "Could not add user") }
                                }
                            }) { Text("Add") }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.lockSession() }) { Text("Lock Desktop") }
                            OutlinedButton(onClick = { viewModel.signOutAndResetSession() }) { Text("Sign Out / Switch User") }
                        }
                    }
                }

                Win10SettingsCategory.TIME_LANGUAGE -> {
                    SettingsBadgeHeader("System Locale & Time Zone", isAndroidNative = true)
                    Text("Locale: ${Locale.getDefault().displayName}", style = MaterialTheme.typography.bodyMedium, color = winColors.textPrimary)
                    Text("Time Zone: ${TimeZone.getDefault().id}", style = MaterialTheme.typography.bodyMedium, color = winColors.textPrimary)
                    OutlinedButton(onClick = { viewModel.notificationManager.openAndroidSystemSetting(Settings.ACTION_DATE_SETTINGS) }) {
                        Text("Open Android Date & Time Settings")
                    }
                }

                Win10SettingsCategory.GAMING -> {
                    SettingsBadgeHeader("Focus & Performance", isAndroidNative = false)
                    SettingSwitchRow("Focus Assist (Suppress desktop notifications)", telemetry.focusAssistEnabled) {
                        viewModel.notificationManager.toggleFocusAssist()
                    }
                    Text("Hardware CPU/GPU frequencies are managed by Android.", style = MaterialTheme.typography.bodySmall, color = winColors.textSecondary)
                }

                Win10SettingsCategory.EASE_OF_ACCESS -> {
                    SettingsBadgeHeader("On-Screen Keyboard & Accessibility", isAndroidNative = false)
                    SettingSwitchRow("Prefer Android Native Keyboard Fallback", personalization.useNativeKeyboardFallback) { v ->
                        scope.launch { viewModel.themeManager.update { it.copy(useNativeKeyboardFallback = v) } }
                    }
                    Button(onClick = { viewModel.keyboardManager.toggleVisibility() }) {
                        Text("Toggle COREX On-Screen Keyboard")
                    }
                    OutlinedButton(onClick = { viewModel.notificationManager.openAndroidSystemSetting(Settings.ACTION_ACCESSIBILITY_SETTINGS) }) {
                        Text("Open Android Accessibility Settings")
                    }
                }

                Win10SettingsCategory.PRIVACY -> {
                    SettingsBadgeHeader("Storage & Security Transparency", isAndroidNative = true)
                    Text("• Passwords and PINs are hashed locally with salted PBKDF2-HMAC-SHA256.", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                    Text("• Device files are accessed only via Android Storage Access Framework (SAF) folders you explicitly authorize.", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                    Text("• COREX Browser runs Mozilla GeckoView with Enhanced Tracking Protection & Private Browsing support.", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                    OutlinedButton(onClick = { viewModel.notificationManager.openAndroidSystemSetting(Settings.ACTION_PRIVACY_SETTINGS) }) {
                        Text("Open Android Privacy Settings")
                    }
                }

                Win10SettingsCategory.UPDATE_SECURITY -> {
                    // Official COREX Brand Card with exact required copy
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CorexPalette.MidnightBlack)
                            .border(1.5.dp, CorexPalette.CoreBlue)
                            .padding(20.dp)
                            .testTag("about_corex_card"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CorexBrandMark(size = 48.dp)
                            Column {
                                Text(
                                    text = "COREX",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 4.sp,
                                    color = CorexPalette.PureWhite
                                )
                                Text(
                                    text = "DESKTOP",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 5.sp,
                                    color = CorexPalette.ElectricCyan
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "The Core of Computing.",
                            style = MaterialTheme.typography.titleMedium,
                            color = CorexPalette.PureWhite
                        )
                        Text(
                            text = "A PRODUCT BY AURA COMMUNITY ACT",
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.4.sp,
                            color = CorexPalette.Silver
                        )
                        Text(
                            text = "Version 1.0 | Desktop Environment",
                            style = MaterialTheme.typography.labelSmall,
                            color = CorexPalette.ElectricCyan
                        )
                        HorizontalDivider(color = CorexPalette.MidnightBorder, modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "COREX Desktop is a modern desktop computing experience developed by Aura Community ACT. It brings a PC-inspired desktop environment to Android with a familiar interface and integrated desktop features.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CorexPalette.Silver
                        )
                    }

                    SettingsBadgeHeader("Environment Specifications", isAndroidNative = true)
                    Text("Product Name: COREX Desktop", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                    Text("Developer: Aura Community ACT", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                    Text("Version: 1.0 | Product Type: Desktop Environment", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                    Text("Browser Engine: Mozilla GeckoView 138", style = MaterialTheme.typography.bodySmall, color = winColors.textSecondary)
                    Text("Host Device: ${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", style = MaterialTheme.typography.bodySmall, color = winColors.textSecondary)
                    Text("Status: Up to date • Local workspace active", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4ADE80))
                }
            }
        }
    }
}

@Composable
private fun PointerSliderSetting(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    val winColors = LocalWin10Colors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(winColors.windowSurface)
            .border(1.dp, winColors.divider)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary, fontWeight = FontWeight.Medium)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = CorexPalette.ElectricCyan, fontWeight = FontWeight.SemiBold)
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
private fun SettingsBadgeHeader(title: String, isAndroidNative: Boolean) {
    val winColors = LocalWin10Colors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
        Text(
            text = if (isAndroidNative) "ANDROID HOST" else "COREX DESKTOP",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier
                .background(if (isAndroidNative) Color(0xFF107C10) else CorexPalette.CoreBlue)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val winColors = LocalWin10Colors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(winColors.windowSurface)
            .border(1.dp, winColors.divider)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
