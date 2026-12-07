package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.webkit.ConsoleMessage
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.DesktopConnectionState
import com.example.ui.components.AuraGlassCard
import com.example.ui.components.AuraGradientButton
import com.example.ui.components.AuraOutlinedActionButton
import com.example.ui.components.AuraStatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.AuraCyan
import com.example.ui.theme.AuraObsidian
import com.example.ui.theme.AuraViolet
import com.example.ui.viewmodel.DesktopViewModel
import com.example.ui.viewmodel.MouseInteractionMode

@Composable
fun DesktopScreen(
    viewModel: DesktopViewModel,
    preferredSessionId: String?,
    launchApp: String?,
    onNavigateBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAssistant: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val mouseMode by viewModel.mouseMode.collectAsStateWithLifecycle()
    val ctrlActive by viewModel.ctrlActive.collectAsStateWithLifecycle()
    val altActive by viewModel.altActive.collectAsStateWithLifecycle()
    val shiftActive by viewModel.shiftActive.collectAsStateWithLifecycle()
    val fullscreen by viewModel.fullscreen.collectAsStateWithLifecycle()
    val landscapeLocked by viewModel.landscapeLocked.collectAsStateWithLifecycle()
    val toolbarExpanded by viewModel.toolbarExpanded.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        onNavigateBack()
    }

    LaunchedEffect(preferredSessionId, launchApp) {
        viewModel.initializeSessionIfNeeded(preferredSessionId, launchApp)
    }

    // Apply immersive full-screen system bars safely
    DisposableEffect(fullscreen, activity) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (fullscreen && connectionState is DesktopConnectionState.Connected) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Apply landscape orientation preference safely and restore on exit
    DisposableEffect(landscapeLocked, activity) {
        if (activity != null) {
            activity.requestedOrientation = if (landscapeLocked) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Lifecycle-aware WebView pause/resume/destroy
    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> wv.onResume()
                Lifecycle.Event.ON_PAUSE -> wv.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AuraObsidian)
    ) {
        when (val state = connectionState) {
            is DesktopConnectionState.Connected -> {
                NoVncWebView(
                    viewerUrl = state.ticket.viewerUrl,
                    wsUrl = state.ticket.wsUrl,
                    touchpadSensitivity = settings.touchpadSensitivity,
                    pointerSpeed = settings.pointerSpeed,
                    onWebViewReady = { webViewRef = it },
                    onConnectionError = { reason -> viewModel.handleWebViewConnectionLost(reason) }
                )

                // Collapsible floating Android Control Toolbar
                CollapsibleDesktopToolbar(
                    expanded = toolbarExpanded,
                    sessionLabel = "${state.session.serverNode} • ${state.session.resolution}",
                    mouseMode = mouseMode,
                    ctrlActive = ctrlActive,
                    altActive = altActive,
                    shiftActive = shiftActive,
                    fullscreen = fullscreen,
                    landscapeLocked = landscapeLocked,
                    onToggleExpand = { viewModel.toggleToolbarExpanded() },
                    onNavigateBack = onNavigateBack,
                    onSelectMouseMode = { mode ->
                        viewModel.setMouseMode(mode)
                        webViewRef?.evaluateJavascript(
                            "window.__auraBridge && window.__auraBridge.setMouseMode('${mode.name}');",
                            null
                        )
                    },
                    onToggleKeyboard = {
                        webViewRef?.let { wv ->
                            wv.requestFocus()
                            wv.evaluateJavascript(
                                "window.__auraBridge && window.__auraBridge.focusKeyboard();",
                                null
                            )
                            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                            imm?.showSoftInput(wv, InputMethodManager.SHOW_IMPLICIT)
                        }
                    },
                    onToggleCtrl = { viewModel.toggleCtrl() },
                    onToggleAlt = { viewModel.toggleAlt() },
                    onToggleShift = { viewModel.toggleShift() },
                    onSendKeyCombo = { keyCode, keyName ->
                        webViewRef?.evaluateJavascript(
                            "window.__auraBridge && window.__auraBridge.sendKey('$keyName', $keyCode, $ctrlActive, $altActive, $shiftActive);",
                            null
                        )
                    },
                    onMouseClick = { button ->
                        webViewRef?.evaluateJavascript(
                            "window.__auraBridge && window.__auraBridge.click($button);",
                            null
                        )
                    },
                    onScroll = { deltaY ->
                        webViewRef?.evaluateJavascript(
                            "window.__auraBridge && window.__auraBridge.scroll($deltaY);",
                            null
                        )
                    },
                    onResetZoom = {
                        webViewRef?.evaluateJavascript(
                            "window.__auraBridge && window.__auraBridge.resetView();",
                            null
                        )
                    },
                    onToggleFullscreen = { viewModel.toggleFullscreen() },
                    onToggleLandscape = { viewModel.toggleLandscapeLock() },
                    onReconnect = { viewModel.connect() },
                    onDisconnect = { viewModel.disconnect(stopRemoteSession = false) },
                    onStopSession = { viewModel.disconnect(stopRemoteSession = true) },
                    onOpenAiOps = onOpenAssistant
                )
            }

            else -> {
                // Honest non-connected view: NEVER displays a fake Linux desktop
                DisconnectedDesktopOverlay(
                    state = state,
                    onBack = onNavigateBack,
                    onConnect = { viewModel.connect() },
                    onOpenSettings = onOpenSettings,
                    onOpenAiOps = onOpenAssistant
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun NoVncWebView(
    viewerUrl: String,
    wsUrl: String,
    touchpadSensitivity: Double,
    pointerSpeed: Double,
    onWebViewReady: (WebView) -> Unit,
    onConnectionError: (String) -> Unit
) {
    val allowedHost = remember(viewerUrl) { Uri.parse(viewerUrl).host.orEmpty() }

    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .testTag("novnc_webview"),
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.BLACK)
                isFocusable = true
                isFocusableInTouchMode = true

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        val msg = consoleMessage?.message().orEmpty()
                        if (msg.contains("WebSocket", ignoreCase = true) &&
                            (msg.contains("closed", ignoreCase = true) || msg.contains("failed", ignoreCase = true))
                        ) {
                            onConnectionError(msg)
                        }
                        return super.onConsoleMessage(consoleMessage)
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url ?: return true
                        val isHttps = url.scheme.equals("https", ignoreCase = true)
                        val sameHost = url.host.equals(allowedHost, ignoreCase = true)
                        return !(isHttps && sameHost)
                    }

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: SslError?
                    ) {
                        // NEVER disable TLS certificate validation
                        handler?.cancel()
                        onConnectionError("TLS certificate validation failed for remote noVNC host.")
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            val desc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                error?.description?.toString()
                            } else null
                            onConnectionError(desc ?: "Failed to load noVNC desktop stream.")
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?
                    ) {
                        if (request?.isForMainFrame == true) {
                            val code = errorResponse?.statusCode ?: 500
                            onConnectionError("noVNC gateway returned HTTP $code.")
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        // Inject non-intrusive Aura bridge to forward virtual keys/mouse controls to noVNC canvas
                        val bridgeJs = """
                            (function() {
                              if (window.__auraBridge) return;
                              window.__auraBridge = {
                                mouseMode: 'TRACKPAD',
                                sensitivity: $touchpadSensitivity,
                                pointerSpeed: $pointerSpeed,
                                wsUrl: '${wsUrl.replace("'", "")}',
                                setMouseMode: function(m) { this.mouseMode = m; },
                                focusKeyboard: function() {
                                  var el = document.getElementById('noVNC_keyboardinput') || document.querySelector('canvas');
                                  if (el && el.focus) el.focus();
                                },
                                sendKey: function(key, code, ctrl, alt, shift) {
                                  var target = document.getElementById('noVNC_keyboardinput') || document.querySelector('canvas') || document;
                                  var opts = { key: key, code: key, keyCode: code, which: code, ctrlKey: !!ctrl, altKey: !!alt, shiftKey: !!shift, bubbles: true, cancelable: true };
                                  target.dispatchEvent(new KeyboardEvent('keydown', opts));
                                  target.dispatchEvent(new KeyboardEvent('keyup', opts));
                                },
                                click: function(btn) {
                                  var canvas = document.querySelector('canvas');
                                  if (!canvas) return;
                                  var rect = canvas.getBoundingClientRect();
                                  var cx = rect.left + rect.width / 2;
                                  var cy = rect.top + rect.height / 2;
                                  var opts = { button: btn, buttons: btn === 2 ? 2 : 1, clientX: cx, clientY: cy, bubbles: true, cancelable: true };
                                  canvas.dispatchEvent(new MouseEvent('mousedown', opts));
                                  canvas.dispatchEvent(new MouseEvent('mouseup', opts));
                                  canvas.dispatchEvent(new MouseEvent(btn === 2 ? 'contextmenu' : 'click', opts));
                                },
                                scroll: function(deltaY) {
                                  var canvas = document.querySelector('canvas') || document;
                                  canvas.dispatchEvent(new WheelEvent('wheel', { deltaY: deltaY, bubbles: true, cancelable: true }));
                                },
                                resetView: function() {
                                  window.scrollTo(0, 0);
                                }
                              };
                            })();
                        """.trimIndent()
                        view?.evaluateJavascript(bridgeJs, null)
                    }
                }

                loadUrl(viewerUrl)
                onWebViewReady(this)
            }
        },
        update = { wv ->
            if (wv.url != viewerUrl && viewerUrl.startsWith("https://")) {
                wv.loadUrl(viewerUrl)
            }
        },
        onRelease = { wv ->
            wv.stopLoading()
            wv.loadUrl("about:blank")
            wv.removeAllViews()
            wv.destroy()
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollapsibleDesktopToolbar(
    expanded: Boolean,
    sessionLabel: String,
    mouseMode: MouseInteractionMode,
    ctrlActive: Boolean,
    altActive: Boolean,
    shiftActive: Boolean,
    fullscreen: Boolean,
    landscapeLocked: Boolean,
    onToggleExpand: () -> Unit,
    onNavigateBack: () -> Unit,
    onSelectMouseMode: (MouseInteractionMode) -> Unit,
    onToggleKeyboard: () -> Unit,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onToggleShift: () -> Unit,
    onSendKeyCombo: (Int, String) -> Unit,
    onMouseClick: (Int) -> Unit,
    onScroll: (Int) -> Unit,
    onResetZoom: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleLandscape: () -> Unit,
    onReconnect: () -> Unit,
    onDisconnect: () -> Unit,
    onStopSession: () -> Unit,
    onOpenAiOps: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp)
    ) {
        if (!expanded) {
            Surface(
                shape = RoundedCornerShape(50),
                color = AuraObsidian.copy(alpha = 0.85f),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .border(1.dp, AuraViolet.copy(alpha = 0.65f), RoundedCornerShape(50))
                    .clickable(onClick = onToggleExpand)
                    .testTag("desktop_toolbar_expand_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AuraStatusPill("LIVE", StatusTone.ONLINE)
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Expand desktop controls",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = AuraObsidian.copy(alpha = 0.90f),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .border(1.dp, AuraViolet.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onNavigateBack) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Exit Viewer",
                                    tint = Color.White
                                )
                            }
                            AuraStatusPill("WSS LIVE", StatusTone.ONLINE)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = sessionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Row {
                            IconButton(
                                onClick = onToggleKeyboard,
                                modifier = Modifier.testTag("desktop_keyboard_toggle")
                            ) {
                                Icon(Icons.Filled.Keyboard, contentDescription = "Toggle Keyboard", tint = AuraCyan)
                            }
                            IconButton(onClick = onToggleFullscreen) {
                                Icon(
                                    imageVector = if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                    contentDescription = "Toggle Fullscreen",
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = onToggleLandscape) {
                                Icon(
                                    imageVector = Icons.Filled.ScreenRotation,
                                    contentDescription = "Toggle Landscape Orientation",
                                    tint = if (landscapeLocked) AuraViolet else Color.White
                                )
                            }
                            IconButton(
                                onClick = onToggleExpand,
                                modifier = Modifier.testTag("desktop_toolbar_collapse")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Collapse Controls", tint = Color.White)
                            }
                        }
                    }

                    // Modifier & Linux Shortcut Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = ctrlActive,
                            onClick = onToggleCtrl,
                            label = { Text("Ctrl") }
                        )
                        FilterChip(
                            selected = altActive,
                            onClick = onToggleAlt,
                            label = { Text("Alt") }
                        )
                        FilterChip(
                            selected = shiftActive,
                            onClick = onToggleShift,
                            label = { Text("Shift") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onSendKeyCombo(27, "Escape") },
                            label = { Text("Esc") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onSendKeyCombo(9, "Tab") },
                            label = { Text("Tab") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onSendKeyCombo(91, "Meta") },
                            label = { Text("Super") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onSendKeyCombo(84, "t") },
                            label = { Text("Send Key") }
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    // Mouse Mode + Actions Row
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MouseInteractionMode.entries.forEach { mode ->
                            FilterChip(
                                selected = mouseMode == mode,
                                onClick = { onSelectMouseMode(mode) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Mouse,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = { Text(mode.label) }
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = { onMouseClick(0) },
                            label = { Text("L-Click") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onMouseClick(2) },
                            label = { Text("R-Click") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onScroll(-120) },
                            leadingIcon = { Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Scroll") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onScroll(120) },
                            leadingIcon = { Icon(Icons.Filled.ArrowDownward, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Scroll") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = onResetZoom,
                            leadingIcon = { Icon(Icons.Filled.ZoomOutMap, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Fit") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = onOpenAiOps,
                            leadingIcon = { Icon(Icons.Filled.Psychology, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("AI Ops") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = onReconnect,
                            leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Reconnect") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = onDisconnect,
                            leadingIcon = { Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Detach") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = onStopSession,
                            leadingIcon = { Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Stop VM") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DisconnectedDesktopOverlay(
    state: DesktopConnectionState,
    onBack: () -> Unit,
    onConnect: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAiOps: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_aura_workspace_art_1796628916719),
            contentDescription = "Remote workspace background art",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.32f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            AuraObsidian.copy(alpha = 0.72f),
                            AuraObsidian.copy(alpha = 0.92f)
                        )
                    )
                )
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .testTag("desktop_overlay_back")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }

            AuraGlassCard(
                highlighted = true,
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 520.dp)
            ) {
                when (state) {
                    DesktopConnectionState.Idle,
                    is DesktopConnectionState.Connecting -> {
                        val stage = (state as? DesktopConnectionState.Connecting)?.stage
                            ?: "Preparing authenticated desktop tunnel..."
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = AuraViolet)
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Connecting to Ubuntu XFCE4",
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    is DesktopConnectionState.Reconnecting -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = AuraCyan)
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Reconnecting (Attempt ${state.attempt}/3)",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = state.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    is DesktopConnectionState.NotConfigured -> {
                        AuraStatusPill("SERVICE NOT CONFIGURED", StatusTone.WARNING)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Remote Ubuntu Server Required",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = state.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(18.dp))
                        AuraGradientButton(
                            text = "Configure Control Server URL",
                            icon = Icons.Filled.Settings,
                            onClick = onOpenSettings,
                            testTag = "desktop_configure_server_button"
                        )
                        Spacer(Modifier.height(10.dp))
                        AuraOutlinedActionButton(
                            text = "Ask AI Ops for Ubuntu Setup Guide",
                            icon = Icons.Filled.Psychology,
                            onClick = onOpenAiOps,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    is DesktopConnectionState.Disconnected -> {
                        AuraStatusPill("DISCONNECTED", StatusTone.INFO)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Remote Session Detached",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = state.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(18.dp))
                        AuraGradientButton(
                            text = "Reconnect Desktop",
                            icon = Icons.Filled.Refresh,
                            onClick = onConnect,
                            testTag = "desktop_reconnect_button"
                        )
                    }

                    is DesktopConnectionState.Error -> {
                        AuraStatusPill(
                            if (state.isTicketExpired) "TICKET EXPIRED" else "CONNECTION ERROR",
                            StatusTone.ERROR
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(18.dp))
                        AuraGradientButton(
                            text = if (state.isTicketExpired) "Request Fresh Ticket & Reconnect" else "Retry Connection",
                            icon = Icons.Filled.Refresh,
                            onClick = onConnect,
                            testTag = "desktop_retry_button"
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AuraOutlinedActionButton(
                                text = "Settings",
                                icon = Icons.Filled.Settings,
                                onClick = onOpenSettings,
                                modifier = Modifier.weight(1f)
                            )
                            AuraOutlinedActionButton(
                                text = "Troubleshoot AI",
                                icon = Icons.Filled.Psychology,
                                onClick = onOpenAiOps,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    is DesktopConnectionState.Connected -> Unit
                }
            }
        }
    }
}
