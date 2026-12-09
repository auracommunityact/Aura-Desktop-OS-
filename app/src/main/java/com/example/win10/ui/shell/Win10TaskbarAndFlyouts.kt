package com.example.win10.ui.shell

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.win10.manager.ApplicationRegistry
import com.example.win10.model.ActiveFlyout
import com.example.win10.model.DesktopWindowState
import com.example.win10.model.FileEntry
import com.example.win10.model.LocalUserAccount
import com.example.win10.model.PersonalizationState
import com.example.win10.model.SystemNotification
import com.example.win10.model.SystemTelemetry
import com.example.win10.model.TaskbarSearchMode
import com.example.win10.model.Win10AppId
import com.example.win10.theme.LocalWin10Colors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun Win10Taskbar(
    personalization: PersonalizationState,
    pinnedApps: List<Win10AppId>,
    windows: List<DesktopWindowState>,
    activeWindowId: String?,
    activeFlyout: ActiveFlyout,
    telemetry: SystemTelemetry,
    unreadNotificationCount: Int,
    touchpadVisible: Boolean,
    fullScreenTouchpadActive: Boolean = false,
    keyboardVisible: Boolean,
    onStartClick: () -> Unit,
    onSearchClick: () -> Unit,
    onTaskViewClick: () -> Unit,
    onAppTaskbarClick: (Win10AppId) -> Unit,
    onWindowTaskbarClick: (String) -> Unit,
    onToggleTouchpad: () -> Unit,
    onOpenFullScreenTouchpad: () -> Unit = {},
    onToggleKeyboard: () -> Unit,
    onNetworkClick: () -> Unit,
    onVolumeClick: () -> Unit,
    onClockClick: () -> Unit,
    onActionCenterClick: () -> Unit,
    onShowDesktopClick: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    val barHeight = if (personalization.taskbarCompact) 40.dp else 46.dp

    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val timeStr = remember(nowMs) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs)) }
    val dateStr = remember(nowMs) { SimpleDateFormat("MM/dd/yyyy", Locale.getDefault()).format(Date(nowMs)) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(winColors.taskbarBg)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(winColors.taskbarBorder)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Start Button
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = barHeight)
                    .background(if (activeFlyout == ActiveFlyout.START_MENU) winColors.accent.copy(alpha = 0.28f) else Color.Transparent)
                    .clickable(onClick = onStartClick)
                    .testTag("taskbar_start_button"),
                contentAlignment = Alignment.Center
            ) {
                Win10StartLogoIcon(
                    tint = if (activeFlyout == ActiveFlyout.START_MENU) winColors.accentLight else winColors.textPrimary,
                    size = 18.dp
                )
            }

            // Search box or icon
            when (personalization.taskbarSearchMode) {
                TaskbarSearchMode.BOX -> {
                    Row(
                        modifier = Modifier
                            .height(barHeight - 10.dp)
                            .width(154.dp)
                            .background(if (winColors.isDark) Color(0xFF2B2B2B) else Color.White)
                            .border(1.dp, winColors.divider)
                            .clickable(onClick = onSearchClick)
                            .padding(horizontal = 10.dp)
                            .testTag("taskbar_search_box"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Search", tint = winColors.textSecondary, modifier = Modifier.size(16.dp))
                        Text(
                            "Type here to search",
                            style = MaterialTheme.typography.bodySmall,
                            color = winColors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TaskbarSearchMode.ICON -> {
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = barHeight)
                            .clickable(onClick = onSearchClick)
                            .testTag("taskbar_search_icon"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Search", tint = winColors.textPrimary, modifier = Modifier.size(18.dp))
                    }
                }
                TaskbarSearchMode.HIDDEN -> Unit
            }

            // Task View button
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = barHeight)
                    .background(if (activeFlyout == ActiveFlyout.TASK_VIEW) winColors.accent.copy(alpha = 0.25f) else Color.Transparent)
                    .clickable(onClick = onTaskViewClick)
                    .testTag("taskbar_task_view_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.ViewCarousel, contentDescription = "Task View", tint = winColors.textPrimary, modifier = Modifier.size(19.dp))
            }

            // Pinned & Running Applications strip
            val unpinnedRunning = windows.filter { w -> w.appId !in pinnedApps }.distinctBy { it.appId }
            val orderedAppIds = pinnedApps + unpinnedRunning.map { it.appId }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                orderedAppIds.forEach { appId ->
                    val appWindows = windows.filter { it.appId == appId }
                    val isRunning = appWindows.isNotEmpty()
                    val isActiveApp = appWindows.any { it.id == activeWindowId && !it.isMinimized }
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = barHeight)
                            .background(
                                when {
                                    isActiveApp -> winColors.textPrimary.copy(alpha = 0.16f)
                                    isRunning -> winColors.textPrimary.copy(alpha = 0.07f)
                                    else -> Color.Transparent
                                }
                            )
                            .clickable {
                                if (appWindows.size == 1) {
                                    onWindowTaskbarClick(appWindows.first().id)
                                } else {
                                    onAppTaskbarClick(appId)
                                }
                            }
                            .testTag("taskbar_app_${appId.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Win10AppBadgeIcon(appId = appId, size = 22.dp)
                        if (isRunning) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth(if (isActiveApp) 0.85f else 0.5f)
                                    .height(3.dp)
                                    .background(if (isActiveApp) winColors.accentLight else winColors.accent)
                            )
                        }
                    }
                }
            }

            // System Tray controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxHeight()
            ) {
                TrayIconButton(
                    icon = Icons.Filled.TouchApp,
                    contentDescription = "Open Full-Screen Virtual Touchpad",
                    tint = if (fullScreenTouchpadActive) winColors.electricCyan else winColors.accentLight,
                    onClick = onOpenFullScreenTouchpad,
                    testTag = "tray_fullscreen_touchpad_button"
                )
                TrayIconButton(
                    icon = Icons.Filled.Mouse,
                    contentDescription = "Toggle direct-touch desktop arrow cursor mode",
                    tint = if (touchpadVisible) winColors.electricCyan else winColors.textPrimary,
                    onClick = onToggleTouchpad,
                    testTag = "tray_touchpad_toggle"
                )
                TrayIconButton(
                    icon = Icons.Filled.Keyboard,
                    contentDescription = "Toggle on-screen keyboard",
                    tint = if (keyboardVisible) winColors.accentLight else winColors.textPrimary,
                    onClick = onToggleKeyboard,
                    testTag = "tray_keyboard_toggle"
                )
                TrayIconButton(
                    icon = if (telemetry.wifiConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                    contentDescription = telemetry.networkLabel,
                    tint = winColors.textPrimary,
                    onClick = onNetworkClick,
                    testTag = "tray_network_button"
                )
                TrayIconButton(
                    icon = if (telemetry.isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    contentDescription = "Volume ${telemetry.mediaVolumePercent}%",
                    tint = winColors.textPrimary,
                    onClick = onVolumeClick,
                    testTag = "tray_volume_button"
                )

                // Battery indicator
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clickable(onClick = onActionCenterClick)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (telemetry.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                        contentDescription = "Battery ${telemetry.batteryPercent}%",
                        tint = winColors.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        "${telemetry.batteryPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = winColors.textPrimary
                    )
                }

                // Live Clock & Date
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clickable(onClick = onClockClick)
                        .padding(horizontal = 8.dp)
                        .testTag("tray_clock_button"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(timeStr, style = MaterialTheme.typography.labelSmall, color = winColors.textPrimary, fontWeight = FontWeight.Medium)
                    Text(dateStr, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
                }

                // Action Center notification button
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = barHeight)
                        .background(if (activeFlyout == ActiveFlyout.ACTION_CENTER) winColors.accent.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable(onClick = onActionCenterClick)
                        .testTag("tray_action_center_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Notifications, contentDescription = "Action Center", tint = winColors.textPrimary, modifier = Modifier.size(18.dp))
                    if (unreadNotificationCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 5.dp)
                                .size(14.dp)
                                .background(winColors.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = unreadNotificationCount.coerceAtMost(9).toString(),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                // Classic Windows 10 Show Desktop sliver (far right)
                Box(
                    modifier = Modifier
                        .width(10.dp)
                        .fillMaxHeight()
                        .border(width = 1.dp, color = winColors.taskbarBorder)
                        .clickable(onClick = onShowDesktopClick)
                        .testTag("tray_show_desktop")
                )
            }
        }
    }
}

@Composable
private fun TrayIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .size(width = 34.dp, height = 44.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(17.dp))
    }
}

