package com.example.data.remote

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException

/**
 * Streams a SAF ContentResolver [Uri] directly to an OkHttp request body while reporting byte progress.
 */
class ProgressUriRequestBody(
    private val contentResolver: ContentResolver,
    private val uri: Uri,
    private val mimeType: String,
    private val totalBytes: Long,
    private val onProgress: (bytesWritten: Long, totalBytes: Long) -> Unit
) : RequestBody() {

    override fun contentType(): MediaType? =
        mimeType.toMediaTypeOrNull() ?: "application/octet-stream".toMediaTypeOrNull()

    override fun contentLength(): Long = if (totalBytes > 0L) totalBytes else -1L

    override fun writeTo(sink: BufferedSink) {
        val stream = contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open selected file for reading.")
        stream.use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var uploaded = 0L
            while (true) {
                if (Thread.currentThread().isInterrupted) {
                    throw IOException("Upload cancelled.")
                }
                val read = input.read(buffer)
                if (read == -1) break
                sink.write(buffer, 0, read)
                uploaded += read
                onProgress(uploaded, totalBytes.coerceAtLeast(uploaded))
            }
            sink.flush()
        }
    }
}
