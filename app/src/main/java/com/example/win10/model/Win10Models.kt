package com.example.win10.model

import androidx.compose.ui.graphics.Color
import java.util.UUID

enum class Win10AppId(val defaultTitle: String, val category: String) {
    FILE_EXPLORER("File Explorer", "System"),
    VEYRA_BROWSER("Veyra Browser", "Internet"),
    SETTINGS("Settings", "System"),
    NOTEPAD("Notepad", "Accessories"),
    CALCULATOR("Calculator", "Accessories"),
    PAINT("Paint", "Graphics"),
    PHOTOS("Photos", "Media"),
    MEDIA_PLAYER("Media Player", "Media"),
    CLOCK("Clock", "Productivity"),
    CALENDAR("Calendar", "Productivity"),
    TASK_MANAGER("Task Manager", "System"),
    CONTROL_PANEL("Control Panel", "System"),
    RECYCLE_BIN("Recycle Bin", "System"),
    TEXT_EDITOR("Text Editor", "Productivity"),
    DOWNLOADS_MANAGER("Downloads Manager", "Internet")
}

enum class SnapMode {
    NONE,
    LEFT,
    RIGHT,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    MAXIMIZED
}

enum class ResizeEdge {
    TOP,
    BOTTOM,
    LEFT,
    RIGHT,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT
}

data class DesktopWindowState(
    val id: String = UUID.randomUUID().toString(),
    val appId: Win10AppId,
    val title: String = appId.defaultTitle,
    val xDp: Float = 64f,
    val yDp: Float = 36f,
    val widthDp: Float = 680f,
    val heightDp: Float = 440f,
    val minWidthDp: Float = 300f,
    val minHeightDp: Float = 220f,
    val zIndex: Int = 1,
    val isMinimized: Boolean = false,
    val snapMode: SnapMode = SnapMode.NONE,
    val launchArg: String? = null
) {
    val isMaximized: Boolean get() = snapMode == SnapMode.MAXIMIZED
}

data class DesktopIconState(
    val id: String,
    val appId: Win10AppId,
    val label: String,
    val col: Int,
    val row: Int,
    val isSelected: Boolean = false
)

enum class DesktopSessionPhase {
    OOBE_WELCOME,
    OOBE_CREATE_ACCOUNT,
    LOCK_SCREEN,
    LOGIN_SCREEN,
    DESKTOP
}

