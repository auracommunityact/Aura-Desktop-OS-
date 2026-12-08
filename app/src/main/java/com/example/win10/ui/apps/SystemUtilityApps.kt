package com.example.win10.ui.apps

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.win10.manager.FileSystemManager
import com.example.win10.model.DownloadStatus
import com.example.win10.model.Win10AppId
import com.example.win10.theme.LocalWin10Colors
import com.example.win10.ui.shell.Win10AppBadgeIcon
import com.example.win10.viewmodel.Win10DesktopViewModel
import kotlinx.coroutines.launch

// 9. TASK MANAGER (real running windows + real Android ActivityManager RAM & StatFs metrics — no fabricated CPU)
@Composable
fun TaskManagerApp(viewModel: Win10DesktopViewModel) {
    val winColors = LocalWin10Colors.current
    val windows by viewModel.windowManager.windows.collectAsState()
    val telemetry by viewModel.notificationManager.telemetry.collectAsState()
    var tab by remember { mutableIntStateOf(0) }

    val usedRam = (telemetry.totalRamBytes - telemetry.availableRamBytes).coerceAtLeast(0L)
    val ramRatio = if (telemetry.totalRamBytes > 0L) (usedRam.toFloat() / telemetry.totalRamBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val heapRatio = if (telemetry.appHeapMaxBytes > 0L) (telemetry.appHeapUsedBytes.toFloat() / telemetry.appHeapMaxBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val diskUsed = (telemetry.internalTotalBytes - telemetry.internalFreeBytes).coerceAtLeast(0L)
    val diskRatio = if (telemetry.internalTotalBytes > 0L) (diskUsed.toFloat() / telemetry.internalTotalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    Column(modifier = Modifier.fillMaxSize().background(winColors.windowBg).padding(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Processes (${windows.size})", "Performance").forEachIndexed { i, title ->
                Box(
                    modifier = Modifier
                        .background(if (tab == i) winColors.accent else winColors.windowSurfaceAlt)
                        .clickable { tab = i }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(title, style = MaterialTheme.typography.labelLarge, color = if (tab == i) Color.White else winColors.textPrimary)
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = winColors.divider)

        if (tab == 0) {
            Row(modifier = Modifier.fillMaxWidth().background(winColors.windowSurface).padding(horizontal = 8.dp, vertical = 5.dp)) {
                Text("Window / App", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.weight(2f))
                Text("Status", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.weight(1f))
                Text("Action", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.width(84.dp))
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(windows, key = { it.id }) { w ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(winColors.windowSurfaceAlt.copy(alpha = 0.45f))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(2f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Win10AppBadgeIcon(appId = w.appId, size = 18.dp)
                            Text(w.title, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            if (w.isMinimized) "Minimized" else "Running",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (w.isMinimized) winColors.textSecondary else Color(0xFF4ADE80),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { viewModel.windowManager.closeWindow(w.id) },
                            modifier = Modifier.width(84.dp).height(30.dp)
                        ) {
                            Text("End", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricBarCard(
                    title = "Device RAM (Android ActivityManager)",
                    detail = "${FileSystemManager.formatBytes(usedRam)} used / ${FileSystemManager.formatBytes(telemetry.totalRamBytes)} total",
                    ratio = ramRatio
                )
                MetricBarCard(
                    title = "COREX Desktop App Heap (JVM Runtime)",
                    detail = "${FileSystemManager.formatBytes(telemetry.appHeapUsedBytes)} used / ${FileSystemManager.formatBytes(telemetry.appHeapMaxBytes)} max",
                    ratio = heapRatio
                )
                MetricBarCard(
                    title = "Internal Storage (StatFs)",
                    detail = "${FileSystemManager.formatBytes(telemetry.internalFreeBytes)} free of ${FileSystemManager.formatBytes(telemetry.internalTotalBytes)}",
                    ratio = diskRatio
                )
                Column(
                    modifier = Modifier.fillMaxWidth().background(winColors.windowSurface).border(1.dp, winColors.divider).padding(10.dp)
                ) {
                    Text("CPU Cores: ${telemetry.cpuCores} logical cores", style = MaterialTheme.typography.bodyMedium, color = winColors.textPrimary)
                    Text(
                        "Android restricts per-core /proc/stat CPU utilization reads for sandboxed apps on Android 8+. Real CPU load is intentionally not fabricated.",
                        style = MaterialTheme.typography.labelSmall,
                        color = winColors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricBarCard(title: String, detail: String, ratio: Float) {
    val winColors = LocalWin10Colors.current
    Column(
        modifier = Modifier.fillMaxWidth().background(winColors.windowSurface).border(1.dp, winColors.divider).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary, fontWeight = FontWeight.Medium)
            Text("${(ratio * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = winColors.accentLight)
        }
        LinearProgressIndicator(progress = { ratio }, color = winColors.accent, trackColor = winColors.divider, modifier = Modifier.fillMaxWidth().height(8.dp))
        Text(detail, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
    }
}

// 10. COREX CONTROL CENTER
@Composable
fun ControlPanelApp(viewModel: Win10DesktopViewModel) {
    val winColors = LocalWin10Colors.current
    data class PanelEntry(val title: String, val subtitle: String, val icon: ImageVector, val action: () -> Unit)

    val items = listOf(
        PanelEntry("System & About COREX", "Device specs, display scale, and COREX Desktop 1.0 info", Icons.Filled.Security) {
            viewModel.launchApp(Win10AppId.SETTINGS, launchArg = Win10SettingsCategory.UPDATE_SECURITY.name)
        },
        PanelEntry("Network and Internet", "Wi-Fi status and Android network settings", Icons.Filled.Wifi) {
            viewModel.launchApp(Win10AppId.SETTINGS, launchArg = Win10SettingsCategory.NETWORK.name)
        },
        PanelEntry("Mouse, Pointer & Keyboard", "Direct-touch cursor sensitivity, gestures, Bluetooth & OTG", Icons.Filled.Devices) {
            viewModel.launchApp(Win10AppId.SETTINGS, launchArg = Win10SettingsCategory.DEVICES.name)
        },
        PanelEntry("Programs", "All integrated COREX Desktop applications", Icons.Filled.Apps) {
            viewModel.launchApp(Win10AppId.SETTINGS, launchArg = Win10SettingsCategory.APPS.name)
        },
        PanelEntry("User Accounts", "Local accounts, avatars, password & PIN", Icons.Filled.Person) {
            viewModel.launchApp(Win10AppId.SETTINGS, launchArg = Win10SettingsCategory.ACCOUNTS.name)
        },
        PanelEntry("Appearance & Personalization", "Wallpaper, Midnight Black Dark/Light theme, Core Blue accents", Icons.Filled.Brush) {
            viewModel.launchApp(Win10AppId.SETTINGS, launchArg = Win10SettingsCategory.PERSONALIZATION.name)
        },
        PanelEntry("Clock and Region", "Locale, time zone, and Android date settings", Icons.Filled.Language) {
            viewModel.launchApp(Win10AppId.SETTINGS, launchArg = Win10SettingsCategory.TIME_LANGUAGE.name)
        },
        PanelEntry("Android System Settings", "Open host Android Settings directly", Icons.Filled.Security) {
            viewModel.notificationManager.openAndroidSystemSetting(Settings.ACTION_SETTINGS)
        }
    )

    Column(modifier = Modifier.fillMaxSize().background(winColors.windowBg).padding(14.dp)) {
        Text("COREX Control Center", style = MaterialTheme.typography.headlineMedium, color = winColors.textPrimary)
        Spacer(modifier = Modifier.height(10.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 240.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items) { item ->
                Row(
                    modifier = Modifier
                        .background(winColors.windowSurface)
                        .border(1.dp, winColors.divider)
                        .clickable(onClick = item.action)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(item.icon, contentDescription = item.title, tint = winColors.accentLight, modifier = Modifier.size(28.dp))
                    Column {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, color = winColors.accentLight)
                        Text(item.subtitle, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
                    }
                }
            }
        }
    }
}

// 11. RECYCLE BIN (real soft-deleted workspace files with Restore & Empty Recycle Bin)
@Composable
fun RecycleBinApp(viewModel: Win10DesktopViewModel) {
    val winColors = LocalWin10Colors.current
    val scope = rememberCoroutineScope()
    val items by viewModel.fileSystemManager.recycleBinItems.collectAsState()

    Column(modifier = Modifier.fillMaxSize().background(winColors.windowBg).padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Recycle Bin (${items.size} items)", style = MaterialTheme.typography.titleLarge, color = winColors.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = items.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            items.forEach { viewModel.fileSystemManager.restoreFromRecycleBin(it.id) }
                            viewModel.showToast("Restored all items")
                        }
                    }
                ) { Text("Restore All") }
                Button(
                    enabled = items.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            viewModel.fileSystemManager.emptyRecycleBin()
                            viewModel.showToast("Recycle Bin emptied")
                        }
                    },
                    modifier = Modifier.testTag("recycle_bin_empty_button")
                ) { Text("Empty Recycle Bin") }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = winColors.divider)

        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Recycle Bin is empty.", style = MaterialTheme.typography.bodyMedium, color = winColors.textSecondary)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(items, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(winColors.windowSurface)
                            .border(1.dp, winColors.divider)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.originalName, style = MaterialTheme.typography.bodyMedium, color = winColors.textPrimary)
                            Text("Original: ${item.originalPath} • ${FileSystemManager.formatBytes(item.sizeBytes)}", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary)
                        }
                        OutlinedButton(onClick = {
                            scope.launch {
                                viewModel.fileSystemManager.restoreFromRecycleBin(item.id)
                                    .onSuccess { viewModel.showToast("Restored ${item.originalName}") }
                            }
                        }) {
                            Icon(Icons.Filled.RestoreFromTrash, contentDescription = "Restore", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Restore")
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            Icons.Filled.DeleteForever,
                            contentDescription = "Delete permanently",
                            tint = Color(0xFFFF6B6B),
                            modifier = Modifier
                                .size(22.dp)
                                .clickable {
                                    scope.launch { viewModel.fileSystemManager.permanentlyDeleteRecycleItem(item.id) }
                                }
                        )
                    }
                }
            }
        }
    }
}

// 12. DOWNLOADS MANAGER (tracks real COREX Browser downloads + real Android device Downloads folder)
@Composable
fun DownloadsManagerApp(viewModel: Win10DesktopViewModel) {
    val winColors = LocalWin10Colors.current
    val downloads by viewModel.downloads.collectAsState()
    val fsRevision by viewModel.fileSystemManager.fsRevision.collectAsState()
    var deviceDownloads by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<List<com.example.win10.model.FileEntry>>(emptyList())
    }
    var loadingDevice by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }

    androidx.compose.runtime.LaunchedEffect(fsRevision, downloads.size) {
        loadingDevice = true
        deviceDownloads = viewModel.fileSystemManager.listDeviceCategory(
            com.example.win10.model.DeviceFileCategory.DOWNLOADS
        )
        loadingDevice = false
    }

    fun buildDownloadEntry(dl: com.example.win10.model.DownloadEntry): com.example.win10.model.FileEntry {
        val isContentUri = dl.localPath.startsWith("content://")
        return if (isContentUri) {
            com.example.win10.model.FileEntry(
                id = dl.id,
                name = dl.fileName,
                path = "Download/${dl.fileName}",
                uriString = dl.localPath,
                isDirectory = false,
                sizeBytes = dl.bytesDownloaded,
                lastModifiedMs = dl.createdAtMs,
                mimeType = FileSystemManager.guessMimeType(dl.fileName),
                sourceKind = com.example.win10.model.FileSourceKind.MEDIA_STORE,
                relativeLocation = "Download"
            )
        } else {
            val target = viewModel.fileSystemManager.folderFile(dl.localPath)
            com.example.win10.model.FileEntry(
                id = dl.id,
                name = dl.fileName,
                path = dl.localPath,
                isDirectory = false,
                sizeBytes = target.length().coerceAtLeast(dl.bytesDownloaded),
                lastModifiedMs = target.lastModified().takeIf { it > 0L } ?: dl.createdAtMs,
                mimeType = FileSystemManager.guessMimeType(dl.fileName),
                sourceKind = com.example.win10.model.FileSourceKind.VIRTUAL_LOCAL
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(winColors.windowBg).padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "COREX Downloads Manager (${downloads.size} active • ${deviceDownloads.size} on device)",
                style = MaterialTheme.typography.titleLarge,
                color = winColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(onClick = { viewModel.launchApp(Win10AppId.FILE_EXPLORER, launchArg = "category:DOWNLOADS") }) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open Downloads")
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = winColors.divider)

        if (downloads.isEmpty() && deviceDownloads.isEmpty() && !loadingDevice) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No downloads found on this device yet. Files and APKs downloaded in COREX Browser are saved directly to Android Downloads and appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = winColors.textSecondary
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (downloads.isNotEmpty()) {
                    item(key = "header_session_downloads") {
                        Text(
                            "COREX Browser Downloads",
                            style = MaterialTheme.typography.labelLarge,
                            color = winColors.accentLight,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(downloads, key = { "dl_${it.id}" }) { dl ->
                        val isApk = dl.fileName.lowercase().endsWith(".apk")
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(winColors.windowSurface)
                                .border(1.dp, winColors.divider)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    dl.fileName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = winColors.textPrimary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (dl.status == DownloadStatus.COMPLETED) {
                                        val entry = remember(dl.id, dl.localPath, dl.bytesDownloaded) { buildDownloadEntry(dl) }
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.fileSystemManager.openEntryWithAndroidApp(entry)
                                                    .onFailure { viewModel.showToast(it.localizedMessage ?: "Unable to open ${dl.fileName}") }
                                            },
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Text(if (isApk) "Install APK" else "Open", style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.fileSystemManager.shareEntries(listOf(entry))
                                                    .onFailure { viewModel.showToast(it.localizedMessage ?: "Unable to share ${dl.fileName}") }
                                            },
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Text("Share", style = MaterialTheme.typography.labelSmall)
                                        }
                                        Icon(Icons.Filled.DownloadDone, contentDescription = "Completed", tint = Color(0xFF4ADE80), modifier = Modifier.size(18.dp))
                                    }
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remove",
                                        tint = winColors.textSecondary,
                                        modifier = Modifier.size(16.dp).clickable { viewModel.removeDownloadRecord(dl.id) }
                                    )
                                }
                            }
                            Text(dl.sourceUrl, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (dl.status == DownloadStatus.IN_PROGRESS) {
                                if (dl.totalBytes > 0L) {
                                    LinearProgressIndicator(
                                        progress = { (dl.bytesDownloaded.toFloat() / dl.totalBytes.toFloat()).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(6.dp)
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(6.dp))
                                }
                            }
                            Text(
                                "${dl.status.name} • ${FileSystemManager.formatBytes(dl.bytesDownloaded)} • ${if (dl.localPath.startsWith("content://")) "Android Public Downloads" else dl.localPath}",
                                style = MaterialTheme.typography.labelSmall,
                                color = winColors.accentLight
                            )
                        }
                    }
                }

                if (deviceDownloads.isNotEmpty()) {
                    item(key = "header_device_downloads") {
                        Text(
                            "Real Device Downloads (${deviceDownloads.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = winColors.accentLight,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = if (downloads.isNotEmpty()) 8.dp else 0.dp)
                        )
                    }
                    items(deviceDownloads, key = { "dev_${it.id}" }) { entry ->
                        val isApk = entry.name.lowercase().endsWith(".apk")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(winColors.windowSurface)
                                .border(1.dp, winColors.divider)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    entry.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = winColors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${FileSystemManager.formatBytes(entry.sizeBytes)} • ${entry.mimeType} • ${entry.relativeLocation.ifBlank { entry.sourceKind.name }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = winColors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.fileSystemManager.openEntryWithAndroidApp(entry)
                                        .onFailure { viewModel.showToast(it.localizedMessage ?: "Unable to open ${entry.name}") }
                                },
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(if (isApk) "Install APK" else "Open", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.fileSystemManager.shareEntries(listOf(entry))
                                        .onFailure { viewModel.showToast(it.localizedMessage ?: "Unable to share ${entry.name}") }
                                },
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("Share", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
