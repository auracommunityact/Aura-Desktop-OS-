package com.example.data.repository

import com.example.data.remote.RemoteApiClientFactory
import com.example.domain.model.ConnectionTicketResponse
import com.example.domain.model.SessionDto
import com.example.domain.repository.DesktopRepository
import com.example.domain.repository.SessionRepository
import com.example.security.SecurityValidators
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DesktopRepositoryImpl(
    private val apiFactory: RemoteApiClientFactory,
    private val sessionRepository: SessionRepository
) : DesktopRepository {

    override suspend fun requestConnectionTicket(
        serverUrl: String,
        sessionId: String
    ): Result<ConnectionTicketResponse> = withContext(Dispatchers.IO) {
        try {
            val api = apiFactory.createApi(serverUrl).getOrElse { return@withContext Result.failure(it) }
            val response = api.createConnectionTicket(sessionId)
            if (!response.isSuccessful) {
                val msg = when (response.code()) {
                    401 -> "Unauthorized: Firebase token rejected when issuing connection ticket (401)."
                    403 -> "Forbidden: You do not own this remote desktop session (403)."
                    410 -> "Ticket or session expired (410)."
                    else -> "Failed to obtain connection ticket (HTTP ${response.code()})."
                }
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val ticket = response.body()
                ?: return@withContext Result.failure(IllegalStateException("Empty connection ticket response."))

            SecurityValidators.validateWssGatewayUrl(ticket.wsUrl).getOrElse {
                return@withContext Result.failure(it)
            }
            SecurityValidators.validateHttpsApiUrl(ticket.viewerUrl).getOrElse {
                return@withContext Result.failure(it)
            }

            if (ticket.ticket.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Server returned an empty connection ticket."))
            }
            if (ticket.expiresAtEpochMs > 0L && ticket.expiresAtEpochMs <= System.currentTimeMillis()) {
                return@withContext Result.failure(IllegalStateException("Received an already-expired connection ticket."))
            }
            Result.success(ticket)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun connectOrResumeDesktop(
        userId: String,
        serverUrl: String,
        resolution: String,
        preferredSessionId: String?,
        launchApp: String?
    ): Result<Pair<SessionDto, ConnectionTicketResponse>> {
        val sessionResult = if (!preferredSessionId.isNullOrBlank()) {
            sessionRepository.resumeSession(userId, serverUrl, preferredSessionId)
        } else {
            val current = sessionRepository.getCurrentSession(serverUrl)
            val active = current.getOrNull()
            if (active != null && active.status.uppercase() in setOf("RUNNING", "PAUSED")) {
                if (active.status.uppercase() == "PAUSED") {
                    sessionRepository.resumeSession(userId, serverUrl, active.sessionId)
                } else {
                    Result.success(active)
                }
            } else {
                sessionRepository.createSession(userId, serverUrl, resolution, launchApp)
            }
        }

        val session = sessionResult.getOrElse { return Result.failure(it) }
        val ticket = requestConnectionTicket(serverUrl, session.sessionId)
            .getOrElse { return Result.failure(it) }

        return Result.success(session to ticket)
    }
}
