package com.example.win10.ui.apps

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.win10.model.ClipboardOp
import com.example.win10.model.FileEntry
import com.example.win10.model.FileSourceKind
import com.example.win10.model.Win10AppId
import com.example.win10.theme.LocalWin10Colors
import com.example.win10.viewmodel.Win10DesktopViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ExplorerSection(val label: String, val virtualPath: String?) {
    QUICK_ACCESS("Quick Access", null),
    THIS_PC("This PC", null),
    DESKTOP("Desktop", "Desktop"),
    DOWNLOADS("Downloads", "Downloads"),
    DOCUMENTS("Documents", "Documents"),
    PICTURES("Pictures", "Pictures"),
    MUSIC("Music", "Music"),
    VIDEOS("Videos", "Videos"),
    RECENT("Recent Files", null),
    ANDROID_SAF("Android Storage (SAF)", null)
}

@Composable
fun FileExplorerApp(
    viewModel: Win10DesktopViewModel,
    initialPath: String?,
    onRequestSafFolderPicker: () -> Unit,
    onRequestImportFile: (destVirtualFolder: String) -> Unit
) {
    val winColors = LocalWin10Colors.current
    val scope = rememberCoroutineScope()
    val fs = viewModel.fileSystemManager

    val safUri by fs.safTreeUri.collectAsState()
    val safLabel by fs.safTreeLabel.collectAsState()
    val clipboard by fs.clipboard.collectAsState()
    val recentFiles by fs.recentFiles.collectAsState()
    val fsRevision by fs.fsRevision.collectAsState()

    var activeSection by remember {
        mutableStateOf(
            when (initialPath) {
                "Downloads" -> ExplorerSection.DOWNLOADS
                "Documents" -> ExplorerSection.DOCUMENTS
                "Pictures" -> ExplorerSection.PICTURES
                "Desktop" -> ExplorerSection.DESKTOP
                else -> ExplorerSection.THIS_PC
            }
        )
    }
    var currentVirtualPath by remember { mutableStateOf(initialPath ?: "") }
    var safDocStack by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var entries by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isGridView by remember { mutableStateOf(false) }
    var sortAscending by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var propertiesTarget by remember { mutableStateOf<FileEntry?>(null) }

    suspend fun reload() {
        selectedIds = emptySet()
        statusMessage = null
        if (searchQuery.isNotBlank()) {
            entries = fs.searchVirtualFiles(searchQuery)
            return
        }
        when (activeSection) {
            ExplorerSection.QUICK_ACCESS, ExplorerSection.THIS_PC -> {
                entries = fs.listVirtualDirectory("")
            }
            ExplorerSection.RECENT -> {
                entries = recentFiles
            }
            ExplorerSection.ANDROID_SAF -> {
                val uri = safUri
                if (uri == null) {
                    entries = emptyList()
                    statusMessage = "No Android folder connected yet. Click 'Connect Android Folder (SAF)' to authorize access."
                } else {
                    val parentDoc = safDocStack.lastOrNull()?.first
                    fs.listSafDirectory(uri, parentDoc)
                        .onSuccess { entries = it }
                        .onFailure {
                            entries = emptyList()
                            statusMessage = it.localizedMessage ?: "Permission error reading authorized folder."
                        }
                }
            }
            else -> {
                entries = fs.listVirtualDirectory(currentVirtualPath)
            }
        }
        if (!sortAscending) {
            entries = entries.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenByDescending { it.name.lowercase() })
        }
    }

    LaunchedEffect(activeSection, currentVirtualPath, safUri, safDocStack, fsRevision, searchQuery, sortAscending, recentFiles) {
        reload()
    }

    fun openEntry(entry: FileEntry) {
        if (entry.isDirectory) {
            searchQuery = ""
            if (entry.sourceKind == FileSourceKind.VIRTUAL_LOCAL) {
                activeSection = when {
                    entry.path.startsWith("Desktop") -> ExplorerSection.DESKTOP
                    entry.path.startsWith("Downloads") -> ExplorerSection.DOWNLOADS
                    entry.path.startsWith("Documents") -> ExplorerSection.DOCUMENTS
                    entry.path.startsWith("Pictures") -> ExplorerSection.PICTURES
                    entry.path.startsWith("Music") -> ExplorerSection.MUSIC
                    entry.path.startsWith("Videos") -> ExplorerSection.VIDEOS
                    else -> ExplorerSection.DOCUMENTS
                }
                currentVirtualPath = entry.path
            } else {
                activeSection = ExplorerSection.ANDROID_SAF
                safDocStack = safDocStack + (entry.path to entry.name)
            }
        } else {
            val arg = if (entry.sourceKind == FileSourceKind.VIRTUAL_LOCAL) "virtual:${entry.path}" else "saf:${entry.uriString}"
            when {
                entry.mimeType.startsWith("image/") -> viewModel.launchApp(Win10AppId.PHOTOS, launchArg = arg)
                entry.mimeType.startsWith("audio/") || entry.mimeType.startsWith("video/") ->
                    viewModel.launchApp(Win10AppId.MEDIA_PLAYER, launchArg = arg)
                entry.name.endsWith(".kt") || entry.name.endsWith(".json") || entry.name.endsWith(".md") || entry.name.endsWith(".xml") ->
                    viewModel.launchApp(Win10AppId.TEXT_EDITOR, launchArg = arg)
                else -> viewModel.launchApp(Win10AppId.NOTEPAD, launchArg = arg)
            }
        }
    }

    val selectedEntries = remember(entries, selectedIds) { entries.filter { it.id in selectedIds } }

    Column(modifier = Modifier.fillMaxSize().background(winColors.windowBg)) {
        // Ribbon / Command Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExplorerActionChip(Icons.Filled.CreateNewFolder, "New Folder", enabled = activeSection != ExplorerSection.THIS_PC && activeSection != ExplorerSection.RECENT) {
                newFolderName = ""
                showNewFolderDialog = true
            }
            ExplorerActionChip(Icons.Filled.UploadFile, "Import Android File") {
                val targetFolder = currentVirtualPath.ifBlank { "Documents" }
                onRequestImportFile(targetFolder)
            }
            ExplorerActionChip(Icons.Filled.FolderOpen, "Connect Android Folder (SAF)") {
                onRequestSafFolderPicker()
            }
            ExplorerActionChip(Icons.Filled.ContentCopy, "Copy", enabled = selectedEntries.isNotEmpty()) {
                fs.setClipboard(selectedEntries, ClipboardOp.COPY)
                viewModel.showToast("Copied ${selectedEntries.size} item(s)")
            }
            ExplorerActionChip(Icons.Filled.ContentCut, "Cut", enabled = selectedEntries.isNotEmpty()) {
                fs.setClipboard(selectedEntries, ClipboardOp.CUT)
                viewModel.showToast("Cut ${selectedEntries.size} item(s)")
            }
            ExplorerActionChip(Icons.Filled.ContentPaste, "Paste", enabled = clipboard.entries.isNotEmpty() && activeSection != ExplorerSection.ANDROID_SAF) {
                val dest = currentVirtualPath.ifBlank { "Documents" }
                scope.launch {
                    fs.pasteIntoVirtualDir(dest)
                        .onSuccess { count -> viewModel.showToast("Pasted $count item(s) into $dest") }
                        .onFailure { viewModel.showToast(it.localizedMessage ?: "Paste failed") }
                }
            }
            ExplorerActionChip(Icons.Filled.DriveFileRenameOutline, "Rename", enabled = selectedEntries.size == 1) {
                val target = selectedEntries.first()
                renameTarget = target
                renameInput = target.name
            }
            ExplorerActionChip(Icons.Filled.Delete, "Delete", enabled = selectedEntries.isNotEmpty()) {
                scope.launch {
                    selectedEntries.forEach { fs.deleteEntry(it) }
                    viewModel.showToast("Moved ${selectedEntries.size} item(s) to Recycle Bin / Deleted")
                }
            }
            ExplorerActionChip(Icons.Filled.Info, "Properties", enabled = selectedEntries.size == 1) {
                propertiesTarget = selectedEntries.first()
            }
            ExplorerActionChip(Icons.Filled.SortByAlpha, if (sortAscending) "A-Z" else "Z-A") {
                sortAscending = !sortAscending
            }
            ExplorerActionChip(if (isGridView) Icons.Filled.ViewList else Icons.Filled.GridView, if (isGridView) "Details" else "Icons") {
                isGridView = !isGridView
            }
        }

        HorizontalDivider(color = winColors.divider)

        // Address Bar + Breadcrumb + Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowBg)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Up",
                tint = winColors.textPrimary,
                modifier = Modifier
                    .size(22.dp)
                    .clickable {
                        if (activeSection == ExplorerSection.ANDROID_SAF && safDocStack.isNotEmpty()) {
                            safDocStack = safDocStack.dropLast(1)
                        } else if (currentVirtualPath.contains('/')) {
                            currentVirtualPath = currentVirtualPath.substringBeforeLast('/')
                        } else {
                            activeSection = ExplorerSection.THIS_PC
                            currentVirtualPath = ""
                        }
                    }
            )
            Icon(
                Icons.Filled.Refresh,
                contentDescription = "Refresh",
                tint = winColors.textPrimary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable { scope.launch { reload() } }
            )

            // Breadcrumb bar
            val breadcrumbText = when {
                searchQuery.isNotBlank() -> "Search Results: \"$searchQuery\""
                activeSection == ExplorerSection.THIS_PC -> "This PC"
                activeSection == ExplorerSection.QUICK_ACCESS -> "Quick Access"
                activeSection == ExplorerSection.RECENT -> "Quick Access > Recent Files"
                activeSection == ExplorerSection.ANDROID_SAF ->
                    "Android SAF > ${safLabel ?: "Not Connected"}" +
                        if (safDocStack.isNotEmpty()) " > " + safDocStack.joinToString(" > ") { it.second } else ""
                else -> "Virtual Workspace > ${currentVirtualPath.replace("/", " > ").ifBlank { activeSection.label }}"
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, winColors.divider)
                    .background(winColors.windowSurface)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text(
                    breadcrumbText,
                    style = MaterialTheme.typography.bodySmall,
                    color = winColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search files", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .width(175.dp)
                    .height(44.dp)
                    .testTag("explorer_search_input")
            )
        }

        HorizontalDivider(color = winColors.divider)

        // Main Split Pane: Sidebar + Content
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Left Navigation Sidebar
            LazyColumn(
                modifier = Modifier
                    .width(176.dp)
                    .fillMaxHeight()
                    .background(winColors.windowSurface)
                    .border(width = 1.dp, color = winColors.divider)
                    .padding(vertical = 6.dp)
            ) {
                val navItems = listOf(
                    ExplorerSection.QUICK_ACCESS to Icons.Filled.History,
                    ExplorerSection.DESKTOP to Icons.Filled.Computer,
                    ExplorerSection.DOWNLOADS to Icons.Filled.Download,
                    ExplorerSection.DOCUMENTS to Icons.Filled.Description,
                    ExplorerSection.PICTURES to Icons.Filled.Image,
                    ExplorerSection.MUSIC to Icons.Filled.MusicNote,
                    ExplorerSection.VIDEOS to Icons.Filled.VideoFile,
                    ExplorerSection.RECENT to Icons.Filled.History,
                    ExplorerSection.THIS_PC to Icons.Filled.Computer,
                    ExplorerSection.ANDROID_SAF to Icons.Filled.Storage
                )
                items(navItems) { (sec, icon) ->
                    val isSelected = activeSection == sec && searchQuery.isBlank()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSelected) winColors.selectionBg else Color.Transparent)
                            .clickable {
                                searchQuery = ""
                                activeSection = sec
                                safDocStack = emptyList()
                                currentVirtualPath = sec.virtualPath.orEmpty()
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(icon, contentDescription = sec.label, tint = winColors.accentLight, modifier = Modifier.size(16.dp))
                        Text(
                            sec.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = winColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Right Content Area
            Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(10.dp)) {
                if (activeSection == ExplorerSection.THIS_PC && searchQuery.isBlank()) {
                    ThisPcOverviewPane(
                        fs = fs,
                        onOpenVirtualFolder = { folder ->
                            activeSection = ExplorerSection.entries.firstOrNull { it.virtualPath == folder } ?: ExplorerSection.DOCUMENTS
                            currentVirtualPath = folder
                        },
                        onOpenSaf = {
                            if (safUri != null) {
                                activeSection = ExplorerSection.ANDROID_SAF
                            } else {
                                onRequestSafFolderPicker()
                            }
                        }
                    )
                } else {
                    if (!statusMessage.isNullOrBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(winColors.windowSurfaceAlt)
                                .border(1.dp, winColors.divider)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(statusMessage!!, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                            if (activeSection == ExplorerSection.ANDROID_SAF && safUri == null) {
                                TextButton(onClick = onRequestSafFolderPicker) {
                                    Text("Authorize Real Android Folder (SAF)")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    if (entries.isEmpty() && statusMessage.isNullOrBlank()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("This folder is empty.", style = MaterialTheme.typography.bodyMedium, color = winColors.textSecondary)
                        }
                    } else if (isGridView) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 112.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(entries, key = { it.id }) { entry ->
                                val selected = entry.id in selectedIds
                                Column(
                                    modifier = Modifier
                                        .background(if (selected) winColors.selectionBg else Color.Transparent)
                                        .border(1.dp, if (selected) winColors.accent else Color.Transparent)
                                        .clickable {
                                            if (selected) openEntry(entry)
                                            else selectedIds = setOf(entry.id)
                                        }
                                        .padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        fileEntryIcon(entry),
                                        contentDescription = entry.name,
                                        tint = if (entry.isDirectory) Color(0xFFE0B43E) else winColors.accentLight,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        entry.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = winColors.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    } else {
                        // Details Table Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(winColors.windowSurface)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text("Name", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.weight(2.2f))
                            Text("Source", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.weight(1f))
                            Text("Size", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.weight(0.8f))
                            Text("Modified", style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.weight(1.1f))
                        }
                        HorizontalDivider(color = winColors.divider)
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(entries, key = { it.id }) { entry ->
                                val selected = entry.id in selectedIds
                                val modText = remember(entry.lastModifiedMs) {
                                    if (entry.lastModifiedMs > 0L) SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(entry.lastModifiedMs))
                                    else "—"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (selected) winColors.selectionBg else Color.Transparent)
                                        .clickable {
                                            if (selected) openEntry(entry)
                                            else selectedIds = setOf(entry.id)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(modifier = Modifier.weight(2.2f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(
                                            fileEntryIcon(entry),
                                            contentDescription = null,
                                            tint = if (entry.isDirectory) Color(0xFFE0B43E) else winColors.accentLight,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(entry.name, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(
                                        if (entry.sourceKind == FileSourceKind.ANDROID_SAF) "Android SAF" else "Workspace",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = winColors.textSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        if (entry.isDirectory) "${entry.sizeBytes} items" else FileSystemManager.formatBytes(entry.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = winColors.textSecondary,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    Text(modText, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.weight(1.1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Status bar
        HorizontalDivider(color = winColors.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowSurface)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "${entries.size} items • ${selectedIds.size} selected (tap selected item again to open)",
                style = MaterialTheme.typography.labelSmall,
                color = winColors.textSecondary
            )
            Text(
                if (activeSection == ExplorerSection.ANDROID_SAF) "Real Android Storage (SAF)" else "Local Virtual Workspace",
                style = MaterialTheme.typography.labelSmall,
                color = winColors.accentLight
            )
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create New Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newFolderName
                    showNewFolderDialog = false
                    scope.launch {
                        val res = if (activeSection == ExplorerSection.ANDROID_SAF && safUri != null) {
                            fs.createSafFolder(safUri!!, safDocStack.lastOrNull()?.first, name)
                        } else {
                            fs.createVirtualFolder(currentVirtualPath.ifBlank { "Documents" }, name).map { Unit }
                        }
                        res.onSuccess { viewModel.showToast("Folder created") }
                            .onFailure { viewModel.showToast(it.localizedMessage ?: "Could not create folder") }
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename '${target.name}'") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("New name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val newN = renameInput
                    renameTarget = null
                    scope.launch {
                        fs.renameEntry(target, newN)
                            .onSuccess { viewModel.showToast("Renamed to $newN") }
                            .onFailure { viewModel.showToast(it.localizedMessage ?: "Rename failed") }
                    }
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    propertiesTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { propertiesTarget = null },
            title = { Text("${target.name} Properties") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Type: ${if (target.isDirectory) "Folder" else target.mimeType}", style = MaterialTheme.typography.bodySmall)
                    Text("Source: ${if (target.sourceKind == FileSourceKind.ANDROID_SAF) "Real Android Storage (SAF)" else "Aura Virtual Workspace"}", style = MaterialTheme.typography.bodySmall)
                    Text("Location: ${target.path}", style = MaterialTheme.typography.bodySmall)
                    Text("Size: ${if (target.isDirectory) "${target.sizeBytes} entries" else FileSystemManager.formatBytes(target.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { propertiesTarget = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun ThisPcOverviewPane(
    fs: FileSystemManager,
    onOpenVirtualFolder: (String) -> Unit,
    onOpenSaf: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    val volumes = remember(fs.safTreeUri.value) { fs.getStorageVolumes() }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("User Folders (Virtual Workspace)", style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Desktop", "Documents", "Downloads", "Pictures", "Music", "Videos").forEach { folder ->
                    Column(
                        modifier = Modifier
                            .width(104.dp)
                            .background(winColors.windowSurface)
                            .border(1.dp, winColors.divider)
                            .clickable { onOpenVirtualFolder(folder) }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Filled.Folder, contentDescription = folder, tint = Color(0xFFE0B43E), modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(folder, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                    }
                }
            }
        }

        item {
            Text("Devices and Storage (Android Storage — Not NTFS)", style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                volumes.forEach { vol ->
                    val used = (vol.totalBytes - vol.freeBytes).coerceAtLeast(0L)
                    val fraction = if (vol.totalBytes > 0L) (used.toFloat() / vol.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(winColors.windowSurface)
                            .border(1.dp, winColors.divider)
                            .clickable {
                                if (vol.isRealAndroidStorage) onOpenSaf() else onOpenVirtualFolder("Documents")
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Storage, contentDescription = vol.label, tint = winColors.accentLight, modifier = Modifier.size(32.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(vol.label, style = MaterialTheme.typography.bodyMedium, color = winColors.textPrimary, fontWeight = FontWeight.Medium)
                                Text(vol.mountLabel, style = MaterialTheme.typography.labelSmall, color = winColors.accentLight)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { fraction },
                                color = if (fraction > 0.85f) Color(0xFFE81123) else winColors.accent,
                                trackColor = winColors.divider,
                                modifier = Modifier.fillMaxWidth().height(8.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "${FileSystemManager.formatBytes(vol.freeBytes)} free of ${FileSystemManager.formatBytes(vol.totalBytes)}",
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

@Composable
private fun ExplorerActionChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    Row(
        modifier = Modifier
            .background(if (enabled) winColors.windowSurfaceAlt else winColors.windowSurface)
            .border(1.dp, winColors.divider)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (enabled) winColors.textPrimary else winColors.textSecondary.copy(alpha = 0.4f),
            modifier = Modifier.size(14.dp)
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) winColors.textPrimary else winColors.textSecondary.copy(alpha = 0.4f)
        )
    }
}

private fun fileEntryIcon(entry: FileEntry): ImageVector = when {
    entry.isDirectory -> Icons.Filled.Folder
    entry.mimeType.startsWith("image/") -> Icons.Filled.Image
    entry.mimeType.startsWith("audio/") -> Icons.Filled.AudioFile
    entry.mimeType.startsWith("video/") -> Icons.Filled.VideoFile
    entry.mimeType.startsWith("text/") -> Icons.Filled.Description
    else -> Icons.AutoMirrored.Filled.InsertDriveFile
}
