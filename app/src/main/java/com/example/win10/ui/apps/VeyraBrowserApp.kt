package com.example.win10.ui.apps

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.win10.model.BrowserTabState
import com.example.win10.model.SearchEngine
import com.example.win10.model.VirtualKeyEvent
import com.example.win10.model.Win10AppId
import com.example.win10.theme.LocalWin10Colors
import com.example.win10.viewmodel.Win10DesktopViewModel

private enum class VeyraDrawer { NONE, BOOKMARKS, HISTORY, SETTINGS }

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36 VeyraBrowser/1.0"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VeyraBrowserApp(
    viewModel: Win10DesktopViewModel,
    isWindowActive: Boolean,
    initialUrl: String?
) {
    val winColors = LocalWin10Colors.current
    val bookmarks by viewModel.bookmarks.collectAsState()
    val history by viewModel.history.collectAsState()
    val searchEngine by viewModel.searchEngine.collectAsState()
    val desktopMode by viewModel.browserDesktopMode.collectAsState()
    val jsEnabled by viewModel.browserJsEnabled.collectAsState()

    var tabs by remember {
        mutableStateOf(
            listOf(
                BrowserTabState(
                    title = "Veyra Home",
                    url = initialUrl?.takeIf { it.startsWith("http") } ?: "https://www.google.com"
                )
            )
        )
    }
    var activeTabId by remember { mutableStateOf(tabs.first().id) }
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    var addressInput by remember(activeTab.id, activeTab.url) { mutableStateOf(activeTab.url) }
    var activeDrawer by remember { mutableStateOf(VeyraDrawer.NONE) }
    val webViews = remember { mutableStateMapOf<String, WebView>() }

    DisposableEffect(Unit) {
        onDispose {
            webViews.values.forEach { wv ->
                wv.stopLoading()
                wv.destroy()
            }
            webViews.clear()
        }
    }

    fun resolveNavigationUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "https://www.google.com"
        if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) return trimmed
        if (!trimmed.contains(" ") && trimmed.contains(".")) return "https://$trimmed"
        return searchEngine.queryUrlPrefix + java.net.URLEncoder.encode(trimmed, "UTF-8")
    }

    fun navigateActiveTab(rawInput: String) {
        val target = resolveNavigationUrl(rawInput)
        addressInput = target
        tabs = tabs.map { if (it.id == activeTab.id) it.copy(url = target) else it }
        webViews[activeTab.id]?.loadUrl(target)
    }

    // Receive Virtual On-Screen Keyboard keystrokes when Veyra Browser window is active
    LaunchedEffect(isWindowActive, activeTab.id) {
        if (!isWindowActive) return@LaunchedEffect
        viewModel.keyboardManager.events.collect { ev ->
            when (ev) {
                is VirtualKeyEvent.Text -> addressInput += ev.value
                VirtualKeyEvent.Backspace -> addressInput = addressInput.dropLast(1)
                VirtualKeyEvent.Enter -> navigateActiveTab(addressInput)
                else -> Unit
            }
        }
    }

    val isBookmarked = bookmarks.any { it.url == activeTab.url }

    Column(modifier = Modifier.fillMaxSize().background(winColors.windowBg)) {
        // Veyra Browser Tab Bar with Official Veyra Logo
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(if (activeTab.isPrivate) Color(0xFF1F1633) else winColors.windowSurface)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_veyra_browser_logo_1796707976626),
                contentDescription = "Veyra Browser",
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                "VEYRA",
                style = MaterialTheme.typography.labelSmall,
                color = winColors.accentLight,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(8.dp))

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = tab.id == activeTab.id
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .width(150.dp)
                            .background(
                                when {
                                    selected && tab.isPrivate -> Color(0xFF392361)
                                    selected -> winColors.windowBg
                                    else -> winColors.windowSurfaceAlt.copy(alpha = 0.7f)
                                }
                            )
                            .border(1.dp, if (selected) winColors.accent else winColors.divider)
                            .clickable { activeTabId = tab.id }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (tab.isPrivate) {
                            Icon(Icons.Filled.Security, contentDescription = "Private tab", tint = Color(0xFFC084FC), modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            tab.title.ifBlank { "New Tab" },
                            style = MaterialTheme.typography.labelSmall,
                            color = winColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (tabs.size > 1) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Close tab",
                                tint = winColors.textSecondary,
                                modifier = Modifier
                                    .size(13.dp)
                                    .clickable {
                                        webViews.remove(tab.id)?.destroy()
                                        val remaining = tabs.filterNot { it.id == tab.id }
                                        tabs = remaining
                                        if (activeTabId == tab.id) activeTabId = remaining.first().id
                                    }
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = {
                    val created = BrowserTabState(title = "New Tab", url = "https://www.google.com")
                    tabs = tabs + created
                    activeTabId = created.id
                },
                modifier = Modifier.size(30.dp).testTag("veyra_new_tab_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New tab", tint = winColors.textPrimary, modifier = Modifier.size(17.dp))
            }
            IconButton(
                onClick = {
                    val priv = BrowserTabState(title = "Private Tab", url = "https://duckduckgo.com", isPrivate = true)
                    tabs = tabs + priv
                    activeTabId = priv.id
                    viewModel.showToast("Opened Private Browsing tab")
                },
                modifier = Modifier.size(30.dp).testTag("veyra_private_tab_button")
            ) {
                Icon(Icons.Filled.Security, contentDescription = "New private tab", tint = Color(0xFFC084FC), modifier = Modifier.size(16.dp))
            }
        }

        // Navigation & Address Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(winColors.windowBg)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = { webViews[activeTab.id]?.takeIf { it.canGoBack() }?.goBack() },
                enabled = activeTab.canGoBack,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = if (activeTab.canGoBack) winColors.textPrimary else winColors.textSecondary.copy(alpha = 0.4f), modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = { webViews[activeTab.id]?.takeIf { it.canGoForward() }?.goForward() },
                enabled = activeTab.canGoForward,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward", tint = if (activeTab.canGoForward) winColors.textPrimary else winColors.textSecondary.copy(alpha = 0.4f), modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = { webViews[activeTab.id]?.reload() },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = winColors.textPrimary, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = { navigateActiveTab("https://www.google.com") },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Filled.Home, contentDescription = "Home", tint = winColors.textPrimary, modifier = Modifier.size(18.dp))
            }

            OutlinedTextField(
                value = addressInput,
                onValueChange = { addressInput = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                leadingIcon = {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = "HTTPS",
                        tint = if (activeTab.url.startsWith("https://")) Color(0xFF4ADE80) else winColors.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                },
                placeholder = { Text("Search or enter website URL", style = MaterialTheme.typography.bodySmall) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { navigateActiveTab(addressInput) }),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("veyra_address_input")
            )

            IconButton(
                onClick = {
                    if (isBookmarked) {
                        bookmarks.firstOrNull { it.url == activeTab.url }?.let { viewModel.removeBookmark(it.id) }
                    } else {
                        viewModel.addBookmark(activeTab.title, activeTab.url)
                    }
                },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    contentDescription = "Bookmark page",
                    tint = if (isBookmarked) winColors.accentLight else winColors.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = {
                    viewModel.setBrowserDesktopMode(!desktopMode)
                    webViews[activeTab.id]?.apply {
                        settings.userAgentString = if (!desktopMode) DESKTOP_USER_AGENT else WebSettings.getDefaultUserAgent(context)
                        reload()
                    }
                    viewModel.showToast(if (!desktopMode) "Desktop site mode ON" else "Mobile site mode ON")
                },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Filled.DesktopWindows, contentDescription = "Desktop mode", tint = if (desktopMode) winColors.accentLight else winColors.textSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = { activeDrawer = if (activeDrawer == VeyraDrawer.BOOKMARKS) VeyraDrawer.NONE else VeyraDrawer.BOOKMARKS },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Filled.Bookmark, contentDescription = "Bookmarks", tint = winColors.textPrimary, modifier = Modifier.size(17.dp))
            }
            IconButton(
                onClick = { activeDrawer = if (activeDrawer == VeyraDrawer.HISTORY) VeyraDrawer.NONE else VeyraDrawer.HISTORY },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Filled.History, contentDescription = "History", tint = winColors.textPrimary, modifier = Modifier.size(17.dp))
            }
            IconButton(
                onClick = { viewModel.launchApp(Win10AppId.DOWNLOADS_MANAGER) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Filled.Download, contentDescription = "Downloads Manager", tint = winColors.textPrimary, modifier = Modifier.size(17.dp))
            }
            IconButton(
                onClick = { activeDrawer = if (activeDrawer == VeyraDrawer.SETTINGS) VeyraDrawer.NONE else VeyraDrawer.SETTINGS },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Filled.Settings, contentDescription = "Browser settings", tint = winColors.textPrimary, modifier = Modifier.size(17.dp))
            }
        }

        // Bookmarks Quick Bar
        if (bookmarks.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(winColors.windowSurface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                bookmarks.take(8).forEach { bm ->
                    Text(
                        text = bm.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = winColors.textPrimary,
                        maxLines = 1,
                        modifier = Modifier
                            .background(winColors.windowSurfaceAlt)
                            .clickable { navigateActiveTab(bm.url) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        if (activeTab.isLoading) {
            LinearProgressIndicator(
                progress = { (activeTab.progress / 100f).coerceIn(0.05f, 1f) },
                color = winColors.accent,
                modifier = Modifier.fillMaxWidth().height(2.dp)
            )
        } else {
            HorizontalDivider(color = winColors.divider)
        }

        // WebView + Optional Side Drawer
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                key(activeTab.id) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val existing = webViews[activeTab.id]
                            if (existing != null) {
                                (existing.parent as? ViewGroup)?.removeView(existing)
                                existing
                            } else {
                                WebView(ctx).also { wv ->
                                    configureVeyraWebView(
                                        webView = wv,
                                        tabId = activeTab.id,
                                        isPrivate = activeTab.isPrivate,
                                        desktopMode = desktopMode,
                                        jsEnabled = jsEnabled,
                                        onTabUpdate = { id, transform ->
                                            tabs = tabs.map { if (it.id == id) transform(it) else it }
                                        },
                                        onHistoryRecord = { title, url ->
                                            viewModel.recordHistory(title, url, activeTab.isPrivate)
                                        },
                                        onDownloadRequested = { url, fileName ->
                                            viewModel.startRealDownload(url, fileName)
                                        }
                                    )
                                    wv.loadUrl(activeTab.url)
                                    webViews[activeTab.id] = wv
                                }
                            }
                        },
                        update = { wv ->
                            wv.settings.javaScriptEnabled = jsEnabled
                            wv.settings.userAgentString = if (desktopMode) DESKTOP_USER_AGENT else WebSettings.getDefaultUserAgent(wv.context)
                            if (wv.url == null && activeTab.url.isNotBlank()) {
                                wv.loadUrl(activeTab.url)
                            }
                        }
                    )
                }
            }

            if (activeDrawer != VeyraDrawer.NONE) {
                Column(
                    modifier = Modifier
                        .width(240.dp)
                        .fillMaxHeight()
                        .background(winColors.windowSurface)
                        .border(1.dp, winColors.divider)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(activeDrawer.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium, color = winColors.textPrimary)
                        IconButton(onClick = { activeDrawer = VeyraDrawer.NONE }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Close panel", tint = winColors.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = winColors.divider)

                    when (activeDrawer) {
                        VeyraDrawer.BOOKMARKS -> {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(bookmarks, key = { it.id }) { bm ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { navigateActiveTab(bm.url); activeDrawer = VeyraDrawer.NONE }
                                            .padding(4.dp),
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
                        VeyraDrawer.HISTORY -> {
                            if (history.isNotEmpty()) {
                                TextButton(onClick = { viewModel.clearHistory() }) { Text("Clear Browsing History") }
                            }
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(history, key = { it.id }) { h ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { navigateActiveTab(h.url); activeDrawer = VeyraDrawer.NONE }
                                            .padding(4.dp)
                                    ) {
                                        Text(h.title, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(h.url, style = MaterialTheme.typography.labelSmall, color = winColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        VeyraDrawer.SETTINGS -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Desktop Site Mode", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                                    Switch(checked = desktopMode, onCheckedChange = { viewModel.setBrowserDesktopMode(it) })
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Enable JavaScript", style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                                    Switch(checked = jsEnabled, onCheckedChange = { viewModel.setBrowserJsEnabled(it) })
                                }
                                Text("Search Engine", style = MaterialTheme.typography.labelLarge, color = winColors.textPrimary)
                                SearchEngine.entries.forEach { eng ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (searchEngine == eng) winColors.selectionBg else Color.Transparent)
                                            .clickable { viewModel.setSearchEngine(eng) }
                                            .padding(6.dp)
                                    ) {
                                        Text(eng.label, style = MaterialTheme.typography.bodySmall, color = winColors.textPrimary)
                                    }
                                }
                            }
                        }
                        VeyraDrawer.NONE -> Unit
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureVeyraWebView(
    webView: WebView,
    tabId: String,
    isPrivate: Boolean,
    desktopMode: Boolean,
    jsEnabled: Boolean,
    onTabUpdate: (String, (BrowserTabState) -> BrowserTabState) -> Unit,
    onHistoryRecord: (String, String) -> Unit,
    onDownloadRequested: (String, String?) -> Unit
) {
    webView.settings.apply {
        javaScriptEnabled = jsEnabled
        domStorageEnabled = !isPrivate
        useWideViewPort = true
        loadWithOverviewMode = true
        builtInZoomControls = true
        displayZoomControls = false
        setSupportZoom(true)
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        cacheMode = if (isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        userAgentString = if (desktopMode) DESKTOP_USER_AGENT else WebSettings.getDefaultUserAgent(webView.context)
    }
    CookieManager.getInstance().setAcceptCookie(!isPrivate)

    webView.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            onTabUpdate(tabId) {
                it.copy(
                    url = url ?: it.url,
                    isLoading = true,
                    canGoBack = view?.canGoBack() == true,
                    canGoForward = view?.canGoForward() == true
                )
            }
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            val title = view?.title?.takeIf { it.isNotBlank() } ?: url.orEmpty()
            val finalUrl = url.orEmpty()
            onTabUpdate(tabId) {
                it.copy(
                    title = title,
                    url = finalUrl,
                    isLoading = false,
                    progress = 100,
                    canGoBack = view?.canGoBack() == true,
                    canGoForward = view?.canGoForward() == true
                )
            }
            onHistoryRecord(title, finalUrl)
        }
    }

    webView.webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            onTabUpdate(tabId) { it.copy(progress = newProgress, isLoading = newProgress < 100) }
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            if (!title.isNullOrBlank()) {
                onTabUpdate(tabId) { it.copy(title = title) }
            }
        }
    }

    webView.setDownloadListener { url, _, contentDisposition, mimeType, _ ->
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        onDownloadRequested(url, fileName)
    }
}
