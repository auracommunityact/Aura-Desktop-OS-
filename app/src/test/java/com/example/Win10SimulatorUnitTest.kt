package com.example

import com.example.win10.manager.AccountManager
import com.example.win10.manager.ApplicationRegistry
import com.example.win10.manager.DesktopManager
import com.example.win10.manager.FileSystemManager
import com.example.win10.manager.WindowManager
import com.example.win10.model.SnapMode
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
    fun windowManager_handlesMultiWindowFocusSnapAndLifecycle() {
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

        // Snap Left
        wm.snapWindow(w1, SnapMode.LEFT)
        val snapped = wm.windows.value.first { it.id == w1 }
        assertEquals(SnapMode.LEFT, snapped.snapMode)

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
    fun fileSystemHelpers_sanitizeAndFormatCorrectly() {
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

        var rejectedBlank = false
        try {
            FileSystemManager.sanitizeFileName("   ")
        } catch (_: IllegalArgumentException) {
            rejectedBlank = true
        }
        assertTrue(rejectedBlank)

        assertEquals("text/plain", FileSystemManager.guessMimeType("notes.txt"))
        assertEquals("image/png", FileSystemManager.guessMimeType("canvas.PNG"))
        assertEquals("1.0 KB", FileSystemManager.formatBytes(1024L))
        assertEquals("2.0 MB", FileSystemManager.formatBytes(2L * 1024L * 1024L))
    }

    @Test
    fun applicationRegistry_containsAll15BuiltInApps() {
        assertEquals(15, ApplicationRegistry.allApps.size)
        assertEquals(Win10AppId.VEYRA_BROWSER, ApplicationRegistry.get(Win10AppId.VEYRA_BROWSER).appId)
        assertTrue(ApplicationRegistry.search("veyra").any { it.appId == Win10AppId.VEYRA_BROWSER })
        assertTrue(ApplicationRegistry.search("explorer").any { it.appId == Win10AppId.FILE_EXPLORER })
        assertTrue(ApplicationRegistry.search("recycle").any { it.appId == Win10AppId.RECYCLE_BIN })
    }
}
