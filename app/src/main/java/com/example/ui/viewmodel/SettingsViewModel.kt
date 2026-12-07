package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.DesktopSettings
import com.example.domain.model.UserProfile
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val currentUserId: String,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    val settings: StateFlow<DesktopSettings> = settingsRepository.observeLocalSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DesktopSettings(userId = currentUserId))

    val profile: StateFlow<UserProfile?> = authRepository.observeUserProfile(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _saveMessage = MutableStateFlow<String?>(null)
    val saveMessage: StateFlow<String?> = _saveMessage.asStateFlow()

    private val _isError = MutableStateFlow(false)
    val isError: StateFlow<Boolean> = _isError.asStateFlow()

    fun saveSettings(updated: DesktopSettings) {
        viewModelScope.launch {
            settingsRepository.updateSettings(currentUserId, updated).fold(
                onSuccess = {
                    _isError.value = false
                    _saveMessage.value = "Settings saved & synced."
                },
                onFailure = { err ->
                    _isError.value = true
                    _saveMessage.value = err.localizedMessage ?: "Failed to update settings."
                }
            )
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    fun clearMessage() {
        _saveMessage.value = null
    }
}
