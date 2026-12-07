package com.example.domain.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class CreateSessionRequest(
    val resolution: String,
    val desktopEnvironment: String = "XFCE4",
    val launchApp: String? = null
)

@JsonClass(generateAdapter = true)
data class SessionDto(
    val sessionId: String,
    val status: String,
    val serverNode: String,
    val desktopEnvironment: String = "XFCE4",
    val ubuntuVersion: String = "24.04 LTS",
    val resolution: String = "1920x1080",
    val latencyMs: Long = 0L,
    val startedAtEpochMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class ConnectionTicketResponse(
    val sessionId: String,
    val ticket: String,
    val wsUrl: String,
    val viewerUrl: String,
    val expiresAtEpochMs: Long,
    val desktopEnvironment: String = "XFCE4",
    val resolution: String = "1920x1080"
)

@JsonClass(generateAdapter = true)
data class ServerStatusResponse(
    val online: Boolean,
    val nodeName: String = "ubuntu-xfce-node",
    val region: String = "unknown",
    val ubuntuVersion: String = "Ubuntu 24.04 LTS",
    val desktopEnvironment: String = "XFCE4",
    val latencyMs: Long = 0L,
    val activeSessions: Int = 0,
    val maxSessions: Int = 0,
    val storageQuotaBytes: Long = 0L,
    val storageUsedBytes: Long = 0L,
    val installedApps: List<String> = emptyList(),
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class RemoteFileItemDto(
    val name: String,
    val path: String,
    val directory: Boolean = false,
    val sizeBytes: Long = 0L,
    val mimeType: String = "application/octet-stream",
    val modifiedAtEpochMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class RemoteFilesResponse(
    val currentPath: String = "~",
    val storageQuotaBytes: Long = 0L,
    val storageUsedBytes: Long = 0L,
    val items: List<RemoteFileItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class UploadTicketRequest(
    val targetPath: String,
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String
)

@JsonClass(generateAdapter = true)
data class UploadTicketResponse(
    val ticket: String,
    val uploadUrl: String,
    val expiresAtEpochMs: Long,
    val maxFileSizeBytes: Long = 104_857_600L
)

@JsonClass(generateAdapter = true)
data class DownloadTicketRequest(
    val remotePath: String
)

@JsonClass(generateAdapter = true)
data class DownloadTicketResponse(
    val ticket: String,
    val downloadUrl: String,
    val fileName: String,
    val sizeBytes: Long = 0L,
    val mimeType: String = "application/octet-stream",
    val expiresAtEpochMs: Long
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface ServerHealthState {
    data object NotConfigured : ServerHealthState
    data object Checking : ServerHealthState
    data class Online(val status: ServerStatusResponse) : ServerHealthState
    data class Unavailable(val reason: String) : ServerHealthState
}

sealed interface DesktopConnectionState {
    data object Idle : DesktopConnectionState
    data class NotConfigured(val reason: String) : DesktopConnectionState
    data class Connecting(val stage: String) : DesktopConnectionState
    data class Connected(
        val session: SessionDto,
        val ticket: ConnectionTicketResponse
    ) : DesktopConnectionState
    data class Reconnecting(val attempt: Int, val reason: String) : DesktopConnectionState
    data class Disconnected(val reason: String) : DesktopConnectionState
    data class Error(val title: String, val message: String, val isTicketExpired: Boolean = false) : DesktopConnectionState
}

data class ActiveTransferState(
    val id: String,
    val fileName: String,
    val direction: TransferDirection,
    val progressPercent: Int,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val isInProgress: Boolean,
    val errorMessage: String? = null
)

data class AuthUser(
    val uid: String,
    val displayName: String,
    val email: String?,
    val photoUrl: String?
)
