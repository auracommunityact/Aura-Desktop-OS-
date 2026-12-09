package com.example.win10.model

import androidx.compose.ui.graphics.Color
import java.util.UUID

enum class Win10AppId(val defaultTitle: String, val category: String) {
    FILE_EXPLORER("COREX File Explorer", "System"),
    VEYRA_BROWSER("COREX Browser", "Internet"),
    SETTINGS("COREX Settings", "System"),
    TERMINAL("COREX Terminal", "System"),
    NOTEPAD("COREX Notepad", "Accessories"),
    CALCULATOR("COREX Calculator", "Accessories"),
    PAINT("Paint Studio", "Graphics"),
    PHOTOS("Photos", "Media"),
    MEDIA_PLAYER("COREX Media Player", "Media"),
    CLOCK("Clock", "Productivity"),
    CALENDAR("Calendar", "Productivity"),
    TASK_MANAGER("COREX Task Manager", "System"),
    CONTROL_PANEL("COREX Control Center", "System"),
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
    WIN10_BLUE("win10_blue", "COREX Hero Blue"),
    ALPINE_TWILIGHT("alpine_twilight", "Alpine Twilight"),
    DARK_SLATE("dark_slate", "Midnight Black"),
    DEEP_TEAL("deep_teal", "Electric Horizon"),
    CUSTOM_URI("custom_uri", "Custom Picture")
}

enum class Win10AccentColor(val id: String, val label: String, val hex: Long) {
    CORE_BLUE("core_blue", "Core Blue", 0xFF3478F6),
    ELECTRIC_CYAN("electric_cyan", "Electric Cyan", 0xFF00D9FF),
    WINDOWS_BLUE("blue", "Classic Blue", 0xFF0078D7),
    EMERALD("green", "Forest Green", 0xFF107C10),
    IRIS_VIOLET("purple", "Iris Purple", 0xFF744DA9),
    CRIMSON("crimson", "Crimson", 0xFFE81123),
    AMBER("amber", "Amber Gold", 0xFFFF8C00),
    SLATE("slate", "Silver Slate", 0xFF515C6B);

    fun toColor(): Color = Color(hex)
}

enum class CursorAppearance(val id: String, val label: String) {
    CLASSIC_WHITE("classic_white", "Classic White"),
    MIDNIGHT_DARK("midnight_dark", "Midnight Dark"),
    ELECTRIC_CYAN("electric_cyan", "Electric Cyan")
}

enum class DesktopIconSizePreset(val id: String, val label: String, val scale: Float) {
    SMALL("small", "Small Icons", 0.75f),
    MEDIUM("medium", "Medium Icons", 1.00f),
    LARGE("large", "Large Icons", 1.40f),
    CUSTOM("custom", "Custom Size", 1.00f)
}

enum class PointerShapeOption(
    val id: String,
    val label: String,
    val description: String,
    val isPrimarySelectable: Boolean = true
) {
    CLASSIC_ARROW("classic_arrow", "Classic Arrow", "Standard desktop arrow"),
    WINDOWS_ARROW("windows_arrow", "Windows Style Arrow", "Windows 10-inspired arrow"),
    LARGE_ARROW("large_arrow", "Large Arrow", "Enlarged arrow"),
    BLACK_ARROW("black_arrow", "Black Arrow", "Solid black pointer"),
    WHITE_ARROW("white_arrow", "White Arrow", "White pointer with dark outline"),
    INVERTED_POINTER("inverted_pointer", "Inverted Pointer", "High-contrast inverted appearance"),
    PRECISION_CROSSHAIR("precision_crosshair", "Precision Crosshair", "Cross-shaped precision cursor"),
    TEXT_IBEAM("text_ibeam", "Text I-Beam", "Text selection cursor"),
    HAND("hand", "Hand Pointer", "For clickable links and buttons"),
    MOVE("move", "Move Cursor", "For dragging windows and objects"),
    RESIZE_EW("resize_ew", "Horizontal Resize", "For horizontal resizing"),
    RESIZE_NS("resize_ns", "Vertical Resize", "For vertical resizing"),
    RESIZE_DIAGONAL("resize_diagonal", "Diagonal Resize", "For diagonal resizing"),
    BUSY("busy", "Busy Cursor", "For loading operations")
}

enum class PointerColorPreset(val id: String, val label: String, val argb: Long) {
    WHITE("white", "White", 0xFFFFFFFF),
    BLACK("black", "Black", 0xFF10131C),
    BLUE("blue", "Blue", 0xFF3478F6),
    CYAN("cyan", "Cyan", 0xFF00D9FF),
    YELLOW("yellow", "Yellow", 0xFFFFD60A),
    CUSTOM("custom", "Custom", 0xFFFF4D8D);

