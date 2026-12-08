package com.example.win10.manager

import com.example.win10.model.DesktopWindowState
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
        val targetW = reg.defaultWidthDp.coerceAtMost(maxW)
        val targetH = reg.defaultHeightDp.coerceAtMost(maxH)

        val offset = (cascadeStep % 6) * 26f
        cascadeStep++
        val startX = (32f + offset).coerceIn(8f, (workspaceWidthDp - targetW - 8f).coerceAtLeast(8f))
        val startY = (20f + offset).coerceIn(8f, (workspaceHeightDp - targetH - 8f).coerceAtLeast(8f))

        // On compact portrait/small screens, default to maximized for comfortable ergonomics
        val autoMaximize = workspaceWidthDp < 520f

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

    fun minimizeAll() {
        _windows.update { list -> list.map { it.copy(isMinimized = true) } }
        _activeWindowId.value = null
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

    fun moveWindow(windowId: String, deltaXDp: Float, deltaYDp: Float, workspaceWidthDp: Float, workspaceHeightDp: Float) {
        _windows.update { list ->
            list.map {
                if (it.id == windowId) {
                    val unSnapped = if (it.snapMode != SnapMode.NONE) it.copy(snapMode = SnapMode.NONE) else it
                    val nextX = (unSnapped.xDp + deltaXDp).coerceIn(-unSnapped.widthDp + 80f, workspaceWidthDp - 80f)
                    val nextY = (unSnapped.yDp + deltaYDp).coerceIn(0f, (workspaceHeightDp - 40f).coerceAtLeast(0f))
                    unSnapped.copy(xDp = nextX, yDp = nextY)
                } else it
            }
        }
    }

    fun resizeWindow(windowId: String, deltaWidthDp: Float, deltaHeightDp: Float, workspaceWidthDp: Float, workspaceHeightDp: Float) {
        _windows.update { list ->
            list.map {
                if (it.id == windowId) {
                    val nextW = (it.widthDp + deltaWidthDp).coerceIn(it.minWidthDp, workspaceWidthDp.coerceAtLeast(it.minWidthDp))
                    val nextH = (it.heightDp + deltaHeightDp).coerceIn(it.minHeightDp, workspaceHeightDp.coerceAtLeast(it.minHeightDp))
                    it.copy(widthDp = nextW, heightDp = nextH, snapMode = SnapMode.NONE)
                } else it
            }
        }
    }

    fun updateTitle(windowId: String, newTitle: String) {
        _windows.update { list ->
            list.map { if (it.id == windowId) it.copy(title = newTitle) else it }
        }
    }

    fun closeWindow(windowId: String) {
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
}
