package com.example.win10.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.win10.manager.AccountManager
import com.example.win10.manager.DesktopManager
import com.example.win10.manager.FileSystemManager
import com.example.win10.manager.KeyboardManager
import com.example.win10.manager.NotificationManager
import com.example.win10.manager.PointerManager
import com.example.win10.manager.StartMenuManager
import com.example.win10.manager.TaskbarManager
import com.example.win10.manager.ThemeManager
import com.example.win10.manager.WindowManager
import com.example.win10.model.BookmarkEntry
import com.example.win10.model.CalendarEventItem
import com.example.win10.model.DesktopIconSizePreset
import com.example.win10.model.DownloadEntry
import com.example.win10.model.DownloadStatus
import com.example.win10.model.HistoryEntry
import com.example.win10.model.PointerSettings
import com.example.win10.model.SearchEngine
import com.example.win10.model.TouchpadSettings
import com.example.win10.model.WallpaperFitMode
import com.example.win10.model.Win10AppId
import com.example.win10.model.Win10Wallpaper
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

private val Context.win10AppDataStore by preferencesDataStore(name = "win10_appdata")

class Win10DesktopViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext

    val accountManager = AccountManager(appContext)
    val themeManager = ThemeManager(appContext)
    val windowManager = WindowManager()
    val desktopManager = DesktopManager()
    val taskbarManager = TaskbarManager(appContext)
    val startMenuManager = StartMenuManager(appContext)
    val pointerManager = PointerManager()
    val fileSystemManager = FileSystemManager(appContext)
    val notificationManager = NotificationManager(appContext)
    val keyboardManager = KeyboardManager()

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val bookmarkListAdapter = moshi.adapter<List<BookmarkEntry>>(
        Types.newParameterizedType(List::class.java, BookmarkEntry::class.java)
    )
    private val historyListAdapter = moshi.adapter<List<HistoryEntry>>(
        Types.newParameterizedType(List::class.java, HistoryEntry::class.java)
    )
    private val calendarListAdapter = moshi.adapter<List<CalendarEventItem>>(
        Types.newParameterizedType(List::class.java, CalendarEventItem::class.java)
    )

    private val keyBookmarks = stringPreferencesKey("veyra_bookmarks_json")
    private val keyHistory = stringPreferencesKey("veyra_history_json")
    private val keyCalendarEvents = stringPreferencesKey("calendar_events_json")

    private val _bootCompleted = MutableStateFlow(false)
    val bootCompleted: StateFlow<Boolean> = _bootCompleted.asStateFlow()

    private val _altTabVisible = MutableStateFlow(false)
    val altTabVisible: StateFlow<Boolean> = _altTabVisible.asStateFlow()

    private val _altTabSelectedIndex = MutableStateFlow(0)
    val altTabSelectedIndex: StateFlow<Int> = _altTabSelectedIndex.asStateFlow()

    private val _runDialogVisible = MutableStateFlow(false)
    val runDialogVisible: StateFlow<Boolean> = _runDialogVisible.asStateFlow()

    private val _bookmarks = MutableStateFlow(defaultBookmarks())
    val bookmarks: StateFlow<List<BookmarkEntry>> = _bookmarks.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    private val _downloads = MutableStateFlow<List<DownloadEntry>>(emptyList())
    val downloads: StateFlow<List<DownloadEntry>> = _downloads.asStateFlow()

    private val _searchEngine = MutableStateFlow(SearchEngine.GOOGLE)
    val searchEngine: StateFlow<SearchEngine> = _searchEngine.asStateFlow()

    private val _browserDesktopMode = MutableStateFlow(true)
    val browserDesktopMode: StateFlow<Boolean> = _browserDesktopMode.asStateFlow()

    private val _browserJsEnabled = MutableStateFlow(true)
    val browserJsEnabled: StateFlow<Boolean> = _browserJsEnabled.asStateFlow()

    private val _browserCookiesEnabled = MutableStateFlow(true)
    val browserCookiesEnabled: StateFlow<Boolean> = _browserCookiesEnabled.asStateFlow()

    private val _calendarEvents = MutableStateFlow<List<CalendarEventItem>>(emptyList())
    val calendarEvents: StateFlow<List<CalendarEventItem>> = _calendarEvents.asStateFlow()

    private val _workspaceSizeDp = MutableStateFlow(960f to 540f)
    val workspaceSizeDp: StateFlow<Pair<Float, Float>> = _workspaceSizeDp.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _stagedWallpaperUri = MutableStateFlow<String?>(null)
    val stagedWallpaperUri: StateFlow<String?> = _stagedWallpaperUri.asStateFlow()

    private val _fullScreenTouchpadActive = MutableStateFlow(false)
    val fullScreenTouchpadActive: StateFlow<Boolean> = _fullScreenTouchpadActive.asStateFlow()

    init {
        viewModelScope.launch {
            accountManager.initialize()
            themeManager.initialize()
            taskbarManager.initialize()
            startMenuManager.initialize()
            loadPersistedAppData()
            val theme = themeManager.state.value
            desktopManager.setIconScale(theme.desktopIconScale, theme.desktopIconSizePreset)
            pointerManager.restorePersistedState(
                enabled = theme.pointerEnabled,
                touchPointerModeEnabled = theme.pointerSettings.touchPointerModeEnabled
            )
            fileSystemManager.startObservingDeviceStorage()
            notificationManager.refreshTelemetry()
        }

        // Keep real Android battery/network/RAM/storage telemetry updated periodically
        viewModelScope.launch {
            while (isActive) {
                notificationManager.refreshTelemetry()
                delay(5000L)
            }
        }
    }

    override fun onCleared() {
        fileSystemManager.stopObservingDeviceStorage()
        super.onCleared()
    }

    fun markBootComplete() {
        _bootCompleted.value = true
    }

    fun updateWorkspaceSize(widthDp: Float, heightDp: Float) {
        if (widthDp > 0f && heightDp > 0f) {
            _workspaceSizeDp.value = widthDp to heightDp
        }
    }

    fun onSignedIn(userId: String, displayName: String) {
        viewModelScope.launch {
            fileSystemManager.initialize(userId)
            notificationManager.pushNotification(
                Win10AppId.SETTINGS,
                "Welcome to COREX Desktop, $displayName",
                "Desktop session ready. Slide anywhere to move the arrow cursor, tap to click, or connect a mouse & keyboard."
            )
        }
    }

    fun launchApp(appId: Win10AppId, launchArg: String? = null, customTitle: String? = null) {
        val (w, h) = _workspaceSizeDp.value
        windowManager.openApp(
            appId = appId,
            workspaceWidthDp = w,
            workspaceHeightDp = h,
            launchArg = launchArg,
            customTitle = customTitle
        )
        taskbarManager.closeFlyouts()
        desktopManager.dismissContextMenu()
        _runDialogVisible.value = false
        _altTabVisible.value = false
        viewModelScope.launch { startMenuManager.recordAppLaunch(appId) }
    }

    fun triggerAltTab(reverse: Boolean = false) {
        val ordered = windowManager.orderedWindowsForSwitcher()
        if (ordered.isEmpty()) return
        if (!_altTabVisible.value) {
            _altTabVisible.value = true
            _altTabSelectedIndex.value = if (ordered.size > 1) 1 else 0
        } else {
            val count = ordered.size
            val next = if (reverse) {
                (_altTabSelectedIndex.value - 1 + count) % count
            } else {
                (_altTabSelectedIndex.value + 1) % count
            }
            _altTabSelectedIndex.value = next
        }
    }

    fun commitAltTabSelection() {
        if (!_altTabVisible.value) return
        val ordered = windowManager.orderedWindowsForSwitcher()
        val chosen = ordered.getOrNull(_altTabSelectedIndex.value)
        _altTabVisible.value = false
        if (chosen != null) {
            windowManager.focusWindow(chosen.id)
        }
    }

    fun dismissAltTab() {
        _altTabVisible.value = false
    }

    fun openRunDialog() {
        taskbarManager.closeFlyouts()
        desktopManager.dismissContextMenu()
        _runDialogVisible.value = true
    }

    fun closeRunDialog() {
        _runDialogVisible.value = false
    }

    fun executeRunCommand(rawCommand: String) {
        val cmd = rawCommand.trim()
        val lower = cmd.lowercase()
        _runDialogVisible.value = false
        when {
            lower in setOf("explorer", "files", "file explorer") -> launchApp(Win10AppId.FILE_EXPLORER)
            lower in setOf("browser", "corex", "web", "gecko", "firefox") -> launchApp(Win10AppId.VEYRA_BROWSER)
            lower in setOf("cmd", "terminal", "sh", "bash", "console") -> launchApp(Win10AppId.TERMINAL)
            lower in setOf("notepad", "note") -> launchApp(Win10AppId.NOTEPAD)
            lower in setOf("calc", "calculator") -> launchApp(Win10AppId.CALCULATOR)
            lower in setOf("settings", "ms-settings:") -> launchApp(Win10AppId.SETTINGS)
            lower in setOf("control", "control panel", "control center") -> launchApp(Win10AppId.CONTROL_PANEL)
            lower in setOf("taskmgr", "task manager") -> launchApp(Win10AppId.TASK_MANAGER)
            lower in setOf("paint", "mspaint") -> launchApp(Win10AppId.PAINT)
            lower in setOf("photos") -> launchApp(Win10AppId.PHOTOS)
            lower in setOf("media", "player") -> launchApp(Win10AppId.MEDIA_PLAYER)
            lower in setOf("clock") -> launchApp(Win10AppId.CLOCK)
            lower in setOf("calendar") -> launchApp(Win10AppId.CALENDAR)
            lower in setOf("downloads") -> launchApp(Win10AppId.DOWNLOADS_MANAGER)
            lower in setOf("code", "editor") -> launchApp(Win10AppId.TEXT_EDITOR)
            lower.startsWith("http://") || lower.startsWith("https://") || lower.contains('.') -> {
                val url = if (lower.startsWith("http://") || lower.startsWith("https://")) cmd else "https://$cmd"
                launchApp(Win10AppId.VEYRA_BROWSER, launchArg = url)
            }
            else -> showToast("COREX Run: unknown command '$cmd'")
        }
    }

    fun signOutAndResetSession() {
        windowManager.closeAll()
        taskbarManager.closeFlyouts()
        desktopManager.dismissContextMenu()
        keyboardManager.hide()
        _altTabVisible.value = false
        _runDialogVisible.value = false
        accountManager.signOut()
    }

    fun lockSession() {
        taskbarManager.closeFlyouts()
        desktopManager.dismissContextMenu()
        keyboardManager.hide()
        _altTabVisible.value = false
        _runDialogVisible.value = false
        accountManager.lockDesktop()
    }

    fun restartSimulator() {
        windowManager.closeAll()
        taskbarManager.closeFlyouts()
        desktopManager.dismissContextMenu()
        keyboardManager.hide()
        _altTabVisible.value = false
        _runDialogVisible.value = false
        _bootCompleted.value = false
        accountManager.lockDesktop()
        showToast("COREX Desktop restarting...")
    }

    fun showToast(message: String) {
        _statusToast.value = message
        viewModelScope.launch {
            delay(2800L)
            if (_statusToast.value == message) _statusToast.value = null
        }
    }

    fun setSearchEngine(engine: SearchEngine) {
        _searchEngine.value = engine
    }

    fun setBrowserDesktopMode(enabled: Boolean) {
        _browserDesktopMode.value = enabled
    }

    fun setBrowserJsEnabled(enabled: Boolean) {
        _browserJsEnabled.value = enabled
    }

    fun setBrowserCookiesEnabled(enabled: Boolean) {
        _browserCookiesEnabled.value = enabled
    }

    fun addBookmark(title: String, url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        val existing = _bookmarks.value.any { it.url == cleanUrl }
        if (existing) {
            showToast("Already bookmarked")
            return
        }
        val next = listOf(BookmarkEntry(title = title.ifBlank { cleanUrl }, url = cleanUrl)) + _bookmarks.value
        _bookmarks.value = next
        persistBookmarks(next)
        showToast("Bookmarked in COREX Browser")
    }

    fun removeBookmark(id: String) {
        val next = _bookmarks.value.filterNot { it.id == id }
        _bookmarks.value = next
        persistBookmarks(next)
    }

    fun recordHistory(title: String, url: String, isPrivate: Boolean) {
        if (isPrivate || url.isBlank() || url.startsWith("about:")) return
        val next = (listOf(HistoryEntry(title = title.ifBlank { url }, url = url)) +
            _history.value.filterNot { it.url == url }).take(120)
        _history.value = next
        persistHistory(next)
    }

    fun clearHistory() {
        _history.value = emptyList()
        persistHistory(emptyList())
        showToast("Browsing history cleared")
    }

    fun startRealDownload(url: String, suggestedFileName: String? = null) {
        val cleanName = FileSystemManager.sanitizeFileName(
            suggestedFileName?.takeIf { it.isNotBlank() }
                ?: url.substringAfterLast('/').substringBefore('?').ifBlank { "download_${System.currentTimeMillis()}.bin" }
        )
        val entryId = UUID.randomUUID().toString()
        val relPath = "Downloads/$cleanName"
        val initial = DownloadEntry(
            id = entryId,
            fileName = cleanName,
            sourceUrl = url,
            localPath = relPath,
            status = DownloadStatus.IN_PROGRESS
        )
        _downloads.update { listOf(initial) + it }
        notificationManager.pushNotification(
            Win10AppId.DOWNLOADS_MANAGER,
            "Downloading $cleanName",
            "Saving to COREX Workspace / Downloads"
        )

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 25_000
                    instanceFollowRedirects = true
                }
                val total = connection.contentLengthLong
                val mime = connection.contentType?.substringBefore(';')?.takeIf { it.isNotBlank() }
                    ?: FileSystemManager.guessMimeType(cleanName)

                var downloaded = 0L
                val savedMediaUri = fileSystemManager.deviceStorageProvider.saveToPublicDownloads(
                    fileName = cleanName,
                    mimeType = mime
                ) { output ->
                    connection.inputStream.use { input ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            _downloads.update { list ->
                                list.map {
                                    if (it.id == entryId) it.copy(bytesDownloaded = downloaded, totalBytes = total)
                                    else it
                                }
                            }
                        }
                    }
                }

                val finalLocation = if (savedMediaUri.isSuccess) {
                    savedMediaUri.getOrThrow().toString()
                } else {
                    // Fallback to local Downloads folder on pre-Q devices
                    val fallbackConn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 25_000
                        instanceFollowRedirects = true
                    }
                    val targetFile = fileSystemManager.folderFile(relPath)
                    targetFile.parentFile?.mkdirs()
                    downloaded = 0L
                    fallbackConn.inputStream.use { input ->
                        FileOutputStream(targetFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                _downloads.update { list ->
                                    list.map {
                                        if (it.id == entryId) it.copy(bytesDownloaded = downloaded, totalBytes = total)
                                        else it
                                    }
                                }
                            }
                        }
                    }
                    relPath
                }

                _downloads.update { list ->
                    list.map {
                        if (it.id == entryId) it.copy(
                            localPath = finalLocation,
                            bytesDownloaded = downloaded,
                            totalBytes = if (total > 0) total else downloaded,
                            status = DownloadStatus.COMPLETED
                        ) else it
                    }
                }
                notificationManager.pushNotification(
                    Win10AppId.DOWNLOADS_MANAGER,
                    "Download complete",
                    "$cleanName saved to Device Downloads (${FileSystemManager.formatBytes(downloaded)})."
                )
            } catch (e: Exception) {
                _downloads.update { list ->
                    list.map {
                        if (it.id == entryId) it.copy(status = DownloadStatus.FAILED) else it
                    }
                }
                notificationManager.pushNotification(
                    Win10AppId.DOWNLOADS_MANAGER,
                    "Download failed",
                    e.localizedMessage ?: "Unable to download $cleanName"
                )
            }
        }
    }

    fun removeDownloadRecord(id: String) {
        _downloads.update { list -> list.filterNot { it.id == id } }
    }

    fun addCalendarEvent(dateIso: String, title: String, timeLabel: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val next = _calendarEvents.value + CalendarEventItem(
            dateIso = dateIso,
            title = clean,
            timeLabel = timeLabel.ifBlank { "All day" }
        )
        _calendarEvents.value = next
        persistCalendarEvents(next)
    }

    fun removeCalendarEvent(id: String) {
        val next = _calendarEvents.value.filterNot { it.id == id }
        _calendarEvents.value = next
        persistCalendarEvents(next)
    }

    fun updatePointerSettings(transform: (PointerSettings) -> PointerSettings) {
        viewModelScope.launch {
            themeManager.update { current ->
                val updated = transform(current.pointerSettings)
                pointerManager.setTouchPointerModeEnabled(updated.touchPointerModeEnabled)
                current.copy(
                    cursorScale = updated.cursorScale,
                    pointerEnabled = if (updated.touchPointerModeEnabled) true else current.pointerEnabled,
                    pointerSettings = updated
                )
            }
        }
    }

    fun restoreDefaultPointerSettings() {
        val defaults = PointerSettings()
        pointerManager.setTouchPointerModeEnabled(defaults.touchPointerModeEnabled)
        viewModelScope.launch {
            themeManager.update { current ->
                current.copy(
                    pointerEnabled = true,
                    cursorScale = defaults.cursorScale,
                    pointerSettings = defaults
                )
            }
        }
        showToast("Mouse pointer, gesture & scroll settings restored to defaults")
    }

    fun enterFullScreenTouchpad() {
        // Ensure desktop cursor is visible while preserving every open window, session, and app state
        pointerManager.setEnabled(true)
        keyboardManager.hide()
        _fullScreenTouchpadActive.value = true
    }

    fun exitFullScreenTouchpad() {
        // Cleanly release any active drag visual state without modifying open windows or app sessions
        if (pointerManager.state.value.isDragging) {
            pointerManager.setDragging(false)
        }
        pointerManager.setPressed(false)
        _fullScreenTouchpadActive.value = false
    }

    fun toggleFullScreenTouchpad() {
        if (_fullScreenTouchpadActive.value) exitFullScreenTouchpad() else enterFullScreenTouchpad()
    }

    fun updateTouchpadSettings(transform: (TouchpadSettings) -> TouchpadSettings) {
        viewModelScope.launch {
            themeManager.update { current ->
                current.copy(touchpadSettings = transform(current.touchpadSettings))
            }
        }
    }

    fun restoreDefaultTouchpadSettings() {
        val defaults = TouchpadSettings()
        viewModelScope.launch {
            themeManager.update { current ->
                current.copy(touchpadSettings = defaults)
            }
        }
        showToast("Full-Screen Virtual Touchpad settings restored to defaults")
    }

    fun setDesktopIconSize(preset: DesktopIconSizePreset, customScale: Float? = null) {
        val targetScale = (customScale ?: preset.scale).coerceIn(0.50f, 2.00f)
        val effectivePreset = if (customScale != null) {
            ThemeManager.inferDesktopIconPreset(targetScale)
        } else {
            preset
        }
        desktopManager.setIconScale(targetScale, effectivePreset)
        viewModelScope.launch {
            themeManager.update { current ->
                current.copy(
                    desktopIconScale = targetScale,
                    desktopIconSizePreset = effectivePreset
                )
            }
        }
    }

    fun toggleTouchPointerMode() {
        val next = !pointerManager.state.value.touchPointerModeEnabled
        pointerManager.setTouchPointerModeEnabled(next)
        viewModelScope.launch {
            themeManager.update { current ->
                current.copy(
                    pointerEnabled = if (next) true else current.pointerEnabled,
                    pointerSettings = current.pointerSettings.copy(touchPointerModeEnabled = next)
                )
            }
        }
        showToast(
            if (next) "Direct-Touch Desktop Cursor ON (Slide to move • Tap to click • 2-Finger tap = Right-Click)"
            else "Direct-Touch Cursor OFF (Standard Touch Mode)"
        )
    }

    fun togglePointerVisible() {
        val next = !pointerManager.state.value.enabled
        pointerManager.setEnabled(next)
        viewModelScope.launch {
            themeManager.update { current ->
                current.copy(
                    pointerEnabled = next,
                    pointerSettings = current.pointerSettings.copy(
                        touchPointerModeEnabled = if (!next) false else current.pointerSettings.touchPointerModeEnabled
                    )
                )
            }
        }
    }

    fun handleSafFolderSelected(uri: Uri?) {
        if (uri == null) {
            showToast("Folder authorization cancelled")
            return
        }
        viewModelScope.launch {
            fileSystemManager.setAuthorizedSafTree(uri)
                .onSuccess { mount ->
                    showToast("Connected '${mount.label}' via Storage Access Framework")
                    notificationManager.pushNotification(
                        Win10AppId.FILE_EXPLORER,
                        "Storage connected",
                        "Authorized Android folder '${mount.label}' is ready in COREX File Explorer."
                    )
                }
                .onFailure {
                    showToast(it.localizedMessage ?: "Permission denied or unable to access selected folder")
                }
        }
    }

    fun handleCustomWallpaperSelected(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            fileSystemManager.saveCustomWallpaperCopy(uri)
                .onSuccess { localFileUri ->
                    _stagedWallpaperUri.value = localFileUri
                    showToast("Wallpaper loaded into preview — tap Apply Wallpaper to set")
                }
                .onFailure {
                    showToast(it.localizedMessage ?: "Could not load selected image")
                }
        }
    }

    fun applyWallpaperCustomization(
        wallpaper: Win10Wallpaper,
        fitMode: WallpaperFitMode,
        customUri: String?
    ) {
        viewModelScope.launch {
            themeManager.update {
                it.copy(
                    wallpaper = wallpaper,
                    wallpaperFitMode = fitMode,
                    customWallpaperUri = if (wallpaper == Win10Wallpaper.CUSTOM_URI) {
                        customUri ?: it.customWallpaperUri
                    } else {
                        it.customWallpaperUri
                    }
                )
            }
            showToast("Desktop wallpaper saved (${fitMode.label})")
        }
    }

    private suspend fun loadPersistedAppData() = withContext(Dispatchers.IO) {
        val prefs = appContext.win10AppDataStore.data.first()
        prefs[keyBookmarks]?.let { raw ->
            runCatching { bookmarkListAdapter.fromJson(raw) }.getOrNull()?.let { _bookmarks.value = it }
        }
        prefs[keyHistory]?.let { raw ->
            runCatching { historyListAdapter.fromJson(raw) }.getOrNull()?.let { _history.value = it }
        }
        prefs[keyCalendarEvents]?.let { raw ->
            runCatching { calendarListAdapter.fromJson(raw) }.getOrNull()?.let { _calendarEvents.value = it }
        }
    }

    private fun persistBookmarks(items: List<BookmarkEntry>) {
        viewModelScope.launch(Dispatchers.IO) {
            appContext.win10AppDataStore.edit { it[keyBookmarks] = bookmarkListAdapter.toJson(items) }
        }
    }

    private fun persistHistory(items: List<HistoryEntry>) {
        viewModelScope.launch(Dispatchers.IO) {
            appContext.win10AppDataStore.edit { it[keyHistory] = historyListAdapter.toJson(items) }
        }
    }

    private fun persistCalendarEvents(items: List<CalendarEventItem>) {
        viewModelScope.launch(Dispatchers.IO) {
            appContext.win10AppDataStore.edit { it[keyCalendarEvents] = calendarListAdapter.toJson(items) }
        }
    }

    companion object {
        private fun defaultBookmarks(): List<BookmarkEntry> = listOf(
            BookmarkEntry(title = "Google", url = "https://www.google.com"),
            BookmarkEntry(title = "Wikipedia", url = "https://en.wikipedia.org"),
            BookmarkEntry(title = "GitHub", url = "https://github.com"),
            BookmarkEntry(title = "DuckDuckGo", url = "https://duckduckgo.com"),
            BookmarkEntry(title = "Mozilla MDN", url = "https://developer.mozilla.org")
        )
    }
}
