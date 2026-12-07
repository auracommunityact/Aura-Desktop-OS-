package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.ActiveTransferState
import com.example.domain.model.DesktopSettings
import com.example.domain.model.RemoteFilesResponse
import com.example.domain.model.TransferDirection
import com.example.domain.model.TransferRecord
import com.example.domain.model.UiState
import com.example.domain.repository.RemoteFileRepository
import com.example.domain.repository.SettingsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "FilesVM"

class FilesViewModel(
    private val currentUserId: String,
    private val fileRepository: RemoteFileRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<DesktopSettings> = settingsRepository.observeLocalSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DesktopSettings(userId = currentUserId))

    val transferHistory: StateFlow<UiState<List<TransferRecord>>> = fileRepository.observeTransferHistory(currentUserId)
        .map<List<TransferRecord>, UiState<List<TransferRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing transfers", root)
            emit(UiState.Error(root.message ?: "Failed to load transfer history"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _currentPath = MutableStateFlow("~")
    val currentPath: StateFlow<String> = _currentPath.asStateFlow()

    private val _filesState = MutableStateFlow<UiState<RemoteFilesResponse>>(UiState.Loading)
    val filesState: StateFlow<UiState<RemoteFilesResponse>> = _filesState.asStateFlow()

    private val _activeTransfer = MutableStateFlow<ActiveTransferState?>(null)
    val activeTransfer: StateFlow<ActiveTransferState?> = _activeTransfer.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var activeTransferJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.observeLocalSettings().collectLatest { current ->
                loadDirectory(_currentPath.value, current.serverApiUrl)
            }
        }
    }

    fun loadDirectory(path: String = _currentPath.value, overrideUrl: String? = null) {
        val url = (overrideUrl ?: settings.value.serverApiUrl).trim()
        if (url.isEmpty()) {
            _filesState.value = UiState.Error("Server API URL is not configured. Configure your Ubuntu host in Settings to browse remote files.")
            return
        }
        _currentPath.value = path
        viewModelScope.launch {
            _filesState.value = UiState.Loading
            fileRepository.listFiles(url, path).fold(
                onSuccess = { response -> _filesState.value = UiState.Success(response) },
                onFailure = { err -> _filesState.value = UiState.Error(err.localizedMessage ?: "Failed to list remote files.") }
            )
        }
    }

    fun navigateUp() {
        val current = _currentPath.value
        if (current == "~" || !current.contains('/')) return
        val parent = current.substringBeforeLast('/', "~").ifBlank { "~" }
        loadDirectory(parent)
    }

    fun uploadFromUri(sourceUri: Uri, displayNameHint: String = "Upload") {
        val url = settings.value.serverApiUrl.trim()
        if (url.isEmpty()) {
            _statusMessage.value = "Configure a remote Ubuntu server URL in Settings before uploading."
            return
        }
        activeTransferJob?.cancel()
        val transferId = UUID.randomUUID().toString()
        activeTransferJob = viewModelScope.launch {
            _activeTransfer.value = ActiveTransferState(
                id = transferId,
                fileName = displayNameHint,
                direction = TransferDirection.UPLOAD,
                progressPercent = 0,
                bytesTransferred = 0L,
                totalBytes = 0L,
                isInProgress = true
            )
            try {
                val res = fileRepository.uploadFile(
                    userId = currentUserId,
                    serverUrl = url,
                    targetDirPath = _currentPath.value,
                    sourceUri = sourceUri
                ) { written, total ->
                    val pct = if (total > 0L) ((written * 100) / total).toInt().coerceIn(0, 100) else 0
                    _activeTransfer.value = ActiveTransferState(
                        id = transferId,
                        fileName = displayNameHint,
                        direction = TransferDirection.UPLOAD,
                        progressPercent = pct,
                        bytesTransferred = written,
                        totalBytes = total,
                        isInProgress = true
                    )
                }
                res.fold(
                    onSuccess = {
                        _activeTransfer.value = null
                        _statusMessage.value = "Uploaded to ${_currentPath.value}"
                        loadDirectory(_currentPath.value, url)
                    },
                    onFailure = { err ->
                        _activeTransfer.value = _activeTransfer.value?.copy(
                            isInProgress = false,
                            errorMessage = err.localizedMessage ?: "Upload failed."
                        )
                    }
                )
            } catch (e: CancellationException) {
                _activeTransfer.value = null
                _statusMessage.value = "Upload cancelled."
                throw e
            }
        }
    }

    fun downloadToUri(remotePath: String, fileName: String, destinationUri: Uri) {
        val url = settings.value.serverApiUrl.trim()
        if (url.isEmpty()) {
            _statusMessage.value = "Configure a remote Ubuntu server URL in Settings before downloading."
            return
        }
        activeTransferJob?.cancel()
        val transferId = UUID.randomUUID().toString()
        activeTransferJob = viewModelScope.launch {
            _activeTransfer.value = ActiveTransferState(
                id = transferId,
                fileName = fileName,
                direction = TransferDirection.DOWNLOAD,
                progressPercent = 0,
                bytesTransferred = 0L,
                totalBytes = 0L,
                isInProgress = true
            )
            try {
                val res = fileRepository.downloadFile(
                    userId = currentUserId,
                    serverUrl = url,
                    remotePath = remotePath,
                    destinationUri = destinationUri
                ) { read, total ->
                    val pct = if (total > 0L) ((read * 100) / total).toInt().coerceIn(0, 100) else 0
                    _activeTransfer.value = ActiveTransferState(
                        id = transferId,
                        fileName = fileName,
                        direction = TransferDirection.DOWNLOAD,
                        progressPercent = pct,
                        bytesTransferred = read,
                        totalBytes = total,
                        isInProgress = true
                    )
                }
                res.fold(
                    onSuccess = {
                        _activeTransfer.value = null
                        _statusMessage.value = "Downloaded $fileName to device."
                    },
                    onFailure = { err ->
                        _activeTransfer.value = _activeTransfer.value?.copy(
                            isInProgress = false,
                            errorMessage = err.localizedMessage ?: "Download failed."
                        )
                    }
                )
            } catch (e: CancellationException) {
                _activeTransfer.value = null
                _statusMessage.value = "Download cancelled."
                throw e
            }
        }
    }

    fun cancelActiveTransfer() {
        activeTransferJob?.cancel()
        _activeTransfer.value = null
    }

    fun dismissTransferError() {
        _activeTransfer.value = null
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
