package com.example.win10.manager

import com.example.win10.model.DesktopWindowState
import com.example.win10.model.ResizeEdge
import com.example.win10.model.SnapMode
import com.example.win10.model.Win10AppId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class WindowManager {
    private val _windows = MutableStateFlow<List<DesktopWindowState>>(emptyList())
    val windows: StateFlow<List<DesktopWindowState>> = _windows.asStateFlow()

    private val _activeWindowId = MutableStateFlow<String?>(null)
    val activeWindowId: StateFlow<String?> = _activeWindowId.asStateFlow()

    // Remember last known floating geometry per app during the current session
    private val sessionGeometryMemory = mutableMapOf<Win10AppId, WindowBounds>()

    private var nextZ = 10
    private var cascadeStep = 0

    fun openApp(
        appId: Win10AppId,
        workspaceWidthDp: Float,
        workspaceHeightDp: Float,
        launchArg: String? = null,
        customTitle: String? = null
    ): String {
        val reg = ApplicationRegistry.get(appId)
        if (!reg.allowMultipleInstances) {
            val existing = _windows.value.firstOrNull { it.appId == appId }
            if (existing != null) {
                focusWindow(existing.id)
                if (launchArg != null) {
                    _windows.update { list ->
                        list.map { if (it.id == existing.id) it.copy(launchArg = launchArg) else it }
                    }
                }
                return existing.id
            }
        }

        val maxW = (workspaceWidthDp - 16f).coerceAtLeast(300f)
        val maxH = (workspaceHeightDp - 16f).coerceAtLeast(220f)
        val remembered = sessionGeometryMemory[appId]

        val targetW = (remembered?.widthDp ?: reg.defaultWidthDp).coerceIn(300f, maxW)
        val targetH = (remembered?.heightDp ?: reg.defaultHeightDp).coerceIn(220f, maxH)

        val offset = (cascadeStep % 6) * 26f
        cascadeStep++
        val startX = (remembered?.xDp ?: (32f + offset))
            .coerceIn(8f, (workspaceWidthDp - targetW - 8f).coerceAtLeast(8f))
        val startY = (remembered?.yDp ?: (20f + offset))
            .coerceIn(8f, (workspaceHeightDp - targetH - 8f).coerceAtLeast(8f))

        // On compact portrait/small screens, default to maximized for comfortable ergonomics
        val autoMaximize = workspaceWidthDp < 500f

        val window = DesktopWindowState(
            appId = appId,
            title = customTitle ?: reg.displayName,
            xDp = startX,
            yDp = startY,
            widthDp = targetW,
            heightDp = targetH,
            zIndex = ++nextZ,
            isMinimized = false,
            snapMode = if (autoMaximize) SnapMode.MAXIMIZED else SnapMode.NONE,
            launchArg = launchArg
        )

        _windows.update { it + window }
        _activeWindowId.value = window.id
        return window.id
    }

    fun focusWindow(windowId: String) {
        val target = _windows.value.firstOrNull { it.id == windowId } ?: return
        if (_activeWindowId.value == windowId && !target.isMinimized) return
        _windows.update { list ->
            list.map {
                if (it.id == target.id) it.copy(isMinimized = false, zIndex = ++nextZ) else it
            }
        }
        _activeWindowId.value = windowId
    }

    fun toggleMinimizeFromTaskbar(windowId: String) {
        val target = _windows.value.firstOrNull { it.id == windowId } ?: return
        if (!target.isMinimized && _activeWindowId.value == windowId) {
            minimizeWindow(windowId)
        } else {
            focusWindow(windowId)
        }
    }

    fun minimizeWindow(windowId: String) {
        _windows.update { list ->
            list.map { if (it.id == windowId) it.copy(isMinimized = true) else it }
        }
        if (_activeWindowId.value == windowId) {
            _activeWindowId.value = _windows.value
                .filter { !it.isMinimized }
                .maxByOrNull { it.zIndex }
                ?.id
        }
    }

    private var showDesktopHiddenIds: Set<String> = emptySet()

    fun minimizeAll() {
        _windows.update { list -> list.map { it.copy(isMinimized = true) } }
        _activeWindowId.value = null
    }

    fun toggleShowDesktop() {
        val visible = _windows.value.filter { !it.isMinimized }
        if (visible.isNotEmpty()) {
            showDesktopHiddenIds = visible.map { it.id }.toSet()
            minimizeAll()
        } else if (showDesktopHiddenIds.isNotEmpty()) {
            val toRestore = showDesktopHiddenIds
            showDesktopHiddenIds = emptySet()
            _windows.update { list ->
                list.map { if (it.id in toRestore) it.copy(isMinimized = false) else it }
            }
            _activeWindowId.value = _windows.value
                .filter { !it.isMinimized }
                .maxByOrNull { it.zIndex }
                ?.id
        }
    }

    fun orderedWindowsForSwitcher(): List<DesktopWindowState> {
        return _windows.value.sortedByDescending { it.zIndex }
    }

    fun toggleMaximize(windowId: String) {
        _windows.update { list ->
            list.map {
                if (it.id == windowId) {
                    val nextSnap = if (it.snapMode == SnapMode.MAXIMIZED) SnapMode.NONE else SnapMode.MAXIMIZED
                    it.copy(snapMode = nextSnap, isMinimized = false, zIndex = ++nextZ)
                } else it
            }
        }
        _activeWindowId.value = windowId
    }

    fun snapWindow(windowId: String, snapMode: SnapMode) {
        _windows.update { list ->
            list.map {
                if (it.id == windowId) {
                    it.copy(snapMode = snapMode, isMinimized = false, zIndex = ++nextZ)
                } else it
            }
        }
        _activeWindowId.value = windowId
    }

    fun moveWindow(
        windowId: String,
        deltaXDp: Float,
        deltaYDp: Float,
        workspaceWidthDp: Float,
        workspaceHeightDp: Float
    ) {
        _windows.update { list ->
            list.map { win ->
                if (win.id == windowId) {
                    val unSnapped = if (win.snapMode != SnapMode.NONE) {
                        val eff = resolveEffectiveBounds(win, workspaceWidthDp, workspaceHeightDp)
                        win.copy(
                            snapMode = SnapMode.NONE,
                            xDp = eff.xDp,
                            yDp = eff.yDp,
                            widthDp = win.widthDp.coerceAtMost(workspaceWidthDp),
                            heightDp = win.heightDp.coerceAtMost(workspaceHeightDp)
                        )
                    } else win

                    val minVisibleHeader = 110f
                    val nextX = (unSnapped.xDp + deltaXDp)
                        .coerceIn(-unSnapped.widthDp + minVisibleHeader, (workspaceWidthDp - minVisibleHeader).coerceAtLeast(0f))
                    val nextY = (unSnapped.yDp + deltaYDp)
                        .coerceIn(0f, (workspaceHeightDp - 42f).coerceAtLeast(0f))

                    val moved = unSnapped.copy(xDp = nextX, yDp = nextY)
                    sessionGeometryMemory[moved.appId] = WindowBounds(moved.xDp, moved.yDp, moved.widthDp, moved.heightDp)
                    moved
                } else win
            }
        }
    }

    fun applyEdgeSnapIfNearBorder(
        windowId: String,
        workspaceWidthDp: Float,
        workspaceHeightDp: Float
    ) {
        val win = _windows.value.firstOrNull { it.id == windowId } ?: return
        if (win.snapMode != SnapMode.NONE) return
        val edgeThreshold = 14f
        val nearTop = win.yDp <= 4f
        val nearLeft = win.xDp <= edgeThreshold
        val nearRight = (win.xDp + win.widthDp) >= (workspaceWidthDp - edgeThreshold)
        val nearBottom = (win.yDp + win.heightDp) >= (workspaceHeightDp - edgeThreshold)

        val targetSnap = when {
            nearTop && nearLeft -> SnapMode.TOP_LEFT
            nearTop && nearRight -> SnapMode.TOP_RIGHT
            nearBottom && nearLeft -> SnapMode.BOTTOM_LEFT
            nearBottom && nearRight -> SnapMode.BOTTOM_RIGHT
            nearTop -> SnapMode.MAXIMIZED
            nearLeft && win.xDp < -10f -> SnapMode.LEFT
            nearRight && (win.xDp + win.widthDp) > (workspaceWidthDp + 10f) -> SnapMode.RIGHT
            else -> null
        }
        if (targetSnap != null) {
            snapWindow(windowId, targetSnap)
        }
    }

    fun resizeWindow(
        windowId: String,
        deltaWidthDp: Float,
        deltaHeightDp: Float,
        workspaceWidthDp: Float,
        workspaceHeightDp: Float
    ) {
        resizeWindowFromEdge(
            windowId = windowId,
            edge = ResizeEdge.BOTTOM_RIGHT,
            deltaXDp = deltaWidthDp,
            deltaYDp = deltaHeightDp,
            workspaceWidthDp = workspaceWidthDp,
            workspaceHeightDp = workspaceHeightDp
        )
    }

    fun resizeWindowFromEdge(
        windowId: String,
        edge: ResizeEdge,
        deltaXDp: Float,
        deltaYDp: Float,
        workspaceWidthDp: Float,
        workspaceHeightDp: Float
    ) {
        val safeMaxW = workspaceWidthDp.coerceAtLeast(300f)
        val safeMaxH = workspaceHeightDp.coerceAtLeast(220f)
        _windows.update { list ->
            list.map { win ->
                if (win.id != windowId) return@map win

                val base = if (win.snapMode != SnapMode.NONE) {
                    val eff = resolveEffectiveBounds(win, safeMaxW, safeMaxH)
                    win.copy(
                        xDp = eff.xDp,
                        yDp = eff.yDp,
                        widthDp = eff.widthDp,
                        heightDp = eff.heightDp,
                        snapMode = SnapMode.NONE
                    )
                } else win

                var newX = base.xDp
                var newY = base.yDp
                var newW = base.widthDp
                var newH = base.heightDp

                // Horizontal edge resizing
                when (edge) {
                    ResizeEdge.RIGHT, ResizeEdge.TOP_RIGHT, ResizeEdge.BOTTOM_RIGHT -> {
                        val maxAllowedW = (safeMaxW - newX).coerceAtLeast(base.minWidthDp)
                        newW = (base.widthDp + deltaXDp).coerceIn(base.minWidthDp, maxAllowedW)
                    }
                    ResizeEdge.LEFT, ResizeEdge.TOP_LEFT, ResizeEdge.BOTTOM_LEFT -> {
                        val rightEdge = base.xDp + base.widthDp
                        val candidateX = (base.xDp + deltaXDp).coerceIn(0f, (rightEdge - base.minWidthDp).coerceAtLeast(0f))
                        newX = candidateX
                        newW = (rightEdge - newX).coerceIn(base.minWidthDp, safeMaxW)
                    }
                    else -> Unit
                }

                // Vertical edge resizing
                when (edge) {
                    ResizeEdge.BOTTOM, ResizeEdge.BOTTOM_LEFT, ResizeEdge.BOTTOM_RIGHT -> {
                        val maxAllowedH = (safeMaxH - newY).coerceAtLeast(base.minHeightDp)
                        newH = (base.heightDp + deltaYDp).coerceIn(base.minHeightDp, maxAllowedH)
                    }
                    ResizeEdge.TOP, ResizeEdge.TOP_LEFT, ResizeEdge.TOP_RIGHT -> {
                        val bottomEdge = base.yDp + base.heightDp
                        val candidateY = (base.yDp + deltaYDp).coerceIn(0f, (bottomEdge - base.minHeightDp).coerceAtLeast(0f))
                        newY = candidateY
                        newH = (bottomEdge - newY).coerceIn(base.minHeightDp, safeMaxH)
                    }
                    else -> Unit
                }

                val resized = base.copy(
                    xDp = newX.coerceIn(-newW + 110f, (safeMaxW - 110f).coerceAtLeast(0f)),
                    yDp = newY.coerceIn(0f, (safeMaxH - 42f).coerceAtLeast(0f)),
                    widthDp = newW,
                    heightDp = newH,
                    snapMode = SnapMode.NONE
                )
                sessionGeometryMemory[resized.appId] = WindowBounds(resized.xDp, resized.yDp, resized.widthDp, resized.heightDp)
                resized
            }
        }
    }

    fun updateTitle(windowId: String, newTitle: String) {
        _windows.update { list ->
            list.map { if (it.id == windowId) it.copy(title = newTitle) else it }
        }
    }

    fun closeWindow(windowId: String) {
        val closing = _windows.value.firstOrNull { it.id == windowId }
        if (closing != null && closing.snapMode == SnapMode.NONE) {
            sessionGeometryMemory[closing.appId] = WindowBounds(closing.xDp, closing.yDp, closing.widthDp, closing.heightDp)
        }
        _windows.update { list -> list.filterNot { it.id == windowId } }
        if (_activeWindowId.value == windowId) {
            _activeWindowId.value = _windows.value
                .filter { !it.isMinimized }
                .maxByOrNull { it.zIndex }
                ?.id
        }
    }

    fun closeAll() {
        _windows.value = emptyList()
        _activeWindowId.value = null
    }

    companion object {
        fun resolveEffectiveBounds(
            window: DesktopWindowState,
            workspaceWidthDp: Float,
            workspaceHeightDp: Float
        ): WindowBounds = when (window.snapMode) {
            SnapMode.MAXIMIZED -> WindowBounds(0f, 0f, workspaceWidthDp, workspaceHeightDp)
            SnapMode.LEFT -> WindowBounds(0f, 0f, workspaceWidthDp / 2f, workspaceHeightDp)
            SnapMode.RIGHT -> WindowBounds(workspaceWidthDp / 2f, 0f, workspaceWidthDp / 2f, workspaceHeightDp)
            SnapMode.TOP_LEFT -> WindowBounds(0f, 0f, workspaceWidthDp / 2f, workspaceHeightDp / 2f)
            SnapMode.TOP_RIGHT -> WindowBounds(workspaceWidthDp / 2f, 0f, workspaceWidthDp / 2f, workspaceHeightDp / 2f)
            SnapMode.BOTTOM_LEFT -> WindowBounds(0f, workspaceHeightDp / 2f, workspaceWidthDp / 2f, workspaceHeightDp / 2f)
            SnapMode.BOTTOM_RIGHT -> WindowBounds(workspaceWidthDp / 2f, workspaceHeightDp / 2f, workspaceWidthDp / 2f, workspaceHeightDp / 2f)
            SnapMode.NONE -> {
                val effW = window.widthDp.coerceIn(window.minWidthDp, workspaceWidthDp.coerceAtLeast(window.minWidthDp))
                val effH = window.heightDp.coerceIn(window.minHeightDp, workspaceHeightDp.coerceAtLeast(window.minHeightDp))
                WindowBounds(
                    xDp = window.xDp.coerceIn(-effW + 110f, (workspaceWidthDp - 110f).coerceAtLeast(0f)),
                    yDp = window.yDp.coerceIn(0f, (workspaceHeightDp - 42f).coerceAtLeast(0f)),
                    widthDp = effW,
                    heightDp = effH
                )
            }
        }
    }
}

data class WindowBounds(
    val xDp: Float,
    val yDp: Float,
    val widthDp: Float,
    val heightDp: Float
)
