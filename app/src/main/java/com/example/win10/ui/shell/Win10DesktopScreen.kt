package com.example.win10.ui.shell

import android.app.Activity
import android.content.pm.ActivityInfo
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.win10.model.ActiveFlyout
import com.example.win10.model.DesktopSessionPhase
import com.example.win10.model.FileEntry
import com.example.win10.model.ScreenOrientationPref
import com.example.win10.model.Win10AppId
import com.example.win10.theme.LocalWin10Colors
import com.example.win10.theme.Win10DesktopTheme
import com.example.win10.ui.apps.CalculatorApp
import com.example.win10.ui.apps.CalendarApp
import com.example.win10.ui.apps.ClockApp
import com.example.win10.ui.apps.ControlPanelApp
import com.example.win10.ui.apps.DownloadsManagerApp
import com.example.win10.ui.apps.FileExplorerApp
import com.example.win10.ui.apps.MediaPlayerApp
import com.example.win10.ui.apps.NotepadApp
import com.example.win10.ui.apps.PaintApp
import com.example.win10.ui.apps.PhotosApp
import com.example.win10.ui.apps.RecycleBinApp
import com.example.win10.ui.apps.SettingsApp
import com.example.win10.ui.apps.TaskManagerApp
import com.example.win10.ui.apps.TextEditorApp
import com.example.win10.ui.apps.VeyraBrowserApp
import com.example.win10.ui.apps.Win10SettingsCategory
import com.example.win10.viewmodel.Win10DesktopViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Win10SimulatorRoot(
    viewModel: Win10DesktopViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    val accountState by viewModel.accountManager.state.collectAsState()
    val personalization by viewModel.themeManager.state.collectAsState()
    val telemetry by viewModel.notificationManager.telemetry.collectAsState()
    val keyboardState by viewModel.keyboardManager.state.collectAsState()
    val pointerState by viewModel.pointerManager.state.collectAsState()

    // Apply requested screen orientation preference
    LaunchedEffect(personalization.orientationPref) {
        activity?.requestedOrientation = when (personalization.orientationPref) {
            ScreenOrientationPref.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            ScreenOrientationPref.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            ScreenOrientationPref.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Initialize workspace whenever an account signs into the desktop
    LaunchedEffect(accountState.phase, accountState.activeAccountId) {
        val acc = accountState.activeAccount
        if (accountState.phase == DesktopSessionPhase.DESKTOP && acc != null) {
            viewModel.onSignedIn(acc.id, acc.displayName)
        }
    }

    Win10DesktopTheme(personalization = personalization) {
        if (!accountState.isLoaded) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xFF005A9E)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Win10StartLogoIcon(tint = Color.White, size = 56.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Starting Aura Desktop OS...", color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
            }
            return@Win10DesktopTheme
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when (accountState.phase) {
                DesktopSessionPhase.OOBE_WELCOME -> {
                    Win10OobeWelcomeScreen(
                        onGetStarted = { viewModel.accountManager.proceedToAccountSetup() }
                    )
                }

                DesktopSessionPhase.OOBE_CREATE_ACCOUNT -> {
                    Win10OobeAccountSetupScreen(
                        authError = accountState.authError,
                        onCreateAccount = { name, pwd, confirm, pin, avatar ->
                            scope.launch {
                                viewModel.accountManager.createAccount(
                                    displayName = name,
                                    password = pwd,
                                    confirmPassword = confirm,
                                    pin = pin,
                                    avatarIndex = avatar,
                                    autoSignIn = true
                                )
                            }
                        },
                        onToggleKeyboard = { viewModel.keyboardManager.toggleVisibility() },
                        keyEvents = viewModel.keyboardManager.events
                    )
                }

                DesktopSessionPhase.LOCK_SCREEN -> {
                    Win10LockScreen(
                        personalization = personalization,
                        telemetry = telemetry,
                        onUnlock = { viewModel.accountManager.dismissLockScreen() }
                    )
                }

                DesktopSessionPhase.LOGIN_SCREEN -> {
                    Win10LoginScreen(
                        accountState = accountState,
                        personalization = personalization,
                        onSelectAccount = { viewModel.accountManager.selectLoginAccount(it) },
                        onSignIn = { id, secret, usePin ->
                            scope.launch { viewModel.accountManager.signIn(id, secret, usePin) }
                        },
                        onToggleKeyboard = { viewModel.keyboardManager.toggleVisibility() },
                        onBackToLock = { viewModel.accountManager.lockDesktop() },
                        keyEvents = viewModel.keyboardManager.events
                    )
                }

                DesktopSessionPhase.DESKTOP -> {
                    Win10ActiveDesktopShell(viewModel = viewModel)
                }
            }

            // Virtual keyboard works across OOBE, Login, AND Desktop apps
            Win10VirtualKeyboardOverlay(
                state = keyboardState,
                keyboardManager = viewModel.keyboardManager,
                onWinKeyPressed = {
                    if (accountState.phase == DesktopSessionPhase.DESKTOP) {
                        viewModel.taskbarManager.toggleFlyout(ActiveFlyout.START_MENU)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (accountState.phase == DesktopSessionPhase.DESKTOP) 54.dp else 14.dp)
            )
        }
    }
}

@Composable
private fun Win10ActiveDesktopShell(
    viewModel: Win10DesktopViewModel
) {
    val winColors = LocalWin10Colors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val accountState by viewModel.accountManager.state.collectAsState()
    val personalization by viewModel.themeManager.state.collectAsState()
    val windows by viewModel.windowManager.windows.collectAsState()
    val activeWindowId by viewModel.windowManager.activeWindowId.collectAsState()
    val desktopIcons by viewModel.desktopManager.icons.collectAsState()
    val contextMenu by viewModel.desktopManager.contextMenu.collectAsState()
    val refreshTick by viewModel.desktopManager.refreshTick.collectAsState()
    val iconScale by viewModel.desktopManager.iconScale.collectAsState()
    val pinnedTaskbarApps by viewModel.taskbarManager.pinnedApps.collectAsState()
    val activeFlyout by viewModel.taskbarManager.activeFlyout.collectAsState()
    val pinnedTiles by viewModel.startMenuManager.pinnedTiles.collectAsState()
    val frequentApps by viewModel.startMenuManager.frequentApps.collectAsState()
    val searchQuery by viewModel.startMenuManager.searchQuery.collectAsState()
    val pointerState by viewModel.pointerManager.state.collectAsState()
    val notifications by viewModel.notificationManager.notifications.collectAsState()
    val telemetry by viewModel.notificationManager.telemetry.collectAsState()
    val keyboardState by viewModel.keyboardManager.state.collectAsState()
    val statusToast by viewModel.statusToast.collectAsState()

    var pendingImportDest by remember { mutableStateOf("Documents") }
    var searchMatchingFiles by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var desktopFlash by remember { mutableStateOf(false) }

    // Android Storage Access Framework & zero-permission Photo Picker launchers
    val safFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        viewModel.handleSafFolderSelected(uri)
    }
    val importFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.fileSystemManager.importUriToVirtualFolder(uri, pendingImportDest)
                    .onSuccess { viewModel.showToast("Imported ${it.name} to $pendingImportDest") }
                    .onFailure { viewModel.showToast(it.localizedMessage ?: "Import failed") }
            }
        }
    }
    val wallpaperDocPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        viewModel.handleCustomWallpaperSelected(uri)
    }
    val photosImportPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.fileSystemManager.importUriToVirtualFolder(uri, "Pictures")
                    .onSuccess { viewModel.showToast("Imported ${it.name} to Pictures") }
            }
        }
    }

    LaunchedEffect(refreshTick) {
        if (refreshTick > 0) {
            desktopFlash = true
            delay(110L)
            desktopFlash = false
        }
    }

    LaunchedEffect(searchQuery, activeFlyout) {
        if (activeFlyout == ActiveFlyout.SEARCH && searchQuery.isNotBlank()) {
            searchMatchingFiles = viewModel.fileSystemManager.searchVirtualFiles(searchQuery)
        } else {
            searchMatchingFiles = emptyList()
        }
    }

    BackHandler(enabled = activeFlyout != ActiveFlyout.NONE || contextMenu.visible || keyboardState.isVisible) {
        when {
            keyboardState.isVisible -> viewModel.keyboardManager.hide()
            contextMenu.visible -> viewModel.desktopManager.dismissContextMenu()
            activeFlyout != ActiveFlyout.NONE -> viewModel.taskbarManager.closeFlyouts()
        }
    }

    var desktopOriginInView by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                desktopOriginInView = coords.positionInRoot()
            }
            .pointerInput(Unit) {
                // Track real physical Bluetooth / USB OTG mouse movement & secondary button automatically
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.type == PointerType.Mouse) {
                            when (event.type) {
                                PointerEventType.Move, PointerEventType.Enter, PointerEventType.Press -> {
                                    viewModel.pointerManager.setAbsolutePosition(
                                        xPx = change.position.x,
                                        yPx = change.position.y,
                                        maxWidthPx = size.width.toFloat(),
                                        maxHeightPx = size.height.toFloat(),
                                        fromExternalMouse = true
                                    )
                                }
                                else -> Unit
                            }
                        }
                    }
                }
            }
    ) {
        val fullWidthPx = with(density) { maxWidth.toPx() }
        val fullHeightPx = with(density) { maxHeight.toPx() }
        val taskbarHeightDp = if (personalization.taskbarCompact) 40f else 46f
        val workspaceWidthDp = maxWidth.value
        val workspaceHeightDp = (maxHeight.value - taskbarHeightDp).coerceAtLeast(240f)

        LaunchedEffect(workspaceWidthDp, workspaceHeightDp) {
            viewModel.updateWorkspaceSize(workspaceWidthDp, workspaceHeightDp)
        }

        // Simulated Desktop + Taskbar layer — shielded from finger touches when PC Mouse-Only Mode is ON
        Column(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pointerState.mouseOnlyMode) {
                    if (!pointerState.mouseOnlyMode) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { change ->
                                if (change.type == PointerType.Touch) {
                                    change.consume()
                                }
                            }
                        }
                    }
                }
        ) {
            // Desktop Workspace Area (above Taskbar)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: continue
                                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                    viewModel.taskbarManager.closeFlyouts()
                                    with(density) {
                                        viewModel.desktopManager.showContextMenu(
                                            change.position.x.toDp().value,
                                            change.position.y.toDp().value,
                                            null
                                        )
                                    }
                                }
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                viewModel.desktopManager.selectIcon(null)
                                viewModel.desktopManager.dismissContextMenu()
                                viewModel.taskbarManager.closeFlyouts()
                            },
                            onLongPress = { offset ->
                                viewModel.taskbarManager.closeFlyouts()
                                with(density) {
                                    viewModel.desktopManager.showContextMenu(offset.x.toDp().value, offset.y.toDp().value, null)
                                }
                            }
                        )
                    }
                    .testTag("desktop_workspace_surface")
            ) {
                Win10WallpaperBackground(personalization = personalization)

                // Desktop Icons Layer (selectable + draggable + double-tap or tap-selected to launch)
                if (personalization.showDesktopIcons) {
                    val cellW = 86f * iconScale
                    val cellH = 88f * iconScale
                    Box(modifier = Modifier.fillMaxSize().alpha(if (desktopFlash) 0.25f else 1f)) {
                        desktopIcons.forEach { icon ->
                            var dragX by remember(icon.id, icon.col) { mutableStateOf(0f) }
                            var dragY by remember(icon.id, icon.row) { mutableStateOf(0f) }
                            val baseX = 10f + icon.col * cellW
                            val baseY = 12f + icon.row * cellH
                            val pxX = with(density) { (baseX + dragX).dp.toPx().roundToInt() }
                            val pxY = with(density) { (baseY + dragY).dp.toPx().roundToInt() }

                            Column(
                                modifier = Modifier
                                    .offset { IntOffset(pxX, pxY) }
                                    .size(width = (cellW - 6f).dp, height = (cellH - 6f).dp)
                                    .background(if (icon.isSelected) winColors.accent.copy(alpha = 0.38f) else Color.Transparent)
                                    .border(1.dp, if (icon.isSelected) Color.White.copy(alpha = 0.7f) else Color.Transparent)
                                    .pointerInput(icon.id, icon.isSelected) {
                                        detectTapGestures(
                                            onTap = {
                                                viewModel.desktopManager.dismissContextMenu()
                                                viewModel.taskbarManager.closeFlyouts()
                                                if (icon.isSelected) {
                                                    viewModel.launchApp(icon.appId)
                                                } else {
                                                    viewModel.desktopManager.selectIcon(icon.id)
                                                }
                                            },
                                            onDoubleTap = { viewModel.launchApp(icon.appId) },
                                            onLongPress = {
                                                viewModel.desktopManager.selectIcon(icon.id)
                                                viewModel.desktopManager.showContextMenu(baseX + 24f, baseY + 24f, icon.id)
                                            }
                                        )
                                    }
                                    .pointerInput(icon.id) {
                                        detectDragGestures(
                                            onDrag = { change, amount ->
                                                change.consume()
                                                with(density) {
                                                    dragX += amount.x.toDp().value
                                                    dragY += amount.y.toDp().value
                                                }
                                            },
                                            onDragEnd = {
                                                val newCol = ((baseX + dragX) / cellW).roundToInt()
                                                val newRow = ((baseY + dragY) / cellH).roundToInt()
                                                viewModel.desktopManager.moveIcon(icon.id, newCol, newRow)
                                                dragX = 0f
                                                dragY = 0f
                                            },
                                            onDragCancel = { dragX = 0f; dragY = 0f }
                                        )
                                    }
                                    .padding(4.dp)
                                    .testTag("desktop_icon_${icon.appId.name.lowercase()}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Win10AppBadgeIcon(appId = icon.appId, size = (34f * iconScale).dp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = icon.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Multi-Window Layer — every running window retains independent state via key(win.id)
                windows.sortedBy { it.zIndex }.forEach { win ->
                    key(win.id) {
                        val isActive = win.id == activeWindowId && !win.isMinimized
                        Win10WindowFrame(
                            window = win,
                            isActive = isActive,
                            workspaceWidthDp = workspaceWidthDp,
                            workspaceHeightDp = workspaceHeightDp,
                            onFocus = {
                                viewModel.taskbarManager.closeFlyouts()
                                viewModel.desktopManager.dismissContextMenu()
                                viewModel.windowManager.focusWindow(win.id)
                            },
                            onMove = { dx, dy -> viewModel.windowManager.moveWindow(win.id, dx, dy, workspaceWidthDp, workspaceHeightDp) },
                            onMoveEnd = { viewModel.windowManager.applyEdgeSnapIfNearBorder(win.id, workspaceWidthDp, workspaceHeightDp) },
                            onResizeEdge = { edge, dx, dy ->
                                viewModel.windowManager.resizeWindowFromEdge(win.id, edge, dx, dy, workspaceWidthDp, workspaceHeightDp)
                            },
                            onCursorShapeChange = { shape -> viewModel.pointerManager.setShape(shape) },
                            onMinimize = { viewModel.windowManager.minimizeWindow(win.id) },
                            onToggleMaximize = { viewModel.windowManager.toggleMaximize(win.id) },
                            onSnap = { snap -> viewModel.windowManager.snapWindow(win.id, snap) },
                            onClose = { viewModel.windowManager.closeWindow(win.id) }
                        ) {
                            when (win.appId) {
                                Win10AppId.FILE_EXPLORER -> FileExplorerApp(
                                    viewModel = viewModel,
                                    initialPath = win.launchArg,
                                    onRequestSafFolderPicker = { initialUri -> safFolderLauncher.launch(initialUri) },
                                    onRequestImportFile = { dest ->
                                        pendingImportDest = dest
                                        importFileLauncher.launch(arrayOf("*/*"))
                                    }
                                )
                                Win10AppId.VEYRA_BROWSER -> VeyraBrowserApp(
                                    viewModel = viewModel,
                                    isWindowActive = isActive,
                                    initialUrl = win.launchArg
                                )
                                Win10AppId.SETTINGS -> SettingsApp(
                                    viewModel = viewModel,
                                    initialCategoryRaw = win.launchArg,
                                    onRequestCustomWallpaper = {
                                        wallpaperDocPicker.launch(arrayOf("image/jpeg", "image/png", "image/webp"))
                                    }
                                )
                                Win10AppId.NOTEPAD -> NotepadApp(
                                    viewModel = viewModel,
                                    isWindowActive = isActive,
                                    launchArg = win.launchArg,
                                    onTitleChange = { viewModel.windowManager.updateTitle(win.id, it) }
                                )
                                Win10AppId.TEXT_EDITOR -> TextEditorApp(
                                    viewModel = viewModel,
                                    isWindowActive = isActive,
                                    launchArg = win.launchArg
                                )
                                Win10AppId.CALCULATOR -> CalculatorApp()
                                Win10AppId.PAINT -> PaintApp(viewModel = viewModel)
                                Win10AppId.PHOTOS -> PhotosApp(
                                    viewModel = viewModel,
                                    launchArg = win.launchArg,
                                    onPickAndroidPhoto = {
                                        photosImportPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                )
                                Win10AppId.MEDIA_PLAYER -> MediaPlayerApp(
                                    viewModel = viewModel,
                                    launchArg = win.launchArg,
                                    onPickMediaFile = {
                                        pendingImportDest = "Music"
                                        importFileLauncher.launch(arrayOf("audio/*", "video/*"))
                                    }
                                )
                                Win10AppId.CLOCK -> ClockApp(viewModel = viewModel)
                                Win10AppId.CALENDAR -> CalendarApp(viewModel = viewModel)
                                Win10AppId.TASK_MANAGER -> TaskManagerApp(viewModel = viewModel)
                                Win10AppId.CONTROL_PANEL -> ControlPanelApp(viewModel = viewModel)
                                Win10AppId.RECYCLE_BIN -> RecycleBinApp(viewModel = viewModel)
                                Win10AppId.DOWNLOADS_MANAGER -> DownloadsManagerApp(viewModel = viewModel)
                            }
                        }
                    }
                }

                // Desktop Right-Click Context Menu
                if (contextMenu.visible) {
                    val menuX = contextMenu.xDp.coerceIn(8f, (workspaceWidthDp - 210f).coerceAtLeast(8f))
                    val menuY = contextMenu.yDp.coerceIn(8f, (workspaceHeightDp - 240f).coerceAtLeast(8f))
                    val targetIcon = desktopIcons.firstOrNull { it.id == contextMenu.targetIconId }

                    Column(
                        modifier = Modifier
                            .zIndex(7000f)
                            .offset { IntOffset(with(density) { menuX.dp.toPx().roundToInt() }, with(density) { menuY.dp.toPx().roundToInt() }) }
                            .width(206.dp)
                            .background(winColors.flyoutBg)
                            .border(1.dp, winColors.divider)
                            .padding(vertical = 4.dp)
                            .testTag("desktop_context_menu")
                    ) {
                        if (targetIcon != null) {
                            ContextMenuAction("Open ${targetIcon.label}") {
                                viewModel.desktopManager.dismissContextMenu()
                                viewModel.launchApp(targetIcon.appId)
                            }
                            ContextMenuAction(
                                if (targetIcon.appId in pinnedTaskbarApps) "Unpin from Taskbar" else "Pin to Taskbar"
                            ) {
                                viewModel.desktopManager.dismissContextMenu()
                                scope.launch { viewModel.taskbarManager.togglePin(targetIcon.appId) }
                            }
                            HorizontalDivider(color = winColors.divider, modifier = Modifier.padding(vertical = 3.dp))
                        }
                        ContextMenuAction("Refresh Desktop") { viewModel.desktopManager.triggerRefresh() }
                        ContextMenuAction("Sort Icons by Name") {
                            viewModel.desktopManager.sortIconsByName()
                            viewModel.desktopManager.dismissContextMenu()
                        }
                        ContextMenuAction("New Text Document (Notepad)") {
                            viewModel.desktopManager.dismissContextMenu()
                            viewModel.launchApp(Win10AppId.NOTEPAD)
                        }
                        ContextMenuAction("Open File Explorer") {
                            viewModel.desktopManager.dismissContextMenu()
                            viewModel.launchApp(Win10AppId.FILE_EXPLORER)
                        }
                        HorizontalDivider(color = winColors.divider, modifier = Modifier.padding(vertical = 3.dp))
                        ContextMenuAction("Display Settings") {
                            viewModel.desktopManager.dismissContextMenu()
                            viewModel.launchApp(Win10AppId.SETTINGS, launchArg = Win10SettingsCategory.SYSTEM.name)
                        }
                        ContextMenuAction("Personalize") {
                            viewModel.desktopManager.dismissContextMenu()
                            viewModel.launchApp(Win10AppId.SETTINGS, launchArg = Win10SettingsCategory.PERSONALIZATION.name)
                        }
                    }
                }

                // Task View Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeFlyout == ActiveFlyout.TASK_VIEW,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.zIndex(7500f)
                ) {
                    Win10TaskViewOverlay(
                        windows = windows,
                        onSelectWindow = { id ->
                            viewModel.taskbarManager.closeFlyouts()
                            viewModel.windowManager.focusWindow(id)
                        },
                        onCloseWindow = { id -> viewModel.windowManager.closeWindow(id) },
                        onDismiss = { viewModel.taskbarManager.closeFlyouts() }
                    )
                }

                // Windows 10 Start Menu (animated slide up from bottom-left)
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeFlyout == ActiveFlyout.START_MENU,
                    enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it / 3 }) + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomStart).zIndex(7600f)
                ) {
                    Win10StartMenuFlyout(
                        account = accountState.activeAccount,
                        frequentApps = frequentApps,
                        pinnedTiles = pinnedTiles,
                        pinnedTaskbarApps = pinnedTaskbarApps,
                        onLaunchApp = { viewModel.launchApp(it) },
                        onTogglePinTile = { appId -> scope.launch { viewModel.startMenuManager.togglePinTile(appId) } },
                        onTogglePinTaskbar = { appId -> scope.launch { viewModel.taskbarManager.togglePin(appId) } },
                        onLock = { viewModel.lockSession() },
                        onSignOut = { viewModel.signOutAndResetSession() },
                        onRestart = { viewModel.restartSimulator() }
                    )
                }

                // Search Flyout
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeFlyout == ActiveFlyout.SEARCH,
                    enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it / 3 }) + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 48.dp).zIndex(7600f)
                ) {
                    Win10SearchFlyout(
                        query = searchQuery,
                        matchingFiles = searchMatchingFiles,
                        onQueryChange = { viewModel.startMenuManager.updateSearchQuery(it) },
                        onLaunchApp = { viewModel.launchApp(it) },
                        onOpenFile = { file ->
                            viewModel.launchApp(Win10AppId.NOTEPAD, launchArg = "virtual:${file.path}")
                        }
                    )
                }

                // Action Center Flyout (slides from right edge)
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeFlyout == ActiveFlyout.ACTION_CENTER,
                    enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                    exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                    modifier = Modifier.align(Alignment.CenterEnd).zIndex(7600f)
                ) {
                    Win10ActionCenterFlyout(
                        notifications = notifications,
                        telemetry = telemetry,
                        onDismissNotification = { viewModel.notificationManager.dismissNotification(it) },
                        onClearAll = { viewModel.notificationManager.clearAll() },
                        onToggleFocusAssist = { viewModel.notificationManager.toggleFocusAssist() },
                        onOpenSettingsApp = { viewModel.launchApp(Win10AppId.SETTINGS) },
                        onOpenAndroidSetting = { viewModel.notificationManager.openAndroidSystemSetting(it) },
                        onVolumeChange = { viewModel.notificationManager.setMediaVolumePercent(it) }
                    )
                }

                // Clock & Calendar Flyout
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeFlyout == ActiveFlyout.CLOCK_CALENDAR,
                    enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it / 3 }) + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomEnd).zIndex(7600f)
                ) {
                    Win10ClockCalendarFlyout(onOpenCalendarApp = { viewModel.launchApp(Win10AppId.CALENDAR) })
                }

                // Volume Flyout
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeFlyout == ActiveFlyout.VOLUME,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 90.dp).zIndex(7600f)
                ) {
                    Win10VolumeFlyout(
                        telemetry = telemetry,
                        onVolumeChange = { viewModel.notificationManager.setMediaVolumePercent(it) },
                        onOpenSoundSettings = { viewModel.notificationManager.openAndroidSystemSetting(Settings.ACTION_SOUND_SETTINGS) }
                    )
                }

                // Network Flyout
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeFlyout == ActiveFlyout.NETWORK,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 120.dp).zIndex(7600f)
                ) {
                    Win10NetworkFlyout(
                        telemetry = telemetry,
                        onOpenWifiSettings = { viewModel.notificationManager.openAndroidSystemSetting(Settings.ACTION_WIFI_SETTINGS) }
                    )
                }

                // Transient Windows-style Toast Banner
                if (!statusToast.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .zIndex(8000f)
                            .background(winColors.flyoutBg)
                            .border(1.dp, winColors.accent)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(statusToast!!, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                    }
                }
            }

            // Classic Windows 10 Taskbar (bottom)
            Win10Taskbar(
                personalization = personalization,
                pinnedApps = pinnedTaskbarApps,
                windows = windows,
                activeWindowId = activeWindowId,
                activeFlyout = activeFlyout,
                telemetry = telemetry,
                unreadNotificationCount = notifications.count { !it.isRead },
                touchpadVisible = pointerState.showTouchpad,
                keyboardVisible = keyboardState.isVisible,
                onStartClick = { viewModel.taskbarManager.toggleFlyout(ActiveFlyout.START_MENU) },
                onSearchClick = { viewModel.taskbarManager.toggleFlyout(ActiveFlyout.SEARCH) },
                onTaskViewClick = { viewModel.taskbarManager.toggleFlyout(ActiveFlyout.TASK_VIEW) },
                onAppTaskbarClick = { appId -> viewModel.launchApp(appId) },
                onWindowTaskbarClick = { winId ->
                    viewModel.taskbarManager.closeFlyouts()
                    viewModel.windowManager.toggleMinimizeFromTaskbar(winId)
                },
                onToggleTouchpad = {
                    val next = !pointerState.showTouchpad
                    viewModel.pointerManager.setShowTouchpad(next)
                    scope.launch { viewModel.themeManager.update { it.copy(showOnScreenTouchpad = next) } }
                },
                onToggleKeyboard = { viewModel.keyboardManager.toggleVisibility() },
                onNetworkClick = { viewModel.taskbarManager.toggleFlyout(ActiveFlyout.NETWORK) },
                onVolumeClick = { viewModel.taskbarManager.toggleFlyout(ActiveFlyout.VOLUME) },
                onClockClick = { viewModel.taskbarManager.toggleFlyout(ActiveFlyout.CLOCK_CALENDAR) },
                onActionCenterClick = {
                    viewModel.notificationManager.markAllRead()
                    viewModel.taskbarManager.toggleFlyout(ActiveFlyout.ACTION_CENTER)
                },
                onShowDesktopClick = {
                    viewModel.taskbarManager.closeFlyouts()
                    viewModel.windowManager.minimizeAll()
                }
            )
        }

        // Veyra-style Realistic PC Mouse Pointer + Floating Mouse Control Ball Overlay
        // Lives ABOVE the Mouse-Only Mode touch shield so user can always control mouse or exit Mouse Mode
        Win10PointerOverlay(
            pointer = pointerState,
            pointerManager = viewModel.pointerManager,
            cursorScale = personalization.cursorScale,
            containerWidthPx = fullWidthPx,
            containerHeightPx = fullHeightPx,
            desktopOriginInView = desktopOriginInView,
            onRightClickAtPointer = { xDp, yDp ->
                viewModel.taskbarManager.closeFlyouts()
                val hitIcon = desktopIcons.firstOrNull { icon ->
                    val cellW = 86f * iconScale
                    val cellH = 88f * iconScale
                    val bx = 10f + icon.col * cellW
                    val by = 12f + icon.row * cellH
                    xDp in bx..(bx + cellW) && yDp in by..(by + cellH)
                }
                if (hitIcon != null) {
                    viewModel.desktopManager.selectIcon(hitIcon.id)
                }
                viewModel.desktopManager.showContextMenu(xDp, yDp, hitIcon?.id)
            },
            onTogglePointerVisible = { viewModel.togglePointerVisible() },
            onToggleMouseOnlyMode = { viewModel.toggleMouseOnlyMode() },
            onPersistControlBallState = { expanded, xFrac, yFrac ->
                viewModel.persistControlBallState(expanded, xFrac, yFrac)
            }
        )
    }
}

@Composable
private fun ContextMenuAction(label: String, onClick: () -> Unit) {
    val winColors = LocalWin10Colors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
    }
}
