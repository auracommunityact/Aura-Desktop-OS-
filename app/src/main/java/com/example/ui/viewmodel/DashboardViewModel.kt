package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.DesktopSettings
import com.example.domain.model.ServerHealthState
import com.example.domain.model.SessionDto
import com.example.domain.model.SessionRecord
import com.example.domain.model.UiState
import com.example.domain.model.UserProfile
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.SessionRepository
import com.example.domain.repository.SettingsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "DashboardVM"
private const val STOP_TIMEOUT_MS = 5000L

class DashboardViewModel(
    private val currentUserId: String,
    private val authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    val userProfile: StateFlow<UiState<UserProfile?>> = authRepository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load user profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val recentSessions: StateFlow<UiState<List<SessionRecord>>> = sessionRepository.observeRecentSessions(currentUserId)
        .map<List<SessionRecord>, UiState<List<SessionRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing recent sessions", root)
            emit(UiState.Error(root.message ?: "Failed to load session history"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val settings: StateFlow<DesktopSettings> = settingsRepository.observeLocalSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DesktopSettings(userId = currentUserId))

    private val _serverHealth = MutableStateFlow<ServerHealthState>(ServerHealthState.NotConfigured)
    val serverHealth: StateFlow<ServerHealthState> = _serverHealth.asStateFlow()

    private val _activeSession = MutableStateFlow<SessionDto?>(null)
    val activeSession: StateFlow<SessionDto?> = _activeSession.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.observeSyncedSettings(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error syncing settings", firestoreError ?: error)
                }
                .collectLatest { }
        }

        viewModelScope.launch {
            settingsRepository.observeLocalSettings()
                .collectLatest { current ->
                    refreshServerStatus(current.serverApiUrl)
                }
        }
    }

    fun refreshServerStatus(overrideUrl: String? = null) {
        val url = (overrideUrl ?: settings.value.serverApiUrl).trim()
        if (url.isEmpty()) {
            _serverHealth.value = ServerHealthState.NotConfigured
            _activeSession.value = null
            return
        }
        viewModelScope.launch {
            _serverHealth.value = ServerHealthState.Checking
            val statusResult = sessionRepository.checkServerStatus(url)
            statusResult.fold(
                onSuccess = { status ->
                    _serverHealth.value = if (status.online) {
                        ServerHealthState.Online(status)
                    } else {
                        ServerHealthState.Unavailable(status.message ?: "Remote Ubuntu host reported offline status.")
                    }
                    if (status.online) {
                        sessionRepository.getCurrentSession(url).onSuccess { session ->
                            _activeSession.value = session
                        }
                    } else {
                        _activeSession.value = null
                    }
                },
                onFailure = { err ->
                    _serverHealth.value = ServerHealthState.Unavailable(
                        err.localizedMessage ?: "Unable to connect to remote control API."
                    )
                    _activeSession.value = null
                }
            )
        }
    }

    fun stopActiveSession(sessionId: String) {
        val url = settings.value.serverApiUrl.trim()
        if (url.isEmpty()) {
            _actionMessage.value = "Remote control server URL is not configured."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            sessionRepository.stopSession(currentUserId, url, sessionId).fold(
                onSuccess = {
                    _activeSession.value = null
                    _actionMessage.value = "Remote Ubuntu session stopped."
                    refreshServerStatus(url)
                },
                onFailure = { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to stop session."
                }
            )
            _isBusy.value = false
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }
}
