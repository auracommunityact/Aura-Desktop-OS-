package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.remote.ProgressUriRequestBody
import com.example.data.remote.RemoteApiClientFactory
import com.example.domain.model.DownloadTicketRequest
import com.example.domain.model.RemoteFilesResponse
import com.example.domain.model.TransferDirection
import com.example.domain.model.TransferRecord
import com.example.domain.model.TransferStatus
import com.example.domain.model.UploadTicketRequest
import com.example.domain.repository.RemoteFileRepository
import com.example.security.SecurityValidators
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.Request

class RemoteFileRepositoryImpl(
    private val context: Context,
    private val apiFactory: RemoteApiClientFactory,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) : RemoteFileRepository {

    override fun observeTransferHistory(userId: String): Flow<List<TransferRecord>> = flow {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before observing transfers.")
        check(uid == userId) { "Refusing cross-user transfer history read." }
        val collectionRef = db.collection("users").document(uid).collection("transfers")
        emitAll(
            collectionRef
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TransferRecord::class.java,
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

    override suspend fun listFiles(serverUrl: String, path: String): Result<RemoteFilesResponse> =
        withContext(Dispatchers.IO) {
            try {
                val safePath = SecurityValidators.validateRemoteDirectoryPath(path)
                    .getOrElse { return@withContext Result.failure(it) }
                val api = apiFactory.createApi(serverUrl).getOrElse { return@withContext Result.failure(it) }
                val response = api.listFiles(safePath)
                if (response.isSuccessful) {
                    val body = response.body()
                        ?: return@withContext Result.failure(IllegalStateException("Empty directory response from server."))
                    Result.success(body)
                } else {
                    val message = when (response.code()) {
                        401 -> "Unauthorized to browse remote files (401)."
                        403 -> "Permission denied for remote directory (403)."
                        404 -> "Remote directory not found (404)."
                        else -> "Unable to list files (HTTP ${response.code()})."
                    }
                    Result.failure(IllegalStateException(message))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun uploadFile(
        userId: String,
        serverUrl: String,
        targetDirPath: String,
        sourceUri: Uri,
        onProgress: (bytesWritten: Long, totalBytes: Long) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var fileName = "upload.bin"
        var fileSize = 0L
        var mimeType = "application/octet-stream"

        try {
            val safeDir = SecurityValidators.validateRemoteDirectoryPath(targetDirPath)
                .getOrElse { return@withContext Result.failure(it) }

            resolver.query(sourceUri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                    }
                }
            mimeType = resolver.getType(sourceUri) ?: mimeType

            fileName = SecurityValidators.validateRemoteFileName(fileName)
                .getOrElse { return@withContext Result.failure(it) }

            if (fileSize <= 0L) {
                fileSize = resolver.openAssetFileDescriptor(sourceUri, "r")?.use { it.length } ?: 0L
            }
            if (fileSize <= 0L) {
                return@withContext Result.failure(IllegalArgumentException("Cannot upload an empty or unreadable file."))
            }

            val api = apiFactory.createApi(serverUrl).getOrElse { return@withContext Result.failure(it) }
            val ticketRes = api.createUploadTicket(
                UploadTicketRequest(
                    targetPath = safeDir,
                    fileName = fileName,
                    sizeBytes = fileSize,
                    mimeType = mimeType
                )
            )
            if (!ticketRes.isSuccessful) {
                val msg = when (ticketRes.code()) {
                    413 -> "File exceeds remote storage quota or maximum upload limit (413)."
                    403 -> "Upload permission denied (403)."
                    else -> "Failed to obtain upload ticket (HTTP ${ticketRes.code()})."
                }
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val ticket = ticketRes.body()
                ?: return@withContext Result.failure(IllegalStateException("Empty upload ticket response."))
            if (fileSize > ticket.maxFileSizeBytes) {
                return@withContext Result.failure(
                    IllegalArgumentException("File exceeds server maximum upload size (${ticket.maxFileSizeBytes / (1024 * 1024)} MB).")
                )
            }
            val safeUploadUrl = SecurityValidators.validateHttpsApiUrl(ticket.uploadUrl)
                .getOrElse { return@withContext Result.failure(it) }

            val requestBody = ProgressUriRequestBody(
                contentResolver = resolver,
                uri = sourceUri,
                mimeType = mimeType,
                totalBytes = fileSize,
                onProgress = onProgress
            )
            val request = Request.Builder()
                .url(safeUploadUrl)
                .header("X-Transfer-Ticket", ticket.ticket)
                .put(requestBody)
                .build()

            val call = apiFactory.okHttpClient.newCall(request)
            currentCoroutineContext().ensureActive()
            val response = call.execute()
            response.use { res ->
                if (!res.isSuccessful) {
                    recordTransfer(userId, fileName, TransferDirection.UPLOAD, fileSize, mimeType, TransferStatus.FAILED)
                    return@withContext Result.failure(IllegalStateException("Upload rejected by server (HTTP ${res.code})."))
                }
            }
            recordTransfer(userId, fileName, TransferDirection.UPLOAD, fileSize, mimeType, TransferStatus.COMPLETED)
            Result.success(Unit)
        } catch (e: CancellationException) {
            recordTransfer(userId, fileName, TransferDirection.UPLOAD, fileSize, mimeType, TransferStatus.CANCELLED)
            throw e
        } catch (e: Exception) {
            recordTransfer(userId, fileName, TransferDirection.UPLOAD, fileSize, mimeType, TransferStatus.FAILED)
            Result.failure(e)
        }
    }

    override suspend fun downloadFile(
        userId: String,
        serverUrl: String,
        remotePath: String,
        destinationUri: Uri,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        var fileName = remotePath.substringAfterLast('/')
        var fileSize = 0L
        var mimeType = "application/octet-stream"

        try {
            val safePath = SecurityValidators.validateRemoteDirectoryPath(remotePath)
                .getOrElse { return@withContext Result.failure(it) }
            val api = apiFactory.createApi(serverUrl).getOrElse { return@withContext Result.failure(it) }
            val ticketRes = api.createDownloadTicket(DownloadTicketRequest(remotePath = safePath))
            if (!ticketRes.isSuccessful) {
                val msg = when (ticketRes.code()) {
                    403 -> "Download permission denied (403)."
                    404 -> "Remote file not found (404)."
                    else -> "Failed to acquire download ticket (HTTP ${ticketRes.code()})."
                }
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val ticket = ticketRes.body()
                ?: return@withContext Result.failure(IllegalStateException("Empty download ticket response."))
            fileName = SecurityValidators.validateRemoteFileName(ticket.fileName).getOrDefault(fileName)
            fileSize = ticket.sizeBytes
            mimeType = ticket.mimeType

            val safeDownloadUrl = SecurityValidators.validateHttpsApiUrl(ticket.downloadUrl)
                .getOrElse { return@withContext Result.failure(it) }

            val request = Request.Builder()
                .url(safeDownloadUrl)
                .header("X-Transfer-Ticket", ticket.ticket)
                .get()
                .build()

            val response = apiFactory.okHttpClient.newCall(request).execute()
            response.use { res ->
                if (!res.isSuccessful) {
                    recordTransfer(userId, fileName, TransferDirection.DOWNLOAD, fileSize, mimeType, TransferStatus.FAILED)
                    return@withContext Result.failure(IllegalStateException("Download failed (HTTP ${res.code})."))
                }
                val body = res.body ?: return@withContext Result.failure(IllegalStateException("Empty file stream."))
                val total = if (body.contentLength() > 0L) body.contentLength() else fileSize

                val outStream = context.contentResolver.openOutputStream(destinationUri)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to write to selected Android destination."))

                outStream.use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var copied = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            copied += read
                            onProgress(copied, total.coerceAtLeast(copied))
                        }
                        output.flush()
                        fileSize = copied
                    }
                }
            }
            recordTransfer(userId, fileName, TransferDirection.DOWNLOAD, fileSize, mimeType, TransferStatus.COMPLETED)
            Result.success(Unit)
        } catch (e: CancellationException) {
            recordTransfer(userId, fileName, TransferDirection.DOWNLOAD, fileSize, mimeType, TransferStatus.CANCELLED)
            throw e
        } catch (e: Exception) {
            recordTransfer(userId, fileName, TransferDirection.DOWNLOAD, fileSize, mimeType, TransferStatus.FAILED)
            Result.failure(e)
        }
    }

    private suspend fun recordTransfer(
        userId: String,
        fileName: String,
        direction: TransferDirection,
        sizeBytes: Long,
        mimeType: String,
        status: TransferStatus
    ) {
        val uid = auth.currentUser?.uid ?: return
        if (uid != userId) return
        val docRef = db.collection("users").document(uid).collection("transfers").document()
        try {
            val record = TransferRecord(
                userId = uid,
                fileName = fileName.take(255),
                direction = direction.name,
                sizeBytes = sizeBytes.coerceAtLeast(0L),
                mimeType = mimeType.take(128),
                status = status.name
            )
            docRef.set(record.toCreateMap()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
        }
    }
}
