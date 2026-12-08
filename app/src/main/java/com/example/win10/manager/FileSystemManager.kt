package com.example.win10.manager

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.win10.model.ClipboardOp
import com.example.win10.model.DeviceFileCategory
import com.example.win10.model.FileClipboardState
import com.example.win10.model.FileEntry
import com.example.win10.model.FileSortField
import com.example.win10.model.FileSourceKind
import com.example.win10.model.RecycleBinItem
import com.example.win10.model.SafMountInfo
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
    val deviceStorageProvider = AndroidDeviceStorageProvider(context)

    private val _safTreeUri = MutableStateFlow<String?>(null)
    val safTreeUri: StateFlow<String?> = _safTreeUri.asStateFlow()

    private val _safTreeLabel = MutableStateFlow<String?>(null)
    val safTreeLabel: StateFlow<String?> = _safTreeLabel.asStateFlow()

    private val _safMounts = MutableStateFlow<List<SafMountInfo>>(emptyList())
    val safMounts: StateFlow<List<SafMountInfo>> = _safMounts.asStateFlow()

    private val _safPermissionRevokedNotice = MutableStateFlow<String?>(null)
    val safPermissionRevokedNotice: StateFlow<String?> = _safPermissionRevokedNotice.asStateFlow()

    private val _clipboard = MutableStateFlow(FileClipboardState())
    val clipboard: StateFlow<FileClipboardState> = _clipboard.asStateFlow()

    private val _recycleBinItems = MutableStateFlow<List<RecycleBinItem>>(emptyList())
    val recycleBinItems: StateFlow<List<RecycleBinItem>> = _recycleBinItems.asStateFlow()

    private val _recentFiles = MutableStateFlow<List<FileEntry>>(emptyList())
    val recentFiles: StateFlow<List<FileEntry>> = _recentFiles.asStateFlow()

    private val _fsRevision = MutableStateFlow(0)
    val fsRevision: StateFlow<Int> = _fsRevision.asStateFlow()

    fun startObservingDeviceStorage() {
        deviceStorageProvider.startObserving {
            verifyPersistedSafPermissions()
            bumpRevision()
        }
    }

    fun stopObservingDeviceStorage() {
        deviceStorageProvider.stopObserving()
    }

    fun verifyPersistedSafPermissions(): Boolean {
        val previousMounts = _safMounts.value
        refreshPersistedSafMountsLocked()
        val currentUris = _safMounts.value.map { it.uriString }.toSet()
        val revoked = previousMounts.firstOrNull { it.uriString !in currentUris }
        val activeUri = _safTreeUri.value
        val activeRevoked = activeUri != null && !hasPersistedSafPermission(activeUri)
        if (activeRevoked) {
            val fallback = _safMounts.value.firstOrNull()
            _safTreeUri.value = fallback?.uriString
            _safTreeLabel.value = fallback?.label
        }
        if (revoked != null || activeRevoked) {
            val label = revoked?.label ?: _safTreeLabel.value ?: "Android Storage"
            _safPermissionRevokedNotice.value =
                "Storage access for '$label' was revoked or disconnected. Re-authorize via SAF to continue accessing real device files."
            bumpRevision()
            return false
        }
        return true
    }

    fun dismissRevokedNotice() {
        _safPermissionRevokedNotice.value = null
    }

    suspend fun initialize(userId: String) = withContext(Dispatchers.IO) {
        activeUserId = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "default" }
        ensureWorkspaceDirectories()
        refreshPersistedSafMountsLocked()
        val prefs = context.win10FsStore.data.first()
        val persistedUri = prefs[keySafTreeUri]
        if (persistedUri != null && hasPersistedSafPermission(persistedUri)) {
            _safTreeUri.value = persistedUri
            _safTreeLabel.value = prefs[keySafTreeLabel] ?: labelFromTreeUri(Uri.parse(persistedUri))
            _safPermissionRevokedNotice.value = null
        } else {
            if (persistedUri != null) {
                _safPermissionRevokedNotice.value =
                    "Previously authorized folder '${prefs[keySafTreeLabel] ?: "Device Storage"}' is no longer accessible. Authorize a device folder via SAF."
            }
            val firstMount = _safMounts.value.firstOrNull()
            _safTreeUri.value = firstMount?.uriString
            _safTreeLabel.value = firstMount?.label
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
    }

    suspend fun setAuthorizedSafTree(uri: Uri): Result<SafMountInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            var writable = true
            try {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: SecurityException) {
                writable = false
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val label = labelFromTreeUri(uri)
            context.win10FsStore.edit { prefs ->
                prefs[keySafTreeUri] = uri.toString()
                prefs[keySafTreeLabel] = label
            }
            _safTreeUri.value = uri.toString()
            _safTreeLabel.value = label
            _safPermissionRevokedNotice.value = null
            refreshPersistedSafMountsLocked()
            bumpRevision()
            SafMountInfo(uriString = uri.toString(), label = label, isWritable = writable)
        }
    }

    fun selectActiveSafMount(uriString: String) {
        val mount = _safMounts.value.firstOrNull { it.uriString == uriString } ?: return
        _safTreeUri.value = mount.uriString
        _safTreeLabel.value = mount.label
        bumpRevision()
    }

    fun findAuthorizedMountForDirectory(dirName: String): SafMountInfo? {
        val target = dirName.lowercase()
        return _safMounts.value.firstOrNull { mount ->
            val clean = mount.label.lowercase().trimEnd('/')
            clean == target || clean.endsWith("/$target") || clean == "internal storage"
        }
    }

    fun buildSafInitialUriHint(androidSubfolder: String?): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val docId = if (androidSubfolder.isNullOrBlank()) {
            "primary:"
        } else {
            "primary:${androidSubfolder.trim('/')}"
        }
        return runCatching {
            DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", docId)
        }.getOrNull()
    }

    private fun refreshPersistedSafMountsLocked() {
        val mounts = context.contentResolver.persistedUriPermissions
            .filter { it.isReadPermission && DocumentsContract.isTreeUri(it.uri) }
            .map { perm ->
                SafMountInfo(
                    uriString = perm.uri.toString(),
                    label = labelFromTreeUri(perm.uri),
                    isWritable = perm.isWritePermission
                )
            }
            .distinctBy { it.uriString }
        _safMounts.value = mounts
    }

    private fun labelFromTreeUri(uri: Uri): String {
        val raw = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
            ?: uri.lastPathSegment
            ?: "Android Storage"
        return when {
            raw == "primary:" -> "Internal Storage"
            raw.startsWith("primary:") -> raw.removePrefix("primary:").ifBlank { "Internal Storage" }
            raw.contains(":") -> {
                val vol = raw.substringBefore(':')
                val sub = raw.substringAfter(':')
                if (sub.isBlank()) "SD Card ($vol)" else "SD Card/$sub"
            }
            else -> raw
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
            }
            .orEmpty()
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
                        val mime = cursor.getString(mimeCol) ?: guessMimeType(name)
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
                            mimeType = if (isDir) "inode/directory" else mime,
                            sourceKind = FileSourceKind.ANDROID_SAF
                        )
                    }
                } ?: error("Storage provider returned no access for this folder.")
                results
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

    suspend fun createSafFile(
        treeUriString: String,
        parentDocumentId: String?,
        fileName: String,
        initialText: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = sanitizeFileName(fileName)
            val treeUri = Uri.parse(treeUriString)
            val docId = parentDocumentId ?: DocumentsContract.getTreeDocumentId(treeUri)
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val mime = guessMimeType(safeName)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                mime,
                safeName
            ) ?: error("Android storage provider refused to create file '$safeName'.")
            if (initialText.isNotEmpty()) {
                context.contentResolver.openOutputStream(createdUri)?.use { out ->
                    out.write(initialText.toByteArray(Charsets.UTF_8))
                }
            }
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
                FileSourceKind.MEDIA_STORE -> {
                    val uriStr = requireNotNull(entry.uriString) { "MediaStore URI missing." }
                    deviceStorageProvider.renameMediaStoreEntry(uriStr, safe).getOrThrow()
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
                    FileSourceKind.ANDROID_SAF, FileSourceKind.MEDIA_STORE -> {
                        if (!entry.isDirectory && entry.uriString != null) {
                            val srcUri = Uri.parse(entry.uriString)
                            context.contentResolver.openInputStream(srcUri)?.use { input ->
                                FileOutputStream(targetFile).use { output -> input.copyTo(output) }
                            }
                            if (clip.operation == ClipboardOp.CUT) {
                                if (entry.sourceKind == FileSourceKind.ANDROID_SAF) {
                                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, srcUri) }
                                } else {
                                    runCatching { context.contentResolver.delete(srcUri, null, null) }
                                }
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

    suspend fun pasteIntoSafDir(treeUriString: String, parentDocumentId: String?): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clip = _clipboard.value
                if (clip.entries.isEmpty()) return@runCatching 0
                val treeUri = Uri.parse(treeUriString)
                val docId = parentDocumentId ?: DocumentsContract.getTreeDocumentId(treeUri)
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                var pasted = 0

                for (entry in clip.entries) {
                    val safeName = sanitizeFileName(entry.name)
                    if (entry.isDirectory) {
                        val createdDir = DocumentsContract.createDocument(
                            context.contentResolver,
                            parentUri,
                            DocumentsContract.Document.MIME_TYPE_DIR,
                            safeName
                        ) ?: continue
                        if (entry.sourceKind == FileSourceKind.VIRTUAL_LOCAL) {
                            copyLocalDirIntoSaf(folderFile(entry.path), createdDir)
                            if (clip.operation == ClipboardOp.CUT) {
                                folderFile(entry.path).deleteRecursively()
                            }
                            pasted++
                        }
                        continue
                    }

                    val mime = entry.mimeType.ifBlank { guessMimeType(safeName) }
                    val newDocUri = DocumentsContract.createDocument(
                        context.contentResolver,
                        parentUri,
                        mime,
                        safeName
                    ) ?: continue

                    when (entry.sourceKind) {
                        FileSourceKind.VIRTUAL_LOCAL -> {
                            val src = folderFile(entry.path)
                            if (src.exists() && src.isFile) {
                                src.inputStream().use { input ->
                                    context.contentResolver.openOutputStream(newDocUri)?.use { output ->
                                        input.copyTo(output)
                                    }
                                }
                                if (clip.operation == ClipboardOp.CUT) {
                                    src.delete()
                                }
                                pasted++
                            }
                        }
                        FileSourceKind.ANDROID_SAF, FileSourceKind.MEDIA_STORE -> {
                            val srcUri = entry.uriString?.let { Uri.parse(it) } ?: continue
                            context.contentResolver.openInputStream(srcUri)?.use { input ->
                                context.contentResolver.openOutputStream(newDocUri)?.use { output ->
                                    input.copyTo(output)
                                }
                            }
                            if (clip.operation == ClipboardOp.CUT) {
                                if (entry.sourceKind == FileSourceKind.ANDROID_SAF) {
                                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, srcUri) }
                                } else {
                                    runCatching { context.contentResolver.delete(srcUri, null, null) }
                                }
                            }
                            pasted++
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

    private fun copyLocalDirIntoSaf(localDir: File, targetParentSafUri: Uri) {
        localDir.listFiles()?.forEach { child ->
            if (child.name.startsWith(".")) return@forEach
            val safe = runCatching { sanitizeFileName(child.name) }.getOrNull() ?: return@forEach
            if (child.isDirectory) {
                val subUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    targetParentSafUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    safe
                ) ?: return@forEach
                copyLocalDirIntoSaf(child, subUri)
            } else {
                val fileUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    targetParentSafUri,
                    guessMimeType(safe),
                    safe
                ) ?: return@forEach
                child.inputStream().use { input ->
                    context.contentResolver.openOutputStream(fileUri)?.use { output ->
                        input.copyTo(output)
                    }
                }
            }
        }
    }

    suspend fun deleteEntry(entry: FileEntry, permanentWorkspaceDelete: Boolean = false): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                when (entry.sourceKind) {
                    FileSourceKind.VIRTUAL_LOCAL -> {
                        val src = folderFile(entry.path)
                        if (!src.exists()) return@runCatching
                        if (permanentWorkspaceDelete) {
                            src.deleteRecursively()
                        } else {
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
                        }
                        refreshRecentFilesLocked()
                    }
                    FileSourceKind.ANDROID_SAF -> {
                        val uri = Uri.parse(requireNotNull(entry.uriString))
                        val deleted = DocumentsContract.deleteDocument(context.contentResolver, uri)
                        require(deleted) { "Android storage provider refused to delete '${entry.name}'." }
                    }
                    FileSourceKind.MEDIA_STORE -> {
                        val uriStr = requireNotNull(entry.uriString) { "MediaStore URI missing." }
                        deviceStorageProvider.deleteMediaStoreEntry(uriStr).getOrThrow()
                    }
                }
                bumpRevision()
            }
        }

    fun resolveShareableUri(entry: FileEntry): Uri {
        return when (entry.sourceKind) {
            FileSourceKind.ANDROID_SAF, FileSourceKind.MEDIA_STORE -> Uri.parse(requireNotNull(entry.uriString))
            FileSourceKind.VIRTUAL_LOCAL -> {
                val file = folderFile(entry.path)
                require(file.exists()) { "File not found." }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
        }
    }

    fun openEntryWithAndroidApp(entry: FileEntry): Result<Unit> = runCatching {
        require(!entry.isDirectory) { "Select a file to open in an external Android app." }
        val targetUri = resolveShareableUri(entry)
        val mime = entry.mimeType.takeIf { it.isNotBlank() && it != "application/octet-stream" }
            ?: guessMimeType(entry.name)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(targetUri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(Intent.createChooser(viewIntent, "Open ${entry.name}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: ActivityNotFoundException) {
            error("No installed Android application can open '${entry.name}' ($mime).")
        }
    }

    fun shareEntries(entries: List<FileEntry>): Result<Unit> = runCatching {
        val files = entries.filter { !it.isDirectory }
        require(files.isNotEmpty()) { "Select at least one file to share." }
        val uris = ArrayList(files.map { resolveShareableUri(it) })
        val intent = if (uris.size == 1) {
            val single = files.first()
            val mime = single.mimeType.takeIf { it.isNotBlank() } ?: guessMimeType(single.name)
            Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uris.first())
                putExtra(Intent.EXTRA_SUBJECT, single.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        val chooser = Intent.createChooser(intent, "Share ${files.size} file(s)").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    /**
     * Lists REAL Android device files for a category (Pictures, Videos, Music, Documents,
     * Downloads, APKs & Archives) by querying real MediaStore + all authorized SAF folders.
     * Never generates fake files or placeholder entries.
     */
    suspend fun listDeviceCategory(category: DeviceFileCategory): List<FileEntry> = withContext(Dispatchers.IO) {
        verifyPersistedSafPermissions()
        val combined = mutableListOf<FileEntry>()
        combined += deviceStorageProvider.queryCategory(category)

        // Also scan all authorized SAF folders for real files matching this category
        val mounts = _safMounts.value
        for (mount in mounts) {
            val isDownloadMount = mount.label.contains("Download", ignoreCase = true)
            val safItems = collectSafFilesMatchingCategory(
                treeUriString = mount.uriString,
                category = category,
                includeAllInDownloadsMount = category == DeviceFileCategory.DOWNLOADS && isDownloadMount,
                maxDepth = 3,
                maxItems = 250
            )
            combined += safItems
        }

        // For Downloads/Documents, also include any real files saved by COREX apps (e.g., Notepad/Paint/Downloads)
        val localSubfolder = when (category) {
            DeviceFileCategory.DOWNLOADS -> "Downloads"
            DeviceFileCategory.DOCUMENTS -> "Documents"
            DeviceFileCategory.PICTURES -> "Pictures"
            DeviceFileCategory.MUSIC -> "Music"
            DeviceFileCategory.VIDEOS -> "Videos"
            DeviceFileCategory.APKS_AND_ARCHIVES -> "Downloads"
        }
        val localRealFiles = listVirtualDirectory(localSubfolder).filter { entry ->
            !entry.isDirectory && AndroidDeviceStorageProvider.matchesCategory(entry.name, entry.mimeType, category)
        }
        combined += localRealFiles

        combined.distinctBy { entry ->
            // Prefer SAF/MediaStore real device URI deduplicated by name + size
            "${entry.name.lowercase()}:${entry.sizeBytes}"
        }
    }

    suspend fun listRecentDeviceFiles(): List<FileEntry> = withContext(Dispatchers.IO) {
        verifyPersistedSafPermissions()
        val mediaRecent = deviceStorageProvider.queryRecentMedia(limit = 30)
        val safRecent = mutableListOf<FileEntry>()
        _safMounts.value.take(3).forEach { mount ->
            safRecent += listSafDirectory(mount.uriString, null).getOrNull().orEmpty().filter { !it.isDirectory }
        }
        (mediaRecent + safRecent + _recentFiles.value)
            .distinctBy { "${it.name.lowercase()}:${it.sizeBytes}" }
            .sortedByDescending { it.lastModifiedMs }
            .take(35)
    }

    suspend fun searchAllDeviceFiles(query: String): List<FileEntry> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val mediaHits = deviceStorageProvider.searchMediaStore(q, limit = 50)
        val safHits = mutableListOf<FileEntry>()
        for (mount in _safMounts.value) {
            if (safHits.size >= 60) break
            safHits += searchSafDirectory(mount.uriString, q, maxDepth = 3)
        }
        val workspaceHits = searchVirtualFiles(q)
        (safHits + mediaHits + workspaceHits).distinctBy { "${it.name.lowercase()}:${it.sizeBytes}:${it.isDirectory}" }
    }

    private suspend fun collectSafFilesMatchingCategory(
        treeUriString: String,
        category: DeviceFileCategory,
        includeAllInDownloadsMount: Boolean,
        maxDepth: Int,
        maxItems: Int
    ): List<FileEntry> {
        val result = mutableListOf<FileEntry>()
        suspend fun walk(parentDocId: String?, depth: Int) {
            if (depth > maxDepth || result.size >= maxItems) return
            val children = listSafDirectory(treeUriString, parentDocId).getOrNull().orEmpty()
            for (item in children) {
                if (result.size >= maxItems) return
                if (item.isDirectory) {
                    if (depth < maxDepth) walk(item.path, depth + 1)
                } else if (includeAllInDownloadsMount ||
                    AndroidDeviceStorageProvider.matchesCategory(item.name, item.mimeType, category)
                ) {
                    result += item
                }
            }
        }
        walk(null, 0)
        return result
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

    suspend fun importUriToVirtualFolder(
        sourceUri: Uri,
        destRelativeFolder: String,
        preferredName: String? = null
    ): Result<FileEntry> = withContext(Dispatchers.IO) {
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

    suspend fun saveCustomWallpaperCopy(sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val wpDir = File(context.filesDir, "win10_wallpapers").apply { mkdirs() }
            val rawName = queryDisplayName(sourceUri) ?: "wallpaper.jpg"
            val ext = rawName.substringAfterLast('.', "jpg").lowercase()
                .takeIf { it in setOf("jpg", "jpeg", "png", "webp") } ?: "jpg"
            val outFile = File(wpDir, "desktop_wallpaper_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            } ?: error("Unable to read selected image from device storage.")
            // Clean up older wallpaper copies to keep storage lean
            wpDir.listFiles()?.filter { it != outFile }?.forEach { it.delete() }
            Uri.fromFile(outFile).toString()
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

    suspend fun searchSafDirectory(
        treeUriString: String,
        query: String,
        maxDepth: Int = 3
    ): List<FileEntry> = withContext(Dispatchers.IO) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return@withContext emptyList()
        val found = mutableListOf<FileEntry>()
        suspend fun walk(parentDocId: String?, depth: Int) {
            if (depth > maxDepth || found.size >= 80) return
            val children = listSafDirectory(treeUriString, parentDocId).getOrNull().orEmpty()
            for (item in children) {
                if (item.name.lowercase().contains(q)) {
                    found += item
                    if (found.size >= 80) return
                }
                if (item.isDirectory && depth < maxDepth) {
                    walk(item.path, depth + 1)
                }
            }
        }
        walk(null, 0)
        found
    }

    fun getStorageVolumes(): List<StorageVolumeInfo> {
        val volumes = mutableListOf<StorageVolumeInfo>()

        // 1. Real Android Internal Storage (StatFs on /data)
        val internalStat = StatFs(Environment.getDataDirectory().path)
        volumes += StorageVolumeInfo(
            label = "Internal Storage",
            mountLabel = "Android Internal Storage",
            totalBytes = internalStat.totalBytes,
            freeBytes = internalStat.availableBytes,
            isRealAndroidStorage = true,
            isRemovableSd = false,
            pathOrUri = _safTreeUri.value.orEmpty()
        )

        // 2. Real Removable SD Card (only if physically mounted & accessible)
        val extDirs = context.getExternalFilesDirs(null).filterNotNull()
        extDirs.drop(1).forEachIndexed { idx, dir ->
            val removable = runCatching { Environment.isExternalStorageRemovable(dir) }.getOrDefault(false)
            val mounted = runCatching { Environment.getExternalStorageState(dir) == Environment.MEDIA_MOUNTED }.getOrDefault(false)
            if (removable && mounted && dir.exists()) {
                runCatching {
                    val sdStat = StatFs(dir.path)
                    volumes += StorageVolumeInfo(
                        label = if (idx == 0) "SD Card" else "SD Card ${idx + 1}",
                        mountLabel = "Removable External Storage",
                        totalBytes = sdStat.totalBytes,
                        freeBytes = sdStat.availableBytes,
                        isRealAndroidStorage = true,
                        isRemovableSd = true,
                        pathOrUri = dir.absolutePath
                    )
                }
            }
        }

        // 3. Each Authorized Android SAF Folder Mount
        _safMounts.value.forEach { mount ->
            volumes += StorageVolumeInfo(
                label = mount.label,
                mountLabel = if (mount.isWritable) "Authorized Android Folder (Read/Write)" else "Authorized Android Folder (Read-only)",
                totalBytes = internalStat.totalBytes,
                freeBytes = internalStat.availableBytes,
                isRealAndroidStorage = true,
                isRemovableSd = mount.label.startsWith("SD Card"),
                pathOrUri = mount.uriString
            )
        }

        return volumes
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
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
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
        val ANDROID_COMMON_DIRECTORIES = listOf(
            "Download",
            "Documents",
            "Pictures",
            "DCIM",
            "Movies",
            "Music"
        )

        fun sortEntries(
            entries: List<FileEntry>,
            field: FileSortField,
            ascending: Boolean
        ): List<FileEntry> {
            val baseComparator: Comparator<FileEntry> = when (field) {
                FileSortField.NAME -> compareBy { it.name.lowercase() }
                FileSortField.DATE -> compareBy { it.lastModifiedMs }
                FileSortField.SIZE -> compareBy { it.sizeBytes }
                FileSortField.TYPE -> compareBy<FileEntry> {
                    if (it.isDirectory) "" else it.name.substringAfterLast('.', "").lowercase()
                }.thenBy { it.name.lowercase() }
            }
            val directional = if (ascending) baseComparator else baseComparator.reversed()
            return entries.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.then(directional))
        }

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
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                "mp3", "wav", "ogg", "m4a" -> "audio/*"
                "mp4", "mkv", "webm" -> "video/*"
                "pdf" -> "application/pdf"
                "zip", "rar", "7z", "tar", "gz" -> "application/zip"
                "apk" -> "application/vnd.android.package-archive"
                else -> runCatching { MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) }.getOrNull()
                    ?: "application/octet-stream"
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
