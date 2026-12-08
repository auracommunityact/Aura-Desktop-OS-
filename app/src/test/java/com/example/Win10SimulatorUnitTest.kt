package com.example

import com.example.win10.manager.AccountManager
import com.example.win10.manager.ApplicationRegistry
import com.example.win10.manager.DesktopManager
import com.example.win10.manager.FileSystemManager
import com.example.win10.manager.PointerManager
import com.example.win10.manager.WindowManager
import com.example.win10.model.CursorShape
import com.example.win10.model.FileEntry
import com.example.win10.model.FileSortField
import com.example.win10.model.FileSourceKind
import com.example.win10.model.ResizeEdge
import com.example.win10.model.SnapMode
import com.example.win10.model.WallpaperFitMode
import com.example.win10.model.Win10AppId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Win10SimulatorUnitTest {

    @Test
    fun accountHashing_usesUniqueSaltAndVerifiesCorrectSecretOnly() {
        val secret = "AuraWin10#2026"
        val (hash1, salt1) = AccountManager.hashSecret(secret)
        val (hash2, salt2) = AccountManager.hashSecret(secret)

        assertNotEquals("Salts must be randomly generated per call", salt1, salt2)
        assertNotEquals("Salted hashes must differ for identical inputs", hash1, hash2)
        assertFalse("Hash must never contain plaintext secret", hash1.contains(secret))

        assertTrue(AccountManager.verifySecret(secret, salt1, hash1))
        assertTrue(AccountManager.verifySecret(secret, salt2, hash2))
        assertFalse(AccountManager.verifySecret("wrong-password", salt1, hash1))
        assertFalse(AccountManager.verifySecret(secret, "invalid-hex", hash1))
    }

    @Test
    fun pointerManager_supportsMouseOnlyModeControlBallAndLiveMovement() {
        val pm = PointerManager()
        pm.restorePersistedState(
            enabled = false,
            mouseOnlyMode = false,
            showControlBall = false,
            expanded = false,
            xFraction = 0.85f,
            yFraction = 0.70f
        )
        assertFalse(pm.state.value.enabled)
        assertFalse(pm.state.value.mouseOnlyMode)

        // Enabling Mouse-Only Mode automatically enables pointer and Floating Control Ball
        pm.setMouseOnlyMode(true)
        assertTrue(pm.state.value.mouseOnlyMode)
        assertTrue(pm.state.value.enabled)
        assertTrue(pm.state.value.showTouchpad)

        // Moving pointer returns live clamped coordinates
        val (nx, ny) = pm.moveBy(dxPx = 50f, dyPx = -30f, maxWidthPx = 1920f, maxHeightPx = 1080f, sensitivity = 1.0f)
        assertEquals(pm.state.value.xPx, nx, 0.01f)
        assertEquals(pm.state.value.yPx, ny, 0.01f)

        // Control Ball dragging clamps safely inside screen bounds
        val (bx, by) = pm.moveControlBallBy(dxPx = 5000f, dyPx = -5000f, containerWidthPx = 1000f, containerHeightPx = 600f)
        assertTrue(bx in 0.02f..0.92f)
        assertTrue(by in 0.04f..0.82f)

        // Drag-lock switches cursor shape to MOVE and back
        assertTrue(pm.toggleDragLock())
        assertEquals(CursorShape.MOVE, pm.state.value.shape)
        assertFalse(pm.toggleDragLock())
        assertEquals(CursorShape.ARROW, pm.state.value.shape)

        // Disabling pointer safely exits Mouse-Only Mode so user is never trapped
        pm.setEnabled(false)
        assertFalse(pm.state.value.mouseOnlyMode)
    }

    @Test
    fun windowManager_handlesMultiWindow8EdgeResizingSnapAndSessionMemory() {
        val wm = WindowManager()
        val w1 = wm.openApp(Win10AppId.NOTEPAD, workspaceWidthDp = 1200f, workspaceHeightDp = 700f)
        val w2 = wm.openApp(Win10AppId.VEYRA_BROWSER, workspaceWidthDp = 1200f, workspaceHeightDp = 700f)

        assertEquals(2, wm.windows.value.size)
        assertEquals(w2, wm.activeWindowId.value)
        assertTrue(wm.windows.value.first { it.id == w2 }.zIndex > wm.windows.value.first { it.id == w1 }.zIndex)

        // Single-instance enforcement for Settings
        val s1 = wm.openApp(Win10AppId.SETTINGS, workspaceWidthDp = 1200f, workspaceHeightDp = 700f)
        val s2 = wm.openApp(Win10AppId.SETTINGS, workspaceWidthDp = 1200f, workspaceHeightDp = 700f)
        assertEquals(s1, s2)
        assertEquals(3, wm.windows.value.size)

        // 8-edge resize: dragging LEFT edge moves X and updates width
        val before = wm.windows.value.first { it.id == w1 }
        wm.resizeWindowFromEdge(w1, ResizeEdge.LEFT, deltaXDp = 40f, deltaYDp = 0f, workspaceWidthDp = 1200f, workspaceHeightDp = 700f)
        val afterLeft = wm.windows.value.first { it.id == w1 }
        assertTrue(afterLeft.xDp > before.xDp)
        assertTrue(afterLeft.widthDp < before.widthDp)

        // Dragging TOP_RIGHT corner updates Y, height, and width while honoring min dimensions
        wm.resizeWindowFromEdge(w1, ResizeEdge.TOP_RIGHT, deltaXDp = 60f, deltaYDp = -10f, workspaceWidthDp = 1200f, workspaceHeightDp = 700f)
        val afterTopRight = wm.windows.value.first { it.id == w1 }
        assertTrue(afterTopRight.widthDp >= afterTopRight.minWidthDp)
        assertTrue(afterTopRight.heightDp >= afterTopRight.minHeightDp)
        assertTrue(afterTopRight.yDp >= 0f)

        // Snap Left
        wm.snapWindow(w1, SnapMode.LEFT)
        assertEquals(SnapMode.LEFT, wm.windows.value.first { it.id == w1 }.snapMode)

        // Minimize & Restore
        wm.minimizeWindow(w1)
        assertTrue(wm.windows.value.first { it.id == w1 }.isMinimized)
        wm.focusWindow(w1)
        assertFalse(wm.windows.value.first { it.id == w1 }.isMinimized)
        assertEquals(w1, wm.activeWindowId.value)

        // Close active window hands focus to next top window
        wm.closeWindow(w1)
        assertEquals(2, wm.windows.value.size)
        assertNotNull(wm.activeWindowId.value)
        assertNotEquals(w1, wm.activeWindowId.value)
    }

    @Test
    fun desktopManager_selectsMovesPreventsCollisionAndSorts() {
        val dm = DesktopManager()
        val initialIcons = dm.icons.value
        assertTrue(initialIcons.size >= 6)

        val first = initialIcons.first()
        val second = initialIcons[1]
        dm.selectIcon(first.id)
        assertTrue(dm.icons.value.first { it.id == first.id }.isSelected)
        assertFalse(dm.icons.value.first { it.id == second.id }.isSelected)

        // Moving to an occupied cell must not collide
        dm.moveIcon(first.id, second.col, second.row)
        val afterCollisionAttempt = dm.icons.value.first { it.id == first.id }
        assertEquals(first.col, afterCollisionAttempt.col)
        assertEquals(first.row, afterCollisionAttempt.row)

        // Moving to an empty cell succeeds
        dm.moveIcon(first.id, 4, 3)
        val moved = dm.icons.value.first { it.id == first.id }
        assertEquals(4, moved.col)
        assertEquals(3, moved.row)

        dm.showContextMenu(100f, 120f, first.id)
        assertTrue(dm.contextMenu.value.visible)
        dm.dismissContextMenu()
        assertFalse(dm.contextMenu.value.visible)
    }

    @Test
    fun fileSystemHelpers_sanitizeSortAndMimeDetectCorrectly() {
        val sanitized = FileSystemManager.sanitizeFileName("report/2026:*.txt")
        assertFalse(sanitized.contains("/"))
        assertFalse(sanitized.contains(":"))
        assertFalse(sanitized.contains("*"))
        assertEquals("report_2026__.txt", sanitized)

        var rejectedTraversal = false
        try {
            FileSystemManager.sanitizeFileName("..")
        } catch (_: IllegalArgumentException) {
            rejectedTraversal = true
        }
        assertTrue(rejectedTraversal)

        assertEquals("text/plain", FileSystemManager.guessMimeType("notes.txt"))
        assertEquals("image/png", FileSystemManager.guessMimeType("canvas.PNG"))
        assertEquals("image/webp", FileSystemManager.guessMimeType("bg.webp"))
        assertEquals("application/pdf", FileSystemManager.guessMimeType("manual.pdf"))
        assertEquals("application/zip", FileSystemManager.guessMimeType("archive.zip"))
        assertEquals("application/vnd.android.package-archive", FileSystemManager.guessMimeType("app.apk"))
        assertEquals("1.0 KB", FileSystemManager.formatBytes(1024L))
        assertEquals("2.0 MB", FileSystemManager.formatBytes(2L * 1024L * 1024L))

        val sample = listOf(
            FileEntry("1", "zebra.txt", "zebra.txt", null, false, 500L, 100L, "text/plain", FileSourceKind.VIRTUAL_LOCAL),
            FileEntry("2", "alpha.apk", "alpha.apk", null, false, 2000L, 300L, "application/vnd.android.package-archive", FileSourceKind.VIRTUAL_LOCAL),
            FileEntry("3", "Docs", "Docs", null, true, 0L, 50L, "inode/directory", FileSourceKind.VIRTUAL_LOCAL)
        )
        val bySizeDesc = FileSystemManager.sortEntries(sample, FileSortField.SIZE, ascending = false)
        assertEquals("Docs", bySizeDesc[0].name) // Folders always appear first
        assertEquals("alpha.apk", bySizeDesc[1].name)

        val byTypeAsc = FileSystemManager.sortEntries(sample, FileSortField.TYPE, ascending = true)
        assertEquals("Docs", byTypeAsc[0].name)
        assertEquals("alpha.apk", byTypeAsc[1].name)
        assertEquals("zebra.txt", byTypeAsc[2].name)
    }

    @Test
    fun wallpaperFitModes_andApplicationRegistry_areComplete() {
        assertEquals(5, WallpaperFitMode.entries.size)
        assertEquals(15, ApplicationRegistry.allApps.size)
        assertEquals(Win10AppId.VEYRA_BROWSER, ApplicationRegistry.get(Win10AppId.VEYRA_BROWSER).appId)
        assertTrue(ApplicationRegistry.search("veyra").any { it.appId == Win10AppId.VEYRA_BROWSER })
        assertTrue(ApplicationRegistry.search("explorer").any { it.appId == Win10AppId.FILE_EXPLORER })
        assertTrue(ApplicationRegistry.search("recycle").any { it.appId == Win10AppId.RECYCLE_BIN })
    }
}
