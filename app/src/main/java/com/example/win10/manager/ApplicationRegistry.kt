package com.example.win10.manager

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.win10.model.Win10AppId

data class RegisteredApp(
    val appId: Win10AppId,
    val displayName: String,
    val description: String,
    val category: String,
    val icon: ImageVector,
    val tileColor: Color,
    val defaultWidthDp: Float,
    val defaultHeightDp: Float,
    val allowMultipleInstances: Boolean = true,
    val isDesktopDefault: Boolean = false,
    val isStartTileDefault: Boolean = false,
    val isTaskbarPinnedDefault: Boolean = false
)

object ApplicationRegistry {
    val allApps: List<RegisteredApp> = listOf(
        RegisteredApp(
            appId = Win10AppId.FILE_EXPLORER,
            displayName = "File Explorer",
            description = "Browse virtual workspace folders and authorized Android storage",
            category = "System",
            icon = Icons.Filled.Folder,
            tileColor = Color(0xFFD9A326),
            defaultWidthDp = 720f,
            defaultHeightDp = 460f,
            isDesktopDefault = true,
            isStartTileDefault = true,
            isTaskbarPinnedDefault = true
        ),
        RegisteredApp(
            appId = Win10AppId.VEYRA_BROWSER,
            displayName = "Veyra Browser",
            description = "Full desktop web browser with tabs, private mode, bookmarks, and downloads",
            category = "Internet",
            icon = Icons.Filled.Public,
            tileColor = Color(0xFF0078D7),
            defaultWidthDp = 780f,
            defaultHeightDp = 490f,
            isDesktopDefault = true,
            isStartTileDefault = true,
            isTaskbarPinnedDefault = true
        ),
        RegisteredApp(
            appId = Win10AppId.SETTINGS,
            displayName = "Settings",
            description = "Windows 10-style System, Personalization, Accounts, and Android settings",
            category = "System",
            icon = Icons.Filled.Settings,
            tileColor = Color(0xFF0063B1),
            defaultWidthDp = 720f,
            defaultHeightDp = 470f,
            allowMultipleInstances = false,
            isDesktopDefault = true,
            isStartTileDefault = true,
            isTaskbarPinnedDefault = true
        ),
        RegisteredApp(
            appId = Win10AppId.NOTEPAD,
            displayName = "Notepad",
            description = "Classic plain text editor with file open/save and word wrap",
            category = "Accessories",
            icon = Icons.Filled.Description,
            tileColor = Color(0xFF2B7CD3),
            defaultWidthDp = 560f,
            defaultHeightDp = 390f,
            isDesktopDefault = true,
            isStartTileDefault = true,
            isTaskbarPinnedDefault = true
        ),
        RegisteredApp(
            appId = Win10AppId.CALCULATOR,
            displayName = "Calculator",
            description = "Standard and Scientific calculator with calculation history",
            category = "Accessories",
            icon = Icons.Filled.Calculate,
            tileColor = Color(0xFF2D7D9A),
            defaultWidthDp = 360f,
            defaultHeightDp = 470f,
            isStartTileDefault = true
        ),
        RegisteredApp(
            appId = Win10AppId.PAINT,
            displayName = "Paint",
            description = "Canvas drawing studio with brushes, shapes, colors, and PNG export",
            category = "Graphics",
            icon = Icons.Filled.Brush,
            tileColor = Color(0xFF881798),
            defaultWidthDp = 720f,
            defaultHeightDp = 470f,
            isStartTileDefault = true
        ),
        RegisteredApp(
            appId = Win10AppId.PHOTOS,
            displayName = "Photos",
            description = "View and zoom images from Pictures, wallpapers, and Android Photo Picker",
            category = "Media",
            icon = Icons.Filled.PhotoLibrary,
            tileColor = Color(0xFF0099BC),
            defaultWidthDp = 680f,
            defaultHeightDp = 450f,
            isStartTileDefault = true
        ),
        RegisteredApp(
            appId = Win10AppId.MEDIA_PLAYER,
            displayName = "Media Player",
            description = "Play local audio and video files with transport and volume controls",
            category = "Media",
            icon = Icons.Filled.PlayCircle,
            tileColor = Color(0xFFE74856),
            defaultWidthDp = 640f,
            defaultHeightDp = 420f
        ),
        RegisteredApp(
            appId = Win10AppId.CLOCK,
            displayName = "Clock",
            description = "World Clock, Stopwatch, Countdown Timer, and Alarms",
            category = "Productivity",
            icon = Icons.Filled.AccessTime,
            tileColor = Color(0xFF4A5459),
            defaultWidthDp = 520f,
            defaultHeightDp = 410f
        ),
        RegisteredApp(
            appId = Win10AppId.CALENDAR,
            displayName = "Calendar",
            description = "Monthly planner with saved local appointments and reminders",
            category = "Productivity",
            icon = Icons.Filled.CalendarMonth,
            tileColor = Color(0xFF0078D7),
            defaultWidthDp = 640f,
            defaultHeightDp = 450f,
            isStartTileDefault = true
        ),
        RegisteredApp(
            appId = Win10AppId.TASK_MANAGER,
            displayName = "Task Manager",
            description = "Monitor running desktop windows, Android memory, and storage metrics",
            category = "System",
            icon = Icons.Filled.Memory,
            tileColor = Color(0xFF107C10),
            defaultWidthDp = 620f,
            defaultHeightDp = 430f,
            allowMultipleInstances = false,
            isDesktopDefault = true
        ),
        RegisteredApp(
            appId = Win10AppId.CONTROL_PANEL,
            displayName = "Control Panel",
            description = "Classic categorized control panel for simulated & Android settings",
            category = "System",
            icon = Icons.Filled.Tune,
            tileColor = Color(0xFF005A9E),
            defaultWidthDp = 660f,
            defaultHeightDp = 440f,
            allowMultipleInstances = false
        ),
        RegisteredApp(
            appId = Win10AppId.RECYCLE_BIN,
            displayName = "Recycle Bin",
            description = "Inspect, restore, or permanently erase deleted workspace files",
            category = "System",
            icon = Icons.Filled.DeleteOutline,
            tileColor = Color(0xFF515C6B),
            defaultWidthDp = 580f,
            defaultHeightDp = 400f,
            allowMultipleInstances = false,
            isDesktopDefault = true
        ),
        RegisteredApp(
            appId = Win10AppId.TEXT_EDITOR,
            displayName = "Text Editor",
            description = "Multi-tab code and markdown editor with line numbers and syntax highlight",
            category = "Productivity",
            icon = Icons.Filled.Code,
            tileColor = Color(0xFF0066B8),
            defaultWidthDp = 700f,
            defaultHeightDp = 460f
        ),
        RegisteredApp(
            appId = Win10AppId.DOWNLOADS_MANAGER,
            displayName = "Downloads Manager",
            description = "Track Veyra Browser downloads, progress, and open saved files",
            category = "Internet",
            icon = Icons.Filled.Download,
            tileColor = Color(0xFF10893E),
            defaultWidthDp = 600f,
            defaultHeightDp = 400f,
            allowMultipleInstances = false
        )
    )

    private val byId = allApps.associateBy { it.appId }

    fun get(appId: Win10AppId): RegisteredApp = byId.getValue(appId)

    fun search(query: String): List<RegisteredApp> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return allApps
        return allApps.filter {
            it.displayName.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.category.lowercase().contains(q)
        }
    }
}