    fun toColor(customArgb: Long = argb): Color =
        Color(if (this == CUSTOM) customArgb else argb)
}

enum class LeftClickBehavior(val id: String, val label: String) {
    STANDARD("standard", "Standard (Tap = Left-click)"),
    SWAPPED("swapped", "Left-Handed (Swap Left & Right)")
}

enum class ExplorerViewMode(val label: String) {
    LARGE_ICONS("Large icons"),
    SMALL_ICONS("Small icons"),
    LIST("List"),
    DETAILS("Details")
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

data class PointerSettings(
    val pointerSizePercent: Int = 50,
    val pointerShape: PointerShapeOption = PointerShapeOption.WINDOWS_ARROW,
    val pointerColorPreset: PointerColorPreset = PointerColorPreset.WHITE,
    val customPointerColorArgb: Long = 0xFFFF4D8D,
    val pointerOutlineEnabled: Boolean = true,
    val pointerShadowEnabled: Boolean = true,
    val cursorSensitivity: Float = 1.0f,
    val pointerSpeed: Float = 1.0f,
    val cursorScale: Float = 1.0f,
    val cursorAppearance: CursorAppearance = CursorAppearance.CLASSIC_WHITE,
    val pointerAcceleration: Boolean = true,
    val leftClickBehavior: LeftClickBehavior = LeftClickBehavior.STANDARD,
    val rightClickGestureEnabled: Boolean = true,
    val scrollGestureEnabled: Boolean = true,
    val gestureSensitivity: Float = 1.0f,
    val dragSensitivity: Float = 1.0f,
    val scrollSpeed: Float = 1.0f,
    val horizontalScrollEnabled: Boolean = true,
    val naturalScrollDirection: Boolean = false,
    val doubleClickSpeedMs: Long = 320L,
    val touchPointerModeEnabled: Boolean = true
)

data class TouchpadSettings(
    val pointerSpeed: Float = 1.0f,
    val sensitivity: Float = 1.0f,
    val tapToClickEnabled: Boolean = true,
    val doubleTapToClickEnabled: Boolean = true,
    val naturalScrollingEnabled: Boolean = false,
    val twoFingerScrollingEnabled: Boolean = true,
    val rightClickGestureEnabled: Boolean = true,
    val dragAndDropGestureEnabled: Boolean = true,
    val pinchToZoomEnabled: Boolean = true,
    val showClickButtons: Boolean = true
)

data class PersonalizationState(
    val isDarkMode: Boolean = true,
    val accentColor: Win10AccentColor = Win10AccentColor.CORE_BLUE,
    val wallpaper: Win10Wallpaper = Win10Wallpaper.WIN10_BLUE,
    val customWallpaperUri: String? = null,
    val wallpaperFitMode: WallpaperFitMode = WallpaperFitMode.FILL,
    val showDesktopIcons: Boolean = true,
    val desktopIconScale: Float = 1.0f,
    val desktopIconSizePreset: DesktopIconSizePreset = DesktopIconSizePreset.MEDIUM,
    val taskbarSearchMode: TaskbarSearchMode = TaskbarSearchMode.BOX,
    val taskbarCompact: Boolean = false,
    val cursorScale: Float = 1.0f,
    val displayScale: Float = 1.0f,
    val orientationPref: ScreenOrientationPref = ScreenOrientationPref.LANDSCAPE,
    val pointerEnabled: Boolean = true,
    val pointerSettings: PointerSettings = PointerSettings(),
    val touchpadSettings: TouchpadSettings = TouchpadSettings(),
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
    CROSSHAIR,
    LOADING
}

data class PointerState(
    val enabled: Boolean = true,
    val touchPointerModeEnabled: Boolean = true,
    val xPx: Float = 420f,
    val yPx: Float = 240f,
    val shape: CursorShape = CursorShape.ARROW,
    val isPressed: Boolean = false,
    val isDragging: Boolean = false,
    val isHoveringExternalMouse: Boolean = false,
    val clickPulseId: Long = 0L,
    val clickPulseIsRight: Boolean = false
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
    ANDROID_SAF,
    MEDIA_STORE,
    VIRTUAL_LOCAL
}

enum class DeviceFileCategory(val label: String, val androidFolderHint: String) {
    PICTURES("Pictures", "Pictures"),
    VIDEOS("Videos", "Movies"),
    MUSIC("Music", "Music"),
    DOCUMENTS("Documents", "Documents"),
    DOWNLOADS("Downloads", "Download"),
    APKS_AND_ARCHIVES("APKs & Archives", "Download")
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
    val sourceKind: FileSourceKind,
    val relativeLocation: String = ""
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
    val canGoForward: Boolean = false,
    val isSecure: Boolean = true,
    val securityHost: String = "",
    val errorMessage: String? = null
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
    val dateIso: String,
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
