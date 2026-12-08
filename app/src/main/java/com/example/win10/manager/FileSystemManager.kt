package com.example.win10.manager

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.win10.model.ClipboardOp
import com.example.win10.model.FileClipboardState
import com.example.win10.model.FileEntry
import com.example.win10.model.FileSourceKind
import com.example.win10.model.RecycleBinItem
import com.example.win10.model.StorageVolumeInfo
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private val Context.win10FsStore by preferencesDataStore(name = "win10_filesystem")

class FileSystemManager(private val context: Context) {
    private val keySafTreeUri = stringPreferencesKey("saf_tree_uri")
    private val keySafTreeLabel = stringPreferencesKey("saf_tree_label")

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val recycleListType = Types.newParameterizedType(List::class.java, RecycleBinItem::class.java)
    private val recycleAdapter = moshi.adapter<List<RecycleBinItem>>(recycleListType)

    private var activeUserId: String = "default"

    private val _safTreeUri = MutableStateFlow<String?>(null)
    val safTreeUri: StateFlow<String?> = _safTreeUri.asStateFlow()

    private val _safTreeLabel = MutableStateFlow<String?>(null)
    val safTreeLabel: StateFlow<String?> = _safTreeLabel.asStateFlow()

    private val _clipboard = MutableStateFlow(FileClipboardState())
    val clipboard: StateFlow<FileClipboardState> = _clipboard.asStateFlow()

    private val _recycleBinItems = MutableStateFlow<List<RecycleBinItem>>(emptyList())
    val recycleBinItems: StateFlow<List<RecycleBinItem>> = _recycleBinItems.asStateFlow()

    private val _recentFiles = MutableStateFlow<List<FileEntry>>(emptyList())
    val recentFiles: StateFlow<List<FileEntry>> = _recentFiles.asStateFlow()

    private val _fsRevision = MutableStateFlow(0)
    val fsRevision: StateFlow<Int> = _fsRevision.asStateFlow()

