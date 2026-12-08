package com.example.win10.ui.apps

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowUpward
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
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.win10.manager.FileSystemManager
import com.example.win10.model.ClipboardOp
import com.example.win10.model.DeviceFileCategory
import com.example.win10.model.ExplorerViewMode
import com.example.win10.model.FileEntry
import com.example.win10.model.FileSortField
import com.example.win10.model.FileSourceKind
import com.example.win10.model.SafMountInfo
import com.example.win10.model.Win10AppId
import com.example.win10.theme.LocalWin10Colors
import com.example.win10.viewmodel.Win10DesktopViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ExplorerSection(val label: String, val deviceCategory: DeviceFileCategory? = null) {
    THIS_PC("This PC"),
    ANDROID_SAF("Device Storage (SAF)"),
    PICTURES("Pictures", DeviceFileCategory.PICTURES),
    VIDEOS("Videos", DeviceFileCategory.VIDEOS),
    MUSIC("Music", DeviceFileCategory.MUSIC),
    DOCUMENTS("Documents", DeviceFileCategory.DOCUMENTS),
    DOWNLOADS("Downloads", DeviceFileCategory.DOWNLOADS),
    APKS_ARCHIVES("APKs & Archives", DeviceFileCategory.APKS_AND_ARCHIVES),
    RECENT("Recent Device Files")
}

private data class ExplorerLocation(
    val section: ExplorerSection,
    val safTreeUri: String? = null,
    val safDocStack: List<Pair<String, String>> = emptyList()
)

