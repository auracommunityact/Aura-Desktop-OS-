package com.example.domain.repository

import android.net.Uri
import com.example.domain.model.AuthUser
import com.example.domain.model.ConnectionTicketResponse
import com.example.domain.model.DesktopSettings
import com.example.domain.model.RemoteFilesResponse
import com.example.domain.model.ServerStatusResponse
import com.example.domain.model.SessionDto
import com.example.domain.model.SessionRecord
import com.example.domain.model.TransferRecord
import com.example.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    fun observeAuthUser(): Flow<AuthUser?>
    fun currentUserId(): String?
    suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser>
    suspend fun signOut(): Result<Unit>
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    suspend fun ensureUserProfile(user: AuthUser): Result<Unit>
}

interface SettingsRepository {
    fun observeLocalSettings(): Flow<DesktopSettings>
    fun observeSyncedSettings(userId: String): Flow<DesktopSettings?>
    suspend fun updateSettings(userId: String, settings: DesktopSettings): Result<Unit>
}

interface SessionRepository {
    fun observeRecentSessions(userId: String): Flow<List<SessionRecord>>
    suspend fun checkServerStatus(serverUrl: String): Result<ServerStatusResponse>
    suspend fun createSession(
        userId: String,
        serverUrl: String,
        resolution: String,
        launchApp: String? = null
    ): Result<SessionDto>
    suspend fun getCurrentSession(serverUrl: String): Result<SessionDto?>
    suspend fun getSession(serverUrl: String, sessionId: String): Result<SessionDto>
    suspend fun resumeSession(userId: String, serverUrl: String, sessionId: String): Result<SessionDto>
    suspend fun stopSession(userId: String, serverUrl: String, sessionId: String): Result<Unit>
}

interface RemoteDesktopRepository {
    suspend fun requestConnectionTicket(
        serverUrl: String,
        sessionId: String
    ): Result<ConnectionTicketResponse>
}

interface DesktopRepository : RemoteDesktopRepository {
    suspend fun connectOrResumeDesktop(
        userId: String,
        serverUrl: String,
        resolution: String,
        preferredSessionId: String? = null,
        launchApp: String? = null
    ): Result<Pair<SessionDto, ConnectionTicketResponse>>
}

interface RemoteFileRepository {
    fun observeTransferHistory(userId: String): Flow<List<TransferRecord>>
    suspend fun listFiles(serverUrl: String, path: String): Result<RemoteFilesResponse>
    suspend fun uploadFile(
        userId: String,
        serverUrl: String,
        targetDirPath: String,
        sourceUri: Uri,
        onProgress: (bytesWritten: Long, totalBytes: Long) -> Unit
    ): Result<Unit>
    suspend fun downloadFile(
        userId: String,
        serverUrl: String,
        remotePath: String,
        destinationUri: Uri,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): Result<Unit>
}

enum class AiAssistantMode(val label: String, val subtitle: String) {
    SEARCH_GROUNDED(
        label = "Search-Grounded Ops",
        subtitle = "Web-grounded Ubuntu 24.04 & noVNC answers"
    ),
    DEEP_THINKING(
        label = "Deep Think Architect",
        subtitle = "High-reasoning Linux & XFCE troubleshooting"
    )
}

data class AiStreamResult(
    val textDelta: String? = null,
    val accumulatedText: String = "",
    val groundingSources: List<Pair<String, String>> = emptyList(),
    val isComplete: Boolean = false
)

interface AiAssistantRepository {
    fun streamLinuxAssistance(
        prompt: String,
        mode: AiAssistantMode
    ): Flow<AiStreamResult>
}