data class LocalUserAccount(
    val id: String = UUID.randomUUID().toString(),
    val username: String,
    val displayName: String,
    val avatarIndex: Int = 0,
    val passwordHash: String,
    val passwordSalt: String,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val isAdmin: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class Win10Wallpaper(val id: String, val label: String) {
    WIN10_BLUE("win10_blue", "Aura Hero Blue"),
    ALPINE_TWILIGHT("alpine_twilight", "Alpine Twilight"),
    DARK_SLATE("dark_slate", "Midnight Slate"),
    DEEP_TEAL("deep_teal", "Oceanic Glass"),
    CUSTOM_URI("custom_uri", "Custom Picture")
}

enum class Win10AccentColor(val id: String, val label: String, val hex: Long) {
    WINDOWS_BLUE("blue", "Default Blue", 0xFF0078D7),
    STEEL_CYAN("cyan", "Cerulean", 0xFF0099BC),
    EMERALD("green", "Forest Green", 0xFF107C10),
    IRIS_VIOLET("purple", "Iris Purple", 0xFF744DA9),
    CRIMSON("crimson", "Crimson", 0xFFE81123),
    AMBER("amber", "Amber Gold", 0xFFFF8C00),
    ROSE("rose", "Magenta", 0xFFC30052),
    SLATE("slate", "Storm Slate", 0xFF515C6B);

    fun toColor(): Color = Color(hex)
}

enum class TaskbarSearchMode(val label: String) {
    ICON("Show search icon"),
    BOX("Show search box"),
    HIDDEN("Hidden")
}

enum class ScreenOrientationPref(val label: String) {
    LANDSCAPE("Landscape (PC Default)"),
    AUTO("Auto-rotate"),
    PORTRAIT("Portrait")
}

enum class WallpaperFitMode(val id: String, val label: String) {
    FILL("fill", "Fill"),
    FIT("fit", "Fit"),
    STRETCH("stretch", "Stretch"),
    TILE("tile", "Tile"),
    CENTER("center", "Center")
}

data class PersonalizationState(
    val isDarkMode: Boolean = true,
    val accentColor: Win10AccentColor = Win10AccentColor.WINDOWS_BLUE,
    val wallpaper: Win10Wallpaper = Win10Wallpaper.WIN10_BLUE,
    val customWallpaperUri: String? = null,
    val wallpaperFitMode: WallpaperFitMode = WallpaperFitMode.FILL,
    val showDesktopIcons: Boolean = true,
    val taskbarSearchMode: TaskbarSearchMode = TaskbarSearchMode.BOX,
    val taskbarCompact: Boolean = false,
    val cursorScale: Float = 1.0f,
    val displayScale: Float = 1.0f,
    val orientationPref: ScreenOrientationPref = ScreenOrientationPref.LANDSCAPE,
    val showOnScreenTouchpad: Boolean = true,
    val pointerEnabled: Boolean = true,
    val mouseOnlyMode: Boolean = false,
    val controlBallExpanded: Boolean = false,
    val controlBallXFraction: Float = 0.88f,
    val controlBallYFraction: Float = 0.72f,
    val useNativeKeyboardFallback: Boolean = false
)

enum class CursorShape {
    ARROW,
    HAND,
    TEXT_IBEAM,
    MOVE,
    RESIZE_NWSE,
    RESIZE_NESW,
    RESIZE_EW,
    RESIZE_NS,
    LOADING
}

data class PointerState(
    val enabled: Boolean = true,
    val mouseOnlyMode: Boolean = false,
    val xPx: Float = 420f,
    val yPx: Float = 240f,
    val shape: CursorShape = CursorShape.ARROW,
    val isPressed: Boolean = false,
    val isDragLocked: Boolean = false,
    val isHoveringExternalMouse: Boolean = false,
    val showTouchpad: Boolean = true,
    val controlBallExpanded: Boolean = false,
    val controlBallXFraction: Float = 0.88f,
    val controlBallYFraction: Float = 0.72f,
    val touchpadX: Float = 24f,
    val touchpadY: Float = 24f
)

enum class ActiveFlyout {
    NONE,
    START_MENU,
    SEARCH,
    TASK_VIEW,
    ACTION_CENTER,
    CLOCK_CALENDAR,
    VOLUME,
    NETWORK,
    POWER_MENU
}

data class DesktopContextMenuState(
    val visible: Boolean = false,
    val xDp: Float = 0f,
    val yDp: Float = 0f,
    val targetIconId: String? = null
)

data class SystemNotification(
    val id: String = UUID.randomUUID().toString(),
    val appId: Win10AppId,
    val title: String,
    val body: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)

enum class FileSourceKind {
    VIRTUAL_LOCAL,
    ANDROID_SAF
}

data class FileEntry(
    val id: String,
    val name: String,
    val path: String,
    val uriString: String? = null,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val mimeType: String,
    val sourceKind: FileSourceKind
)

data class RecycleBinItem(
    val id: String = UUID.randomUUID().toString(),
    val originalName: String,
    val originalPath: String,
    val trashFileName: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val deletedAtMs: Long = System.currentTimeMillis()
)

enum class ClipboardOp {
    COPY,
    CUT
}

data class FileClipboardState(
    val entries: List<FileEntry> = emptyList(),
    val operation: ClipboardOp = ClipboardOp.COPY
)

enum class FileSortField(val label: String) {
    NAME("Name"),
    DATE("Date modified"),
    SIZE("Size"),
    TYPE("Type")
}

data class SafMountInfo(
    val uriString: String,
    val label: String,
    val isWritable: Boolean
)

data class StorageVolumeInfo(
    val label: String,
    val mountLabel: String,
    val totalBytes: Long,
    val freeBytes: Long,
    val isRealAndroidStorage: Boolean,
    val isRemovableSd: Boolean = false,
    val pathOrUri: String
)

enum class SearchEngine(val label: String, val queryUrlPrefix: String) {
    GOOGLE("Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
    BING("Bing", "https://www.bing.com/search?q=")
}

data class BrowserTabState(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Tab",
    val url: String = "https://www.google.com",
    val isPrivate: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false
)

data class BookmarkEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

data class HistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val visitedAtMs: Long = System.currentTimeMillis()
)

enum class DownloadStatus {
    IN_PROGRESS,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class DownloadEntry(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val sourceUrl: String,
    val localPath: String,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val status: DownloadStatus = DownloadStatus.IN_PROGRESS,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class CalendarEventItem(
    val id: String = UUID.randomUUID().toString(),
    val dateIso: String, // YYYY-MM-DD
    val title: String,
    val timeLabel: String = "All day"
)

enum class KeyboardLayoutMode(val label: String) {
    QWERTY("ENG US"),
    NUMPAD("123"),
    EMOJI("Emoji"),
    HINDI_QUICK("हिन्दी")
}

sealed interface VirtualKeyEvent {
    data class Text(val value: String) : VirtualKeyEvent
    data object Backspace : VirtualKeyEvent
    data object Enter : VirtualKeyEvent
    data object Tab : VirtualKeyEvent
    data object Escape : VirtualKeyEvent
    data object ArrowLeft : VirtualKeyEvent
    data object ArrowRight : VirtualKeyEvent
    data object ArrowUp : VirtualKeyEvent
    data object ArrowDown : VirtualKeyEvent
    data object SelectAll : VirtualKeyEvent
    data object Copy : VirtualKeyEvent
    data object Paste : VirtualKeyEvent
}

data class VirtualKeyboardState(
    val isVisible: Boolean = false,
    val isShift: Boolean = false,
    val isCapsLock: Boolean = false,
    val isCtrl: Boolean = false,
    val isAlt: Boolean = false,
    val layoutMode: KeyboardLayoutMode = KeyboardLayoutMode.QWERTY,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
)

data class SystemTelemetry(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val wifiConnected: Boolean = false,
    val networkLabel: String = "Offline",
    val mediaVolumePercent: Int = 60,
    val isMuted: Boolean = false,
    val focusAssistEnabled: Boolean = false,
    val totalRamBytes: Long = 0L,
    val availableRamBytes: Long = 0L,
    val appHeapUsedBytes: Long = 0L,
    val appHeapMaxBytes: Long = 0L,
    val internalTotalBytes: Long = 0L,
    val internalFreeBytes: Long = 0L,
    val cpuCores: Int = Runtime.getRuntime().availableProcessors()
)
