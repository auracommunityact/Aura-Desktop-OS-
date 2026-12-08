package com.example

import com.example.win10.browser.CorexGeckoRuntime
import com.example.win10.manager.AccountManager
import com.example.win10.manager.ApplicationRegistry
import com.example.win10.manager.CorexKeyboardShortcuts
import com.example.win10.manager.CorexShortcutAction
import com.example.win10.manager.CorexTouchGestureStateMachine
import com.example.win10.manager.DesktopManager
import com.example.win10.manager.FileSystemManager
import com.example.win10.manager.PointerGestureAction
import com.example.win10.manager.PointerManager
import com.example.win10.manager.WindowManager
import com.example.win10.model.CursorShape
import com.example.win10.model.FileEntry
import com.example.win10.model.FileSortField
import com.example.win10.model.FileSourceKind
import com.example.win10.model.PointerSettings
import com.example.win10.model.ResizeEdge
import com.example.win10.model.SearchEngine
import com.example.win10.model.SnapMode
import com.example.win10.model.WallpaperFitMode
import com.example.win10.model.Win10AppId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Win10SimulatorUnitTest {

    @Test
    fun accountHashing_usesUniqueSaltAndVerifiesCorrectSecretOnly() {
        val secret = "CorexDesktop#2026"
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
    fun pointerManager_supportsDirectTouchArrowCursorWithoutFloatingBall() {
        val pm = PointerManager()
        pm.restorePersistedState(
            enabled = false,
            touchPointerModeEnabled = false
        )
        assertFalse(pm.state.value.enabled)
        assertFalse(pm.state.value.touchPointerModeEnabled)

        // Enabling Direct-Touch Desktop Cursor automatically enables cursor visibility
        pm.setTouchPointerModeEnabled(true)
        assertTrue(pm.state.value.touchPointerModeEnabled)
        assertTrue(pm.state.value.enabled)

        // Moving pointer returns live clamped coordinates
        val (nx, ny) = pm.moveBy(dxPx = 50f, dyPx = -30f, maxWidthPx = 1920f, maxHeightPx = 1080f, sensitivity = 1.0f)
        assertEquals(pm.state.value.xPx, nx, 0.01f)
        assertEquals(pm.state.value.yPx, ny, 0.01f)

        // Dragging switches cursor shape to MOVE and back to ARROW
        pm.setDragging(true)
        assertTrue(pm.state.value.isDragging)
        assertEquals(CursorShape.MOVE, pm.state.value.shape)
        pm.setDragging(false)
        assertFalse(pm.state.value.isDragging)
        assertEquals(CursorShape.ARROW, pm.state.value.shape)

        // Click pulse updates pulse state for left and right clicks
        pm.emitClickPulse(isRightClick = true)
        assertTrue(pm.state.value.clickPulseIsRight)
        assertTrue(pm.state.value.clickPulseId > 0L)

        // Disabling cursor safely exits direct-touch pointer mode
        pm.setEnabled(false)
        assertFalse(pm.state.value.touchPointerModeEnabled)
    }

    @Test
    fun touchGestureStateMachine_handlesAllSixDirectTouchCursorGestures() {
        val sm = CorexTouchGestureStateMachine()
        val settings = PointerSettings(
            cursorSensitivity = 1.0f,
            pointerSpeed = 1.0f,
            pointerAcceleration = false,
            gestureSensitivity = 1.0f,
            scrollSpeed = 1.0f,
            doubleClickSpeedMs = 320
        )

        // 1. 1-finger move -> moves cursor smoothly and emits NO click on release
        assertTrue(sm.onPointerDown(1L, 100f, 100f, 1000L).isEmpty())
        val moveActions = sm.onPointerMove(1L, 140f, 120f, 1020L, settings)
        assertTrue(moveActions.any { it is PointerGestureAction.MoveCursor })
        val upAfterMove = sm.onPointerUp(1L, 1050L, settings, remainingPressedCount = 0)
        assertTrue("Lifting after moving cursor must NOT emit a click", upAfterMove.isEmpty())

        // 2. Single tap -> LeftClick
        sm.onPointerDown(2L, 200f, 200f, 2000L)
        val firstTap = sm.onPointerUp(2L, 2080L, settings, remainingPressedCount = 0)
        assertEquals(listOf(PointerGestureAction.LeftClick), firstTap)

        // 3. Quick second tap within doubleClickSpeedMs -> DoubleClick
        sm.onPointerDown(3L, 202f, 201f, 2180L)
        val secondTap = sm.onPointerUp(3L, 2240L, settings, remainingPressedCount = 0)
        assertEquals(listOf(PointerGestureAction.DoubleClick), secondTap)

        // Tap separated by > doubleClickSpeedMs -> LeftClick again
        sm.onPointerDown(4L, 202f, 201f, 2800L)
        val slowTap = sm.onPointerUp(4L, 2860L, settings, remainingPressedCount = 0)
        assertEquals(listOf(PointerGestureAction.LeftClick), slowTap)

        // 4. Finger 1 held + Finger 2 quick tap -> RightClick (and lifting Finger 1 emits no click)
        sm.onPointerDown(10L, 300f, 300f, 4000L)
        sm.onPointerDown(11L, 420f, 310f, 4050L)
        val rightClick = sm.onPointerUp(11L, 4120L, settings, remainingPressedCount = 1)
        assertEquals(listOf(PointerGestureAction.RightClick), rightClick)
        val liftPrimary = sm.onPointerUp(10L, 4200L, settings, remainingPressedCount = 0)
        assertTrue(liftPrimary.isEmpty())

        // 5. Finger 1 held + Finger 2 drag -> vertical & horizontal scrolling
        sm.onPointerDown(20L, 300f, 300f, 5000L)
        sm.onPointerDown(21L, 450f, 350f, 5040L)
        val scrollUp = sm.onPointerMove(21L, 450f, 310f, 5080L, settings)
        val upAction = scrollUp.filterIsInstance<PointerGestureAction.Scroll>().firstOrNull()
        assertNotNull(upAction)
        assertTrue("Upward drag (dy < 0) should produce positive vScrollSteps", upAction!!.vScrollSteps > 0f)

        val scrollDown = sm.onPointerMove(21L, 450f, 370f, 5120L, settings)
        val downAction = scrollDown.filterIsInstance<PointerGestureAction.Scroll>().firstOrNull()
        assertNotNull(downAction)
        assertTrue("Downward drag (dy > 0) should produce negative vScrollSteps", downAction!!.vScrollSteps < 0f)
        sm.onPointerUp(21L, 5160L, settings, remainingPressedCount = 1)
        sm.onPointerUp(20L, 5200L, settings, remainingPressedCount = 0)

        // 6. Press-and-hold + move + lift -> DragStart, DragMove, DragEnd
        sm.onPointerDown(30L, 150f, 150f, 6000L)
        val holdStart = sm.onHoldTimeout(6400L)
        assertEquals(listOf(PointerGestureAction.DragStart), holdStart)
        assertTrue(sm.isDragging)
        val dragMove = sm.onPointerMove(30L, 210f, 190f, 6450L, settings)
        assertTrue(dragMove.any { it is PointerGestureAction.DragMove })
        val dragEnd = sm.onPointerUp(30L, 6500L, settings, remainingPressedCount = 0)
        assertEquals(listOf(PointerGestureAction.DragEnd), dragEnd)
        assertFalse(sm.isDragging)
    }

    @Test
    fun touchGestureStateMachine_scalesSensitivityAndAcceleration() {
        val low = PointerSettings(cursorSensitivity = 0.5f, pointerSpeed = 1.0f, pointerAcceleration = false)
        val high = PointerSettings(cursorSensitivity = 2.5f, pointerSpeed = 1.0f, pointerAcceleration = false)
        val (dxLow, _) = CorexTouchGestureStateMachine.scaleDelta(10f, 0f, 16L, low)
        val (dxHigh, _) = CorexTouchGestureStateMachine.scaleDelta(10f, 0f, 16L, high)
        assertTrue("Higher sensitivity must produce larger cursor delta", dxHigh > dxLow * 4f)

        val accel = PointerSettings(cursorSensitivity = 1.0f, pointerSpeed = 1.0f, pointerAcceleration = true)
        val (slowDx, _) = CorexTouchGestureStateMachine.scaleDelta(2f, 0f, 20L, accel)
        val (fastDx, _) = CorexTouchGestureStateMachine.scaleDelta(40f, 0f, 16L, accel)
        val slowGain = slowDx / 2f
        val fastGain = fastDx / 40f
        assertTrue("Pointer acceleration should boost fast flicks relative to slow precision moves", fastGain > slowGain)
    }

    @Test
    fun keyboardShortcuts_resolveAllCoreDesktopHotkeys() {
        assertEquals(
            CorexShortcutAction.ALT_TAB_NEXT,
            CorexKeyboardShortcuts.resolveAction(CorexKeyboardShortcuts.CODE_TAB, false, true, false, false)
        )
        assertEquals(
            CorexShortcutAction.ALT_TAB_PREV,
            CorexKeyboardShortcuts.resolveAction(CorexKeyboardShortcuts.CODE_TAB, false, true, true, false)
        )
        assertEquals(
            CorexShortcutAction.CLOSE_ACTIVE_WINDOW,
            CorexKeyboardShortcuts.resolveAction(CorexKeyboardShortcuts.CODE_F4, false, true, false, false)
        )
        assertEquals(
            CorexShortcutAction.OPEN_FILE_EXPLORER,
            CorexKeyboardShortcuts.resolveAction(CorexKeyboardShortcuts.CODE_E, false, false, false, true)
        )
        assertEquals(
            CorexShortcutAction.TOGGLE_SHOW_DESKTOP,
            CorexKeyboardShortcuts.resolveAction(CorexKeyboardShortcuts.CODE_D, false, false, false, true)
        )
        assertEquals(
            CorexShortcutAction.OPEN_RUN_DIALOG,
            CorexKeyboardShortcuts.resolveAction(CorexKeyboardShortcuts.CODE_R, false, false, false, true)
        )
        assertEquals(
            CorexShortcutAction.OPEN_TASK_MANAGER,
            CorexKeyboardShortcuts.resolveAction(CorexKeyboardShortcuts.CODE_ESCAPE, true, false, true, false)
        )
        assertEquals(
            CorexShortcutAction.TOGGLE_START_MENU,
            CorexKeyboardShortcuts.resolveAction(CorexKeyboardShortcuts.CODE_META_LEFT, false, false, false, true)
        )
        assertEquals(
            CorexShortcutAction.REFRESH_DESKTOP,
            CorexKeyboardShortcuts.resolveAction(CorexKeyboardShortcuts.CODE_F5, false, false, false, false)
        )
        assertEquals(
            CorexShortcutAction.TOGGLE_MAXIMIZE_ACTIVE,
            CorexKeyboardShortcuts.resolveAction(CorexKeyboardShortcuts.CODE_F11, false, false, false, false)
        )
        assertEquals(
            CorexShortcutAction.DISMISS_OVERLAYS,
            CorexKeyboardShortcuts.resolveAction(CorexKeyboardShortcuts.CODE_ESCAPE, false, false, false, false)
        )
    }

    @Test
    fun geckoRuntimeHelpers_resolveUrlsAndFilenames() {
        assertEquals(
            "https://example.org",
            CorexGeckoRuntime.resolveInputToUrl("example.org", SearchEngine.GOOGLE)
        )
        assertEquals(
            "https://mozilla.org/en-US/",
            CorexGeckoRuntime.resolveInputToUrl("https://mozilla.org/en-US/", SearchEngine.GOOGLE)
        )
        val searchUrl = CorexGeckoRuntime.resolveInputToUrl("corex desktop os", SearchEngine.DUCKDUCKGO)
        assertTrue(searchUrl.startsWith(SearchEngine.DUCKDUCKGO.queryUrlPrefix))
        assertTrue(searchUrl.contains("corex+desktop+os"))

        assertEquals(
            "corex_setup.apk",
            CorexGeckoRuntime.extractFileNameFromDisposition("attachment; filename=\"corex_setup.apk\"")
        )
        assertNull(CorexGeckoRuntime.extractFileNameFromDisposition(null))
    }

    @Test
    fun windowManager_handlesMultiWindow8EdgeResizingSnapShowDesktopAndSwitcher() {
        val wm = WindowManager()
        val w1 = wm.openApp(Win10AppId.NOTEPAD, workspaceWidthDp = 1200f, workspaceHeightDp = 700f)
        val w2 = wm.openApp(Win10AppId.VEYRA_BROWSER, workspaceWidthDp = 1200f, workspaceHeightDp = 700f)

        assertEquals(2, wm.windows.value.size)
        assertEquals(w2, wm.activeWindowId.value)
        assertTrue(wm.windows.value.first { it.id == w2 }.zIndex > wm.windows.value.first { it.id == w1 }.zIndex)

        // Alt+Tab switcher ordering puts most recently focused window first
        val switcherOrder = wm.orderedWindowsForSwitcher()
        assertEquals(w2, switcherOrder.first().id)

        // Win+D Show Desktop minimizes all, calling again restores them
        wm.toggleShowDesktop()
        assertTrue(wm.windows.value.all { it.isMinimized })
        wm.toggleShowDesktop()
        assertTrue(wm.windows.value.none { it.isMinimized })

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
        assertEquals(16, ApplicationRegistry.allApps.size)
        assertEquals(Win10AppId.VEYRA_BROWSER, ApplicationRegistry.get(Win10AppId.VEYRA_BROWSER).appId)
        assertEquals(Win10AppId.TERMINAL, ApplicationRegistry.get(Win10AppId.TERMINAL).appId)
        assertTrue(ApplicationRegistry.search("corex").any { it.appId == Win10AppId.VEYRA_BROWSER })
        assertTrue(ApplicationRegistry.search("terminal").any { it.appId == Win10AppId.TERMINAL })
        assertTrue(ApplicationRegistry.search("explorer").any { it.appId == Win10AppId.FILE_EXPLORER })
        assertTrue(ApplicationRegistry.search("recycle").any { it.appId == Win10AppId.RECYCLE_BIN })
    }
}
