package com.example.vault.data

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.BlackholeDatabase
import com.example.data.local.DownloadedVideoEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

enum class VaultStorageMode {
    INTERNAL,
    PHONE_DOWNLOADS,
    SAF_EXTERNAL,
}

enum class VaultCategory {
    PHOTOS,
    VIDEOS,
    FILES,
}

enum class VaultTransferStage {
    PREPARING,
    MOVING,
    FINALIZING,
    COMPLETED,
}

data class VaultMediaMetadata(
    val originalName: String,
    val mimeType: String,
    val originalSizeBytes: Long,
)

data class VaultTransferProgress(
    val fraction: Float,
    val bytesProcessed: Long,
    val totalBytes: Long,
    val stage: VaultTransferStage,
    val metadata: VaultMediaMetadata,
    val originalDeleted: Boolean = false,
    val recoverableDeleteSender: IntentSender? = null,
    val resolvedOriginalPath: String? = null,
    val resolvedMediaUris: List<String> = emptyList(),
)

data class VaultFileEntry(
    val id: String,
    val fileName: String,
    val displayTitle: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val uriString: String,
    val localFilePath: String? = null,
    val isSafExternal: Boolean,
    val mimeType: String = "video/mp4",
    val category: VaultCategory = VaultCategory.VIDEOS,
    val isEncrypted: Boolean = true,
)

data class PendingOriginalDeletion(
    val uriString: String,
    val filePath: String?,
    val displayName: String,
    val category: VaultCategory,
    val resolvedMediaUris: List<String> = emptyList(),
)

internal data class OriginalDeleteResult(
    val deleted: Boolean,
    val recoverableSender: IntentSender? = null,
    val resolvedPath: String? = null,
    val resolvedMediaUris: List<Uri> = emptyList(),
)

