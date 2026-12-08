package com.example.win10.manager

import com.example.win10.model.DesktopContextMenuState
import com.example.win10.model.DesktopIconState
import com.example.win10.model.Win10AppId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class DesktopManager {
    private val _icons = MutableStateFlow(defaultIcons())
    val icons: StateFlow<List<DesktopIconState>> = _icons.asStateFlow()

    private val _contextMenu = MutableStateFlow(DesktopContextMenuState())
    val contextMenu: StateFlow<DesktopContextMenuState> = _contextMenu.asStateFlow()

    private val _refreshTick = MutableStateFlow(0)
    val refreshTick: StateFlow<Int> = _refreshTick.asStateFlow()

    private val _iconScale = MutableStateFlow(1.0f)
    val iconScale: StateFlow<Float> = _iconScale.asStateFlow()

    fun selectIcon(iconId: String?) {
        _icons.update { list ->
            list.map { it.copy(isSelected = it.id == iconId) }
        }
    }

    fun moveIcon(iconId: String, targetCol: Int, targetRow: Int) {
        val safeCol = targetCol.coerceIn(0, 12)
        val safeRow = targetRow.coerceIn(0, 8)
        _icons.update { list ->
            val occupied = list.any { it.id != iconId && it.col == safeCol && it.row == safeRow }
            if (occupied) list
            else list.map { if (it.id == iconId) it.copy(col = safeCol, row = safeRow) else it }
        }
    }

    fun sortIconsByName() {
        _icons.update { list ->
            list.sortedBy { it.label.lowercase() }.mapIndexed { idx, icon ->
                icon.copy(col = idx / 5, row = idx % 5)
            }
        }
    }

    fun setIconScale(scale: Float) {
        _iconScale.value = scale.coerceIn(0.8f, 1.3f)
    }

    fun triggerRefresh() {
        _refreshTick.update { it + 1 }
        dismissContextMenu()
    }

    fun showContextMenu(xDp: Float, yDp: Float, targetIconId: String? = null) {
        _contextMenu.value = DesktopContextMenuState(
            visible = true,
            xDp = xDp,
            yDp = yDp,
            targetIconId = targetIconId
        )
    }

    fun dismissContextMenu() {
        if (_contextMenu.value.visible) {
            _contextMenu.value = DesktopContextMenuState()
        }
    }

    companion object {
        fun defaultIcons(): List<DesktopIconState> {
            val defaults = listOf(
                Win10AppId.FILE_EXPLORER to "This PC",
                Win10AppId.RECYCLE_BIN to "Recycle Bin",
                Win10AppId.VEYRA_BROWSER to "Veyra Browser",
                Win10AppId.SETTINGS to "Settings",
                Win10AppId.NOTEPAD to "Notepad",
                Win10AppId.PAINT to "Paint",
                Win10AppId.CALCULATOR to "Calculator",
                Win10AppId.TASK_MANAGER to "Task Manager"
            )
            return defaults.mapIndexed { idx, (appId, label) ->
                DesktopIconState(
                    id = "desktop_${appId.name.lowercase()}",
                    appId = appId,
                    label = label,
                    col = idx / 5,
                    row = idx % 5
                )
            }
        }
    }
}
