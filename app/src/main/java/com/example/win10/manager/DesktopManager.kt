package com.example.win10.manager

import com.example.win10.model.DesktopContextMenuState
import com.example.win10.model.DesktopIconSizePreset
import com.example.win10.model.DesktopIconState
import com.example.win10.model.Win10AppId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.floor

data class DesktopGridMetrics(
    val cellWidthDp: Float,
    val cellHeightDp: Float,
    val iconGraphicDp: Float,
    val labelFontSp: Float,
    val maxCols: Int,
    val maxRows: Int
)

class DesktopManager {
    private val _icons = MutableStateFlow(defaultIcons())
    val icons: StateFlow<List<DesktopIconState>> = _icons.asStateFlow()

    private val _contextMenu = MutableStateFlow(DesktopContextMenuState())
    val contextMenu: StateFlow<DesktopContextMenuState> = _contextMenu.asStateFlow()

    private val _refreshTick = MutableStateFlow(0)
    val refreshTick: StateFlow<Int> = _refreshTick.asStateFlow()

    private val _iconScale = MutableStateFlow(1.0f)
    val iconScale: StateFlow<Float> = _iconScale.asStateFlow()

    private val _iconPreset = MutableStateFlow(DesktopIconSizePreset.MEDIUM)
    val iconPreset: StateFlow<DesktopIconSizePreset> = _iconPreset.asStateFlow()

    private var lastMaxCols: Int = 12
    private var lastMaxRows: Int = 6

    fun selectIcon(iconId: String?) {
        _icons.update { list ->
            list.map { it.copy(isSelected = it.id == iconId) }
        }
    }

    fun moveIcon(iconId: String, targetCol: Int, targetRow: Int) {
        val safeCol = targetCol.coerceIn(0, (lastMaxCols - 1).coerceAtLeast(0))
        val safeRow = targetRow.coerceIn(0, (lastMaxRows - 1).coerceAtLeast(0))
        _icons.update { list ->
            val occupied = list.any { it.id != iconId && it.col == safeCol && it.row == safeRow }
            if (occupied) list
            else list.map { if (it.id == iconId) it.copy(col = safeCol, row = safeRow) else it }
        }
    }

    fun sortIconsByName() {
        val rows = lastMaxRows.coerceAtLeast(1)
        _icons.update { list ->
            list.sortedBy { it.label.lowercase() }.mapIndexed { idx, icon ->
                icon.copy(col = idx / rows, row = idx % rows)
            }
        }
    }

    fun sortIconsByCategory() {
        val rows = lastMaxRows.coerceAtLeast(1)
        _icons.update { list ->
            list.sortedWith(compareBy<DesktopIconState> { it.appId.category }.thenBy { it.label.lowercase() })
                .mapIndexed { idx, icon ->
                    icon.copy(col = idx / rows, row = idx % rows)
                }
        }
    }

    fun setIconScale(scale: Float, preset: DesktopIconSizePreset = ThemeManager.inferDesktopIconPreset(scale)) {
        _iconScale.value = scale.coerceIn(0.50f, 2.00f)
        _iconPreset.value = preset
    }

    /**
     * Reflows any icons that fall outside the visible grid when desktop icon size or screen bounds change,
     * guaranteeing zero overlapping icons and clean alignment.
     */
    fun reflowToGrid(maxCols: Int, maxRows: Int) {
        val safeCols = maxCols.coerceAtLeast(1)
        val safeRows = maxRows.coerceAtLeast(1)
        lastMaxCols = safeCols
        lastMaxRows = safeRows

        _icons.update { current ->
            val needsReflow = current.any { it.col >= safeCols || it.row >= safeRows } ||
                current.map { it.col to it.row }.distinct().size != current.size
            if (!needsReflow) return@update current

            val occupied = mutableSetOf<Pair<Int, Int>>()
            current.map { icon ->
                val validInPlace = icon.col in 0 until safeCols &&
                    icon.row in 0 until safeRows &&
                    (icon.col to icon.row) !in occupied
                if (validInPlace) {
                    occupied += (icon.col to icon.row)
                    icon
                } else {
                    var placedCol = 0
                    var placedRow = 0
                    outer@ for (c in 0 until safeCols) {
                        for (r in 0 until safeRows) {
                            if ((c to r) !in occupied) {
                                placedCol = c
                                placedRow = r
                                break@outer
                            }
                        }
                    }
                    occupied += (placedCol to placedRow)
                    icon.copy(col = placedCol, row = placedRow)
                }
            }
        }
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
        fun computeGridMetrics(
            scale: Float,
            workspaceWidthDp: Float,
            workspaceHeightDp: Float
        ): DesktopGridMetrics {
            val s = scale.coerceIn(0.50f, 2.00f)
            val cellW = (84f * s).coerceIn(52f, 168f)
            val cellH = (86f * s).coerceIn(56f, 172f)
            val graphicDp = (34f * s).coerceIn(18f, 72f)
            val labelSp = (11f * s.coerceIn(0.75f, 1.45f)).coerceIn(8.5f, 16f)
            val usableW = (workspaceWidthDp - 20f).coerceAtLeast(cellW)
            val usableH = (workspaceHeightDp - 24f).coerceAtLeast(cellH)
            val maxCols = floor(usableW / cellW).toInt().coerceAtLeast(1)
            val maxRows = floor(usableH / cellH).toInt().coerceAtLeast(1)
            return DesktopGridMetrics(
                cellWidthDp = cellW,
                cellHeightDp = cellH,
                iconGraphicDp = graphicDp,
                labelFontSp = labelSp,
                maxCols = maxCols,
                maxRows = maxRows
            )
        }

        fun defaultIcons(): List<DesktopIconState> {
            val defaults = listOf(
                Win10AppId.FILE_EXPLORER to "This PC",
                Win10AppId.RECYCLE_BIN to "Recycle Bin",
                Win10AppId.VEYRA_BROWSER to "COREX Browser",
                Win10AppId.TERMINAL to "COREX Terminal",
                Win10AppId.SETTINGS to "Settings",
                Win10AppId.NOTEPAD to "Notepad",
                Win10AppId.PHOTOS to "Photos",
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