class SafVaultRepository(
    context: Context,
    val cipher: VaultCipher = VaultCipher(context.applicationContext),
) {

    internal val appContext = context.applicationContext
    internal val prefsLock = Any()

    @Volatile
    internal var cachedPrefs: SharedPreferences? = null

    internal fun getPrefs(): SharedPreferences {
        cachedPrefs?.let { return it }
        return synchronized(prefsLock) {
            cachedPrefs?.let { return it }
            appContext.getSharedPreferences(VAULT_PREFS_NAME, Context.MODE_PRIVATE).also {
                cachedPrefs = it
            }
        }
    }

    internal val internalVaultDir: File
        get() = File(appContext.filesDir, INTERNAL_VAULT_FOLDER).apply {
            ensureProtectedDir(this)
        }

    @Suppress("DEPRECATION")
    internal val hiddenExternalVaultDir: File
        get() = File(Environment.getExternalStorageDirectory(), HIDDEN_EXTERNAL_VAULT_FOLDER)

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasMediaReadAccess(): Boolean {
        if (hasAllFilesAccess()) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                return true
            }
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.READ_MEDIA_IMAGES,
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.READ_MEDIA_VIDEO,
                ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.READ_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun buildMediaStoreDeleteSender(uris: List<Uri>): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val canonicalMediaUris = uris.flatMap { uri ->
            val resolvedFile = resolveLocalFileFromUri(uri)
            val meta = runCatching { resolveSourceMetadata(uri, VaultCategory.VIDEOS) }.getOrNull()
            resolveDeletableMediaStoreUris(uri, resolvedFile, meta)
        }.distinct()

        if (canonicalMediaUris.isEmpty()) return null
        return runCatching {
            MediaStore.createDeleteRequest(appContext.contentResolver, canonicalMediaUris).intentSender
        }.getOrNull()
    }

    suspend fun forceDeletePendingOriginal(item: PendingOriginalDeletion): Boolean =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(item.uriString)
            val resolvedFile = item.filePath?.let(::File)?.takeIf { it.exists() }
                ?: resolveLocalFileFromUri(uri)
            val extraMeta = VaultMediaMetadata(
                originalName = item.displayName,
                mimeType = inferMimeFromFileName(item.displayName) ?: "video/mp4",
                originalSizeBytes = resolvedFile?.length() ?: 0L,
            )
            deleteOriginalSource(uri, resolvedFile, extraMeta).deleted
        }

    suspend fun cleanupMediaStoreAfterSystemDelete(uris: List<Uri>) = withContext(Dispatchers.IO) {
        val pathsToClean = LinkedHashSet<String>()
        for (uri in uris) {
            val resolvedFile = resolveLocalFileFromUri(uri)
            if (resolvedFile != null) {
                expandPathAliases(resolvedFile.absolutePath).forEach { pathsToClean.add(it) }
            }
            cleanupMatchingBlackholeDownloads(uri, resolvedFile, null)
        }
        for (path in pathsToClean) {
            if (!File(path).exists()) {
                deleteMediaStoreRowsByPath(path)
            }
        }
        val missingPaths = pathsToClean.filter { !File(it).exists() }
        if (missingPaths.isNotEmpty()) {
            scanDeletedPathsAndWait(missingPaths)
        }
        notifyMediaStoreChanged()
    }

    suspend fun isMediaOriginalGone(uriString: String, filePath: String?): Boolean =
        withContext(Dispatchers.IO) {
            if (!filePath.isNullOrBlank() && File(filePath).exists()) {
                return@withContext false
            }
            val uri = Uri.parse(uriString)
            val resolvedFile = resolveLocalFileFromUri(uri)
            if (resolvedFile != null && resolvedFile.exists()) {
                return@withContext false
            }
            val canonicalUris = resolveDeletableMediaStoreUris(uri, resolvedFile, null)
            !hasRemainingMediaStoreEntry(canonicalUris, filePath ?: resolvedFile?.absolutePath)
        }

    internal fun ensureProtectedDir(dir: File) {
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val nomedia = File(dir, NOMEDIA_FILE_NAME)
        if (!nomedia.exists()) {
            runCatching { nomedia.createNewFile() }
        }
    }

    internal fun getSafTreeUriBlocking(): Uri? {
        val raw = getPrefs().getString(KEY_SAF_TREE_URI, null) ?: return null
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val hasPersistedPerm = runCatching {
            appContext.contentResolver.persistedUriPermissions.any { perm ->
                perm.uri == uri && perm.isReadPermission && perm.isWritePermission
            }
        }.getOrDefault(false)
        val doc = runCatching { DocumentFile.fromTreeUri(appContext, uri) }.getOrNull()
        val writable = runCatching { doc != null && doc.exists() && doc.canWrite() }.getOrDefault(false)
        if (!writable && !hasPersistedPerm) {
            return null
        }
        return if (writable) uri else null
    }

    internal fun getActiveStorageModeBlocking(): VaultStorageMode {
        val raw = getPrefs().getString(KEY_STORAGE_MODE, VaultStorageMode.INTERNAL.name)
        val stored = runCatching { VaultStorageMode.valueOf(raw ?: VaultStorageMode.INTERNAL.name) }
            .getOrDefault(VaultStorageMode.INTERNAL)
        return when (stored) {
            VaultStorageMode.SAF_EXTERNAL -> {
                if (getSafTreeUriBlocking() != null) VaultStorageMode.SAF_EXTERNAL else VaultStorageMode.INTERNAL
            }
            VaultStorageMode.PHONE_DOWNLOADS -> {
                if (hasAllFilesAccess()) VaultStorageMode.PHONE_DOWNLOADS else VaultStorageMode.INTERNAL
            }
            VaultStorageMode.INTERNAL -> VaultStorageMode.INTERNAL
        }
    }

    suspend fun getActiveStorageMode(): VaultStorageMode = withContext(Dispatchers.IO) {
        getActiveStorageModeBlocking()
    }

    suspend fun getStorageDisplayLabel(): String = withContext(Dispatchers.IO) {
        when (getActiveStorageModeBlocking()) {
            VaultStorageMode.SAF_EXTERNAL -> {
                val uri = getSafTreeUriBlocking()
                val docName = uri?.let {
                    runCatching { DocumentFile.fromTreeUri(appContext, it)?.name }.getOrNull()
                }.orEmpty()
                if (docName.isNotBlank()) {
                    "Encrypted SAF folder: $docName (.bhlock)"
                } else {
                    "Encrypted SAF folder (.bhlock)"
                }
            }
            VaultStorageMode.PHONE_DOWNLOADS -> {
                "Hidden encrypted phone Vault ($HIDDEN_EXTERNAL_VAULT_FOLDER)"
            }
            VaultStorageMode.INTERNAL -> {
                "Isolated encrypted app Vault (AES-256)"
            }
        }
    }

    suspend fun persistSafTreeUri(treeUri: Uri): Boolean = withContext(Dispatchers.IO) {
        val bothFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val tookBoth = runCatching {
            appContext.contentResolver.takePersistableUriPermission(treeUri, bothFlags)
        }.isSuccess
        if (!tookBoth) {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        val doc = runCatching { DocumentFile.fromTreeUri(appContext, treeUri) }.getOrNull()
        val writable = runCatching { doc != null && doc.exists() && doc.canWrite() }.getOrDefault(false)
        if (!writable) {
            return@withContext false
        }
        if (doc != null && doc.findFile(NOMEDIA_FILE_NAME) == null) {
            runCatching { doc.createFile("application/octet-stream", NOMEDIA_FILE_NAME) }
        }
        getPrefs().edit()
            .putString(KEY_SAF_TREE_URI, treeUri.toString())
            .putString(KEY_STORAGE_MODE, VaultStorageMode.SAF_EXTERNAL.name)
            .apply()
        true
    }

    suspend fun activatePhoneDownloadsVault(): Boolean = withContext(Dispatchers.IO) {
        if (!hasAllFilesAccess()) {
            return@withContext false
        }
        ensureProtectedDir(hiddenExternalVaultDir)
        getPrefs().edit()
            .putString(KEY_STORAGE_MODE, VaultStorageMode.PHONE_DOWNLOADS.name)
            .apply()
        true
    }

    suspend fun revertToInternalVaultStorage() = withContext(Dispatchers.IO) {
        getPrefs().edit()
            .remove(KEY_SAF_TREE_URI)
            .putString(KEY_STORAGE_MODE, VaultStorageMode.INTERNAL.name)
            .apply()
    }

    suspend fun listVaultEntries(): List<VaultFileEntry> = withContext(Dispatchers.IO) {
        when (getActiveStorageModeBlocking()) {
            VaultStorageMode.SAF_EXTERNAL -> {
                val safUri = getSafTreeUriBlocking()
                if (safUri != null) {
                    val tree = runCatching { DocumentFile.fromTreeUri(appContext, safUri) }.getOrNull()
                    if (tree != null && runCatching { tree.exists() }.getOrDefault(false)) {
                        val files = runCatching { tree.listFiles() }.getOrDefault(emptyArray())
                        files.filter { it.name?.endsWith(STAGING_SUFFIX, ignoreCase = true) == true }
                            .forEach { runCatching { it.delete() } }

                        return@withContext files
                            .filter { doc ->
                                val name = doc.name.orEmpty()
                                doc.isFile &&
                                    name.isNotBlank() &&
                                    !name.equals(NOMEDIA_FILE_NAME, ignoreCase = true) &&
                                    !name.startsWith(".") &&
                                    !name.endsWith(STAGING_SUFFIX, ignoreCase = true) &&
                                    !name.endsWith(LEGACY_ENCRYPTED_EXT, ignoreCase = true)
                            }
                            .mapNotNull { doc -> buildSafVaultEntry(doc) }
                            .sortedByDescending { it.lastModifiedMs }
                    }
                }
            }

            VaultStorageMode.PHONE_DOWNLOADS -> {
                if (hasAllFilesAccess()) {
                    val dir = hiddenExternalVaultDir.apply { ensureProtectedDir(this) }
                    return@withContext listDirectoryEntries(dir, isExternalFlag = true)
                }
            }

            VaultStorageMode.INTERNAL -> Unit
        }

        val dir = internalVaultDir
        listDirectoryEntries(dir, isExternalFlag = false)
    }

    internal fun buildSafVaultEntry(doc: DocumentFile): VaultFileEntry? {
        val rawName = doc.name ?: return null
        val header = if (rawName.endsWith(VaultCipher.ENCRYPTED_VAULT_EXT, ignoreCase = true)) {
            cipher.readHeader(doc.uri)
        } else {
            null
        }

        val displayTitle = header?.metadata?.n ?: rawName
        val mime = header?.metadata?.m?.takeIf { it.isNotBlank() }
            ?: doc.type?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
            ?: inferMimeFromFileName(displayTitle)
            ?: "application/octet-stream"
        val category = header?.category ?: classifyCategory(displayTitle, mime)
        val sizeBytes = header?.plaintextSize?.takeIf { it > 0L } ?: doc.length()

        return VaultFileEntry(
            id = doc.uri.toString().hashCode().toString(),
            fileName = rawName,
            displayTitle = displayTitle,
            sizeBytes = sizeBytes,
            lastModifiedMs = doc.lastModified(),
            uriString = doc.uri.toString(),
            localFilePath = null,
            isSafExternal = true,
            mimeType = mime,
            category = category,
            isEncrypted = header != null,
        )
    }

    internal fun listDirectoryEntries(
        dir: File,
        isExternalFlag: Boolean,
    ): List<VaultFileEntry> {
        ensureProtectedDir(dir)
        dir.listFiles()?.filter { it.name.endsWith(STAGING_SUFFIX, ignoreCase = true) }
            ?.forEach { runCatching { it.delete() } }

        return (dir.listFiles()?.toList() ?: emptyList())
            .filter { file ->
                file.isFile &&
                    !file.name.equals(NOMEDIA_FILE_NAME, ignoreCase = true) &&
                    !file.name.startsWith(".") &&
                    !file.name.endsWith(STAGING_SUFFIX, ignoreCase = true) &&
                    !file.name.endsWith(LEGACY_ENCRYPTED_EXT, ignoreCase = true)
            }
            .map { file ->
                val header = cipher.readHeader(file)
                val displayTitle = header?.metadata?.n ?: file.name
                val mime = header?.metadata?.m?.takeIf { it.isNotBlank() }
                    ?: inferMimeFromFileName(displayTitle)
                    ?: "application/octet-stream"
                val category = header?.category ?: classifyCategory(displayTitle, mime)
                val sizeBytes = header?.plaintextSize?.takeIf { it > 0L } ?: file.length()
                VaultFileEntry(
                    id = file.absolutePath.hashCode().toString(),
                    fileName = file.name,
                    displayTitle = displayTitle,
                    sizeBytes = sizeBytes,
                    lastModifiedMs = file.lastModified(),
                    uriString = Uri.fromFile(file).toString(),
                    localFilePath = file.absolutePath,
                    isSafExternal = isExternalFlag,
                    mimeType = mime,
                    category = category,
                    isEncrypted = header != null,
                )
            }
            .sortedByDescending { it.lastModifiedMs }
    }

    fun moveMediaToVault(
        sourceUri: Uri,
        fallbackCategory: VaultCategory = VaultCategory.VIDEOS,
        deleteOriginal: Boolean = true,
    ): Flow<VaultTransferProgress> = channelFlow {
        val meta = resolveSourceMetadata(sourceUri, fallbackCategory)
        val sanitizedOriginalName = sanitizeTargetFileName(meta.originalName, fallbackCategory)
        val resolvedCategory = classifyCategory(sanitizedOriginalName, meta.mimeType)
        val totalBytes = meta.originalSizeBytes.coerceAtLeast(1L)
        val sourceFile = resolveLocalFileFromUri(sourceUri)

        send(
            VaultTransferProgress(
                fraction = 0.04f,
                bytesProcessed = 0L,
                totalBytes = totalBytes,
                stage = VaultTransferStage.PREPARING,
                metadata = meta.copy(originalName = sanitizedOriginalName),
                resolvedOriginalPath = sourceFile?.absolutePath,
            ),
        )

        val encryptedFileName = generateEncryptedVaultFileName()
        val activeMode = getActiveStorageModeBlocking()

        val inputStream: InputStream = if (sourceFile != null && sourceFile.exists() && sourceFile.canRead()) {
            sourceFile.inputStream()
        } else {
            appContext.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("Unable to read selected file from device.")
        }

        var commitAction: suspend (Long) -> Unit = {}
        var cleanupAction: suspend () -> Unit = {}
        val outStream: OutputStream

        when {
            activeMode == VaultStorageMode.SAF_EXTERNAL -> {
                val safUri = getSafTreeUriBlocking()
                    ?: run {
                        runCatching { inputStream.close() }
                        throw IllegalStateException("External folder (SAF) is unavailable.")
                    }
                val tree = DocumentFile.fromTreeUri(appContext, safUri)
                    ?: run {
                        runCatching { inputStream.close() }
                        throw IllegalStateException("External folder (SAF) is unavailable.")
                    }
                val stagingName = "$encryptedFileName$STAGING_SUFFIX"
                val stagingDoc = tree.createFile("application/octet-stream", stagingName)
                    ?: run {
                        runCatching { inputStream.close() }
                        throw IllegalStateException("Unable to create encrypted file in selected folder.")
                    }
                outStream = appContext.contentResolver.openOutputStream(stagingDoc.uri, "w")
                    ?: run {
                        runCatching { stagingDoc.delete() }
                        runCatching { inputStream.close() }
                        throw IllegalStateException("Unable to open external folder for writing.")
                    }
                commitAction = { actualPlainBytes ->
                    cipher.patchPlaintextSizeInUri(stagingDoc.uri, actualPlainBytes)
                    val renamed = runCatching { stagingDoc.renameTo(encryptedFileName) }.getOrDefault(false)
                    if (!renamed) {
                        val committedDoc = tree.createFile("application/octet-stream", encryptedFileName)
                            ?: throw IllegalStateException("Unable to save encrypted file inside external folder.")
                        appContext.contentResolver.openInputStream(stagingDoc.uri)?.use { src ->
                            appContext.contentResolver.openOutputStream(committedDoc.uri, "w")?.use { dst ->
                                src.copyTo(dst, 64 * 1024)
                                dst.flush()
                            }
                        }
                        cipher.patchPlaintextSizeInUri(committedDoc.uri, actualPlainBytes)
                        runCatching { stagingDoc.delete() }
                    }
                }
                cleanupAction = {
                    runCatching { stagingDoc.delete() }
                }
            }

            else -> {
                val targetDir = if (activeMode == VaultStorageMode.PHONE_DOWNLOADS && hasAllFilesAccess()) {
                    hiddenExternalVaultDir.apply { ensureProtectedDir(this) }
                } else {
                    internalVaultDir
                }
                val destFile = resolveUniqueFile(targetDir, encryptedFileName)
                val stagingFile = File(targetDir, ".${destFile.name}$STAGING_SUFFIX")
                outStream = try {
                    stagingFile.outputStream()
                } catch (t: Throwable) {
                    runCatching { inputStream.close() }
                    throw t
                }
                commitAction = { actualPlainBytes ->
                    cipher.patchPlaintextSizeInFile(stagingFile, actualPlainBytes)
                    if (destFile.exists()) destFile.delete()
                    if (!stagingFile.renameTo(destFile)) {
                        stagingFile.copyTo(destFile, overwrite = true)
                        stagingFile.delete()
                    }
                    if (!destFile.exists() || destFile.length() <= 32L) {
                        throw IllegalStateException("Failed to save encrypted copy inside Vault.")
                    }
                }
                cleanupAction = {
                    runCatching { stagingFile.delete() }
                }
            }
        }

        var committed = false
        var bytesEncrypted = 0L

        try {
            BufferedInputStream(inputStream, 64 * 1024).use { bufferedIn ->
                BufferedOutputStream(outStream, 64 * 1024).use { bufferedOut ->
                    val headerMeta = VaultHeaderMetadata(
                        n = sanitizedOriginalName,
                        m = meta.mimeType,
                    )
                    var lastEmittedBytes = 0L
                    bytesEncrypted = cipher.encryptStreamToOutput(
                        inputStream = bufferedIn,
                        outputStream = bufferedOut,
                        metadata = headerMeta,
                        category = resolvedCategory,
                        expectedPlaintextSize = meta.originalSizeBytes.takeIf { it > 0L } ?: -1L,
                        onBytesRead = { processed ->
                            if (processed - lastEmittedBytes >= 256 * 1024 || processed >= totalBytes) {
                                lastEmittedBytes = processed
                                val fraction = (0.06f + 0.86f * (processed.toFloat() / totalBytes.toFloat()))
                                    .coerceIn(0.06f, 0.92f)
                                trySend(
                                    VaultTransferProgress(
                                        fraction = fraction,
                                        bytesProcessed = processed,
                                        totalBytes = totalBytes,
                                        stage = VaultTransferStage.MOVING,
                                        metadata = meta.copy(originalName = sanitizedOriginalName),
                                        resolvedOriginalPath = sourceFile?.absolutePath,
                                    ),
                                )
                            }
                        },
                    )
                }
            }

            // Emit smooth final progress step before committing
            send(
                VaultTransferProgress(
                    fraction = 0.95f,
                    bytesProcessed = bytesEncrypted,
                    totalBytes = bytesEncrypted.coerceAtLeast(totalBytes),
                    stage = VaultTransferStage.FINALIZING,
                    metadata = meta.copy(originalName = sanitizedOriginalName),
                    resolvedOriginalPath = sourceFile?.absolutePath,
                ),
            )

            commitAction(bytesEncrypted)
            committed = true

            val normalizedMeta = meta.copy(originalName = sanitizedOriginalName)
            val deleteResult = if (deleteOriginal) {
                deleteOriginalSource(sourceUri, sourceFile, normalizedMeta)
            } else {
                OriginalDeleteResult(deleted = false, resolvedPath = sourceFile?.absolutePath)
            }

            send(
                VaultTransferProgress(
                    fraction = 1f,
                    bytesProcessed = bytesEncrypted,
                    totalBytes = bytesEncrypted.coerceAtLeast(totalBytes),
                    stage = VaultTransferStage.COMPLETED,
                    metadata = normalizedMeta,
                    originalDeleted = deleteResult.deleted,
                    recoverableDeleteSender = deleteResult.recoverableSender,
                    resolvedOriginalPath = deleteResult.resolvedPath ?: sourceFile?.absolutePath,
                    resolvedMediaUris = deleteResult.resolvedMediaUris.map { it.toString() },
                ),
            )
        } catch (t: Throwable) {
            if (!committed) {
                withContext(NonCancellable) {
                    runCatching { outStream.close() }
                    cleanupAction()
                }
            }
            if (t is CancellationException) throw t
            throw t
        } finally {
            runCatching { inputStream.close() }
        }
    }.flowOn(Dispatchers.IO)

    companion object {
        internal const val VAULT_PREFS_NAME = "blackhole_vault_saf_prefs"
        internal const val KEY_SAF_TREE_URI = "KEY_SAF_TREE_URI"
        internal const val KEY_STORAGE_MODE = "KEY_STORAGE_MODE"
        internal const val INTERNAL_VAULT_FOLDER = "blackhole_vault"
        internal const val HIDDEN_EXTERNAL_VAULT_FOLDER = ".BlackholeVault"
        internal const val RESTORED_SUBFOLDER = "BlackholeRestored"
        internal const val NOMEDIA_FILE_NAME = ".nomedia"
        internal const val LEGACY_ENCRYPTED_EXT = ".bhv"
        internal const val STAGING_SUFFIX = ".tmp"

        internal val PHOTO_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp", "avif",
        )
        internal val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "webm", "mov", "m4v", "3gp", "avi", "ts", "flv",
        )

        fun inferMimeFromFileName(fileName: String): String? {
            return when (fileName.substringAfterLast('.', "").lowercase()) {
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "heic" -> "image/heic"
                "heif" -> "image/heif"
                "bmp" -> "image/bmp"
                "avif" -> "image/avif"
                "mp4", "m4v" -> "video/mp4"
                "mkv" -> "video/x-matroska"
                "webm" -> "video/webm"
                "mov" -> "video/quicktime"
                "3gp" -> "video/3gpp"
                "avi" -> "video/x-msvideo"
                "pdf" -> "application/pdf"
                "zip" -> "application/zip"
                "txt", "log", "md" -> "text/plain"
                "json" -> "application/json"
                "csv" -> "text/csv"
                "mp3" -> "audio/mpeg"
                "m4a" -> "audio/mp4"
                "wav" -> "audio/wav"
                "doc" -> "application/msword"
                "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                else -> null
            }
        }

        fun classifyCategory(title: String, mimeType: String): VaultCategory {
            val lowerMime = mimeType.lowercase()
            val ext = title.substringAfterLast('.', "").lowercase()
            return when {
                lowerMime.startsWith("image/") || ext in PHOTO_EXTENSIONS -> VaultCategory.PHOTOS
                lowerMime.startsWith("video/") || ext in VIDEO_EXTENSIONS -> VaultCategory.VIDEOS
                else -> VaultCategory.FILES
            }
        }
    }
}
