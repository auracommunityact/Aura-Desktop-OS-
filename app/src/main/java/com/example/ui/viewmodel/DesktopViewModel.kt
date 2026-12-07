package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.DesktopConnectionState
import com.example.domain.model.DesktopSettings
import com.example.domain.model.ResolutionPreset
import com.example.domain.repository.DesktopRepository
import com.example.domain.repository.SessionRepository
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MouseInteractionMode(val label: String) {
    TRACKPAD("Trackpad"),
    DIRECT_TOUCH("Direct Tap"),
    RIGHT_CLICK("Right Click"),
    DRAG_LOCK("Drag Lock")
}

class DesktopViewModel(
    private val currentUserId: String,
    private val desktopRepository: DesktopRepository,
    private val sessionRepository: SessionRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<DesktopSettings> = settingsRepository.observeLocalSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DesktopSettings(userId = currentUserId))

    private val _connectionState = MutableStateFlow<DesktopConnectionState>(DesktopConnectionState.Idle)
    val connectionState: StateFlow<DesktopConnectionState> = _connectionState.asStateFlow()

    private val _mouseMode = MutableStateFlow(MouseInteractionMode.TRACKPAD)
    val mouseMode: StateFlow<MouseInteractionMode> = _mouseMode.asStateFlow()

    private val _ctrlActive = MutableStateFlow(false)
    val ctrlActive: StateFlow<Boolean> = _ctrlActive.asStateFlow()

    private val _altActive = MutableStateFlow(false)
    val altActive: StateFlow<Boolean> = _altActive.asStateFlow()

    private val _shiftActive = MutableStateFlow(false)
    val shiftActive: StateFlow<Boolean> = _shiftActive.asStateFlow()

    private val _fullscreen = MutableStateFlow(true)
    val fullscreen: StateFlow<Boolean> = _fullscreen.asStateFlow()

    private val _landscapeLocked = MutableStateFlow(false)
    val landscapeLocked: StateFlow<Boolean> = _landscapeLocked.asStateFlow()

    private val _toolbarExpanded = MutableStateFlow(true)
    val toolbarExpanded: StateFlow<Boolean> = _toolbarExpanded.asStateFlow()

    private var connectJob: Job? = null
    private var lastPreferredSessionId: String? = null
    private var lastLaunchApp: String? = null

    fun initializeSessionIfNeeded(preferredSessionId: String?, launchApp: String?) {
        lastPreferredSessionId = preferredSessionId
        lastLaunchApp = launchApp
        if (_connectionState.value is DesktopConnectionState.Idle) {
            _fullscreen.value = settings.value.fullscreenPreferred
            connect(preferredSessionId, launchApp)
        }
    }

    fun connect(preferredSessionId: String? = lastPreferredSessionId, launchApp: String? = lastLaunchApp) {
        val currentSettings = settings.value
        val serverUrl = currentSettings.serverApiUrl.trim()
        if (serverUrl.isEmpty()) {
            _connectionState.value = DesktopConnectionState.NotConfigured(
                "No Ubuntu Control API URL is configured. Open Settings to enter your HTTPS control server endpoint."
            )
            return
        }

        val resolution = when (val preset = ResolutionPreset.fromRaw(currentSettings.resolutionPreset)) {
            ResolutionPreset.AUTO -> "1920x1080"
            else -> "${preset.width}x${preset.height}"
        }

        connectJob?.cancel()
        connectJob = viewModelScope.launch {
            _connectionState.value = DesktopConnectionState.Connecting("Authenticating & provisioning XFCE4 session...")
            try {
                val result = desktopRepository.connectOrResumeDesktop(
                    userId = currentUserId,
                    serverUrl = serverUrl,
                    resolution = resolution,
                    preferredSessionId = preferredSessionId,
                    launchApp = launchApp
                )
                result.fold(
                    onSuccess = { (session, ticket) ->
                        lastPreferredSessionId = session.sessionId
                        _connectionState.value = DesktopConnectionState.Connected(session, ticket)
                    },
                    onFailure = { error ->
                        val msg = error.localizedMessage ?: "Failed to establish remote desktop session."
                        val expired = msg.contains("expired", ignoreCase = true) || msg.contains("410")
                        _connectionState.value = DesktopConnectionState.Error(
                            title = if (expired) "Connection Ticket Expired" else "Remote Desktop Unavailable",
                            message = msg,
                            isTicketExpired = expired
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun handleWebViewConnectionLost(reason: String) {
        val current = _connectionState.value
        if (current is DesktopConnectionState.Disconnected) return

        if (!settings.value.autoReconnect) {
            _connectionState.value = DesktopConnectionState.Error(
                title = "WebSocket Stream Interrupted",
                message = reason,
                isTicketExpired = reason.contains("401") || reason.contains("403") || reason.contains("expired", ignoreCase = true)
            )
            return
        }

        connectJob?.cancel()
        connectJob = viewModelScope.launch {
            for (attempt in 1..3) {
                _connectionState.value = DesktopConnectionState.Reconnecting(attempt, reason)
                delay(attempt * 1500L)
                val url = settings.value.serverApiUrl.trim()
                if (url.isEmpty()) break
                val resolution = when (val preset = ResolutionPreset.fromRaw(settings.value.resolutionPreset)) {
                    ResolutionPreset.AUTO -> "1920x1080"
                    else -> "${preset.width}x${preset.height}"
                }
                val res = desktopRepository.connectOrResumeDesktop(
                    userId = currentUserId,
                    serverUrl = url,
                    resolution = resolution,
                    preferredSessionId = lastPreferredSessionId,
                    launchApp = null
                )
                if (res.isSuccess) {
                    val (session, ticket) = res.getOrThrow()
                    _connectionState.value = DesktopConnectionState.Connected(session, ticket)
                    return@launch
                }
            }
            _connectionState.value = DesktopConnectionState.Error(
                title = "Reconnection Failed",
                message = reason.ifBlank { "Unable to re-establish secure WSS connection to noVNC gateway." }
            )
        }
    }

    fun disconnect(stopRemoteSession: Boolean = false) {
        connectJob?.cancel()
        val connected = _connectionState.value as? DesktopConnectionState.Connected
        _connectionState.value = DesktopConnectionState.Disconnected(
            if (stopRemoteSession) "Remote Ubuntu session stopped." else "Disconnected from noVNC stream. Session remains resumable on server."
        )
        if (stopRemoteSession && connected != null) {
            val url = settings.value.serverApiUrl.trim()
            if (url.isNotEmpty()) {
                viewModelScope.launch {
                    sessionRepository.stopSession(currentUserId, url, connected.session.sessionId)
                }
            }
        }
    }

    fun setMouseMode(mode: MouseInteractionMode) {
        _mouseMode.value = mode
    }

    fun toggleCtrl() { _ctrlActive.value = !_ctrlActive.value }
    fun toggleAlt() { _altActive.value = !_altActive.value }
    fun toggleShift() { _shiftActive.value = !_shiftActive.value }
    fun toggleFullscreen() { _fullscreen.value = !_fullscreen.value }
    fun toggleLandscapeLock() { _landscapeLocked.value = !_landscapeLocked.value }
    fun toggleToolbarExpanded() { _toolbarExpanded.value = !_toolbarExpanded.value }
}
