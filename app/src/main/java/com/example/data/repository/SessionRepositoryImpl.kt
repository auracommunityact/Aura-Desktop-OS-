package com.example.data.repository

import android.util.Log
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.remote.RemoteApiClientFactory
import com.example.domain.model.CreateSessionRequest
import com.example.domain.model.RemoteSessionStatus
import com.example.domain.model.ServerStatusResponse
import com.example.domain.model.SessionDto
import com.example.domain.model.SessionRecord
import com.example.domain.repository.SessionRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "SessionRepo"

class SessionRepositoryImpl(
    private val apiFactory: RemoteApiClientFactory,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) : SessionRepository {

    override fun observeRecentSessions(userId: String): Flow<List<SessionRecord>> = flow {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before observing sessions.")
        check(uid == userId) { "Refusing cross-user session history read." }
        val collectionRef = db.collection("users").document(uid).collection("sessions")
        emitAll(
            collectionRef
                .orderBy("startedAtEpochMs", Query.Direction.DESCENDING)
                .limit(15)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SessionRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, collectionRef.path)
                    }
                    throw error
                }
        )
    }

    override suspend fun checkServerStatus(serverUrl: String): Result<ServerStatusResponse> =
        withContext(Dispatchers.IO) {
            try {
                val api = apiFactory.createApi(serverUrl).getOrElse { return@withContext Result.failure(it) }
                val startMs = System.currentTimeMillis()
                val response = api.getServerStatus()
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                if (response.isSuccessful) {
                    val body = response.body()
                        ?: return@withContext Result.failure(IllegalStateException("Server returned an empty status payload."))
                    val withMeasuredLatency = if (body.latencyMs <= 0L) body.copy(latencyMs = elapsed) else body
                    Result.success(withMeasuredLatency)
                } else {
                    Result.failure(IllegalStateException(mapHttpError(response.code(), "server status check")))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Server status check failed", e)
                Result.failure(IllegalStateException(e.localizedMessage ?: "Unable to reach remote Ubuntu control server."))
            }
        }

    override suspend fun createSession(
        userId: String,
        serverUrl: String,
        resolution: String,
        launchApp: String?
    ): Result<SessionDto> = withContext(Dispatchers.IO) {
        try {
            val api = apiFactory.createApi(serverUrl).getOrElse { return@withContext Result.failure(it) }
            val response = api.createSession(
                CreateSessionRequest(
                    resolution = resolution,
                    desktopEnvironment = "XFCE4",
                    launchApp = launchApp
                )
            )
            if (response.isSuccessful) {
                val session = response.body()
                    ?: return@withContext Result.failure(IllegalStateException("Server created session without payload."))
                upsertSessionRecord(userId, session)
                Result.success(session)
            } else {
                Result.failure(IllegalStateException(mapHttpError(response.code(), "create desktop session")))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "createSession failed", e)
            Result.failure(e)
        }
    }

    override suspend fun getCurrentSession(serverUrl: String): Result<SessionDto?> =
        withContext(Dispatchers.IO) {
            try {
                val api = apiFactory.createApi(serverUrl).getOrElse { return@withContext Result.failure(it) }
                val response = api.getCurrentSession()
                when {
                    response.isSuccessful -> Result.success(response.body())
                    response.code() == 404 -> Result.success(null)
                    else -> Result.failure(IllegalStateException(mapHttpError(response.code(), "fetch current session")))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun getSession(serverUrl: String, sessionId: String): Result<SessionDto> =
        withContext(Dispatchers.IO) {
            try {
                val api = apiFactory.createApi(serverUrl).getOrElse { return@withContext Result.failure(it) }
                val response = api.getSession(sessionId)
                if (response.isSuccessful) {
                    val session = response.body()
                        ?: return@withContext Result.failure(IllegalStateException("Session response body empty."))
                    Result.success(session)
                } else {
                    Result.failure(IllegalStateException(mapHttpError(response.code(), "fetch session")))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun resumeSession(
        userId: String,
        serverUrl: String,
        sessionId: String
    ): Result<SessionDto> = withContext(Dispatchers.IO) {
        try {
            val api = apiFactory.createApi(serverUrl).getOrElse { return@withContext Result.failure(it) }
            val response = api.resumeSession(sessionId)
            if (response.isSuccessful) {
                val session = response.body()
                    ?: return@withContext Result.failure(IllegalStateException("Resume response body empty."))
                upsertSessionRecord(userId, session)
                Result.success(session)
            } else {
                Result.failure(IllegalStateException(mapHttpError(response.code(), "resume desktop session")))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun stopSession(
        userId: String,
        serverUrl: String,
        sessionId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val api = apiFactory.createApi(serverUrl).getOrElse { return@withContext Result.failure(it) }
            val response = api.stopSession(sessionId)
            if (response.isSuccessful) {
                markSessionStoppedInFirestore(userId, sessionId)
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException(mapHttpError(response.code(), "stop session")))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun upsertSessionRecord(userId: String, session: SessionDto) {
        val uid = auth.currentUser?.uid ?: return
        if (uid != userId) return
        val docId = sanitizeFirestoreDocId(session.sessionId)
        val path = "users/$uid/sessions/$docId"
        try {
            val docRef = db.collection("users").document(uid).collection("sessions").document(docId)
            val existing = docRef.get().await()
            val mappedStatus = RemoteSessionStatus.fromRaw(session.status.uppercase()).name
            if (!existing.exists()) {
                val record = SessionRecord(
                    userId = uid,
                    remoteSessionId = session.sessionId.take(128),
                    serverNode = session.serverNode,
                    desktopEnv = session.desktopEnvironment,
                    resolution = session.resolution,
                    status = mappedStatus,
                    lastLatencyMs = session.latencyMs.coerceIn(0L, 60000L),
                    startedAtEpochMs = if (session.startedAtEpochMs > 0L) session.startedAtEpochMs else System.currentTimeMillis()
                )
                docRef.set(record.toCreateMap()).await()
            } else if (existing.getString("status") != RemoteSessionStatus.STOPPED.name) {
                docRef.update(
                    mapOf(
                        "status" to mappedStatus,
                        "resolution" to session.resolution.take(32),
                        "lastLatencyMs" to session.latencyMs.coerceIn(0L, 60000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    private suspend fun markSessionStoppedInFirestore(userId: String, sessionId: String) {
        val uid = auth.currentUser?.uid ?: return
        if (uid != userId) return
        val docId = sanitizeFirestoreDocId(sessionId)
        val path = "users/$uid/sessions/$docId"
        try {
            val docRef = db.collection("users").document(uid).collection("sessions").document(docId)
            val existing = docRef.get().await()
            if (existing.exists() && existing.getString("status") != RemoteSessionStatus.STOPPED.name) {
                docRef.update(
                    mapOf(
                        "status" to RemoteSessionStatus.STOPPED.name,
                        "endedAtEpochMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    private fun sanitizeFirestoreDocId(rawId: String): String {
        val cleaned = rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "session_${System.currentTimeMillis()}" }
    }

    private fun mapHttpError(code: Int, action: String): String = when (code) {
        401 -> "Authentication rejected while attempting to $action (HTTP 401)."
        403 -> "Permission denied for $action (HTTP 403)."
        404 -> "Resource not found on Ubuntu control server (HTTP 404)."
        409 -> "Session conflict encountered while trying to $action (HTTP 409)."
        410 -> "Connection ticket expired. Request a new ticket (HTTP 410)."
        429 -> "Rate limit reached on control API (HTTP 429)."
        in 500..599 -> "Remote Ubuntu server error during $action (HTTP $code)."
        else -> "Control API returned HTTP $code during $action."
    }
}
