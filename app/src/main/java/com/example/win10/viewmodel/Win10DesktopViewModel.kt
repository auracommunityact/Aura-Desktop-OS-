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
import com.example.win10.model.ActiveFlyout
import com.example.win10.model.BookmarkEntry
import com.example.win10.model.CalendarEventItem
import com.example.win10.model.DesktopSessionPhase
import com.example.win10.model.DownloadEntry
import com.example.win10.model.DownloadStatus
import com.example.win10.model.HistoryEntry
import com.example.win10.model.SearchEngine
import com.example.win10.model.Win10AppId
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
import java.io.File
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

    private val _calendarEvents = MutableStateFlow<List<CalendarEventItem>>(emptyList())
    val calendarEvents: StateFlow<List<CalendarEventItem>> = _calendarEvents.asStateFlow()

    private val _workspaceSizeDp = MutableStateFlow(960f to 540f)
    val workspaceSizeDp: StateFlow<Pair<Float, Float>> = _workspaceSizeDp.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _stagedWallpaperUri = MutableStateFlow<String?>(null)
    val stagedWallpaperUri: StateFlow<String?> = _stagedWallpaperUri.asStateFlow()

    init {
        viewModelScope.launch {
            accountManager.initialize()
            themeManager.initialize()
            taskbarManager.initialize()
            startMenuManager.initialize()
            loadPersistedAppData()
            val theme = themeManager.state.value
            pointerManager.restorePersistedState(
                enabled = theme.pointerEnabled,
                mouseOnlyMode = theme.mouseOnlyMode,
                showControlBall = theme.showOnScreenTouchpad,
                expanded = theme.controlBallExpanded,
                xFraction = theme.controlBallXFraction,
                yFraction = theme.controlBallYFraction
            )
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
                "Welcome back, $displayName",
                "Aura Desktop OS local session initialized. All desktop windows and workspace files are ready."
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
        viewModelScope.launch { startMenuManager.recordAppLaunch(appId) }
    }

    fun signOutAndResetSession() {
        windowManager.closeAll()
        taskbarManager.closeFlyouts()
        desktopManager.dismissContextMenu()
        keyboardManager.hide()
        accountManager.signOut()
    }

    fun lockSession() {
        taskbarManager.closeFlyouts()
        desktopManager.dismissContextMenu()
        keyboardManager.hide()
        accountManager.lockDesktop()
    }

    fun restartSimulator() {
        windowManager.closeAll()
        taskbarManager.closeFlyouts()
        desktopManager.dismissContextMenu()
        keyboardManager.hide()
        accountManager.lockDesktop()
        showToast("Aura Desktop OS restarted.")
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
        showToast("Bookmarked in Veyra Browser")
    }

    fun removeBookmark(id: String) {
        val next = _bookmarks.value.filterNot { it.id == id }
        _bookmarks.value = next
        persistBookmarks(next)
    }

    fun recordHistory(title: String, url: String, isPrivate: Boolean) {
        if (isPrivate || url.isBlank() || url.startsWith("about:")) return
        val next = (listOf(HistoryEntry(title = title.ifBlank { url }, url = url)) +
            _history.value.filterNot { it.url == url }).take(100)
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
            "Saving to Virtual Workspace / Downloads"
        )

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12_000
                    readTimeout = 20_000
                    instanceFollowRedirects = true
                }
                val total = connection.contentLengthLong
                val targetFile = fileSystemManager.folderFile(relPath)
                targetFile.parentFile?.mkdirs()

                var downloaded = 0L
                connection.inputStream.use { input ->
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
                _downloads.update { list ->
                    list.map {
                        if (it.id == entryId) it.copy(
                            bytesDownloaded = downloaded,
                            totalBytes = if (total > 0) total else downloaded,
                            status = DownloadStatus.COMPLETED
                        ) else it
                    }
                }
                notificationManager.pushNotification(
                    Win10AppId.DOWNLOADS_MANAGER,
                    "Download complete",
                    "$cleanName saved to Downloads (${FileSystemManager.formatBytes(downloaded)})."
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
                    "${e.localizedMessage ?: "Unable to download $cleanName"}"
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

    fun toggleMouseOnlyMode() {
        val next = !pointerManager.state.value.mouseOnlyMode
        pointerManager.setMouseOnlyMode(next)
        viewModelScope.launch {
            themeManager.update {
                it.copy(
                    mouseOnlyMode = next,
                    pointerEnabled = if (next) true else it.pointerEnabled,
                    showOnScreenTouchpad = if (next) true else it.showOnScreenTouchpad
                )
            }
        }
        showToast(if (next) "PC Mouse-Only Mode ON — Desktop touch disabled" else "PC Mouse-Only Mode OFF — Touch restored")
    }

    fun togglePointerVisible() {
        val next = !pointerManager.state.value.enabled
        pointerManager.setEnabled(next)
        viewModelScope.launch {
            themeManager.update {
                it.copy(
                    pointerEnabled = next,
                    mouseOnlyMode = if (!next) false else it.mouseOnlyMode
                )
            }
        }
    }

    fun persistControlBallState(expanded: Boolean, xFrac: Float, yFrac: Float) {
        viewModelScope.launch {
            themeManager.update {
                it.copy(
                    controlBallExpanded = expanded,
                    controlBallXFraction = xFrac.coerceIn(0.02f, 0.94f),
                    controlBallYFraction = yFrac.coerceIn(0.04f, 0.84f)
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
                        "Authorized Android folder '${mount.label}' is ready in File Explorer."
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
        wallpaper: com.example.win10.model.Win10Wallpaper,
        fitMode: com.example.win10.model.WallpaperFitMode,
        customUri: String?
    ) {
        viewModelScope.launch {
            themeManager.update {
                it.copy(
                    wallpaper = wallpaper,
                    wallpaperFitMode = fitMode,
                    customWallpaperUri = if (wallpaper == com.example.win10.model.Win10Wallpaper.CUSTOM_URI) {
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
            BookmarkEntry(title = "DuckDuckGo", url = "https://duckduckgo.com")
        )
    }
}
