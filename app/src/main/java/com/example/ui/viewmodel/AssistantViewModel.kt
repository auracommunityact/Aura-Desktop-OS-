package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.repository.AiAssistantMode
import com.example.domain.repository.AiAssistantRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "AssistantVM"

data class AssistantMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val mode: AiAssistantMode,
    val sources: List<Pair<String, String>> = emptyList()
)

sealed interface AssistantUiState {
    data object Idle : AssistantUiState
    data object Loading : AssistantUiState
    data class Streaming(
        val partialText: String,
        val sources: List<Pair<String, String>>
    ) : AssistantUiState
    data class Error(val message: String) : AssistantUiState
}

class AssistantViewModel(
    private val aiRepository: AiAssistantRepository
) : ViewModel() {

    private val _selectedMode = MutableStateFlow(AiAssistantMode.SEARCH_GROUNDED)
    val selectedMode: StateFlow<AiAssistantMode> = _selectedMode.asStateFlow()

    private val _uiState = MutableStateFlow<AssistantUiState>(AssistantUiState.Idle)
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private val _messages = MutableStateFlow<List<AssistantMessage>>(emptyList())
    val messages: StateFlow<List<AssistantMessage>> = _messages.asStateFlow()

    private var activeJob: Job? = null

    fun selectMode(mode: AiAssistantMode) {
        _selectedMode.value = mode
    }

    fun sendQuery(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return

        val mode = _selectedMode.value
        val userMsg = AssistantMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = prompt,
            mode = mode
        )
        _messages.value = _messages.value + userMsg

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.value = AssistantUiState.Loading
            try {
                var finalText = ""
                var finalSources = emptyList<Pair<String, String>>()
                aiRepository.streamLinuxAssistance(prompt, mode).collect { chunk ->
                    finalText = chunk.accumulatedText
                    finalSources = chunk.groundingSources
                    if (finalText.isNotEmpty() && !chunk.isComplete) {
                        _uiState.value = AssistantUiState.Streaming(finalText, finalSources)
                    }
                }
                if (finalText.isNotBlank()) {
                    _messages.value = _messages.value + AssistantMessage(
                        id = "m_${System.currentTimeMillis()}",
                        isUser = false,
                        text = finalText,
                        mode = mode,
                        sources = finalSources
                    )
                    _uiState.value = AssistantUiState.Idle
                } else {
                    _uiState.value = AssistantUiState.Error("AI assistant returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI query timed out", e)
                _uiState.value = AssistantUiState.Error("Request timed out. Please retry or switch to Search-Grounded Ops.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI query failed", e)
                _uiState.value = AssistantUiState.Error(
                    e.localizedMessage ?: "AI request failed. Check network and Firebase App Check configuration."
                )
            }
        }
    }

    fun clearError() {
        if (_uiState.value is AssistantUiState.Error) {
            _uiState.value = AssistantUiState.Idle
        }
    }

    fun clearConversation() {
        activeJob?.cancel()
        _messages.value = emptyList()
        _uiState.value = AssistantUiState.Idle
    }
}