    suspend fun initialize(userId: String) = withContext(Dispatchers.IO) {
        activeUserId = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "default" }
        ensureWorkspaceDirectories()
        val prefs = context.win10FsStore.data.first()
        val persistedUri = prefs[keySafTreeUri]
        if (persistedUri != null && hasPersistedSafPermission(persistedUri)) {
            _safTreeUri.value = persistedUri
            _safTreeLabel.value = prefs[keySafTreeLabel] ?: "Authorized Android Folder"
        } else {
            _safTreeUri.value = null
            _safTreeLabel.value = null
        }
        loadRecycleBinLocked()
        refreshRecentFilesLocked()
    }

    fun workspaceRoot(): File = File(context.filesDir, "win10_workspace/$activeUserId")

    fun folderFile(relativePath: String): File {
        val root = workspaceRoot().canonicalFile
        val clean = relativePath.trim().trimStart('/')
        val candidate = if (clean.isEmpty()) root else File(root, clean).canonicalFile
        require(candidate.path == root.path || candidate.path.startsWith(root.path + File.separator)) {
            "Access denied: path outside user workspace."
        }
        return candidate
    }

    private fun trashDir(): File = File(workspaceRoot(), ".recycle_bin").apply { mkdirs() }
    private fun trashMetaFile(): File = File(trashDir(), "index.json")

    private fun ensureWorkspaceDirectories() {
        val root = workspaceRoot()
        listOf("Desktop", "Documents", "Downloads", "Pictures", "Music", "Videos", ".recycle_bin")
            .forEach { File(root, it).mkdirs() }

        val readme = File(root, "Documents/Welcome_to_Aura_Desktop_OS.txt")
        if (!readme.exists()) {
            readme.writeText(
                """
                Welcome to Aura Desktop OS — Windows 10 PC Simulator
                ====================================================
                
                This folder lives in your private local virtual workspace on Android.
                
                - Create, edit, rename, copy, move, and delete files here or in Notepad / Text Editor / Paint.
                - To browse real files from your Android device, click "Connect Android Folder (SAF)" inside File Explorer.
                - Deleted workspace files are moved to Recycle Bin so you can restore them anytime.
                """.trimIndent()
            )
        }
    }

    suspend fun setAuthorizedSafTree(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: SecurityException) {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val label = uri.lastPathSegment?.substringAfterLast(':')?.ifBlank { "Authorized Folder" }
                ?: "Authorized Folder"
            context.win10FsStore.edit { prefs ->
                prefs[keySafTreeUri] = uri.toString()
                prefs[keySafTreeLabel] = label
            }
            _safTreeUri.value = uri.toString()
            _safTreeLabel.value = label
            bumpRevision()
        }
    }

    private fun hasPersistedSafPermission(uriString: String): Boolean {
        return context.contentResolver.persistedUriPermissions.any {
            it.uri.toString() == uriString && it.isReadPermission
        }
    }

    suspend fun listVirtualDirectory(relativePath: String): List<FileEntry> = withContext(Dispatchers.IO) {
        val dir = folderFile(relativePath)
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
        val rootPath = workspaceRoot().canonicalPath
        dir.listFiles()
            ?.filterNot { it.name.startsWith(".") }
            ?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            ?.map { file ->
                val rel = file.canonicalPath.removePrefix(rootPath).trimStart(File.separatorChar)
                FileEntry(
                    id = "v:$rel",
                    name = file.name,
                    path = rel,
                    uriString = null,
                    isDirectory = file.isDirectory,
                    sizeBytes = if (file.isDirectory) countChildren(file) else file.length(),
                    lastModifiedMs = file.lastModified(),
                    mimeType = if (file.isDirectory) "inode/directory" else guessMimeType(file.name),
                    sourceKind = FileSourceKind.VIRTUAL_LOCAL
                )
            }.orEmpty()
    }

    suspend fun listSafDirectory(treeUriString: String, parentDocumentId: String? = null): Result<List<FileEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val docId = parentDocumentId ?: DocumentsContract.getTreeDocumentId(treeUri)
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                )
                val results = mutableListOf<FileEntry>()
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    while (cursor.moveToNext()) {
                        val childDocId = cursor.getString(idCol) ?: continue
                        val name = cursor.getString(nameCol) ?: childDocId
                        val mime = cursor.getString(mimeCol) ?: "application/octet-stream"
                        val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                        val mod = if (modCol >= 0 && !cursor.isNull(modCol)) cursor.getLong(modCol) else 0L
                        val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                        val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
                        results += FileEntry(
                            id = "saf:$childDocId",
                            name = name,
                            path = childDocId,
                            uriString = childUri.toString(),
                            isDirectory = isDir,
                            sizeBytes = size,
                            lastModifiedMs = mod,
                            mimeType = mime,
                            sourceKind = FileSourceKind.ANDROID_SAF
                        )
                    }
                }
                results.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
            }
        }

    suspend fun createVirtualFolder(parentRelativePath: String, folderName: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = sanitizeFileName(folderName)
                val parent = folderFile(parentRelativePath)
                val target = File(parent, safeName)
                require(!target.exists()) { "A file or folder named '$safeName' already exists." }
                require(target.mkdirs()) { "Failed to create folder '$safeName'." }
                bumpRevision()
                val rel = target.canonicalPath.removePrefix(workspaceRoot().canonicalPath).trimStart(File.separatorChar)
                FileEntry(
                    id = "v:$rel",
                    name = safeName,
                    path = rel,
                    isDirectory = true,
                    sizeBytes = 0L,
                    lastModifiedMs = target.lastModified(),
                    mimeType = "inode/directory",
                    sourceKind = FileSourceKind.VIRTUAL_LOCAL
                )
            }
        }

    suspend fun createSafFolder(treeUriString: String, parentDocumentId: String?, folderName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = sanitizeFileName(folderName)
                val treeUri = Uri.parse(treeUriString)
                val docId = parentDocumentId ?: DocumentsContract.getTreeDocumentId(treeUri)
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                val created = DocumentsContract.createDocument(
                    context.contentResolver,
                    parentUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    safeName
                )
                requireNotNull(created) { "Android storage provider refused to create folder '$safeName'." }
                bumpRevision()
            }
        }

    suspend fun writeVirtualTextFile(relativePath: String, content: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = folderFile(relativePath)
                target.parentFile?.mkdirs()
                target.writeText(content)
                refreshRecentFilesLocked()
                bumpRevision()
                val rel = target.canonicalPath.removePrefix(workspaceRoot().canonicalPath).trimStart(File.separatorChar)
                FileEntry(
                    id = "v:$rel",
                    name = target.name,
                    path = rel,
                    isDirectory = false,
                    sizeBytes = target.length(),
                    lastModifiedMs = target.lastModified(),
                    mimeType = guessMimeType(target.name),
                    sourceKind = FileSourceKind.VIRTUAL_LOCAL
                )
            }
        }

    suspend fun writeVirtualBytes(relativePath: String, bytes: ByteArray): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = folderFile(relativePath)
                target.parentFile?.mkdirs()
                FileOutputStream(target).use { it.write(bytes) }
                refreshRecentFilesLocked()
                bumpRevision()
                val rel = target.canonicalPath.removePrefix(workspaceRoot().canonicalPath).trimStart(File.separatorChar)
                FileEntry(
                    id = "v:$rel",
                    name = target.name,
                    path = rel,
                    isDirectory = false,
                    sizeBytes = target.length(),
                    lastModifiedMs = target.lastModified(),
                    mimeType = guessMimeType(target.name),
                    sourceKind = FileSourceKind.VIRTUAL_LOCAL
                )
            }
        }

    suspend fun readVirtualTextFile(relativePath: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = folderFile(relativePath)
            require(file.exists() && file.isFile) { "File not found: $relativePath" }
            file.readText()
        }
    }

    suspend fun readSafTextFile(uriString: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Unable to open authorized file stream.")
        }
    }

    suspend fun renameEntry(entry: FileEntry, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safe = sanitizeFileName(newName)
            when (entry.sourceKind) {
                FileSourceKind.VIRTUAL_LOCAL -> {
                    val src = folderFile(entry.path)
                    val dst = File(src.parentFile, safe)
                    require(!dst.exists()) { "Destination '$safe' already exists." }
                    require(src.renameTo(dst)) { "Could not rename '${entry.name}'." }
                    refreshRecentFilesLocked()
                }
                FileSourceKind.ANDROID_SAF -> {
                    val docUri = Uri.parse(requireNotNull(entry.uriString))
                    val renamed = DocumentsContract.renameDocument(context.contentResolver, docUri, safe)
                    requireNotNull(renamed) { "Android storage provider did not allow renaming '${entry.name}'." }
                }
            }
            bumpRevision()
        }
    }

    fun setClipboard(entries: List<FileEntry>, op: ClipboardOp) {
        _clipboard.value = FileClipboardState(entries = entries, operation = op)
    }

    suspend fun pasteIntoVirtualDir(destRelativePath: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val clip = _clipboard.value
            if (clip.entries.isEmpty()) return@runCatching 0
            val destDir = folderFile(destRelativePath)
            require(destDir.exists() && destDir.isDirectory) { "Destination folder does not exist." }
            var pasted = 0
            for (entry in clip.entries) {
                val targetFile = uniqueTargetFile(destDir, entry.name)
                when (entry.sourceKind) {
                    FileSourceKind.VIRTUAL_LOCAL -> {
                        val src = folderFile(entry.path)
                        if (src.exists()) {
                            if (src.isDirectory) {
                                src.copyRecursively(targetFile, overwrite = false)
                            } else {
                                src.copyTo(targetFile, overwrite = false)
                            }
                            if (clip.operation == ClipboardOp.CUT) {
                                src.deleteRecursively()
                            }
                            pasted++
                        }
                    }
                    FileSourceKind.ANDROID_SAF -> {
                        if (!entry.isDirectory && entry.uriString != null) {
                            context.contentResolver.openInputStream(Uri.parse(entry.uriString))?.use { input ->
                                FileOutputStream(targetFile).use { output -> input.copyTo(output) }
                            }
                            pasted++
                        }
                    }
                }
            }
            if (clip.operation == ClipboardOp.CUT) {
                _clipboard.value = FileClipboardState()
            }
            refreshRecentFilesLocked()
            bumpRevision()
            pasted
        }
    }

    suspend fun deleteEntry(entry: FileEntry): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            when (entry.sourceKind) {
                FileSourceKind.VIRTUAL_LOCAL -> {
                    val src = folderFile(entry.path)
                    if (!src.exists()) return@runCatching
                    val trashId = UUID.randomUUID().toString()
                    val trashName = "${trashId}_${src.name}"
                    val dst = File(trashDir(), trashName)
                    val size = if (src.isDirectory) directorySizeBytes(src) else src.length()
                    if (!src.renameTo(dst)) {
                        src.copyRecursively(dst, overwrite = true)
                        src.deleteRecursively()
                    }
                    val item = RecycleBinItem(
                        id = trashId,
                        originalName = entry.name,
                        originalPath = entry.path,
                        trashFileName = trashName,
                        isDirectory = entry.isDirectory,
                        sizeBytes = size
                    )
                    val next = listOf(item) + _recycleBinItems.value
                    saveRecycleBinLocked(next)
                    refreshRecentFilesLocked()
                }
                FileSourceKind.ANDROID_SAF -> {
                    val uri = Uri.parse(requireNotNull(entry.uriString))
                    val deleted = DocumentsContract.deleteDocument(context.contentResolver, uri)
                    require(deleted) { "Android storage provider refused to delete '${entry.name}'." }
                }
            }
            bumpRevision()
        }
    }

    suspend fun restoreFromRecycleBin(itemId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val item = _recycleBinItems.value.firstOrNull { it.id == itemId }
                ?: error("Recycle Bin item not found.")
            val trashed = File(trashDir(), item.trashFileName)
            val originalTarget = folderFile(item.originalPath)
            originalTarget.parentFile?.mkdirs()
            val finalTarget = if (originalTarget.exists()) {
                uniqueTargetFile(originalTarget.parentFile!!, item.originalName)
            } else {
                originalTarget
            }
            if (trashed.exists()) {
                if (!trashed.renameTo(finalTarget)) {
                    trashed.copyRecursively(finalTarget, overwrite = true)
                    trashed.deleteRecursively()
                }
            }
            saveRecycleBinLocked(_recycleBinItems.value.filterNot { it.id == itemId })
            refreshRecentFilesLocked()
            bumpRevision()
        }
    }

    suspend fun permanentlyDeleteRecycleItem(itemId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val item = _recycleBinItems.value.firstOrNull { it.id == itemId } ?: return@runCatching
            File(trashDir(), item.trashFileName).deleteRecursively()
            saveRecycleBinLocked(_recycleBinItems.value.filterNot { it.id == itemId })
            bumpRevision()
        }
    }

    suspend fun emptyRecycleBin(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            _recycleBinItems.value.forEach { item ->
                File(trashDir(), item.trashFileName).deleteRecursively()
            }
            saveRecycleBinLocked(emptyList())
            bumpRevision()
        }
    }

    suspend fun importUriToVirtualFolder(sourceUri: Uri, destRelativeFolder: String, preferredName: String? = null): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val destDir = folderFile(destRelativeFolder)
                destDir.mkdirs()
                val rawName = preferredName ?: queryDisplayName(sourceUri) ?: "imported_${System.currentTimeMillis()}"
                val safe = sanitizeFileName(rawName)
                val target = uniqueTargetFile(destDir, safe)
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                } ?: error("Could not read selected Android file.")
                refreshRecentFilesLocked()
                bumpRevision()
                val rel = target.canonicalPath.removePrefix(workspaceRoot().canonicalPath).trimStart(File.separatorChar)
                FileEntry(
                    id = "v:$rel",
                    name = target.name,
                    path = rel,
                    isDirectory = false,
                    sizeBytes = target.length(),
                    lastModifiedMs = target.lastModified(),
                    mimeType = guessMimeType(target.name),
                    sourceKind = FileSourceKind.VIRTUAL_LOCAL
                )
            }
        }

    suspend fun searchVirtualFiles(query: String): List<FileEntry> = withContext(Dispatchers.IO) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return@withContext emptyList()
        val root = workspaceRoot().canonicalFile
        val rootPath = root.path
        root.walkTopDown()
            .filter { !it.path.contains("${File.separator}.recycle_bin") && it != root }
            .filter { it.name.lowercase().contains(q) }
            .take(80)
            .map { file ->
                val rel = file.canonicalPath.removePrefix(rootPath).trimStart(File.separatorChar)
                FileEntry(
                    id = "v:$rel",
                    name = file.name,
                    path = rel,
                    isDirectory = file.isDirectory,
                    sizeBytes = if (file.isDirectory) 0L else file.length(),
                    lastModifiedMs = file.lastModified(),
                    mimeType = if (file.isDirectory) "inode/directory" else guessMimeType(file.name),
                    sourceKind = FileSourceKind.VIRTUAL_LOCAL
                )
            }
            .toList()
    }

    fun getStorageVolumes(): List<StorageVolumeInfo> {
        val dataDir = Environment.getDataDirectory()
        val stat = StatFs(dataDir.path)
        val total = stat.totalBytes
        val free = stat.availableBytes
        val list = mutableListOf(
            StorageVolumeInfo(
                label = "Android Internal Storage",
                mountLabel = "Local Storage (Android)",
                totalBytes = total,
                freeBytes = free,
                isRealAndroidStorage = true,
                pathOrUri = ""
            ),
            StorageVolumeInfo(
                label = "Aura Virtual Workspace",
                mountLabel = "App Sandbox (Virtual)",
                totalBytes = total,
                freeBytes = free,
                isRealAndroidStorage = false,
                pathOrUri = ""
            )
        )
        _safTreeUri.value?.let { uri ->
            list += StorageVolumeInfo(
                label = _safTreeLabel.value ?: "Authorized Android Folder",
                mountLabel = "SAF Authorized Volume",
                totalBytes = total,
                freeBytes = free,
                isRealAndroidStorage = true,
                pathOrUri = uri
            )
        }
        return list
    }

    private fun loadRecycleBinLocked() {
        val meta = trashMetaFile()
        if (!meta.exists()) {
            _recycleBinItems.value = emptyList()
            return
        }
        val parsed = runCatching { recycleAdapter.fromJson(meta.readText()) }.getOrNull().orEmpty()
        _recycleBinItems.value = parsed.filter { File(trashDir(), it.trashFileName).exists() }
    }

    private fun saveRecycleBinLocked(items: List<RecycleBinItem>) {
        _recycleBinItems.value = items
        trashMetaFile().writeText(recycleAdapter.toJson(items))
    }

    private fun refreshRecentFilesLocked() {
        val root = workspaceRoot().canonicalFile
        val rootPath = root.path
        val recents = root.walkTopDown()
            .filter { it.isFile && !it.path.contains("${File.separator}.recycle_bin") }
            .sortedByDescending { it.lastModified() }
            .take(15)
            .map { file ->
                val rel = file.canonicalPath.removePrefix(rootPath).trimStart(File.separatorChar)
                FileEntry(
                    id = "v:$rel",
                    name = file.name,
                    path = rel,
                    isDirectory = false,
                    sizeBytes = file.length(),
                    lastModifiedMs = file.lastModified(),
                    mimeType = guessMimeType(file.name),
                    sourceKind = FileSourceKind.VIRTUAL_LOCAL
                )
            }
            .toList()
        _recentFiles.value = recents
    }

    private fun bumpRevision() {
        _fsRevision.value = _fsRevision.value + 1
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(
            uri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    private fun uniqueTargetFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($counter)$ext")
            counter++
        }
        return candidate
    }

    private fun countChildren(dir: File): Long = dir.listFiles()?.count { !it.name.startsWith(".") }?.toLong() ?: 0L

    private fun directorySizeBytes(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    companion object {
        fun sanitizeFileName(raw: String): String {
            val cleaned = raw.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
            require(cleaned.isNotBlank() && cleaned != "." && cleaned != "..") {
                "Invalid file or folder name."
            }
            return cleaned
        }

        fun guessMimeType(fileName: String): String {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "txt", "md", "log", "json", "kt", "java", "py", "xml", "html", "css", "js", "sh" -> "text/plain"
                "png" -> "image/png"
                "jpg", "jpeg", "webp" -> "image/jpeg"
                "mp3", "wav", "ogg", "m4a" -> "audio/*"
                "mp4", "mkv", "webm" -> "video/*"
                "pdf" -> "application/pdf"
                else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
            }
        }

        fun formatBytes(bytes: Long): String {
            if (bytes < 1024L) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format("%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024.0) return String.format("%.1f MB", mb)
            return String.format("%.2f GB", mb / 1024.0)
        }
    }
}