@Composable
fun FileExplorerApp(
    viewModel: Win10DesktopViewModel,
    initialPath: String?,
    onRequestSafFolderPicker: (initialUri: Uri?) -> Unit,
    onRequestImportFile: (destVirtualFolder: String) -> Unit
) {
    val winColors = LocalWin10Colors.current
    val scope = rememberCoroutineScope()
    val fs = viewModel.fileSystemManager

    val safUri by fs.safTreeUri.collectAsState()
    val safLabel by fs.safTreeLabel.collectAsState()
    val safMounts by fs.safMounts.collectAsState()
    val revokedNotice by fs.safPermissionRevokedNotice.collectAsState()
    val clipboard by fs.clipboard.collectAsState()
    val fsRevision by fs.fsRevision.collectAsState()

    val startLocation = remember(initialPath) {
        when (initialPath) {
            "Downloads" -> ExplorerLocation(ExplorerSection.DOWNLOADS)
            "Documents" -> ExplorerLocation(ExplorerSection.DOCUMENTS)
            "Pictures" -> ExplorerLocation(ExplorerSection.PICTURES)
            "Music" -> ExplorerLocation(ExplorerSection.MUSIC)
            "Videos" -> ExplorerLocation(ExplorerSection.VIDEOS)
            else -> ExplorerLocation(ExplorerSection.THIS_PC)
        }
    }

    var historyStack by remember { mutableStateOf(listOf(startLocation)) }
    var historyIndex by remember { mutableIntStateOf(0) }
    val currentLoc = historyStack.getOrElse(historyIndex) { startLocation }

    var entries by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var viewMode by remember { mutableStateOf(ExplorerViewMode.DETAILS) }
    var showViewMenu by remember { mutableStateOf(false) }
    var sortField by remember { mutableStateOf(FileSortField.NAME) }
    var sortAscending by remember { mutableStateOf(true) }
    var showSortMenu by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var newFileName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deleteConfirmTargets by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var propertiesTarget by remember { mutableStateOf<FileEntry?>(null) }
    var contextMenuEntry by remember { mutableStateOf<FileEntry?>(null) }

    fun navigateTo(location: ExplorerLocation) {
        if (location == currentLoc) return
        val trimmed = historyStack.take(historyIndex + 1) + location
        historyStack = trimmed.takeLast(30)
        historyIndex = historyStack.lastIndex
        searchQuery = ""
    }

    fun goBack() {
        if (historyIndex > 0) {
            historyIndex--
            searchQuery = ""
        }
    }

    fun goForward() {
        if (historyIndex < historyStack.lastIndex) {
            historyIndex++
            searchQuery = ""
        }
    }

    fun goUp() {
        when {
            currentLoc.section == ExplorerSection.ANDROID_SAF && currentLoc.safDocStack.isNotEmpty() -> {
                navigateTo(currentLoc.copy(safDocStack = currentLoc.safDocStack.dropLast(1)))
            }
            else -> navigateTo(ExplorerLocation(ExplorerSection.THIS_PC))
        }
    }

    fun openAndroidDirectoryShortcut(dirName: String) {
        val existingMount = fs.findAuthorizedMountForDirectory(dirName)
        if (existingMount != null) {
            fs.selectActiveSafMount(existingMount.uriString)
            navigateTo(ExplorerLocation(ExplorerSection.ANDROID_SAF, safTreeUri = existingMount.uriString))
        } else {
            viewModel.showToast("Select your Android '$dirName' folder to authorize real file access")
            onRequestSafFolderPicker(fs.buildSafInitialUriHint(dirName))
        }
    }

    suspend fun reload() {
        selectedIds = emptySet()
        statusMessage = null
        fs.verifyPersistedSafPermissions()
        val activeTree = currentLoc.safTreeUri ?: safUri

        val rawList: List<FileEntry> = if (searchQuery.isNotBlank()) {
            fs.searchAllDeviceFiles(searchQuery)
        } else {
            when (currentLoc.section) {
                ExplorerSection.THIS_PC -> emptyList()
                ExplorerSection.RECENT -> fs.listRecentDeviceFiles()
                ExplorerSection.ANDROID_SAF -> {
                    if (activeTree == null) {
                        statusMessage = "No Android device folder authorized yet. Click 'Authorize Folder (SAF)' to browse and modify real device storage."
                        emptyList()
                    } else {
                        val parentDoc = currentLoc.safDocStack.lastOrNull()?.first
                        fs.listSafDirectory(activeTree, parentDoc)
                            .onFailure {
                                statusMessage = it.localizedMessage ?: "Permission revoked or storage unavailable for this folder."
                            }
                            .getOrDefault(emptyList())
                    }
                }
                else -> {
                    val category = currentLoc.section.deviceCategory
                    if (category != null) fs.listDeviceCategory(category) else emptyList()
                }
            }
        }
        entries = FileSystemManager.sortEntries(rawList, sortField, sortAscending)
    }

    LaunchedEffect(currentLoc, safUri, safMounts, fsRevision, searchQuery, sortField, sortAscending) {
        reload()
    }

    fun openEntry(entry: FileEntry) {
        if (entry.isDirectory) {
            val tree = currentLoc.safTreeUri ?: safUri
            if (entry.sourceKind == FileSourceKind.ANDROID_SAF && tree != null) {
                navigateTo(
                    ExplorerLocation(
                        section = ExplorerSection.ANDROID_SAF,
                        safTreeUri = tree,
                        safDocStack = currentLoc.safDocStack + (entry.path to entry.name)
                    )
                )
            }
        } else {
            val ext = entry.name.substringAfterLast('.', "").lowercase()
            val arg = when (entry.sourceKind) {
                FileSourceKind.VIRTUAL_LOCAL -> "virtual:${entry.path}"
                FileSourceKind.ANDROID_SAF, FileSourceKind.MEDIA_STORE -> "saf:${entry.uriString}"
            }
            when {
                entry.mimeType.startsWith("image/") -> viewModel.launchApp(Win10AppId.PHOTOS, launchArg = arg)
                entry.mimeType.startsWith("audio/") || entry.mimeType.startsWith("video/") ->
                    viewModel.launchApp(Win10AppId.MEDIA_PLAYER, launchArg = arg)
                ext in setOf("kt", "java", "json", "md", "xml", "html", "css", "js", "py", "sh") ->
                    viewModel.launchApp(Win10AppId.TEXT_EDITOR, launchArg = arg)
                ext in setOf("txt", "log", "csv") || entry.mimeType.startsWith("text/") ->
                    viewModel.launchApp(Win10AppId.NOTEPAD, launchArg = arg)
                else -> {
                    fs.openEntryWithAndroidApp(entry)
                        .onFailure { viewModel.showToast(it.localizedMessage ?: "No Android app available to open ${entry.name}") }
                }
            }
        }
    }

    val selectedEntries = remember(entries, selectedIds) { entries.filter { it.id in selectedIds } }
    val activeSafTree = currentLoc.safTreeUri ?: safUri
    val canWriteInCurrent = currentLoc.section == ExplorerSection.ANDROID_SAF && activeSafTree != null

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
            ExplorerActionChip(Icons.Filled.FolderOpen, "Authorize Folder (SAF)") {
                onRequestSafFolderPicker(fs.buildSafInitialUriHint(null))
            }
            ExplorerActionChip(Icons.Filled.CreateNewFolder, "New Folder", enabled = canWriteInCurrent) {
                newFolderName = ""
                showNewFolderDialog = true
            }
            ExplorerActionChip(Icons.AutoMirrored.Filled.NoteAdd, "New File", enabled = canWriteInCurrent) {
                newFileName = "New_Document.txt"
                showNewFileDialog = true
            }
            ExplorerActionChip(Icons.Filled.ContentCopy, "Copy", enabled = selectedEntries.isNotEmpty()) {
                fs.setClipboard(selectedEntries, ClipboardOp.COPY)
                viewModel.showToast("Copied ${selectedEntries.size} real item(s)")
            }
            ExplorerActionChip(Icons.Filled.ContentCut, "Cut / Move", enabled = selectedEntries.isNotEmpty()) {
                fs.setClipboard(selectedEntries, ClipboardOp.CUT)
                viewModel.showToast("Cut ${selectedEntries.size} item(s) — navigate to destination folder & Paste")
            }
            ExplorerActionChip(Icons.Filled.ContentPaste, "Paste", enabled = clipboard.entries.isNotEmpty() && canWriteInCurrent) {
                scope.launch {
                    val tree = activeSafTree ?: return@launch
                    fs.pasteIntoSafDir(tree, currentLoc.safDocStack.lastOrNull()?.first)
                        .onSuccess { count -> viewModel.showToast("Pasted $count item(s) into real device storage") }
                        .onFailure { viewModel.showToast(it.localizedMessage ?: "Paste failed") }
                }
            }
            ExplorerActionChip(Icons.Filled.DriveFileRenameOutline, "Rename", enabled = selectedEntries.size == 1) {
                val target = selectedEntries.first()
                renameTarget = target
                renameInput = target.name
            }
            ExplorerActionChip(Icons.Filled.Delete, "Delete", enabled = selectedEntries.isNotEmpty()) {
                deleteConfirmTargets = selectedEntries
            }
            ExplorerActionChip(Icons.Filled.Share, "Share", enabled = selectedEntries.any { !it.isDirectory }) {
                fs.shareEntries(selectedEntries)
                    .onFailure { viewModel.showToast(it.localizedMessage ?: "Unable to share selected file(s)") }
            }
            ExplorerActionChip(Icons.AutoMirrored.Filled.OpenInNew, "Open With", enabled = selectedEntries.size == 1 && !selectedEntries.first().isDirectory) {
                fs.openEntryWithAndroidApp(selectedEntries.first())
                    .onFailure { viewModel.showToast(it.localizedMessage ?: "Could not open file") }
            }
            ExplorerActionChip(Icons.Filled.Info, "Properties", enabled = selectedEntries.size == 1) {
                propertiesTarget = selectedEntries.first()
            }

            // Sort Menu (Name, Date, Size, Type + Asc/Desc)
            Box {
                ExplorerActionChip(Icons.AutoMirrored.Filled.Sort, "Sort: ${sortField.label} ${if (sortAscending) "↑" else "↓"}") {
                    showSortMenu = true
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    FileSortField.entries.forEach { field ->
                        DropdownMenuItem(
                            text = { Text("${if (sortField == field) "✓ " else ""}${field.label}") },
                            onClick = {
                                if (sortField == field) sortAscending = !sortAscending else {
                                    sortField = field
                                    sortAscending = true
                                }
                                showSortMenu = false
                            }
                        )
                    }
                }
            }

            ExplorerActionChip(
                Icons.Filled.GridView,
                if (multiSelectMode) "Multi-Select: ON" else "Multi-Select"
            ) {
                multiSelectMode = !multiSelectMode
                if (!multiSelectMode && selectedIds.size > 1) {
                    selectedIds = selectedIds.take(1).toSet()
                }
            }
            ExplorerActionChip(
                Icons.AutoMirrored.Filled.ViewList,
                if (selectedIds.size == entries.size && entries.isNotEmpty()) "Deselect All" else "Select All",
                enabled = entries.isNotEmpty()
            ) {
                selectedIds = if (selectedIds.size == entries.size) emptySet() else entries.map { it.id }.toSet()
            }

            // View Mode Menu: Large Icons, Small Icons, List, Details
            Box {
                ExplorerActionChip(
                    if (viewMode == ExplorerViewMode.LARGE_ICONS || viewMode == ExplorerViewMode.SMALL_ICONS) Icons.Filled.GridView else Icons.AutoMirrored.Filled.ViewList,
                    "View: ${viewMode.label}"
                ) {
                    showViewMenu = true
                }
                DropdownMenu(expanded = showViewMenu, onDismissRequest = { showViewMenu = false }) {
                    ExplorerViewMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text("${if (viewMode == mode) "✓ " else ""}${mode.label}") },
                            onClick = {
                                viewMode = mode
                                showViewMenu = false
                            }
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = winColors.divider)

        // Back / Forward / Up / Refresh / Address Bar / Search
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowBg)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = if (historyIndex > 0) winColors.textPrimary else winColors.textSecondary.copy(alpha = 0.35f),
                modifier = Modifier
                    .size(22.dp)
                    .clickable(enabled = historyIndex > 0) { goBack() }
                    .testTag("explorer_back_button")
            )
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Forward",
                tint = if (historyIndex < historyStack.lastIndex) winColors.textPrimary else winColors.textSecondary.copy(alpha = 0.35f),
                modifier = Modifier
                    .size(22.dp)
                    .clickable(enabled = historyIndex < historyStack.lastIndex) { goForward() }
                    .testTag("explorer_forward_button")
            )
            Icon(
                Icons.Filled.ArrowUpward,
                contentDescription = "Up one level",
                tint = winColors.textPrimary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable { goUp() }
            )
            Icon(
                Icons.Filled.Refresh,
                contentDescription = "Refresh",
                tint = winColors.textPrimary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable { scope.launch { reload() } }
            )

            val activeMountLabel = safMounts.firstOrNull { it.uriString == activeSafTree }?.label ?: safLabel ?: "Not Connected"
            val breadcrumbText = when {
                searchQuery.isNotBlank() -> "Device Search: \"$searchQuery\""
                currentLoc.section == ExplorerSection.THIS_PC -> "This PC (Real Android Device)"
                currentLoc.section == ExplorerSection.RECENT -> "Device > Recent Files"
                currentLoc.section == ExplorerSection.ANDROID_SAF ->
                    "This PC > $activeMountLabel" +
                        if (currentLoc.safDocStack.isNotEmpty()) " > " + currentLoc.safDocStack.joinToString(" > ") { it.second } else ""
                else -> "Device Library > ${currentLoc.section.label}"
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
                placeholder = { Text("Search device files", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .width(172.dp)
                    .height(44.dp)
                    .testTag("explorer_search_input")
            )
        }

        // Permission Revoked / Access Warning Banner
        if (!revokedNotice.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF451A03))
                    .border(1.dp, Color(0xFFF59E0B))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Warning, contentDescription = "Storage permission warning", tint = Color(0xFFFBBF24), modifier = Modifier.size(18.dp))
                Text(revokedNotice!!, style = MaterialTheme.typography.labelSmall, color = Color(0xFFFEF3C7), modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { onRequestSafFolderPicker(fs.buildSafInitialUriHint(null)) }) {
                    Text("Authorize SAF", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { fs.dismissRevokedNotice() }) {
                    Text("Dismiss", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }

        HorizontalDivider(color = winColors.divider)

        // Split Pane: Left Navigation Sidebar + Main Content Area
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier
                    .width(192.dp)
                    .fillMaxHeight()
                    .background(winColors.windowSurface)
                    .border(width = 1.dp, color = winColors.divider)
                    .padding(vertical = 6.dp)
            ) {
                item {
                    SidebarHeader("This PC & Storage")
                }
                item {
                    SidebarNavRow(
                        label = "This PC",
                        icon = Icons.Filled.Computer,
                        selected = currentLoc.section == ExplorerSection.THIS_PC && searchQuery.isBlank()
                    ) { navigateTo(ExplorerLocation(ExplorerSection.THIS_PC)) }
                }
                items(safMounts, key = { it.uriString }) { mount ->
                    SidebarNavRow(
                        label = mount.label,
                        icon = if (mount.label.startsWith("SD Card")) Icons.Filled.SdStorage else Icons.Filled.Storage,
                        selected = currentLoc.section == ExplorerSection.ANDROID_SAF && activeSafTree == mount.uriString && searchQuery.isBlank()
                    ) {
                        fs.selectActiveSafMount(mount.uriString)
                        navigateTo(ExplorerLocation(ExplorerSection.ANDROID_SAF, safTreeUri = mount.uriString))
                    }
                }
                item {
                    SidebarNavRow(
                        label = if (safMounts.isEmpty()) "Authorize Storage..." else "Add Folder / SD Card...",
                        icon = Icons.Filled.FolderOpen,
                        selected = false
                    ) { onRequestSafFolderPicker(fs.buildSafInitialUriHint(null)) }
                }

                item { SidebarHeader("Real Device Libraries") }
                val deviceLibraries = listOf(
                    ExplorerSection.PICTURES to Icons.Filled.Image,
                    ExplorerSection.VIDEOS to Icons.Filled.VideoFile,
                    ExplorerSection.MUSIC to Icons.Filled.MusicNote,
                    ExplorerSection.DOCUMENTS to Icons.Filled.Description,
                    ExplorerSection.DOWNLOADS to Icons.Filled.Download,
                    ExplorerSection.APKS_ARCHIVES to Icons.Filled.Android,
                    ExplorerSection.RECENT to Icons.Filled.History
                )
                items(deviceLibraries) { (sec, icon) ->
                    SidebarNavRow(
                        label = sec.label,
                        icon = icon,
                        selected = currentLoc.section == sec && searchQuery.isBlank()
                    ) {
                        navigateTo(ExplorerLocation(sec))
                    }
                }

                item { SidebarHeader("Android Folders (SAF)") }
                items(FileSystemManager.ANDROID_COMMON_DIRECTORIES) { dirName ->
                    val dirIcon = when (dirName) {
                        "Download" -> Icons.Filled.Download
                        "Documents" -> Icons.Filled.Description
                        "Pictures", "DCIM" -> Icons.Filled.Image
                        "Movies" -> Icons.Filled.VideoFile
                        "Music" -> Icons.Filled.MusicNote
                        else -> Icons.Filled.Folder
                    }
                    SidebarNavRow(
                        label = dirName,
                        icon = dirIcon,
                        selected = false
                    ) { openAndroidDirectoryShortcut(dirName) }
                }
            }

            // Right Main Listing Area
            Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(10.dp)) {
                if (currentLoc.section == ExplorerSection.THIS_PC && searchQuery.isBlank()) {
                    ThisPcRealStoragePane(
                        fs = fs,
                        safMounts = safMounts,
                        onOpenAndroidDir = { dir -> openAndroidDirectoryShortcut(dir) },
                        onOpenSafMount = { mount ->
                            fs.selectActiveSafMount(mount.uriString)
                            navigateTo(ExplorerLocation(ExplorerSection.ANDROID_SAF, safTreeUri = mount.uriString))
                        },
                        onAuthorizeStorage = { initialHint -> onRequestSafFolderPicker(initialHint) }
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
                            if (currentLoc.section == ExplorerSection.ANDROID_SAF) {
                                OutlinedButton(onClick = { onRequestSafFolderPicker(fs.buildSafInitialUriHint(null)) }) {
                                    Text("Authorize Real Android Folder (SAF)")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    if (entries.isEmpty() && statusMessage.isNullOrBlank()) {
                        val hintDir = currentLoc.section.deviceCategory?.androidFolderHint
                        Column(
                            modifier = Modifier.fillMaxSize().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                "No files found in ${currentLoc.section.label}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = winColors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Android Scoped Storage restricts automatic reading of folders owned by other apps until authorized via SAF.",
                                style = MaterialTheme.typography.labelSmall,
                                color = winColors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(onClick = { onRequestSafFolderPicker(fs.buildSafInitialUriHint(hintDir)) }) {
                                Text(
                                    if (hintDir != null) "Authorize Android '$hintDir' Folder (SAF)"
                                    else "Authorize Android Folder (SAF)"
                                )
                            }
                        }
                    } else if (viewMode == ExplorerViewMode.LARGE_ICONS || viewMode == ExplorerViewMode.SMALL_ICONS) {
                        val isLarge = viewMode == ExplorerViewMode.LARGE_ICONS
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = if (isLarge) 120.dp else 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(entries, key = { it.id }) { entry ->
                                val selected = entry.id in selectedIds
                                Box {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (selected) winColors.selectionBg else Color.Transparent)
                                            .border(1.dp, if (selected) winColors.accent else Color.Transparent)
                                            .pointerInput(entry.id) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        val ev = awaitPointerEvent()
                                                        if (ev.type == PointerEventType.Press && ev.buttons.isSecondaryPressed) {
                                                            if (entry.id !in selectedIds) selectedIds = setOf(entry.id)
                                                            contextMenuEntry = entry
                                                        }
                                                    }
                                                }
                                            }
                                            .pointerInput(entry.id, selected, multiSelectMode) {
                                                detectTapGestures(
                                                    onTap = {
                                                        if (multiSelectMode) {
                                                            selectedIds = if (selected) selectedIds - entry.id else selectedIds + entry.id
                                                        } else if (selected) {
                                                            openEntry(entry)
                                                        } else {
                                                            selectedIds = setOf(entry.id)
                                                        }
                                                    },
                                                    onDoubleTap = { openEntry(entry) },
                                                    onLongPress = {
                                                        if (entry.id !in selectedIds) selectedIds = setOf(entry.id)
                                                        contextMenuEntry = entry
                                                    }
                                                )
                                            }
                                            .padding(if (isLarge) 8.dp else 5.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            fileEntryIcon(entry),
                                            contentDescription = entry.name,
                                            tint = fileEntryColor(entry, winColors.accentLight),
                                            modifier = Modifier.size(if (isLarge) 38.dp else 24.dp)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            entry.name,
                                            style = if (isLarge) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelSmall,
                                            color = winColors.textPrimary,
                                            maxLines = if (isLarge) 2 else 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    FileEntryContextMenu(
                                        expanded = contextMenuEntry?.id == entry.id,
                                        entry = entry,
                                        onDismiss = { contextMenuEntry = null },
                                        onOpen = { contextMenuEntry = null; openEntry(entry) },
                                        onOpenWithAndroid = {
                                            contextMenuEntry = null
                                            fs.openEntryWithAndroidApp(entry)
                                                .onFailure { viewModel.showToast(it.localizedMessage ?: "No compatible app found") }
                                        },
                                        onShare = {
                                            contextMenuEntry = null
                                            fs.shareEntries(listOf(entry))
                                                .onFailure { viewModel.showToast(it.localizedMessage ?: "Share failed") }
                                        },
                                        onCopy = {
                                            contextMenuEntry = null
                                            fs.setClipboard(listOf(entry), ClipboardOp.COPY)
                                            viewModel.showToast("Copied ${entry.name}")
                                        },
                                        onCut = {
                                            contextMenuEntry = null
                                            fs.setClipboard(listOf(entry), ClipboardOp.CUT)
                                            viewModel.showToast("Cut ${entry.name}")
                                        },
                                        onRename = {
                                            contextMenuEntry = null
                                            renameTarget = entry
                                            renameInput = entry.name
                                        },
                                        onDelete = {
                                            contextMenuEntry = null
                                            deleteConfirmTargets = listOf(entry)
                                        },
                                        onProperties = {
                                            contextMenuEntry = null
                                            propertiesTarget = entry
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        // Details / Compact List Header
                        if (viewMode == ExplorerViewMode.DETAILS) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(winColors.windowSurface)
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                TableSortHeader("Name", FileSortField.NAME, sortField, sortAscending, Modifier.weight(2.2f)) {
                                    if (sortField == FileSortField.NAME) sortAscending = !sortAscending else { sortField = FileSortField.NAME; sortAscending = true }
                                }
                                TableSortHeader("Type", FileSortField.TYPE, sortField, sortAscending, Modifier.weight(0.95f)) {
                                    if (sortField == FileSortField.TYPE) sortAscending = !sortAscending else { sortField = FileSortField.TYPE; sortAscending = true }
                                }
                                TableSortHeader("Size", FileSortField.SIZE, sortField, sortAscending, Modifier.weight(0.85f)) {
                                    if (sortField == FileSortField.SIZE) sortAscending = !sortAscending else { sortField = FileSortField.SIZE; sortAscending = true }
                                }
                                TableSortHeader("Date modified", FileSortField.DATE, sortField, sortAscending, Modifier.weight(1.1f)) {
                                    if (sortField == FileSortField.DATE) sortAscending = !sortAscending else { sortField = FileSortField.DATE; sortAscending = false }
                                }
                            }
                            HorizontalDivider(color = winColors.divider)
                        }
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(entries, key = { it.id }) { entry ->
                                val selected = entry.id in selectedIds
                                val modText = remember(entry.lastModifiedMs) {
                                    if (entry.lastModifiedMs > 0L) SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(entry.lastModifiedMs))
                                    else "—"
                                }
                                val typeLabel = if (entry.isDirectory) "Folder" else entry.name.substringAfterLast('.', "FILE").uppercase()
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (selected) winColors.selectionBg else Color.Transparent)
                                            .pointerInput(entry.id) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        val ev = awaitPointerEvent()
                                                        if (ev.type == PointerEventType.Press && ev.buttons.isSecondaryPressed) {
                                                            if (entry.id !in selectedIds) selectedIds = setOf(entry.id)
                                                            contextMenuEntry = entry
                                                        }
                                                    }
                                                }
                                            }
                                            .pointerInput(entry.id, selected, multiSelectMode) {
                                                detectTapGestures(
                                                    onTap = {
                                                        if (multiSelectMode) {
                                                            selectedIds = if (selected) selectedIds - entry.id else selectedIds + entry.id
                                                        } else if (selected) {
                                                            openEntry(entry)
                                                        } else {
                                                            selectedIds = setOf(entry.id)
                                                        }
                                                    },
                                                    onDoubleTap = { openEntry(entry) },
                                                    onLongPress = {
                                                        if (entry.id !in selectedIds) selectedIds = setOf(entry.id)
                                                        contextMenuEntry = entry
                                                    }
                                                )
                                            }
                                            .padding(horizontal = 8.dp, vertical = if (viewMode == ExplorerViewMode.LIST) 4.dp else 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(modifier = Modifier.weight(2.2f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(
                                                fileEntryIcon(entry),
                                                contentDescription = null,
                                                tint = fileEntryColor(entry, winColors.accentLight),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(entry.name, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(typeLabel, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.weight(0.95f))
                                        Text(
                                            if (entry.isDirectory) {
                                                if (entry.sourceKind == FileSourceKind.ANDROID_SAF) "Folder" else "${entry.sizeBytes} items"
                                            } else FileSystemManager.formatBytes(entry.sizeBytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = winColors.textSecondary,
                                            modifier = Modifier.weight(0.85f)
                                        )
                                        Text(modText, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, modifier = Modifier.weight(1.1f))
                                    }

                                    FileEntryContextMenu(
                                        expanded = contextMenuEntry?.id == entry.id,
                                        entry = entry,
                                        onDismiss = { contextMenuEntry = null },
                                        onOpen = { contextMenuEntry = null; openEntry(entry) },
                                        onOpenWithAndroid = {
                                            contextMenuEntry = null
                                            fs.openEntryWithAndroidApp(entry)
                                                .onFailure { viewModel.showToast(it.localizedMessage ?: "No compatible app found") }
                                        },
                                        onShare = {
                                            contextMenuEntry = null
                                            fs.shareEntries(listOf(entry))
                                                .onFailure { viewModel.showToast(it.localizedMessage ?: "Share failed") }
                                        },
                                        onCopy = {
                                            contextMenuEntry = null
                                            fs.setClipboard(listOf(entry), ClipboardOp.COPY)
                                            viewModel.showToast("Copied ${entry.name}")
                                        },
                                        onCut = {
                                            contextMenuEntry = null
                                            fs.setClipboard(listOf(entry), ClipboardOp.CUT)
                                            viewModel.showToast("Cut ${entry.name}")
                                        },
                                        onRename = {
                                            contextMenuEntry = null
                                            renameTarget = entry
                                            renameInput = entry.name
                                        },
                                        onDelete = {
                                            contextMenuEntry = null
                                            deleteConfirmTargets = listOf(entry)
                                        },
                                        onProperties = {
                                            contextMenuEntry = null
                                            propertiesTarget = entry
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Status Bar
        HorizontalDivider(color = winColors.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowSurface)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "${entries.size} items • ${selectedIds.size} selected (Right-click or long-press for menu)",
                style = MaterialTheme.typography.labelSmall,
                color = winColors.textSecondary
            )
            Text(
                when (currentLoc.section) {
                    ExplorerSection.ANDROID_SAF -> "Real Android Storage (SAF)"
                    ExplorerSection.THIS_PC -> "Real Android Storage Telemetry"
                    else -> "Real Device MediaStore + SAF"
                },
                style = MaterialTheme.typography.labelSmall,
                color = winColors.accentLight
            )
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create New Folder (Device Storage)") },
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
                        val tree = activeSafTree
                        if (tree != null) {
                            fs.createSafFolder(tree, currentLoc.safDocStack.lastOrNull()?.first, name)
                                .onSuccess { viewModel.showToast("Created folder '$name' on device storage") }
                                .onFailure { viewModel.showToast(it.localizedMessage ?: "Could not create folder") }
                        }
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } }
        )
    }

    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("Create New File (Device Storage)") },
            text = {
                OutlinedTextField(
                    value = newFileName,
                    onValueChange = { newFileName = it },
                    label = { Text("File name (e.g. notes.txt)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newFileName
                    showNewFileDialog = false
                    scope.launch {
                        val tree = activeSafTree
                        if (tree != null) {
                            fs.createSafFile(tree, currentLoc.safDocStack.lastOrNull()?.first, name)
                                .onSuccess { viewModel.showToast("Created file '$name' on device storage") }
                                .onFailure { viewModel.showToast(it.localizedMessage ?: "Could not create file") }
                        }
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") } }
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

    if (deleteConfirmTargets.isNotEmpty()) {
        val hasRealDeviceFiles = deleteConfirmTargets.any { it.sourceKind != FileSourceKind.VIRTUAL_LOCAL }
        AlertDialog(
            onDismissRequest = { deleteConfirmTargets = emptyList() },
            title = { Text(if (hasRealDeviceFiles) "Permanently Delete Real Device File(s)?" else "Delete File(s)?") },
            text = {
                Text(
                    if (hasRealDeviceFiles) {
                        "Are you sure you want to permanently delete ${deleteConfirmTargets.size} item(s) from actual Android device storage? This action cannot be undone."
                    } else {
                        "Move ${deleteConfirmTargets.size} item(s) to Recycle Bin?"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val items = deleteConfirmTargets
                    deleteConfirmTargets = emptyList()
                    scope.launch {
                        var deleted = 0
                        var lastErr: String? = null
                        items.forEach { item ->
                            fs.deleteEntry(item)
                                .onSuccess { deleted++ }
                                .onFailure { lastErr = it.localizedMessage }
                        }
                        if (lastErr != null) viewModel.showToast(lastErr)
                        else viewModel.showToast(if (hasRealDeviceFiles) "Permanently deleted $deleted real file(s)" else "Moved $deleted item(s) to Recycle Bin")
                    }
                }) { Text(if (hasRealDeviceFiles) "Delete Permanently" else "Delete", color = Color(0xFFFF5C67)) }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmTargets = emptyList() }) { Text("Cancel") } }
        )
    }

    propertiesTarget?.let { target ->
        val ext = if (target.isDirectory) "Folder" else target.name.substringAfterLast('.', "None").uppercase()
        val modifiedFormatted = if (target.lastModifiedMs > 0L) {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(target.lastModifiedMs))
        } else "Unknown"
        val sourceLabel = when (target.sourceKind) {
            FileSourceKind.ANDROID_SAF -> "Real Android Storage (SAF)"
            FileSourceKind.MEDIA_STORE -> "Real Android MediaStore"
            FileSourceKind.VIRTUAL_LOCAL -> "COREX Local App Storage"
        }
        AlertDialog(
            onDismissRequest = { propertiesTarget = null },
            title = { Text("${target.name} — Properties") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Name: ${target.name}", style = MaterialTheme.typography.bodySmall)
                    Text("Extension / Kind: $ext (${target.mimeType})", style = MaterialTheme.typography.bodySmall)
                    Text("Storage Source: $sourceLabel", style = MaterialTheme.typography.bodySmall)
                    Text("Location: ${target.relativeLocation.ifBlank { target.path }}", style = MaterialTheme.typography.bodySmall)
                    Text("Size: ${if (target.isDirectory) "Folder" else "${FileSystemManager.formatBytes(target.sizeBytes)} (${target.sizeBytes} bytes)"}", style = MaterialTheme.typography.bodySmall)
                    Text("Modified: $modifiedFormatted", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { propertiesTarget = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun ThisPcRealStoragePane(
    fs: FileSystemManager,
    safMounts: List<SafMountInfo>,
    onOpenAndroidDir: (String) -> Unit,
    onOpenSafMount: (SafMountInfo) -> Unit,
    onAuthorizeStorage: (Uri?) -> Unit
) {
    val winColors = LocalWin10Colors.current
    val volumes = remember(safMounts) { fs.getStorageVolumes() }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Android Device Directories", style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
                OutlinedButton(onClick = { onAuthorizeStorage(fs.buildSafInitialUriHint(null)) }) {
                    Text("Authorize Folder (SAF)", style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FileSystemManager.ANDROID_COMMON_DIRECTORIES.forEach { folder ->
                    val isLinked = fs.findAuthorizedMountForDirectory(folder) != null
                    Column(
                        modifier = Modifier
                            .width(106.dp)
                            .background(winColors.windowSurface)
                            .border(1.dp, if (isLinked) winColors.accent else winColors.divider)
                            .clickable { onOpenAndroidDir(folder) }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = when (folder) {
                                "Download" -> Icons.Filled.Download
                                "Documents" -> Icons.Filled.Description
                                "Pictures", "DCIM" -> Icons.Filled.Image
                                "Movies" -> Icons.Filled.VideoFile
                                "Music" -> Icons.Filled.MusicNote
                                else -> Icons.Filled.Folder
                            },
                            contentDescription = folder,
                            tint = Color(0xFFE0B43E),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(folder, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                        Text(
                            if (isLinked) "Connected" else "Tap to grant",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLinked) Color(0xFF4ADE80) else winColors.textSecondary
                        )
                    }
                }
            }
        }

        item {
            Text("Devices and Storage (Live Android StatFs)", style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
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
                                val matchingMount = safMounts.firstOrNull { it.uriString == vol.pathOrUri }
                                if (matchingMount != null) {
                                    onOpenSafMount(matchingMount)
                                } else {
                                    onAuthorizeStorage(fs.buildSafInitialUriHint(null))
                                }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (vol.isRemovableSd) Icons.Filled.SdStorage else Icons.Filled.Storage,
                            contentDescription = vol.label,
                            tint = winColors.accentLight,
                            modifier = Modifier.size(32.dp)
                        )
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
                                "${FileSystemManager.formatBytes(used)} used • ${FileSystemManager.formatBytes(vol.freeBytes)} available of ${FileSystemManager.formatBytes(vol.totalBytes)}",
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
private fun SidebarHeader(title: String) {
    val winColors = LocalWin10Colors.current
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = winColors.textSecondary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun SidebarNavRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) winColors.selectionBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = label, tint = winColors.accentLight, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TableSortHeader(
    label: String,
    field: FileSortField,
    activeField: FileSortField,
    ascending: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    val suffix = if (activeField == field) (if (ascending) " ▲" else " ▼") else ""
    Text(
        text = label + suffix,
        style = MaterialTheme.typography.labelSmall,
        color = if (activeField == field) winColors.accentLight else winColors.textSecondary,
        modifier = modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun FileEntryContextMenu(
    expanded: Boolean,
    entry: FileEntry,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onOpenWithAndroid: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onProperties: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text("Open") }, onClick = onOpen)
        if (!entry.isDirectory) {
            DropdownMenuItem(text = { Text("Open with Android App") }, onClick = onOpenWithAndroid)
            DropdownMenuItem(text = { Text("Share") }, onClick = onShare)
        }
        DropdownMenuItem(text = { Text("Copy") }, onClick = onCopy)
        DropdownMenuItem(text = { Text("Cut / Move") }, onClick = onCut)
        DropdownMenuItem(text = { Text("Rename") }, onClick = onRename)
        DropdownMenuItem(text = { Text("Delete", color = Color(0xFFFF5C67)) }, onClick = onDelete)
        DropdownMenuItem(text = { Text("Properties") }, onClick = onProperties)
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

private fun fileEntryIcon(entry: FileEntry): ImageVector {
    val ext = entry.name.substringAfterLast('.', "").lowercase()
    return when {
        entry.isDirectory -> Icons.Filled.Folder
        ext == "apk" -> Icons.Filled.Android
        ext in setOf("zip", "rar", "7z", "tar", "gz") -> Icons.Filled.FolderZip
        ext == "pdf" -> Icons.Filled.PictureAsPdf
        entry.mimeType.startsWith("image/") -> Icons.Filled.Image
        entry.mimeType.startsWith("audio/") -> Icons.Filled.AudioFile
        entry.mimeType.startsWith("video/") -> Icons.Filled.VideoFile
        entry.mimeType.startsWith("text/") -> Icons.Filled.Description
        else -> Icons.AutoMirrored.Filled.InsertDriveFile
    }
}

private fun fileEntryColor(entry: FileEntry, defaultAccent: Color): Color {
    val ext = entry.name.substringAfterLast('.', "").lowercase()
    return when {
        entry.isDirectory -> Color(0xFFE0B43E)
        ext == "apk" -> Color(0xFF4ADE80)
        ext == "pdf" -> Color(0xFFFF5C67)
        ext in setOf("zip", "rar", "7z") -> Color(0xFFF59E0B)
        else -> defaultAccent
    }
}
