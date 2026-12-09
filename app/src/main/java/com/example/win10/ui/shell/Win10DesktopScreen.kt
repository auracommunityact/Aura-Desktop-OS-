package com.example.win10.ui.shell

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.win10.manager.CorexFullScreenTouchpadEngine
import com.example.win10.manager.CorexHardwareKeyBus
import com.example.win10.manager.CorexKeyboardShortcuts
import com.example.win10.manager.CorexShortcutAction
import com.example.win10.manager.CorexTouchGestureStateMachine
import com.example.win10.manager.DesktopManager
import com.example.win10.manager.PointerGestureAction
import com.example.win10.manager.TouchpadGestureAction
import com.example.win10.model.ActiveFlyout
import com.example.win10.model.CursorShape
import com.example.win10.model.DesktopIconSizePreset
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
import com.example.win10.ui.apps.CorexBrowserApp
import com.example.win10.ui.apps.CorexTerminalApp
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
import com.example.win10.ui.apps.Win10SettingsCategory
import com.example.win10.viewmodel.Win10DesktopViewModel
import kotlinx.coroutines.Job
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
    val configuration = LocalConfiguration.current
    val scope = rememberCoroutineScope()

    val accountState by viewModel.accountManager.state.collectAsState()
    val personalization by viewModel.themeManager.state.collectAsState()
    val telemetry by viewModel.notificationManager.telemetry.collectAsState()
    val keyboardState by viewModel.keyboardManager.state.collectAsState()
    val bootCompleted by viewModel.bootCompleted.collectAsState()
    val fullScreenTouchpadActive by viewModel.fullScreenTouchpadActive.collectAsState()

    // Apply requested screen orientation preference; allow both portrait & landscape during Full-Screen Touchpad
    // and restore the exact previous orientation preference when exiting touchpad mode.
    LaunchedEffect(personalization.orientationPref, fullScreenTouchpadActive) {
        activity?.requestedOrientation = if (fullScreenTouchpadActive) {
            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        } else {
            when (personalization.orientationPref) {
                ScreenOrientationPref.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                ScreenOrientationPref.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                ScreenOrientationPref.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Keep screen awake & apply full immersive system bar hiding while Full-Screen Virtual Touchpad is active,
    // restoring exact previous window flags and system bars immediately upon exit.
    DisposableEffect(fullScreenTouchpadActive, activity) {
        val win = activity?.window
        if (fullScreenTouchpadActive && win != null) {
            win.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val controller = WindowCompat.getInsetsController(win, win.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (fullScreenTouchpadActive && win != null) {
                win.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val controller = WindowCompat.getInsetsController(win, win.decorView)
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.show(WindowInsetsCompat.Type.navigationBars())
                controller.hide(WindowInsetsCompat.Type.statusBars())
            }
        }
    }

    // Auto-hide virtual keyboard when a physical hardware keyboard is connected
    val hwKeyboardConnected = CorexKeyboardShortcuts.isHardwareKeyboardConnected(configuration)
    LaunchedEffect(hwKeyboardConnected) {
        if (hwKeyboardConnected) {
            viewModel.keyboardManager.hide()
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
        if (!bootCompleted || !accountState.isLoaded) {
            CorexBootSplashScreen(
                isDataReady = accountState.isLoaded,
                onBootComplete = { viewModel.markBootComplete() }
            )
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

            // Virtual keyboard lives ABOVE the desktop touch-pointer layer (hidden while Full-Screen Touchpad is active)
            if (!fullScreenTouchpadActive) {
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
}

@Composable
private fun Win10ActiveDesktopShell(
    viewModel: Win10DesktopViewModel
) {
    val winColors = LocalWin10Colors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val targetView = LocalView.current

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
    val altTabVisible by viewModel.altTabVisible.collectAsState()
    val altTabSelectedIndex by viewModel.altTabSelectedIndex.collectAsState()
    val runDialogVisible by viewModel.runDialogVisible.collectAsState()
    val fullScreenTouchpadActive by viewModel.fullScreenTouchpadActive.collectAsState()

    var pendingImportDest by remember { mutableStateOf("Documents") }
    var searchMatchingFiles by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var desktopFlash by remember { mutableStateOf(false) }
    var showViewSubmenu by remember { mutableStateOf(false) }
    var showSortSubmenu by remember { mutableStateOf(false) }
    var showCustomIconSizeDialog by remember { mutableStateOf(false) }
    var showDesktopNewFolderDialog by remember { mutableStateOf(false) }
    var desktopNewFolderName by remember { mutableStateOf("") }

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

    // Listen to physical hardware keyboard global desktop shortcuts
    LaunchedEffect(Unit) {
        CorexHardwareKeyBus.events.collect { signal ->
            if (signal.action == KeyEvent.ACTION_UP &&
                (signal.keyCode == KeyEvent.KEYCODE_ALT_LEFT || signal.keyCode == KeyEvent.KEYCODE_ALT_RIGHT)
            ) {
                viewModel.commitAltTabSelection()
                return@collect
            }
            if (signal.action != KeyEvent.ACTION_DOWN) return@collect

            val action = CorexKeyboardShortcuts.resolveAction(
                keyCode = signal.keyCode,
                isCtrl = signal.isCtrl,
                isAlt = signal.isAlt,
                isShift = signal.isShift,
                isMeta = signal.isMeta
            ) ?: return@collect

            when (action) {
                CorexShortcutAction.ALT_TAB_NEXT -> viewModel.triggerAltTab(reverse = false)
                CorexShortcutAction.ALT_TAB_PREV -> viewModel.triggerAltTab(reverse = true)
                CorexShortcutAction.CLOSE_ACTIVE_WINDOW -> {
                    viewModel.windowManager.activeWindowId.value?.let { viewModel.windowManager.closeWindow(it) }
                }
                CorexShortcutAction.OPEN_FILE_EXPLORER -> viewModel.launchApp(Win10AppId.FILE_EXPLORER)
                CorexShortcutAction.TOGGLE_SHOW_DESKTOP -> {
                    viewModel.taskbarManager.closeFlyouts()
                    viewModel.windowManager.toggleShowDesktop()
                }
                CorexShortcutAction.OPEN_RUN_DIALOG -> viewModel.openRunDialog()
                CorexShortcutAction.LOCK_SESSION -> viewModel.lockSession()
                CorexShortcutAction.OPEN_SETTINGS -> viewModel.launchApp(Win10AppId.SETTINGS)
                CorexShortcutAction.OPEN_TASK_MANAGER -> viewModel.launchApp(Win10AppId.TASK_MANAGER)
                CorexShortcutAction.TOGGLE_START_MENU -> viewModel.taskbarManager.toggleFlyout(ActiveFlyout.START_MENU)
                CorexShortcutAction.REFRESH_DESKTOP -> viewModel.desktopManager.triggerRefresh()
                CorexShortcutAction.TOGGLE_MAXIMIZE_ACTIVE -> {
                    viewModel.windowManager.activeWindowId.value?.let { viewModel.windowManager.toggleMaximize(it) }
                }
                CorexShortcutAction.DISMISS_OVERLAYS -> {
                    viewModel.dismissAltTab()
                    viewModel.closeRunDialog()
                    viewModel.desktopManager.dismissContextMenu()
                    viewModel.taskbarManager.closeFlyouts()
                }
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
            searchMatchingFiles = viewModel.fileSystemManager.searchAllDeviceFiles(searchQuery)
        } else {
            searchMatchingFiles = emptyList()
        }
    }

    LaunchedEffect(contextMenu.visible) {
        if (!contextMenu.visible) {
            showViewSubmenu = false
            showSortSubmenu = false
        }
    }

    BackHandler(
        enabled = fullScreenTouchpadActive ||
            activeFlyout != ActiveFlyout.NONE ||
            contextMenu.visible ||
            keyboardState.isVisible ||
            altTabVisible ||
            runDialogVisible
    ) {
        when {
            fullScreenTouchpadActive -> viewModel.exitFullScreenTouchpad()
            altTabVisible -> viewModel.dismissAltTab()
            runDialogVisible -> viewModel.closeRunDialog()
            keyboardState.isVisible -> viewModel.keyboardManager.hide()
            contextMenu.visible -> viewModel.desktopManager.dismissContextMenu()
            activeFlyout != ActiveFlyout.NONE -> viewModel.taskbarManager.closeFlyouts()
        }
    }

    var desktopOriginInView by remember { mutableStateOf(Offset.Zero) }
    val latestOrigin by rememberUpdatedState(desktopOriginInView)
    val latestPointerSettings by rememberUpdatedState(personalization.pointerSettings)
    val latestTouchpadSettings by rememberUpdatedState(personalization.touchpadSettings)
    val latestIcons by rememberUpdatedState(desktopIcons)
    val latestIconScale by rememberUpdatedState(iconScale)

    val gestureMachine = remember { CorexTouchGestureStateMachine() }
    val touchpadEngine = remember { CorexFullScreenTouchpadEngine() }
    var dragDownTimeMs by remember { mutableLongStateOf(0L) }
    var holdTimerJob by remember { mutableStateOf<Job?>(null) }
    var touchpadHoldTimerJob by remember { mutableStateOf<Job?>(null) }

    // Full-Screen Touchpad control hit-rects & visual press states
    var exitButtonRect by remember { mutableStateOf(Rect.Zero) }
    var leftButtonRect by remember { mutableStateOf(Rect.Zero) }
    var rightButtonRect by remember { mutableStateOf(Rect.Zero) }
    val latestExitRect by rememberUpdatedState(exitButtonRect)
    val latestLeftBtnRect by rememberUpdatedState(leftButtonRect)
    val latestRightBtnRect by rememberUpdatedState(rightButtonRect)

    var touchpadExitPressed by remember { mutableStateOf(false) }
    var touchpadLeftPressed by remember { mutableStateOf(false) }
    var touchpadRightPressed by remember { mutableStateOf(false) }
    var touchpadActiveTouches by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var touchpadGestureBadge by remember { mutableStateOf("Ready") }

    var prevViewportWidthPx by remember { mutableFloatStateOf(0f) }
    var prevViewportHeightPx by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(if (fullScreenTouchpadActive) Modifier.systemGestureExclusion() else Modifier)
            .onGloballyPositioned { coords ->
                desktopOriginInView = coords.positionInRoot()
            }
            // Physical Bluetooth / USB OTG mouse tracking (passes all mouse events through natively)
            .pointerInput(Unit) {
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
        val latestWidthPx by rememberUpdatedState(fullWidthPx)
        val latestHeightPx by rememberUpdatedState(fullHeightPx)

        // Proportionally remap desktop pointer across orientation & viewport changes
        LaunchedEffect(fullWidthPx, fullHeightPx) {
            if (prevViewportWidthPx > 1f && prevViewportHeightPx > 1f &&
                (prevViewportWidthPx != fullWidthPx || prevViewportHeightPx != fullHeightPx)
            ) {
                viewModel.pointerManager.remapForViewportResize(
                    oldWidthPx = prevViewportWidthPx,
                    oldHeightPx = prevViewportHeightPx,
                    newWidthPx = fullWidthPx,
                    newHeightPx = fullHeightPx
                )
            }
            prevViewportWidthPx = fullWidthPx
            prevViewportHeightPx = fullHeightPx
        }

        val taskbarHeightDp = if (personalization.taskbarCompact) 40f else 46f
        val workspaceWidthDp = maxWidth.value
        val workspaceHeightDp = (maxHeight.value - taskbarHeightDp).coerceAtLeast(240f)

        LaunchedEffect(workspaceWidthDp, workspaceHeightDp) {
            viewModel.updateWorkspaceSize(workspaceWidthDp, workspaceHeightDp)
        }

        fun executeGestureActions(actions: List<PointerGestureAction>) {
            actions.forEach { action ->
                when (action) {
                    is PointerGestureAction.MoveCursor -> {
                        val (nx, ny) = viewModel.pointerManager.moveByRawDelta(
                            dxPx = action.dxPx,
                            dyPx = action.dyPx,
                            maxWidthPx = latestWidthPx,
                            maxHeightPx = latestHeightPx
                        )
                        dispatchMouseHoverMove(targetView, latestOrigin.x + nx, latestOrigin.y + ny)
                    }

                    PointerGestureAction.LeftClick, PointerGestureAction.DoubleClick -> {
                        val st = viewModel.pointerManager.state.value
                        val vx = latestOrigin.x + st.xPx
                        val vy = latestOrigin.y + st.yPx
                        viewModel.pointerManager.setPressed(true)
                        viewModel.pointerManager.emitClickPulse(isRightClick = false)
                        dispatchMouseClick(targetView, vx, vy) {
                            viewModel.pointerManager.setPressed(false)
                        }
                    }

                    PointerGestureAction.RightClick -> {
                        val st = viewModel.pointerManager.state.value
                        val vx = latestOrigin.x + st.xPx
                        val vy = latestOrigin.y + st.yPx
                        viewModel.pointerManager.emitClickPulse(isRightClick = true)
                        dispatchMouseSecondaryClick(targetView, vx, vy)
                        // Also open desktop context menu when right-clicking desktop area directly
                        val openWindows = viewModel.windowManager.windows.value.filter { !it.isMinimized }
                        val xDp = with(density) { st.xPx.toDp().value }
                        val yDp = with(density) { st.yPx.toDp().value }
                        val insideAnyWindow = openWindows.any { win ->
                            val b = com.example.win10.manager.WindowManager.resolveEffectiveBounds(win, workspaceWidthDp, workspaceHeightDp)
                            xDp in b.xDp..(b.xDp + b.widthDp) && yDp in b.yDp..(b.yDp + b.heightDp)
                        }
                        if (!insideAnyWindow && yDp < workspaceHeightDp) {
                            viewModel.taskbarManager.closeFlyouts()
                            val hitMetrics = DesktopManager.computeGridMetrics(latestIconScale, workspaceWidthDp, workspaceHeightDp)
                            val hitIcon = latestIcons.firstOrNull { icon ->
                                val bx = 10f + icon.col * hitMetrics.cellWidthDp
                                val by = 12f + icon.row * hitMetrics.cellHeightDp
                                xDp in bx..(bx + hitMetrics.cellWidthDp) && yDp in by..(by + hitMetrics.cellHeightDp)
                            }
                            if (hitIcon != null) viewModel.desktopManager.selectIcon(hitIcon.id)
                            viewModel.desktopManager.showContextMenu(xDp, yDp, hitIcon?.id)
                        }
                    }

                    is PointerGestureAction.Scroll -> {
                        val st = viewModel.pointerManager.state.value
                        dispatchMouseScroll(
                            targetView = targetView,
                            x = latestOrigin.x + st.xPx,
                            y = latestOrigin.y + st.yPx,
                            vScrollDelta = action.vScrollSteps,
                            hScrollDelta = action.hScrollSteps
                        )
                    }

                    PointerGestureAction.DragStart -> {
                        val st = viewModel.pointerManager.state.value
                        viewModel.pointerManager.setDragging(true)
                        dragDownTimeMs = SystemClock.uptimeMillis()
                        dispatchMouseMotionEvent(
                            targetView = targetView,
                            downTime = dragDownTimeMs,
                            action = MotionEvent.ACTION_DOWN,
                            x = latestOrigin.x + st.xPx,
                            y = latestOrigin.y + st.yPx,
                            buttonState = MotionEvent.BUTTON_PRIMARY
                        )
                    }

                    is PointerGestureAction.DragMove -> {
                        val (nx, ny) = viewModel.pointerManager.moveByRawDelta(
                            dxPx = action.dxPx,
                            dyPx = action.dyPx,
                            maxWidthPx = latestWidthPx,
                            maxHeightPx = latestHeightPx
                        )
                        if (dragDownTimeMs > 0L) {
                            dispatchMouseMotionEvent(
                                targetView = targetView,
                                downTime = dragDownTimeMs,
                                action = MotionEvent.ACTION_MOVE,
                                x = latestOrigin.x + nx,
                                y = latestOrigin.y + ny,
                                buttonState = MotionEvent.BUTTON_PRIMARY
                            )
                        }
                    }

                    PointerGestureAction.DragEnd -> {
                        val st = viewModel.pointerManager.state.value
                        if (dragDownTimeMs > 0L) {
                            dispatchMouseMotionEvent(
                                targetView = targetView,
                                downTime = dragDownTimeMs,
                                action = MotionEvent.ACTION_UP,
                                x = latestOrigin.x + st.xPx,
                                y = latestOrigin.y + st.yPx,
                                buttonState = 0
                            )
                            dragDownTimeMs = 0L
                        }
                        viewModel.pointerManager.setDragging(false)
                    }
                }
            }
        }

        fun executeTouchpadActions(actions: List<TouchpadGestureAction>) {
            actions.forEach { action ->
                when (action) {
                    is TouchpadGestureAction.MoveCursor -> {
                        touchpadGestureBadge = "Moving"
                        val (nx, ny) = viewModel.pointerManager.moveByRawDelta(
                            dxPx = action.dxPx,
                            dyPx = action.dyPx,
                            maxWidthPx = latestWidthPx,
                            maxHeightPx = latestHeightPx
                        )
                        dispatchMouseHoverMove(targetView, latestOrigin.x + nx, latestOrigin.y + ny)
                    }

                    TouchpadGestureAction.LeftClick -> {
                        touchpadGestureBadge = "Left Click"
                        executeGestureActions(listOf(PointerGestureAction.LeftClick))
                    }

                    is TouchpadGestureAction.DoubleClick -> {
                        touchpadGestureBadge = "Double Click"
                        if (action.dispatchFullPair) {
                            val st = viewModel.pointerManager.state.value
                            val vx = latestOrigin.x + st.xPx
                            val vy = latestOrigin.y + st.yPx
                            viewModel.pointerManager.setPressed(true)
                            viewModel.pointerManager.emitClickPulse(isRightClick = false)
                            dispatchMouseDoubleClick(targetView, vx, vy) {
                                viewModel.pointerManager.setPressed(false)
                            }
                        } else {
                            executeGestureActions(listOf(PointerGestureAction.DoubleClick))
                        }
                    }

                    TouchpadGestureAction.RightClick -> {
                        touchpadGestureBadge = "Right Click"
                        executeGestureActions(listOf(PointerGestureAction.RightClick))
                    }

                    is TouchpadGestureAction.Scroll -> {
                        touchpadGestureBadge = if (kotlin.math.abs(action.hScrollSteps) > kotlin.math.abs(action.vScrollSteps)) {
                            "H-Scroll"
                        } else {
                            "Scroll"
                        }
                        executeGestureActions(listOf(PointerGestureAction.Scroll(action.vScrollSteps, action.hScrollSteps)))
                    }

                    TouchpadGestureAction.DragStart -> {
                        touchpadGestureBadge = "Dragging"
                        executeGestureActions(listOf(PointerGestureAction.DragStart))
                    }

                    is TouchpadGestureAction.DragMove -> {
                        touchpadGestureBadge = "Dragging"
                        executeGestureActions(listOf(PointerGestureAction.DragMove(action.dxPx, action.dyPx)))
                    }

                    TouchpadGestureAction.DragEnd -> {
                        touchpadGestureBadge = "Ready"
                        executeGestureActions(listOf(PointerGestureAction.DragEnd))
                    }

                    is TouchpadGestureAction.PinchZoom -> {
                        touchpadGestureBadge = if (action.scaleFactor > 1f) "Zoom In" else "Zoom Out"
                        val st = viewModel.pointerManager.state.value
                        viewModel.pointerManager.emitPinchZoom(action.scaleFactor)
                        val wheelDelta = ((action.scaleFactor - 1f) * 8f).coerceIn(-3f, 3f)
                        dispatchMouseCtrlWheelZoom(targetView, latestOrigin.x + st.xPx, latestOrigin.y + st.yPx, wheelDelta)
                    }
                }
            }
        }

        // Guarantee clean release of touch listeners, timers, and drag state whenever exiting Full-Screen Touchpad
        DisposableEffect(fullScreenTouchpadActive) {
            onDispose {
                if (fullScreenTouchpadActive) {
                    touchpadHoldTimerJob?.cancel()
                    val cleanup = touchpadEngine.reset()
                    if (cleanup.isNotEmpty()) executeTouchpadActions(cleanup)
                    if (dragDownTimeMs > 0L) {
                        executeGestureActions(listOf(PointerGestureAction.DragEnd))
                    }
                    touchpadExitPressed = false
                    touchpadLeftPressed = false
                    touchpadRightPressed = false
                    touchpadActiveTouches = emptyList()
                    touchpadGestureBadge = "Ready"
                }
            }
        }

        // Parent shell wrapper holding BOTH the intact COREX Desktop AND the Full-Screen Touchpad Layer.
        // Intercepting PointerType.Touch at this parent on PointerEventPass.Initial guarantees that:
        // 1) Raw finger touches drive ONLY the Full-Screen Virtual Touchpad engine.
        // 2) Synthesized TOOL_TYPE_MOUSE events flow straight through to the REAL COREX desktop below!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(fullScreenTouchpadActive) {
                    if (!fullScreenTouchpadActive) {
                        touchpadHoldTimerJob?.cancel()
                        touchpadEngine.reset()
                        touchpadActiveTouches = emptyList()
                        touchpadExitPressed = false
                        touchpadLeftPressed = false
                        touchpadRightPressed = false
                        touchpadGestureBadge = "Ready"
                        return@pointerInput
                    }
                    var exitPointerId: Long? = null
                    var leftBtnPointerId: Long? = null
                    var rightBtnPointerId: Long? = null

                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val touchChanges = event.changes.filter { it.type == PointerType.Touch }
                            if (touchChanges.isEmpty()) continue

                            val nowMs = SystemClock.uptimeMillis()
                            val tpSettings = latestTouchpadSettings
                            val accelOn = latestPointerSettings.pointerAcceleration

                            // Update live visual finger touch halos on touchpad canvas
                            touchpadActiveTouches = touchChanges
                                .filter { it.pressed && it.id.value != exitPointerId && it.id.value != leftBtnPointerId && it.id.value != rightBtnPointerId }
                                .map { it.position }

                            touchChanges.forEach { change ->
                                change.consume()
                                val pid = change.id.value
                                val rootPos = Offset(latestOrigin.x + change.position.x, latestOrigin.y + change.position.y)

                                when {
                                    change.changedToDownIgnoreConsumed() -> {
                                        when {
                                            exitPointerId == null && latestExitRect.contains(rootPos) -> {
                                                exitPointerId = pid
                                                touchpadExitPressed = true
                                            }
                                            leftBtnPointerId == null && tpSettings.showClickButtons && latestLeftBtnRect.contains(rootPos) -> {
                                                leftBtnPointerId = pid
                                                touchpadLeftPressed = true
                                                touchpadGestureBadge = "Left Click"
                                                // Start real mouse press at current cursor so thumb-hold + slide drags smoothly!
                                                val st = viewModel.pointerManager.state.value
                                                viewModel.pointerManager.setPressed(true)
                                                viewModel.pointerManager.emitClickPulse(isRightClick = false)
                                                dragDownTimeMs = SystemClock.uptimeMillis()
                                                dispatchMouseMotionEvent(
                                                    targetView = targetView,
                                                    downTime = dragDownTimeMs,
                                                    action = MotionEvent.ACTION_DOWN,
                                                    x = latestOrigin.x + st.xPx,
                                                    y = latestOrigin.y + st.yPx,
                                                    buttonState = MotionEvent.BUTTON_PRIMARY
                                                )
                                            }
                                            rightBtnPointerId == null && tpSettings.showClickButtons && latestRightBtnRect.contains(rootPos) -> {
                                                rightBtnPointerId = pid
                                                touchpadRightPressed = true
                                            }
                                            else -> {
                                                val actions = touchpadEngine.onPointerDown(
                                                    pointerId = pid,
                                                    x = change.position.x,
                                                    y = change.position.y,
                                                    timeMs = nowMs,
                                                    settings = tpSettings,
                                                    buttonDragActive = leftBtnPointerId != null
                                                )
                                                executeTouchpadActions(actions)
                                                if (touchpadEngine.isWaitingForDoubleTapHold && tpSettings.dragAndDropGestureEnabled) {
                                                    touchpadHoldTimerJob?.cancel()
                                                    val waitMs = touchpadEngine.doubleTapHoldWaitMs + 10L
                                                    touchpadHoldTimerJob = scope.launch {
                                                        delay(waitMs)
                                                        val holdActions = touchpadEngine.onDoubleTapHoldTimeout(
                                                            SystemClock.uptimeMillis(),
                                                            latestTouchpadSettings
                                                        )
                                                        if (holdActions.isNotEmpty()) {
                                                            executeTouchpadActions(holdActions)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    change.changedToUpIgnoreConsumed() -> {
                                        when (pid) {
                                            exitPointerId -> {
                                                exitPointerId = null
                                                touchpadExitPressed = false
                                                if (latestExitRect.contains(rootPos)) {
                                                    touchpadHoldTimerJob?.cancel()
                                                    val cleanup = touchpadEngine.reset()
                                                    if (cleanup.isNotEmpty()) executeTouchpadActions(cleanup)
                                                    if (dragDownTimeMs > 0L) {
                                                        executeGestureActions(listOf(PointerGestureAction.DragEnd))
                                                    }
                                                    viewModel.exitFullScreenTouchpad()
                                                }
                                            }
                                            leftBtnPointerId -> {
                                                leftBtnPointerId = null
                                                touchpadLeftPressed = false
                                                if (dragDownTimeMs > 0L) {
                                                    val st = viewModel.pointerManager.state.value
                                                    dispatchMouseMotionEvent(
                                                        targetView = targetView,
                                                        downTime = dragDownTimeMs,
                                                        action = MotionEvent.ACTION_UP,
                                                        x = latestOrigin.x + st.xPx,
                                                        y = latestOrigin.y + st.yPx,
                                                        buttonState = 0
                                                    )
                                                    dragDownTimeMs = 0L
                                                }
                                                viewModel.pointerManager.setDragging(false)
                                                viewModel.pointerManager.setPressed(false)
                                                touchpadGestureBadge = "Ready"
                                            }
                                            rightBtnPointerId -> {
                                                rightBtnPointerId = null
                                                touchpadRightPressed = false
                                                if (latestRightBtnRect.contains(rootPos)) {
                                                    executeTouchpadActions(listOf(TouchpadGestureAction.RightClick))
                                                }
                                            }
                                            else -> {
                                                touchpadHoldTimerJob?.cancel()
                                                val actions = touchpadEngine.onPointerUp(
                                                    pointerId = pid,
                                                    timeMs = nowMs,
                                                    settings = tpSettings,
                                                    buttonDragActive = leftBtnPointerId != null
                                                )
                                                executeTouchpadActions(actions)
                                                if (touchChanges.none { it.pressed }) {
                                                    touchpadActiveTouches = emptyList()
                                                    if (!touchpadEngine.isDragging && leftBtnPointerId == null) {
                                                        touchpadGestureBadge = "Ready"
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    change.pressed -> {
                                        if (pid == exitPointerId) {
                                            touchpadExitPressed = latestExitRect.contains(rootPos)
                                        } else if (pid == rightBtnPointerId) {
                                            touchpadRightPressed = latestRightBtnRect.contains(rootPos)
                                        } else if (pid != leftBtnPointerId) {
                                            val actions = touchpadEngine.onPointerMove(
                                                pointerId = pid,
                                                x = change.position.x,
                                                y = change.position.y,
                                                timeMs = nowMs,
                                                settings = tpSettings,
                                                accelerationEnabled = accelOn,
                                                buttonDragActive = leftBtnPointerId != null
                                            )
                                            if (!touchpadEngine.isWaitingForDoubleTapHold) {
                                                touchpadHoldTimerJob?.cancel()
                                            }
                                            if (leftBtnPointerId != null && actions.any { it is TouchpadGestureAction.DragMove }) {
                                                viewModel.pointerManager.setDragging(true)
                                            }
                                            executeTouchpadActions(actions)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
        // Simulated Desktop + Taskbar layer with Direct-Touch Desktop Arrow Cursor Gesture Interceptor
        Column(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pointerState.touchPointerModeEnabled, fullScreenTouchpadActive) {
                    if (!pointerState.touchPointerModeEnabled || fullScreenTouchpadActive) {
                        holdTimerJob?.cancel()
                        gestureMachine.reset()
                        return@pointerInput
                    }
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val touchChanges = event.changes.filter { it.type == PointerType.Touch }
                            if (touchChanges.isEmpty()) continue

                            // Consume raw finger touches so they ONLY drive the real arrow cursor,
                            // while synthetic & physical PointerType.Mouse events flow straight into UI!
                            val nowMs = SystemClock.uptimeMillis()
                            val settings = latestPointerSettings
                            val remainingPressed = touchChanges.count { it.pressed }

                            touchChanges.forEach { change ->
                                change.consume()
                                when {
                                    change.changedToDownIgnoreConsumed() -> {
                                        val actions = gestureMachine.onPointerDown(
                                            pointerId = change.id.value,
                                            x = change.position.x,
                                            y = change.position.y,
                                            timeMs = nowMs
                                        )
                                        executeGestureActions(actions)
                                        if (gestureMachine.isPrimaryWaitingForHold) {
                                            holdTimerJob?.cancel()
                                            val waitMs = gestureMachine.effectiveDragHoldThresholdMs(settings) + 10L
                                            holdTimerJob = scope.launch {
                                                delay(waitMs)
                                                val holdActions = gestureMachine.onHoldTimeout(
                                                    SystemClock.uptimeMillis(),
                                                    latestPointerSettings
                                                )
                                                if (holdActions.isNotEmpty()) {
                                                    executeGestureActions(holdActions)
                                                }
                                            }
                                        }
                                    }

                                    change.changedToUpIgnoreConsumed() -> {
                                        holdTimerJob?.cancel()
                                        val actions = gestureMachine.onPointerUp(
                                            pointerId = change.id.value,
                                            timeMs = nowMs,
                                            settings = settings,
                                            remainingPressedCount = remainingPressed
                                        )
                                        executeGestureActions(actions)
                                    }

                                    change.pressed -> {
                                        val actions = gestureMachine.onPointerMove(
                                            pointerId = change.id.value,
                                            x = change.position.x,
                                            y = change.position.y,
                                            timeMs = nowMs,
                                            settings = settings
                                        )
                                        if (!gestureMachine.isPrimaryWaitingForHold) {
                                            holdTimerJob?.cancel()
                                        }
                                        executeGestureActions(actions)
                                    }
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

                // Desktop Icons Layer — dynamically scaled (50%–200%) with automatic non-overlapping reflow
                if (personalization.showDesktopIcons) {
                    val gridMetrics = remember(iconScale, workspaceWidthDp, workspaceHeightDp) {
                        DesktopManager.computeGridMetrics(iconScale, workspaceWidthDp, workspaceHeightDp)
                    }
                    LaunchedEffect(gridMetrics.maxCols, gridMetrics.maxRows) {
                        viewModel.desktopManager.reflowToGrid(gridMetrics.maxCols, gridMetrics.maxRows)
                    }
                    val cellW = gridMetrics.cellWidthDp
                    val cellH = gridMetrics.cellHeightDp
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
                                    .pointerInput(icon.id) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val ev = awaitPointerEvent()
                                                if (ev.type == PointerEventType.Enter) {
                                                    viewModel.pointerManager.setShape(CursorShape.HAND)
                                                } else if (ev.type == PointerEventType.Exit) {
                                                    viewModel.pointerManager.setShape(CursorShape.ARROW)
                                                }
                                            }
                                        }
                                    }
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
                                    .pointerInput(icon.id, cellW, cellH) {
                                        detectDragGestures(
                                            onDragStart = {
                                                viewModel.pointerManager.setShape(CursorShape.MOVE)
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                with(density) {
                                                    dragX += amount.x.toDp().value
                                                    dragY += amount.y.toDp().value
                                                }
                                            },
                                            onDragEnd = {
                                                viewModel.pointerManager.setShape(CursorShape.ARROW)
                                                val newCol = ((baseX + dragX) / cellW).roundToInt()
                                                val newRow = ((baseY + dragY) / cellH).roundToInt()
                                                viewModel.desktopManager.moveIcon(icon.id, newCol, newRow)
                                                dragX = 0f
                                                dragY = 0f
                                            },
                                            onDragCancel = {
                                                viewModel.pointerManager.setShape(CursorShape.ARROW)
                                                dragX = 0f
                                                dragY = 0f
                                            }
                                        )
                                    }
                                    .padding(4.dp)
                                    .testTag("desktop_icon_${icon.appId.name.lowercase()}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Win10AppBadgeIcon(appId = icon.appId, size = gridMetrics.iconGraphicDp.dp)
                                Spacer(modifier = Modifier.height((4f * iconScale.coerceIn(0.6f, 1.4f)).dp))
                                Text(
                                    text = icon.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = androidx.compose.ui.unit.TextUnit(gridMetrics.labelFontSp, androidx.compose.ui.unit.TextUnitType.Sp)
                                    ),
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Multi-Window Layer — independent state per window via key(win.id)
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
                                Win10AppId.VEYRA_BROWSER -> CorexBrowserApp(
                                    viewModel = viewModel,
                                    isWindowActive = isActive,
                                    initialUrl = win.launchArg,
                                    onToggleWindowFullscreen = { viewModel.windowManager.toggleMaximize(win.id) }
                                )
                                Win10AppId.TERMINAL -> CorexTerminalApp(
                                    viewModel = viewModel,
                                    isWindowActive = isActive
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

                // Windows 10 Desktop Right-Click Context Menu (with View -> Large/Medium/Small/Custom Size, Sort By, Refresh, New Folder, Display Settings, Personalize)
                if (contextMenu.visible) {
                    val menuX = contextMenu.xDp.coerceIn(8f, (workspaceWidthDp - 240f).coerceAtLeast(8f))
                    val menuY = contextMenu.yDp.coerceIn(8f, (workspaceHeightDp - 360f).coerceAtLeast(8f))
                    val targetIcon = desktopIcons.firstOrNull { it.id == contextMenu.targetIconId }

                    Column(
                        modifier = Modifier
                            .zIndex(7000f)
                            .offset { IntOffset(with(density) { menuX.dp.toPx().roundToInt() }, with(density) { menuY.dp.toPx().roundToInt() }) }
                            .width(232.dp)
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

                        // View Submenu (Large, Medium, Small, Custom Size)
                        ContextMenuAction(
                            label = if (showViewSubmenu) "View  ▾" else "View  ▸",
                            testTag = "context_menu_view"
                        ) {
                            showViewSubmenu = !showViewSubmenu
                            showSortSubmenu = false
                        }
                        if (showViewSubmenu) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(winColors.windowSurfaceAlt.copy(alpha = 0.7f))
                                    .padding(start = 14.dp)
                            ) {
                                val currentPreset = personalization.desktopIconSizePreset
                                ContextMenuAction(
                                    label = if (currentPreset == DesktopIconSizePreset.LARGE) "● Large Icons (140%)" else "   Large Icons",
                                    testTag = "context_view_large"
                                ) {
                                    viewModel.setDesktopIconSize(DesktopIconSizePreset.LARGE)
                                    viewModel.desktopManager.dismissContextMenu()
                                }
                                ContextMenuAction(
                                    label = if (currentPreset == DesktopIconSizePreset.MEDIUM) "● Medium Icons (100%)" else "   Medium Icons",
                                    testTag = "context_view_medium"
                                ) {
                                    viewModel.setDesktopIconSize(DesktopIconSizePreset.MEDIUM)
                                    viewModel.desktopManager.dismissContextMenu()
                                }
                                ContextMenuAction(
                                    label = if (currentPreset == DesktopIconSizePreset.SMALL) "● Small Icons (75%)" else "   Small Icons",
                                    testTag = "context_view_small"
                                ) {
                                    viewModel.setDesktopIconSize(DesktopIconSizePreset.SMALL)
                                    viewModel.desktopManager.dismissContextMenu()
                                }
                                ContextMenuAction(
                                    label = if (currentPreset == DesktopIconSizePreset.CUSTOM) "● Custom Size (${(iconScale * 100).toInt()}%)..." else "   Custom Size...",
                                    testTag = "context_view_custom"
                                ) {
                                    viewModel.desktopManager.dismissContextMenu()
                                    showCustomIconSizeDialog = true
                                }
                            }
                        }

                        // Sort By Submenu
                        ContextMenuAction(
                            label = if (showSortSubmenu) "Sort By  ▾" else "Sort By  ▸",
                            testTag = "context_menu_sort"
                        ) {
                            showSortSubmenu = !showSortSubmenu
                            showViewSubmenu = false
                        }
                        if (showSortSubmenu) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(winColors.windowSurfaceAlt.copy(alpha = 0.7f))
                                    .padding(start = 14.dp)
                            ) {
                                ContextMenuAction("Name") {
                                    viewModel.desktopManager.sortIconsByName()
                                    viewModel.desktopManager.dismissContextMenu()
                                }
                                ContextMenuAction("Category") {
                                    viewModel.desktopManager.sortIconsByCategory()
                                    viewModel.desktopManager.dismissContextMenu()
                                }
                            }
                        }

                        ContextMenuAction("Refresh (F5)") { viewModel.desktopManager.triggerRefresh() }
                        HorizontalDivider(color = winColors.divider, modifier = Modifier.padding(vertical = 3.dp))
                        ContextMenuAction("New Folder", testTag = "context_menu_new_folder") {
                            viewModel.desktopManager.dismissContextMenu()
                            desktopNewFolderName = ""
                            showDesktopNewFolderDialog = true
                        }
                        ContextMenuAction("Open COREX File Explorer") {
                            viewModel.desktopManager.dismissContextMenu()
                            viewModel.launchApp(Win10AppId.FILE_EXPLORER)
                        }
                        ContextMenuAction("Open COREX Terminal") {
                            viewModel.desktopManager.dismissContextMenu()
                            viewModel.launchApp(Win10AppId.TERMINAL)
                        }
                        HorizontalDivider(color = winColors.divider, modifier = Modifier.padding(vertical = 3.dp))
                        ContextMenuAction("Mouse & Pointer Settings") {
                            viewModel.desktopManager.dismissContextMenu()
                            viewModel.launchApp(Win10AppId.SETTINGS, launchArg = Win10SettingsCategory.DEVICES.name)
                        }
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

                // Inline Custom Desktop Icon Size Dialog (50% – 200%)
                if (showCustomIconSizeDialog) {
                    AlertDialog(
                        onDismissRequest = { showCustomIconSizeDialog = false },
                        title = { Text("Desktop Icon Size (${(iconScale * 100).toInt()}%)") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Adjust desktop icon scale between 50% and 200%. Icons, labels, and grid spacing update immediately.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        DesktopIconSizePreset.SMALL,
                                        DesktopIconSizePreset.MEDIUM,
                                        DesktopIconSizePreset.LARGE
                                    ).forEach { preset ->
                                        OutlinedButton(onClick = { viewModel.setDesktopIconSize(preset) }) {
                                            Text(preset.label.substringBefore(' '), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                Slider(
                                    value = iconScale.coerceIn(0.50f, 2.00f),
                                    onValueChange = { viewModel.setDesktopIconSize(DesktopIconSizePreset.CUSTOM, customScale = it) },
                                    valueRange = 0.50f..2.00f,
                                    modifier = Modifier.testTag("desktop_custom_icon_size_slider")
                                )
                            }
                        },
                        confirmButton = {
                            Button(onClick = { showCustomIconSizeDialog = false }) { Text("Done") }
                        }
                    )
                }

                // Real New Folder Dialog from Desktop Right-Click Context Menu
                if (showDesktopNewFolderDialog) {
                    val activeSaf = viewModel.fileSystemManager.safTreeUri.collectAsState().value
                    val activeSafLabel = viewModel.fileSystemManager.safTreeLabel.collectAsState().value
                    AlertDialog(
                        onDismissRequest = { showDesktopNewFolderDialog = false },
                        title = { Text("Create New Folder") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    if (activeSaf != null) "Destination: Device Storage / ${activeSafLabel ?: "Authorized Folder"}"
                                    else "Destination: Local Desktop (Authorize a Device Folder via SAF in File Explorer to create folders in Android storage)",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                OutlinedTextField(
                                    value = desktopNewFolderName,
                                    onValueChange = { desktopNewFolderName = it },
                                    singleLine = true,
                                    label = { Text("Folder name") }
                                )
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                val targetName = desktopNewFolderName.trim()
                                if (targetName.isNotEmpty()) {
                                    scope.launch {
                                        val res = if (activeSaf != null) {
                                            viewModel.fileSystemManager.createSafFolder(activeSaf, null, targetName)
                                        } else {
                                            viewModel.fileSystemManager.createVirtualFolder("Desktop", targetName)
                                        }
                                        res.onSuccess {
                                            viewModel.showToast("Created folder '$targetName'")
                                            showDesktopNewFolderDialog = false
                                        }.onFailure {
                                            viewModel.showToast(it.localizedMessage ?: "Failed to create folder")
                                        }
                                    }
                                }
                            }) { Text("Create") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDesktopNewFolderDialog = false }) { Text("Cancel") }
                        }
                    )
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

                // Windows 10-style Alt+Tab Window Switcher Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = altTabVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize().zIndex(7800f)
                ) {
                    CorexAltTabSwitcherOverlay(
                        windows = viewModel.windowManager.orderedWindowsForSwitcher(),
                        selectedIndex = altTabSelectedIndex,
                        onSelectWindow = { id ->
                            viewModel.dismissAltTab()
                            viewModel.windowManager.focusWindow(id)
                        },
                        onDismiss = { viewModel.dismissAltTab() },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Windows 10-style Win+R Run Command Dialog
                androidx.compose.animation.AnimatedVisibility(
                    visible = runDialogVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomStart).padding(18.dp).zIndex(7900f)
                ) {
                    CorexRunCommandDialog(
                        onRun = { cmd -> viewModel.executeRunCommand(cmd) },
                        onDismiss = { viewModel.closeRunDialog() }
                    )
                }

                // Start Menu Flyout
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

                // Action Center Flyout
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

                // Transient COREX Status Toast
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
                touchpadVisible = pointerState.touchPointerModeEnabled,
                fullScreenTouchpadActive = fullScreenTouchpadActive,
                keyboardVisible = keyboardState.isVisible,
                onStartClick = { viewModel.taskbarManager.toggleFlyout(ActiveFlyout.START_MENU) },
                onSearchClick = { viewModel.taskbarManager.toggleFlyout(ActiveFlyout.SEARCH) },
                onTaskViewClick = { viewModel.taskbarManager.toggleFlyout(ActiveFlyout.TASK_VIEW) },
                onAppTaskbarClick = { appId -> viewModel.launchApp(appId) },
                onWindowTaskbarClick = { winId ->
                    viewModel.taskbarManager.closeFlyouts()
                    viewModel.windowManager.toggleMinimizeFromTaskbar(winId)
                },
                onToggleTouchpad = { viewModel.toggleTouchPointerMode() },
                onOpenFullScreenTouchpad = { viewModel.enterFullScreenTouchpad() },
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
                    viewModel.windowManager.toggleShowDesktop()
                }
            )
        }

        // Dedicated 100% Opaque Full-Screen Virtual Touchpad Surface (replaces visible desktop completely
        // while keeping every open window, session, and app mounted and interactive beneath it)
        if (fullScreenTouchpadActive) {
            CorexFullScreenTouchpadOverlay(
                pointerState = pointerState,
                touchpadSettings = personalization.touchpadSettings,
                activeTouchPoints = touchpadActiveTouches,
                activeGestureBadge = touchpadGestureBadge,
                leftButtonPressed = touchpadLeftPressed,
                rightButtonPressed = touchpadRightPressed,
                exitButtonPressed = touchpadExitPressed,
                onExitBoundsChanged = { exitButtonRect = it },
                onLeftButtonBoundsChanged = { leftButtonRect = it },
                onRightButtonBoundsChanged = { rightButtonRect = it }
            )
        }
        }

        // Pure Real Desktop Arrow Cursor Overlay (always rendered ABOVE both Desktop and Full-Screen Touchpad)
        Win10PointerOverlay(
            pointer = pointerState,
            pointerSettings = personalization.pointerSettings,
            displayScale = personalization.displayScale
        )
    }
}

@Composable
private fun ContextMenuAction(
    label: String,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val winColors = LocalWin10Colors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
    }
}
