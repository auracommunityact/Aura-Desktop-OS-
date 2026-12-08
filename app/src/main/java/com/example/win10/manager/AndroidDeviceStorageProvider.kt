package com.example.win10.manager

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.example.win10.model.DeviceFileCategory
import com.example.win10.model.FileEntry
import com.example.win10.model.FileSourceKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream

/**
 * Real Android Device Storage Provider using MediaStore + ContentResolver + ContentObserver.
 *
 * Strictly obeys Android Scoped Storage and Google Play policies:
 * - Zero broad storage permissions required.
 * - Queries real MediaStore collections (Images, Video, Audio, Downloads, Files) directly.
 * - Observes live MediaStore changes so external deletes, renames, moves, and downloads
 *   are immediately reflected in COREX File Explorer, Photos, and Media Player.
 * - Never generates fake files, sample images, or placeholder folders.
 */
class AndroidDeviceStorageProvider(private val context: Context) {

    private var observer: ContentObserver? = null

    fun startObserving(onChange: () -> Unit) {
        if (observer != null) return
        val handler = Handler(Looper.getMainLooper())
        var lastNotifiedMs = 0L
        val obs = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                val now = System.currentTimeMillis()
                if (now - lastNotifiedMs >= 350L) {
                    lastNotifiedMs = now
                    onChange()
                }
            }
        }
        val uris = buildList {
            add(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            add(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            add(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
            add(MediaStore.Files.getContentUri("external"))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
            }
        }
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.registerContentObserver(uri, true, obs)
            }
        }
        observer = obs
    }

    fun stopObserving() {
        observer?.let { obs ->
            runCatching { context.contentResolver.unregisterContentObserver(obs) }
        }
        observer = null
    }

    suspend fun queryCategory(category: DeviceFileCategory): List<FileEntry> = withContext(Dispatchers.IO) {
        when (category) {
            DeviceFileCategory.PICTURES -> queryMediaCollection(
                collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                defaultMime = "image/jpeg"
            )
            DeviceFileCategory.VIDEOS -> queryMediaCollection(
                collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                defaultMime = "video/mp4"
            )
            DeviceFileCategory.MUSIC -> queryMediaCollection(
                collectionUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                defaultMime = "audio/mpeg"
            )
            DeviceFileCategory.DOWNLOADS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    queryMediaCollection(
                        collectionUri = MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        defaultMime = "application/octet-stream"
                    )
                } else {
                    queryFilesFiltered { name, relPath, _ ->
                        relPath.contains("Download", ignoreCase = true) || name.isNotBlank()
                    }.filter { it.relativeLocation.contains("Download", ignoreCase = true) }
                }
            }
            DeviceFileCategory.DOCUMENTS -> queryFilesFiltered { name, _, mime ->
                matchesCategory(name, mime, DeviceFileCategory.DOCUMENTS)
            }
            DeviceFileCategory.APKS_AND_ARCHIVES -> queryFilesFiltered { name, _, mime ->
                matchesCategory(name, mime, DeviceFileCategory.APKS_AND_ARCHIVES)
            }
        }
    }

    suspend fun queryRecentMedia(limit: Int = 25): List<FileEntry> = withContext(Dispatchers.IO) {
        val combined = buildList {
            addAll(queryMediaCollection(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/jpeg", limit = 12))
            addAll(queryMediaCollection(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "video/mp4", limit = 8))
            addAll(queryMediaCollection(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, "audio/mpeg", limit = 8))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                addAll(queryMediaCollection(MediaStore.Downloads.EXTERNAL_CONTENT_URI, "application/octet-stream", limit = 12))
            }
        }
        combined
            .distinctBy { it.uriString ?: it.id }
            .sortedByDescending { it.lastModifiedMs }
            .take(limit)
    }

    suspend fun searchMediaStore(query: String, limit: Int = 60): List<FileEntry> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val results = mutableListOf<FileEntry>()
        val collections = buildList {
            add(MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "image/jpeg")
            add(MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "video/mp4")
            add(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "audio/mpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Downloads.EXTERNAL_CONTENT_URI to "application/octet-stream")
            }
            add(MediaStore.Files.getContentUri("external") to "application/octet-stream")
        }
        for ((uri, fallbackMime) in collections) {
            if (results.size >= limit) break
            val found = queryMediaCollection(
                collectionUri = uri,
                defaultMime = fallbackMime,
                selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
                selectionArgs = arrayOf("%$q%"),
                limit = limit - results.size
            )
            results += found
        }
        results.distinctBy { it.uriString ?: it.id }.take(limit)
    }

    /**
     * Writes a real downloaded file directly into Android's public MediaStore Downloads collection (API 29+).
     * Returns the created content:// Uri string, or null if unsupported/failed.
     */
    suspend fun saveToPublicDownloads(
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            require(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "MediaStore.Downloads requires Android 10+"
            }
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Android MediaStore refused to create download entry.")
            try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    writer(out)
                } ?: error("Unable to open MediaStore download output stream.")
                val finalizeValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(itemUri, finalizeValues, null, null)
                itemUri
            } catch (t: Throwable) {
                runCatching { resolver.delete(itemUri, null, null) }
                throw t
            }
        }
    }

    suspend fun renameMediaStoreEntry(uriString: String, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, newName)
            }
            val updated = context.contentResolver.update(uri, values, null, null)
            require(updated > 0) {
                "Android Scoped Storage denied renaming this external media item. Authorize its parent folder via SAF to edit external files."
            }
        }
    }

    suspend fun deleteMediaStoreEntry(uriString: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            val deleted = context.contentResolver.delete(uri, null, null)
            require(deleted > 0) {
                "Android Scoped Storage denied deleting this external media item. Authorize its parent folder via SAF to modify external files."
            }
        }
    }

    fun openInputStream(uriString: String): InputStream? {
        return runCatching { context.contentResolver.openInputStream(Uri.parse(uriString)) }.getOrNull()
    }

    private fun queryFilesFiltered(
        predicate: (name: String, relPath: String, mime: String) -> Boolean
    ): List<FileEntry> {
        return queryMediaCollection(
            collectionUri = MediaStore.Files.getContentUri("external"),
            defaultMime = "application/octet-stream",
            limit = 400
        ).filter { entry ->
            !entry.isDirectory && predicate(entry.name, entry.relativeLocation, entry.mimeType)
        }
    }

    private fun queryMediaCollection(
        collectionUri: Uri,
        defaultMime: String,
        selection: String? = null,
        selectionArgs: Array<String>? = null,
        limit: Int = 250
    ): List<FileEntry> {
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.RELATIVE_PATH)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        val items = mutableListOf<FileEntry>()
        runCatching {
            context.contentResolver.query(collectionUri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val modCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext() && items.size < limit) {
                    if (idCol < 0 || nameCol < 0) continue
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol)?.takeIf { it.isNotBlank() } ?: continue
                    val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                    val modSeconds = if (modCol >= 0 && !cursor.isNull(modCol)) cursor.getLong(modCol) else 0L
                    val rawMime = if (mimeCol >= 0 && !cursor.isNull(mimeCol)) cursor.getString(mimeCol) else null
                    val mime = rawMime?.takeIf { it.isNotBlank() }
                        ?: FileSystemManager.guessMimeType(name).ifBlank { defaultMime }
                    val relPath = if (relCol >= 0 && !cursor.isNull(relCol)) {
                        cursor.getString(relCol).orEmpty().trimEnd('/')
                    } else ""
                    val contentUri = ContentUris.withAppendedId(collectionUri, id)
                    items += FileEntry(
                        id = "ms:${collectionUri.lastPathSegment}:$id",
                        name = name,
                        path = if (relPath.isNotBlank()) "$relPath/$name" else name,
                        uriString = contentUri.toString(),
                        isDirectory = false,
                        sizeBytes = size,
                        lastModifiedMs = if (modSeconds > 10_000_000_000L) modSeconds else modSeconds * 1000L,
                        mimeType = mime,
                        sourceKind = FileSourceKind.MEDIA_STORE,
                        relativeLocation = relPath
                    )
                }
            }
        }
        return items
    }

    companion object {
        private val DOC_EXTENSIONS = setOf(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "txt", "md", "rtf", "csv", "json", "xml", "log", "odt", "ods"
        )
        private val ARCHIVE_AND_APK_EXTENSIONS = setOf(
            "apk", "apks", "xapk", "zip", "rar", "7z", "tar", "gz", "bz2", "xz"
        )
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
        private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "m4v")
        private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "m4a", "flac", "aac", "opus")

        fun matchesCategory(name: String, mimeType: String, category: DeviceFileCategory): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            val mime = mimeType.lowercase()
            return when (category) {
                DeviceFileCategory.PICTURES -> mime.startsWith("image/") || ext in IMAGE_EXTENSIONS
                DeviceFileCategory.VIDEOS -> mime.startsWith("video/") || ext in VIDEO_EXTENSIONS
                DeviceFileCategory.MUSIC -> mime.startsWith("audio/") || ext in AUDIO_EXTENSIONS
                DeviceFileCategory.DOCUMENTS -> mime.startsWith("text/") ||
                    mime == "application/pdf" ||
                    mime.contains("word") ||
                    mime.contains("spreadsheet") ||
                    mime.contains("presentation") ||
                    ext in DOC_EXTENSIONS
                DeviceFileCategory.APKS_AND_ARCHIVES -> mime == "application/vnd.android.package-archive" ||
                    mime.contains("zip") ||
                    mime.contains("rar") ||
                    mime.contains("compressed") ||
                    ext in ARCHIVE_AND_APK_EXTENSIONS
                DeviceFileCategory.DOWNLOADS -> true
            }
        }
    }
}