@Composable
fun Win10StartMenuFlyout(
    account: LocalUserAccount?,
    frequentApps: List<Win10AppId>,
    pinnedTiles: List<Win10AppId>,
    pinnedTaskbarApps: List<Win10AppId>,
    onLaunchApp: (Win10AppId) -> Unit,
    onTogglePinTile: (Win10AppId) -> Unit,
    onTogglePinTaskbar: (Win10AppId) -> Unit,
    onLock: () -> Unit,
    onSignOut: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val winColors = LocalWin10Colors.current
    var showPowerOptions by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .width(610.dp)
            .height(440.dp)
            .background(winColors.startMenuBg)
            .border(1.dp, winColors.divider)
            .testTag("start_menu_panel")
    ) {
        // Left navigation rail (Profile, File Explorer, Settings, Power)
        Column(
            modifier = Modifier
                .width(50.dp)
                .fillMaxHeight()
                .background(Color.Black.copy(alpha = if (winColors.isDark) 0.25f else 0.05f))
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clickable { onLaunchApp(Win10AppId.SETTINGS) }
                    .testTag("start_rail_profile"),
                contentAlignment = Alignment.Center
            ) {
                UserAccountAvatar(avatarIndex = account?.avatarIndex ?: 0, size = 28.dp)
            }
            IconButton(onClick = { onLaunchApp(Win10AppId.FILE_EXPLORER) }) {
                Icon(Icons.Filled.Folder, contentDescription = "File Explorer", tint = winColors.textPrimary)
            }
            IconButton(onClick = { onLaunchApp(Win10AppId.SETTINGS) }) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = winColors.textPrimary)
            }
            IconButton(
                onClick = { showPowerOptions = !showPowerOptions },
                modifier = Modifier.testTag("start_power_button")
            ) {
                Icon(Icons.Filled.PowerSettingsNew, contentDescription = "Power", tint = winColors.textPrimary)
            }
        }

        // Middle column: All Apps + Frequently Used
        Column(
            modifier = Modifier
                .width(230.dp)
                .fillMaxHeight()
                .padding(10.dp)
        ) {
            Text(
                text = account?.displayName ?: "Local User",
                style = MaterialTheme.typography.titleMedium,
                color = winColors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))

            if (showPowerOptions) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(winColors.windowSurfaceAlt)
                        .border(1.dp, winColors.divider)
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    PowerRow(Icons.Filled.Lock, "Lock") { showPowerOptions = false; onLock() }
                    PowerRow(Icons.Filled.PowerSettingsNew, "Sign out") { showPowerOptions = false; onSignOut() }
                    PowerRow(Icons.Filled.RestartAlt, "Restart COREX Desktop") { showPowerOptions = false; onRestart() }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item {
                    Text(
                        "Most used",
                        style = MaterialTheme.typography.labelSmall,
                        color = winColors.textSecondary,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                items(frequentApps.take(4)) { appId ->
                    val reg = ApplicationRegistry.get(appId)
                    StartAppListRow(
                        appId = appId,
                        title = reg.displayName,
                        isPinnedStart = appId in pinnedTiles,
                        isPinnedTaskbar = appId in pinnedTaskbarApps,
                        onLaunch = { onLaunchApp(appId) },
                        onTogglePinTile = { onTogglePinTile(appId) },
                        onTogglePinTaskbar = { onTogglePinTaskbar(appId) }
                    )
                }
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = winColors.divider)
                    Text(
                        "All Apps",
                        style = MaterialTheme.typography.labelSmall,
                        color = winColors.textSecondary,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                items(ApplicationRegistry.allApps.sortedBy { it.displayName }) { reg ->
                    StartAppListRow(
                        appId = reg.appId,
                        title = reg.displayName,
                        isPinnedStart = reg.appId in pinnedTiles,
                        isPinnedTaskbar = reg.appId in pinnedTaskbarApps,
                        onLaunch = { onLaunchApp(reg.appId) },
                        onTogglePinTile = { onTogglePinTile(reg.appId) },
                        onTogglePinTaskbar = { onTogglePinTaskbar(reg.appId) }
                    )
                }
            }
        }

        // Right pane: Live Tile-inspired grid
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(12.dp)
        ) {
            Text(
                "Productivity & Internet",
                style = MaterialTheme.typography.labelLarge,
                color = winColors.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(pinnedTiles) { appId ->
                    val reg = ApplicationRegistry.get(appId)
                    Box(
                        modifier = Modifier
                            .height(86.dp)
                            .background(reg.tileColor)
                            .clickable { onLaunchApp(appId) }
                            .padding(8.dp)
                            .testTag("start_tile_${appId.name.lowercase()}")
                    ) {
                        Win10AppBadgeIcon(
                            appId = appId,
                            size = 30.dp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                        Text(
                            text = reg.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.BottomStart)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StartAppListRow(
    appId: Win10AppId,
    title: String,
    isPinnedStart: Boolean,
    isPinnedTaskbar: Boolean,
    onLaunch: () -> Unit,
    onTogglePinTile: () -> Unit,
    onTogglePinTaskbar: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onLaunch)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Win10AppBadgeIcon(appId = appId, size = 20.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = winColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Filled.PushPin,
            contentDescription = if (isPinnedTaskbar) "Unpin from taskbar" else "Pin to taskbar",
            tint = if (isPinnedTaskbar) winColors.accentLight else winColors.textSecondary.copy(alpha = 0.5f),
            modifier = Modifier
                .size(16.dp)
                .clickable(onClick = onTogglePinTaskbar)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isPinnedStart) "★" else "☆",
            color = if (isPinnedStart) winColors.accentLight else winColors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.clickable(onClick = onTogglePinTile)
        )
    }
}

@Composable
private fun PowerRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val winColors = LocalWin10Colors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = label, tint = winColors.textPrimary, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
    }
}

