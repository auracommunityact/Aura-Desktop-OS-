package com.example.win10.ui.apps

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.win10.browser.CorexGeckoRuntime
import com.example.win10.model.BrowserTabState
import com.example.win10.model.SearchEngine
import com.example.win10.model.VirtualKeyEvent
import com.example.win10.model.Win10AppId
import com.example.win10.theme.CorexPalette
import com.example.win10.theme.LocalWin10Colors
import com.example.win10.viewmodel.Win10DesktopViewModel
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse

private enum class CorexBrowserPanel {
    NONE,
    BOOKMARKS,
    HISTORY,
    SETTINGS
}

/**
 * COREX Browser powered by real Mozilla GeckoView ([GeckoRuntime] + per-tab [GeckoSession]).
 *
 * Features:
 * - Multiple independent tabs & Private Browsing tabs (each backed by its own GeckoSession)
 * - Desktop & Mobile user-agent / viewport mode switching
 * - Real downloads & APK downloads via ContentDelegate.onExternalResponse -> Downloads Manager
 * - HTTPS/SSL security status indicator, Find-in-Page via GeckoSession.finder, Zoom controls,
 *   Bookmarks, History, JavaScript & Cookie toggles, Fullscreen toggle, Error & Crash recovery
 */
@Composable
fun CorexBrowserApp(
    viewModel: Win10DesktopViewModel,
    isWindowActive: Boolean,
    initialUrl: String?,
    onToggleWindowFullscreen: () -> Unit = {}
) {
    val context = LocalContext.current
    val winColors = LocalWin10Colors.current

    val bookmarks by viewModel.bookmarks.collectAsState()
    val history by viewModel.history.collectAsState()
    val searchEngine by viewModel.searchEngine.collectAsState()
    val desktopMode by viewModel.browserDesktopMode.collectAsState()
    val jsEnabled by viewModel.browserJsEnabled.collectAsState()
    val cookiesEnabled by viewModel.browserCookiesEnabled.collectAsState()
    val fullScreenTouchpadActive by viewModel.fullScreenTouchpadActive.collectAsState()

    val startUrl = initialUrl?.takeIf { it.isNotBlank() } ?: "https://www.google.com"
    val firstTab = remember { BrowserTabState(title = "COREX Start", url = startUrl) }

    var tabs by remember { mutableStateOf(listOf(firstTab)) }
    var activeTabId by remember { mutableStateOf(firstTab.id) }
    var addressInput by remember { mutableStateOf(startUrl) }
    var activePanel by remember { mutableStateOf(CorexBrowserPanel.NONE) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var isPageFullscreen by remember { mutableStateOf(false) }
    var zoomPercent by remember { mutableFloatStateOf(100f) }

    val geckoRuntime = remember(context) { CorexGeckoRuntime.getOrCreate(context) }
    val sessions = remember { mutableStateMapOf<String, GeckoSession>() }
    val geckoViewRef = remember { mutableStateOf<GeckoView?>(null) }

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val isBookmarked = remember(bookmarks, activeTab.url) {
        bookmarks.any { it.url == activeTab.url }
    }

    LaunchedEffect(isWindowActive) {
        if (!isWindowActive) return@LaunchedEffect
        viewModel.pointerManager.zoomEvents.collect { factor ->
            val nextZoom = (zoomPercent * factor).coerceIn(70f, 160f)
            zoomPercent = nextZoom
            geckoRuntime.settings.setFontSizeFactor(nextZoom / 100f)
        }
    }

    fun updateTab(tabId: String, transform: (BrowserTabState) -> BrowserTabState) {
        tabs = tabs.map { if (it.id == tabId) transform(it) else it }
    }

    fun createAndAttachSession(tab: BrowserTabState): GeckoSession {
        val settings = GeckoSessionSettings.Builder()
            .usePrivateMode(tab.isPrivate)
            .userAgentMode(
                if (desktopMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            .viewportMode(
                if (desktopMode) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
            )
            .build()

        val session = GeckoSession(settings)

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                val clean = title?.takeIf { it.isNotBlank() } ?: return
                updateTab(tab.id) { it.copy(title = clean) }
                val latestUrl = tabs.firstOrNull { it.id == tab.id }?.url.orEmpty()
                if (latestUrl.isNotBlank()) {
                    viewModel.recordHistory(clean, latestUrl, tab.isPrivate)
                }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                isPageFullscreen = fullScreen
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                val url = response.uri
                if (url.isNotBlank()) {
                    val disposition = response.headers["content-disposition"]
                        ?: response.headers["Content-Disposition"]
                    val suggested = CorexGeckoRuntime.extractFileNameFromDisposition(disposition)
                    viewModel.startRealDownload(url, suggested)
                    viewModel.showToast("Download started in COREX Downloads Manager")
                }
            }

            override fun onCrash(session: GeckoSession) {
                updateTab(tab.id) { it.copy(isLoading = false, errorMessage = "Tab process crashed. Recovering session...") }
                runCatching {
                    session.open(geckoRuntime)
                    val recoverUrl = tabs.firstOrNull { it.id == tab.id }?.url ?: "https://www.google.com"
                    session.loadUri(recoverUrl)
                }
            }

            override fun onKill(session: GeckoSession) {
                runCatching {
                    session.open(geckoRuntime)
                    val recoverUrl = tabs.firstOrNull { it.id == tab.id }?.url ?: "https://www.google.com"
                    session.loadUri(recoverUrl)
                }
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                updateTab(tab.id) {
                    it.copy(
                        url = url,
                        isLoading = true,
                        progress = 12,
                        errorMessage = null
                    )
                }
                if (tab.id == activeTabId) {
                    addressInput = url
                }
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                updateTab(tab.id) { it.copy(isLoading = false, progress = if (success) 100 else 0) }
                val current = tabs.firstOrNull { it.id == tab.id }
                if (success && current != null) {
                    viewModel.recordHistory(current.title, current.url, current.isPrivate)
                }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                updateTab(tab.id) { it.copy(progress = progress.coerceIn(0, 100)) }
            }

            override fun onSecurityChange(
                session: GeckoSession,
                securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
            ) {
                updateTab(tab.id) {
                    it.copy(
                        isSecure = securityInfo.isSecure,
                        securityHost = securityInfo.host.orEmpty()
                    )
                }
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (!url.isNullOrBlank()) {
                    updateTab(tab.id) { it.copy(url = url, errorMessage = null) }
                    if (tab.id == activeTabId) {
                        addressInput = url
                    }
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                updateTab(tab.id) { it.copy(canGoBack = canGoBack) }
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                updateTab(tab.id) { it.copy(canGoForward = canGoForward) }
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String>? {
                val host = uri?.takeIf { it.isNotBlank() } ?: "page"
                updateTab(tab.id) {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Unable to load $host (GeckoView error code ${error.code}). Check internet connection or retry."
                    )
                }
                return null
            }
        }

        session.open(geckoRuntime)
        session.loadUri(tab.url)
        sessions[tab.id] = session
        return session
    }

    fun getOrCreateSession(tab: BrowserTabState): GeckoSession {
        return sessions[tab.id] ?: createAndAttachSession(tab)
    }

    fun navigateActive(rawInput: String) {
        val resolved = CorexGeckoRuntime.resolveInputToUrl(rawInput, searchEngine)
        addressInput = resolved
        updateTab(activeTab.id) { it.copy(url = resolved, errorMessage = null) }
        getOrCreateSession(activeTab).loadUri(resolved)
    }

    fun openNewTab(url: String = "https://www.google.com", isPrivate: Boolean = false) {
        val newTab = BrowserTabState(
            title = if (isPrivate) "Private Tab" else "New Tab",
            url = url,
            isPrivate = isPrivate
        )
        tabs = tabs + newTab
        activeTabId = newTab.id
        addressInput = url
        createAndAttachSession(newTab)
    }

    fun closeTab(tabId: String) {
        sessions.remove(tabId)?.close()
        if (tabs.size <= 1) {
            val replacement = BrowserTabState(title = "COREX Start", url = "https://www.google.com")
            tabs = listOf(replacement)
            activeTabId = replacement.id
            addressInput = replacement.url
            createAndAttachSession(replacement)
        } else {
            val remaining = tabs.filterNot { it.id == tabId }
            tabs = remaining
            if (activeTabId == tabId) {
                activeTabId = remaining.last().id
                addressInput = remaining.last().url
            }
        }
    }

    // Apply GeckoRuntime JS & Cookie settings live
    LaunchedEffect(jsEnabled, cookiesEnabled) {
        CorexGeckoRuntime.applyRuntimeSettings(context, jsEnabled, cookiesEnabled)
    }

    // Apply Desktop vs Mobile UA/viewport mode to open GeckoSessions immediately
    LaunchedEffect(desktopMode) {
        val uaMode = if (desktopMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        val vpMode = if (desktopMode) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        sessions.values.forEach { session ->
            session.settings.userAgentMode = uaMode
            session.settings.viewportMode = vpMode
        }
        sessions[activeTabId]?.reload()
    }

    LaunchedEffect(activeTabId) {
        addressInput = tabs.firstOrNull { it.id == activeTabId }?.url ?: ""
        val tab = tabs.firstOrNull { it.id == activeTabId } ?: return@LaunchedEffect
        val targetSession = getOrCreateSession(tab)
        geckoViewRef.value?.let { gv ->
            if (gv.session != targetSession) {
                gv.releaseSession()
                gv.setSession(targetSession)
            }
        }
    }

    // Support COREX virtual keyboard in address bar when this browser window is focused
    LaunchedEffect(isWindowActive) {
        if (!isWindowActive) return@LaunchedEffect
        viewModel.keyboardManager.events.collect { ev ->
            when (ev) {
                is VirtualKeyEvent.Text -> addressInput += ev.value
                VirtualKeyEvent.Backspace -> addressInput = addressInput.dropLast(1)
                VirtualKeyEvent.Enter -> navigateActive(addressInput)
                else -> Unit
            }
        }
    }

    // Cleanly release GeckoView & close all tab GeckoSessions when this browser window closes
    DisposableEffect(Unit) {
        onDispose {
            geckoViewRef.value?.releaseSession()
            sessions.values.forEach { runCatching { it.close() } }
            sessions.clear()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(winColors.windowBg)
            .testTag("corex_browser_root")
    ) {
        if (!isPageFullscreen) {
            // Browser Tab Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(winColors.windowTitleBarActive)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                tabs.forEach { tab ->
                    val selected = tab.id == activeTab.id
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .width(164.dp)
                            .background(
                                when {
                                    tab.isPrivate && selected -> Color(0xFF3E1F5C)
                                    tab.isPrivate -> Color(0xFF28173B)
                                    selected -> winColors.windowSurface
                                    else -> winColors.windowSurfaceAlt.copy(alpha = 0.55f)
                                }
                            )
                            .border(
                                1.dp,
                                if (selected) CorexPalette.CoreBlue else winColors.divider
                            )
                            .clickable {
                                activeTabId = tab.id
                                addressInput = tab.url
                            }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (tab.isPrivate) Icons.Filled.VisibilityOff else Icons.Filled.Public,
                                contentDescription = null,
                                tint = if (tab.isPrivate) Color(0xFFD6A8FF) else CorexPalette.ElectricCyan,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = tab.title.ifBlank { tab.url },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (tab.isPrivate) Color.White else winColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close tab",
                            tint = if (tab.isPrivate) Color.White.copy(alpha = 0.8f) else winColors.textSecondary,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { closeTab(tab.id) }
                        )
                    }
                }

                // New Normal Tab
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(winColors.windowSurfaceAlt)
                        .clickable { openNewTab() }
                        .testTag("browser_new_tab_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "New tab", tint = winColors.textPrimary, modifier = Modifier.size(16.dp))
                }

                // New Private Tab
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(Color(0xFF3E1F5C))
                        .clickable { openNewTab(url = "https://duckduckgo.com", isPrivate = true) }
                        .testTag("browser_new_private_tab_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.VisibilityOff, contentDescription = "New private tab", tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }

            // Navigation, SSL Badge, Address Bar & Tool Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(winColors.windowSurface)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                BrowserToolIcon(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    description = "Back",
                    enabled = activeTab.canGoBack,
                    onClick = { sessions[activeTab.id]?.goBack() }
                )
                BrowserToolIcon(
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    description = "Forward",
                    enabled = activeTab.canGoForward,
                    onClick = { sessions[activeTab.id]?.goForward() }
                )
                BrowserToolIcon(
                    icon = if (activeTab.isLoading) Icons.Filled.Stop else Icons.Filled.Refresh,
                    description = if (activeTab.isLoading) "Stop loading" else "Reload",
                    onClick = {
                        val s = sessions[activeTab.id]
                        if (activeTab.isLoading) s?.stop() else s?.reload()
                    }
                )
                BrowserToolIcon(
                    icon = Icons.Filled.Home,
                    description = "Home",
                    onClick = { navigateActive("https://www.google.com") }
                )

                // HTTPS / SSL Security Indicator
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(if (activeTab.isSecure) Color(0x2610B981) else Color(0x26EF4444))
                        .border(1.dp, if (activeTab.isSecure) Color(0xFF10B981) else Color(0xFFEF4444))
                        .clickable {
                            viewModel.showToast(
                                if (activeTab.isSecure) "Secure HTTPS connection (${activeTab.securityHost.ifBlank { activeTab.url }})"
                                else "Connection is not HTTPS encrypted"
                            )
                        }
                        .testTag("browser_ssl_badge"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (activeTab.isSecure) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = if (activeTab.isSecure) "Secure HTTPS" else "Not secure",
                        tint = if (activeTab.isSecure) Color(0xFF34D399) else Color(0xFFF87171),
                        modifier = Modifier.size(14.dp)
                    )
                }

                // URL / Search Bar
                OutlinedTextField(
                    value = addressInput,
                    onValueChange = { addressInput = it },
                    singleLine = true,
                    placeholder = { Text("Search ${searchEngine.label} or enter URL...", style = MaterialTheme.typography.bodySmall) },
                    textStyle = MaterialTheme.typography.bodySmall,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { navigateActive(addressInput) }),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("browser_address_bar")
                )

                BrowserToolIcon(
                    icon = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    description = "Bookmark page",
                    tint = if (isBookmarked) CorexPalette.ElectricCyan else winColors.textPrimary,
                    onClick = { viewModel.addBookmark(activeTab.title, activeTab.url) }
                )
                BrowserToolIcon(
                    icon = if (desktopMode) Icons.Filled.Computer else Icons.Filled.PhoneAndroid,
                    description = if (desktopMode) "Desktop Site Mode (ON)" else "Mobile Site Mode",
                    tint = if (desktopMode) CorexPalette.ElectricCyan else winColors.textSecondary,
                    onClick = {
                        viewModel.setBrowserDesktopMode(!desktopMode)
                        viewModel.showToast(if (!desktopMode) "COREX Browser: Desktop Mode ON" else "COREX Browser: Mobile Mode ON")
                    }
                )
                BrowserToolIcon(
                    icon = Icons.Filled.FindInPage,
                    description = "Find in page",
                    tint = if (showFindBar) CorexPalette.ElectricCyan else winColors.textPrimary,
                    onClick = {
                        showFindBar = !showFindBar
                        if (!showFindBar) {
                            findQuery = ""
                            sessions[activeTab.id]?.finder?.clear()
                        }
                    }
                )
                BrowserToolIcon(
                    icon = Icons.Filled.Fullscreen,
                    description = "Toggle fullscreen window",
                    onClick = onToggleWindowFullscreen
                )
                BrowserToolIcon(
                    icon = Icons.Filled.History,
                    description = "History",
                    tint = if (activePanel == CorexBrowserPanel.HISTORY) CorexPalette.ElectricCyan else winColors.textPrimary,
                    onClick = { activePanel = if (activePanel == CorexBrowserPanel.HISTORY) CorexBrowserPanel.NONE else CorexBrowserPanel.HISTORY }
                )
                BrowserToolIcon(
                    icon = Icons.Filled.Download,
                    description = "Downloads Manager",
                    onClick = { viewModel.launchApp(Win10AppId.DOWNLOADS_MANAGER) }
                )
                BrowserToolIcon(
                    icon = Icons.Filled.Settings,
                    description = "Browser settings & bookmarks",
                    tint = if (activePanel == CorexBrowserPanel.SETTINGS || activePanel == CorexBrowserPanel.BOOKMARKS) CorexPalette.ElectricCyan else winColors.textPrimary,
                    onClick = { activePanel = if (activePanel == CorexBrowserPanel.SETTINGS) CorexBrowserPanel.NONE else CorexBrowserPanel.SETTINGS }
                )
            }

            // Bookmarks Quick Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(winColors.windowBg)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "GeckoView",
                    style = MaterialTheme.typography.labelSmall,
                    color = CorexPalette.ElectricCyan,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .background(CorexPalette.CoreBlue.copy(alpha = 0.22f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
                bookmarks.take(8).forEach { bm ->
                    Text(
                        text = bm.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = winColors.textSecondary,
                        modifier = Modifier
                            .clickable { navigateActive(bm.url) }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            if (showFindBar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(winColors.windowSurfaceAlt)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = findQuery,
                        onValueChange = { q ->
                            findQuery = q
                            val finder = sessions[activeTab.id]?.finder
                            if (q.isBlank()) finder?.clear() else finder?.find(q, 0)
                        },
                        placeholder = { Text("Find in page...", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).height(42.dp)
                    )
                    TextButton(onClick = {
                        if (findQuery.isNotBlank()) {
                            sessions[activeTab.id]?.finder?.find(findQuery, GeckoSession.FINDER_FIND_BACKWARDS)
                        }
                    }) { Text("Prev") }
                    TextButton(onClick = {
                        if (findQuery.isNotBlank()) {
                            sessions[activeTab.id]?.finder?.find(findQuery, 0)
                        }
                    }) { Text("Next") }
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close find bar",
                        tint = winColors.textPrimary,
                        modifier = Modifier.size(18.dp).clickable {
                            showFindBar = false
                            findQuery = ""
                            sessions[activeTab.id]?.finder?.clear()
                        }
                    )
                }
            }

            if (activeTab.isLoading && activeTab.progress in 1..99) {
                LinearProgressIndicator(
                    progress = { activeTab.progress / 100f },
                    color = CorexPalette.ElectricCyan,
                    trackColor = winColors.divider,
                    modifier = Modifier.fillMaxWidth().height(2.dp)
                )
            } else {
                HorizontalDivider(color = winColors.divider)
            }
        }

        // Main GeckoView Viewport + Optional Side Drawer
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("corex_geckoview_surface"),
                    factory = { ctx ->
                        GeckoView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            coverUntilFirstPaint(0xFF10131C.toInt())
                            val session = getOrCreateSession(activeTab)
                            setSession(session)
                            geckoViewRef.value = this
                        }
                    },
                    update = { gv ->
                        geckoViewRef.value = gv
                        // Hide GeckoView's hardware SurfaceView during Full-Screen Touchpad without
                        // detaching or releasing the GeckoSession so webpages never reload or bleed through.
                        val targetVis = if (fullScreenTouchpadActive) android.view.View.INVISIBLE else android.view.View.VISIBLE
                        if (gv.visibility != targetVis) {
                            gv.visibility = targetVis
                        }
                        val targetSession = getOrCreateSession(activeTab)
                        if (gv.session != targetSession) {
                            gv.releaseSession()
                            gv.setSession(targetSession)
                        }
                    }
                )

                // Exit page fullscreen pill when a web video/canvas requests fullscreen
                if (isPageFullscreen) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .background(CorexPalette.MidnightBlack.copy(alpha = 0.85f))
                            .border(1.dp, CorexPalette.ElectricCyan)
                            .clickable {
                                sessions[activeTab.id]?.exitFullScreen()
                                isPageFullscreen = false
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.FullscreenExit, contentDescription = "Exit fullscreen", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Exit Fullscreen", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }

                // Clean Error Recovery Banner
                if (!activeTab.errorMessage.isNullOrBlank()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(400.dp)
                            .background(winColors.flyoutBg)
                            .border(1.5.dp, Color(0xFFEF4444))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = Color(0xFFF87171))
                            Text("Page Load Issue", style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
                        }
                        Text(activeTab.errorMessage, style = MaterialTheme.typography.bodySmall, color = winColors.textSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                updateTab(activeTab.id) { it.copy(errorMessage = null) }
                                sessions[activeTab.id]?.reload()
                            }) { Text("Retry") }
                            OutlinedButton(onClick = {
                                updateTab(activeTab.id) { it.copy(errorMessage = null) }
                                navigateActive("https://www.google.com")
                            }) { Text("Go Home") }
                        }
                    }
                }
            }

            // Optional Right Side Panel (Bookmarks, History, Browser Settings)
            if (activePanel != CorexBrowserPanel.NONE && !isPageFullscreen) {
                Column(
                    modifier = Modifier
                        .width(268.dp)
                        .fillMaxHeight()
                        .background(winColors.windowSurface)
                        .border(1.dp, winColors.divider)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (activePanel) {
                                CorexBrowserPanel.BOOKMARKS -> "Bookmarks"
                                CorexBrowserPanel.HISTORY -> "Browsing History"
                                CorexBrowserPanel.SETTINGS -> "COREX Browser Settings"
                                else -> ""
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = winColors.textPrimary
                        )
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close panel",
                            tint = winColors.textSecondary,
                            modifier = Modifier.size(18.dp).clickable { activePanel = CorexBrowserPanel.NONE }
                        )
                    }
                    HorizontalDivider(color = winColors.divider)

                    when (activePanel) {
                        CorexBrowserPanel.BOOKMARKS -> {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(bookmarks, key = { it.id }) { bm ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(winColors.windowSurfaceAlt)
                                            .clickable {
                                                navigateActive(bm.url)
                                                activePanel = CorexBrowserPanel.NONE
                                            }
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bm.title, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(bm.url, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "Remove bookmark",
                                            tint = winColors.textSecondary,
                                            modifier = Modifier.size(16.dp).clickable { viewModel.removeBookmark(bm.id) }
                                        )
                                    }
                                }
                            }
                        }

                        CorexBrowserPanel.HISTORY -> {
                            OutlinedButton(onClick = { viewModel.clearHistory() }, modifier = Modifier.fillMaxWidth()) {
                                Text("Clear Browsing History")
                            }
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(history, key = { it.id }) { entry ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                navigateActive(entry.url)
                                                activePanel = CorexBrowserPanel.NONE
                                            }
                                            .padding(6.dp)
                                    ) {
                                        Text(entry.title, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(entry.url, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        CorexBrowserPanel.SETTINGS -> {
                            Text("Engine: Mozilla GeckoView 138", style = MaterialTheme.typography.labelSmall, color = CorexPalette.ElectricCyan, fontWeight = FontWeight.SemiBold)

                            Text("Search Engine", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
                            SearchEngine.entries.forEach { engine ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (searchEngine == engine) winColors.selectionBg else Color.Transparent)
                                        .clickable { viewModel.setSearchEngine(engine) }
                                        .padding(6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(engine.label, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                                    if (searchEngine == engine) Text("Active", style = MaterialTheme.typography.labelSmall, color = CorexPalette.ElectricCyan)
                                }
                            }

                            HorizontalDivider(color = winColors.divider)

                            // Zoom controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Zoom: ${zoomPercent.toInt()}%", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    BrowserToolIcon(Icons.Filled.ZoomOut, "Zoom out") {
                                        zoomPercent = (zoomPercent - 10f).coerceAtLeast(70f)
                                        geckoRuntime.settings.setFontSizeFactor(zoomPercent / 100f)
                                    }
                                    BrowserToolIcon(Icons.Filled.ZoomIn, "Zoom in") {
                                        zoomPercent = (zoomPercent + 10f).coerceAtMost(160f)
                                        geckoRuntime.settings.setFontSizeFactor(zoomPercent / 100f)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Desktop User-Agent", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                                Switch(checked = desktopMode, onCheckedChange = { viewModel.setBrowserDesktopMode(it) })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Enable JavaScript", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                                Switch(checked = jsEnabled, onCheckedChange = { viewModel.setBrowserJsEnabled(it) })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Accept Site Cookies", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                                Switch(checked = cookiesEnabled, onCheckedChange = { viewModel.setBrowserCookiesEnabled(it) })
                            }

                            HorizontalDivider(color = winColors.divider)
                            OutlinedButton(
                                onClick = { activePanel = CorexBrowserPanel.BOOKMARKS },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Manage Bookmarks (${bookmarks.size})")
                            }
                            OutlinedButton(
                                onClick = { viewModel.launchApp(Win10AppId.DOWNLOADS_MANAGER) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Open Downloads Manager")
                            }
                        }

                        CorexBrowserPanel.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserToolIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean = true,
    tint: Color = LocalWin10Colors.current.textPrimary,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(17.dp)
        )
    }
}