@Composable
fun Win10SearchFlyout(
    query: String,
    matchingFiles: List<FileEntry>,
    onQueryChange: (String) -> Unit,
    onLaunchApp: (Win10AppId) -> Unit,
    onOpenFile: (FileEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val winColors = LocalWin10Colors.current
    val apps = remember(query) { ApplicationRegistry.search(query) }

    Column(
        modifier = modifier
            .width(420.dp)
            .height(410.dp)
            .background(winColors.flyoutBg)
            .border(1.dp, winColors.divider)
            .padding(12.dp)
            .testTag("search_flyout_panel")
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search apps, settings, and workspace files...") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_flyout_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item {
                Text("Apps", style = MaterialTheme.typography.labelLarge, color = winColors.textSecondary)
            }
            items(apps.take(8)) { reg ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onLaunchApp(reg.appId) }
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Win10AppBadgeIcon(appId = reg.appId, size = 24.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(reg.displayName, style = MaterialTheme.typography.bodyMedium, color = winColors.textPrimary)
                        Text(reg.description, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (matchingFiles.isNotEmpty()) {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = winColors.divider)
                    Text("Workspace Files", style = MaterialTheme.typography.labelLarge, color = winColors.textSecondary)
                }
                items(matchingFiles.take(8)) { file ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenFile(file) }
                            .padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Folder, contentDescription = null, tint = winColors.accentLight, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(file.name, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                            Text(file.path, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Win10ActionCenterFlyout(
    notifications: List<SystemNotification>,
    telemetry: SystemTelemetry,
    onDismissNotification: (String) -> Unit,
    onClearAll: () -> Unit,
    onToggleFocusAssist: () -> Unit,
    onOpenSettingsApp: () -> Unit,
    onOpenAndroidSetting: (String) -> Unit,
    onVolumeChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val winColors = LocalWin10Colors.current

    Column(
        modifier = modifier
            .width(340.dp)
            .fillMaxHeight()
            .background(winColors.flyoutBg)
            .border(1.dp, winColors.divider)
            .padding(14.dp)
            .testTag("action_center_panel")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Action Center", style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
            if (notifications.isNotEmpty()) {
                TextButton(onClick = onClearAll, modifier = Modifier.testTag("action_center_clear_all")) {
                    Text("Clear all")
                }
            }
        }

        if (notifications.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text("No new notifications", style = MaterialTheme.typography.bodyMedium, color = winColors.textSecondary)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(notifications, key = { it.id }) { n ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(winColors.windowSurfaceAlt)
                            .border(1.dp, winColors.divider)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Win10AppBadgeIcon(appId = n.appId, size = 16.dp)
                                Text(n.title, style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Dismiss notification",
                                tint = winColors.textSecondary,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onDismissNotification(n.id) }
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(n.body, style = MaterialTheme.typography.bodySmall, color = winColors.textSecondary)
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = winColors.divider)

        // Volume slider
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.VolumeUp, contentDescription = "Volume", tint = winColors.textPrimary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Slider(
                value = telemetry.mediaVolumePercent.toFloat(),
                onValueChange = { onVolumeChange(it.toInt()) },
                valueRange = 0f..100f,
                modifier = Modifier.weight(1f)
            )
            Text("${telemetry.mediaVolumePercent}%", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Quick action tiles (2 rows x 3 cols)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            QuickActionTile(
                icon = Icons.Filled.Wifi,
                label = "Wi-Fi",
                active = telemetry.wifiConnected,
                modifier = Modifier.weight(1f),
                onClick = { onOpenAndroidSetting(Settings.ACTION_WIFI_SETTINGS) }
            )
            QuickActionTile(
                icon = Icons.Filled.Bluetooth,
                label = "Bluetooth",
                active = false,
                modifier = Modifier.weight(1f),
                onClick = { onOpenAndroidSetting(Settings.ACTION_BLUETOOTH_SETTINGS) }
            )
            QuickActionTile(
                icon = Icons.Filled.DoNotDisturbOn,
                label = "Focus Assist",
                active = telemetry.focusAssistEnabled,
                modifier = Modifier.weight(1f),
                onClick = onToggleFocusAssist
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            QuickActionTile(
                icon = Icons.Filled.BrightnessHigh,
                label = "Display",
                active = false,
                modifier = Modifier.weight(1f),
                onClick = { onOpenAndroidSetting(Settings.ACTION_DISPLAY_SETTINGS) }
            )
            QuickActionTile(
                icon = if (telemetry.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                label = "Battery ${telemetry.batteryPercent}%",
                active = telemetry.isCharging,
                modifier = Modifier.weight(1f),
                onClick = { onOpenAndroidSetting(Settings.ACTION_BATTERY_SAVER_SETTINGS) }
            )
            QuickActionTile(
                icon = Icons.Filled.Settings,
                label = "All Settings",
                active = false,
                modifier = Modifier.weight(1f),
                onClick = onOpenSettingsApp
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    Column(
        modifier = modifier
            .height(58.dp)
            .background(if (active) winColors.accent else winColors.windowSurfaceAlt)
            .border(1.dp, winColors.divider)
            .clickable(onClick = onClick)
            .padding(6.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(icon, contentDescription = label, tint = if (active) Color.White else winColors.textPrimary, modifier = Modifier.size(16.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) Color.White else winColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun Win10ClockCalendarFlyout(
    onOpenCalendarApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val winColors = LocalWin10Colors.current
    val cal = remember { Calendar.getInstance() }
    val timeText = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date()) }
    val fullDate = remember { SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date()) }
    val monthHeader = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time) }
    val todayDay = cal.get(Calendar.DAY_OF_MONTH)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

    Column(
        modifier = modifier
            .width(300.dp)
            .background(winColors.flyoutBg)
            .border(1.dp, winColors.divider)
            .padding(14.dp)
            .testTag("clock_calendar_flyout")
    ) {
        Text(timeText, style = MaterialTheme.typography.headlineLarge, color = winColors.textPrimary)
        Text(fullDate, style = MaterialTheme.typography.bodySmall, color = winColors.accentLight)
        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = winColors.divider)
        Text(monthHeader, style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach { d ->
                Text(d, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.width(32.dp))
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        val rows = (1..daysInMonth).chunked(7)
        rows.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                week.forEach { day ->
                    val isToday = day == todayDay
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(if (isToday) winColors.accent else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            day.toString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isToday) Color.White else winColors.textPrimary
                        )
                    }
                }
                repeat(7 - week.size) { Spacer(modifier = Modifier.size(32.dp)) }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onOpenCalendarApp) {
            Text("Open Calendar App")
        }
    }
}

@Composable
fun Win10VolumeFlyout(
    telemetry: SystemTelemetry,
    onVolumeChange: (Int) -> Unit,
    onOpenSoundSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val winColors = LocalWin10Colors.current
    Column(
        modifier = modifier
            .width(280.dp)
            .background(winColors.flyoutBg)
            .border(1.dp, winColors.divider)
            .padding(14.dp)
            .testTag("volume_flyout")
    ) {
        Text("Speakers (Android Audio)", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (telemetry.isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                contentDescription = "Volume",
                tint = winColors.textPrimary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Slider(
                value = telemetry.mediaVolumePercent.toFloat(),
                onValueChange = { onVolumeChange(it.toInt()) },
                valueRange = 0f..100f,
                modifier = Modifier.weight(1f)
            )
            Text("${telemetry.mediaVolumePercent}%", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
        }
        TextButton(onClick = onOpenSoundSettings) {
            Text("Open Android Sound Settings")
        }
    }
}

@Composable
fun Win10NetworkFlyout(
    telemetry: SystemTelemetry,
    onOpenWifiSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val winColors = LocalWin10Colors.current
    Column(
        modifier = modifier
            .width(290.dp)
            .background(winColors.flyoutBg)
            .border(1.dp, winColors.divider)
            .padding(14.dp)
            .testTag("network_flyout")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                if (telemetry.wifiConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                contentDescription = telemetry.networkLabel,
                tint = if (telemetry.wifiConnected) winColors.accentLight else winColors.textSecondary
            )
            Column {
                Text(telemetry.networkLabel, style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
                Text(
                    if (telemetry.wifiConnected) "Connected • Secured" else "Disconnected",
                    style = MaterialTheme.typography.bodySmall,
                    color = winColors.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            "Android requires system Settings to switch Wi-Fi networks.",
            style = MaterialTheme.typography.labelSmall,
            color = winColors.textSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))
        TextButton(onClick = onOpenWifiSettings) {
            Text("Open Network & Wi-Fi Settings")
        }
    }
}

@Composable
fun Win10TaskViewOverlay(
    windows: List<DesktopWindowState>,
    onSelectWindow: (String) -> Unit,
    onCloseWindow: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss)
            .padding(24.dp)
            .testTag("task_view_overlay")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Task View — Open Windows (${windows.size})", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                TextButton(onClick = onDismiss) {
                    Text("Close Task View", color = Color.White)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            if (windows.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No open windows. Launch an app from Start Menu or Desktop.", color = Color.White.copy(alpha = 0.8f))
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 210.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(windows, key = { it.id }) { win ->
                        Column(
                            modifier = Modifier
                                .height(140.dp)
                                .background(winColors.windowSurface)
                                .border(1.dp, winColors.accent)
                                .clickable { onSelectWindow(win.id) }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Win10AppBadgeIcon(appId = win.appId, size = 18.dp)
                                    Text(win.title, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Close window",
                                    tint = winColors.textSecondary,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onCloseWindow(win.id) }
                                )
                            }
                            Text(
                                text = if (win.isMinimized) "Minimized" else "Running (${win.snapMode.name})",
                                style = MaterialTheme.typography.labelSmall,
                                color = winColors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
