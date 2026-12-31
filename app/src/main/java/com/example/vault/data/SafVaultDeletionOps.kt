package com.example.vault.data

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.BlackholeDatabase
import com.example.data.local.DownloadedVideoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

internal suspend fun SafVaultRepository.restoreEntryToDevice(entry: VaultFileEntry): Boolean = withContext(Dispatchers.IO) {
    val publicDir = when (entry.category) {
        VaultCategory.PHOTOS -> Environment.DIRECTORY_PICTURES
        VaultCategory.VIDEOS -> Environment.DIRECTORY_MOVIES
        VaultCategory.FILES -> Environment.DIRECTORY_DOWNLOADS
    }
    val entryUri = Uri.parse(entry.uriString)
    val localFile = entry.localFilePath?.let(::File)?.takeIf { it.exists() }
    val decryptedStream = try {
        if (localFile != null) {
            cipher.openDecryptedInputStream(localFile)
        } else {
            cipher.openDecryptedInputStream(entryUri)
        }
    } catch (_: Throwable) {
        return@withContext false
    }

    val restoreFileName = entry.displayTitle.ifBlank { entry.fileName }
    val restoredPath: String? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasAllFilesAccess()) {
            val resolver = appContext.contentResolver
            val collection = when (entry.category) {
                VaultCategory.PHOTOS -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                VaultCategory.VIDEOS -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                VaultCategory.FILES -> MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, restoreFileName)
                put(MediaStore.MediaColumns.MIME_TYPE, entry.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$publicDir/$SafVaultRepository.RESTORED_SUBFOLDER")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val outUri = resolver.insert(collection, values) ?: run {
                runCatching { decryptedStream.close() }
                return@withContext false
            }
            val copied = runCatching {
                resolver.openOutputStream(outUri, "w")?.use { dst ->
                    decryptedStream.use { src -> src.copyTo(dst, 64 * 1024) }
                    dst.flush()
                } ?: error("Output stream null")
                resolver.update(
                    outUri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null,
                )
            }.isSuccess
            if (!copied) {
                runCatching { resolver.delete(outUri, null, null) }
                return@withContext false
            }
            null
        } else {
            @Suppress("DEPRECATION")
            val targetDir = File(
                Environment.getExternalStoragePublicDirectory(publicDir),
                SafVaultRepository.RESTORED_SUBFOLDER,
            ).apply { if (!exists()) mkdirs() }
            val destFile = resolveUniqueFile(targetDir, restoreFileName)
            decryptedStream.use { src ->
                destFile.outputStream().use { dst ->
                    src.copyTo(dst, 64 * 1024)
                    dst.flush()
                }
            }
            destFile.absolutePath
        }
    } catch (_: Throwable) {
        runCatching { decryptedStream.close() }
        return@withContext false
    }

    if (restoredPath != null) {
        MediaScannerConnection.scanFile(appContext, arrayOf(restoredPath), arrayOf(entry.mimeType), null)
    }
    val deletedFromVault = deleteEntry(entry)
    if (!deletedFromVault) {
        android.util.Log.w("SafVaultRepository", "Restored ${entry.displayTitle}, but failed to remove vault copy.")
    }
    true
}

internal suspend fun SafVaultRepository.deleteEntry(entry: VaultFileEntry): Boolean = withContext(Dispatchers.IO) {
    val localFile = entry.localFilePath?.let(::File)
    if (localFile != null && localFile.exists()) {
        return@withContext runCatching { localFile.delete() }.getOrDefault(false)
    }
    val uri = Uri.parse(entry.uriString)
    if (uri.scheme.equals("content", ignoreCase = true)) {
        val directDelete = runCatching {
            appContext.contentResolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
        if (directDelete) true else {
            runCatching {
                DocumentFile.fromSingleUri(appContext, uri)?.delete() == true
            }.getOrDefault(false)
        }
    } else {
        runCatching {
            val file = File(uri.path ?: return@runCatching false)
            file.delete()
        }.getOrDefault(false)
    }
}

internal suspend fun SafVaultRepository.listBlackholeDownloadedVideos(): List<File> = withContext(Dispatchers.IO) {
    val downloadsDir = File(appContext.filesDir, "blackhole_videos")
    if (!downloadsDir.exists() || !downloadsDir.isDirectory) return@withContext emptyList()
    (downloadsDir.listFiles()?.toList() ?: emptyList())
        .filter { file ->
            file.isFile && file.length() > 0L && !file.name.endsWith(SafVaultRepository.STAGING_SUFFIX, ignoreCase = true)
        }
        .sortedByDescending { it.lastModified() }
}

internal suspend fun SafVaultRepository.deleteOriginalSource(
    sourceUri: Uri,
    resolvedFile: File?,
    metadata: VaultMediaMetadata?,
): OriginalDeleteResult {
    val resolvedPath = resolvedFile?.absolutePath ?: queryDataColumnPath(sourceUri)

    // Step 0: Always purge any linked Blackhole downloaded video record + exported MediaStore copy
    val linkedGalleryUris = cleanupMatchingBlackholeDownloads(sourceUri, resolvedFile, metadata)

    // Collect all canonical MediaStore URIs BEFORE deleting the physical file so we can verify & purge them
    val preDeleteCanonicalUris = (resolveDeletableMediaStoreUris(sourceUri, resolvedFile, metadata) + linkedGalleryUris)
        .distinct()

    // Step 1: Attempt direct physical deletion (succeeds whenever All Files Access or app-owned storage applies)
    var physicalFileDeleted = false
    if (resolvedFile != null) {
        if (!resolvedFile.exists()) {
            physicalFileDeleted = true
        } else {
            runCatching { resolvedFile.delete() }
            physicalFileDeleted = !resolvedFile.exists()
        }
    }

    // Step 2: Attempt direct ContentResolver deletion on every canonical MediaStore URI & path aliases
    var capturedRecoverableSender: IntentSender? = null
    for (targetUri in preDeleteCanonicalUris) {
        val (_, sender) = tryDeleteMediaStoreRowWithRecovery(targetUri)
        if (capturedRecoverableSender == null && sender != null) {
            capturedRecoverableSender = sender
        }
    }

    if (sourceUri.scheme.equals("content", ignoreCase = true) && sourceUri !in preDeleteCanonicalUris) {
        val (_, sender) = tryDeleteMediaStoreRowWithRecovery(sourceUri)
        if (capturedRecoverableSender == null && sender != null) {
            capturedRecoverableSender = sender
        }
    }

    if (resolvedPath != null && (physicalFileDeleted || resolvedFile == null)) {
        deleteMediaStoreRowsByPath(resolvedPath)
    }

    // Step 3: Attempt SAF DocumentsContract deletion for document provider URIs if file still present
    if (!physicalFileDeleted && DocumentsContract.isDocumentUri(appContext, sourceUri)) {
        runCatching {
            DocumentsContract.deleteDocument(appContext.contentResolver, sourceUri)
        }
        if (resolvedFile != null && !resolvedFile.exists()) {
            physicalFileDeleted = true
            if (resolvedPath != null) {
                deleteMediaStoreRowsByPath(resolvedPath)
            }
        }
    }

    // Step 4: If physical file was deleted, synchronously ask MediaScanner to drop ONLY the deleted file paths
    if (resolvedPath != null && (resolvedFile == null || !resolvedFile.exists())) {
        val aliases = expandPathAliases(resolvedPath)
        scanDeletedPathsAndWait(aliases)
        notifyMediaStoreChanged()
    }

    // Step 5: Verify BOTH physical disk AND MediaStore Gallery index are truly clean
    val fileStillOnDisk = resolvedFile?.exists() == true
    val mediaRowStillExists = hasRemainingMediaStoreEntry(preDeleteCanonicalUris, resolvedPath)

    if (!fileStillOnDisk && !mediaRowStillExists) {
        // Confirm for content:// URIs without a resolvedFile that the stream is no longer readable
        if (resolvedFile != null || preDeleteCanonicalUris.isNotEmpty() || !isContentUriReadable(sourceUri)) {
            return OriginalDeleteResult(
                deleted = true,
                resolvedPath = resolvedPath,
                resolvedMediaUris = preDeleteCanonicalUris,
            )
        }
    }

    return OriginalDeleteResult(
        deleted = false,
        recoverableSender = capturedRecoverableSender,
        resolvedPath = resolvedPath,
        resolvedMediaUris = preDeleteCanonicalUris,
    )
}

internal suspend fun SafVaultRepository.cleanupMatchingBlackholeDownloads(
    sourceUri: Uri,
    resolvedFile: File?,
    metadata: VaultMediaMetadata?,
): List<Uri> {
    val discoveredGalleryUris = mutableListOf<Uri>()
    runCatching {
        val dao = BlackholeDatabase.getInstance(appContext).downloadedVideoDao()
        val allVideos: List<DownloadedVideoEntity> = dao.getAllVideosSnapshot()
        val sourceUriStr = sourceUri.toString()
        val sourceAliases = resolvedFile?.absolutePath?.let { expandPathAliases(it) }.orEmpty().toSet()
        val sourceName = resolvedFile?.name ?: metadata?.originalName
        val sourceSize = resolvedFile?.takeIf { it.exists() }?.length() ?: metadata?.originalSizeBytes ?: 0L

        for (entity in allVideos) {
            val entityFileAliases = entity.filePath.takeIf { it.isNotBlank() }?.let { expandPathAliases(it) }.orEmpty()
            val pathMatches = sourceAliases.isNotEmpty() && entityFileAliases.any { it in sourceAliases }
            val uriMatches = entity.contentUri == sourceUriStr
            val downloadedPairMatches = !sourceName.isNullOrBlank() &&
                (entity.filePath.endsWith("/$sourceName") ||
                    (sourceAliases.any { it.contains("/Movies/Blackhole/", ignoreCase = true) } &&
                        File(entity.filePath).name == sourceName &&
                        (sourceSize <= 0L || entity.fileSizeBytes == sourceSize)))

            if (pathMatches || uriMatches || downloadedPairMatches) {
                val galleryUri = runCatching { Uri.parse(entity.contentUri) }.getOrNull()
                if (galleryUri != null && galleryUri.scheme.equals("content", ignoreCase = true)) {
                    discoveredGalleryUris.add(galleryUri)
                    val deletedGallery = runCatching {
                        appContext.contentResolver.delete(galleryUri, null, null) > 0
                    }.getOrDefault(false)
                    if (!deletedGallery) {
                        queryDataColumnPath(galleryUri)?.let { exportedPath ->
                            runCatching { File(exportedPath).delete() }
                            deleteMediaStoreRowsByPath(exportedPath)
                            scanDeletedPathsAndWait(expandPathAliases(exportedPath))
                        }
                    }
                }
                if (entity.filePath.isNotBlank()) {
                    runCatching { File(entity.filePath).delete() }
                }
                if (!entity.thumbnailPath.isNullOrBlank()) {
                    runCatching { File(entity.thumbnailPath).delete() }
                }
                dao.deleteVideoById(entity.id)
            }
        }
    }.onFailure { err ->
        android.util.Log.w("SafVaultRepository", "Failed to clean linked download metadata", err)
    }
    return discoveredGalleryUris
}

internal fun SafVaultRepository.isContentUriReadable(uri: Uri): Boolean {
    if (!uri.scheme.equals("content", ignoreCase = true)) return false
    return runCatching {
        appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)
}

internal fun SafVaultRepository.hasRemainingMediaStoreEntry(
    canonicalUris: List<Uri>,
    resolvedPath: String?,
): Boolean {
    val resolver = appContext.contentResolver
    for (uri in canonicalUris) {
        val exists = runCatching {
            resolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use { c ->
                c.moveToFirst()
            } ?: false
        }.getOrDefault(false)
        if (exists) return true
    }
    if (!resolvedPath.isNullOrBlank()) {
        val aliases = expandPathAliases(resolvedPath)
        val placeholders = aliases.joinToString(",") { "?" }
        @Suppress("DEPRECATION")
        val selection = "${MediaStore.MediaColumns.DATA} IN ($placeholders)"
        val args = aliases.toTypedArray()
        val mediaTables = listOf(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        )
        for (table in mediaTables) {
            val found = runCatching {
                resolver.query(table, arrayOf(MediaStore.MediaColumns._ID), selection, args, null)?.use { c ->
                    c.moveToFirst()
                } ?: false
            }.getOrDefault(false)
            if (found) return true
        }
    }
    return false
}

internal fun SafVaultRepository.tryDeleteMediaStoreRowWithRecovery(uri: Uri): Pair<Boolean, IntentSender?> {
    if (!uri.scheme.equals("content", ignoreCase = true)) return false to null
    return try {
        val deletedRows = appContext.contentResolver.delete(uri, null, null)
        (deletedRows > 0) to null
    } catch (securityEx: SecurityException) {
        val sender = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            securityEx is RecoverableSecurityException
        ) {
            securityEx.userAction.actionIntent.intentSender
        } else {
            null
        }
        false to sender
    } catch (_: Throwable) {
        false to null
    }
}

internal fun SafVaultRepository.deleteMediaStoreRowsByPath(path: String) {
    val resolver = appContext.contentResolver
    val aliases = expandPathAliases(path)
    val placeholders = aliases.joinToString(",") { "?" }
    @Suppress("DEPRECATION")
    val selection = "${MediaStore.MediaColumns.DATA} IN ($placeholders)"
    val args = aliases.toTypedArray()
    val collections = buildList {
        add(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        add(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        add(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
        add(MediaStore.Files.getContentUri("external"))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
        }
    }
    for (collection in collections) {
        runCatching { resolver.delete(collection, selection, args) }
    }
}

internal fun SafVaultRepository.resolveDeletableMediaStoreUris(
    uri: Uri,
    resolvedFile: File?,
    metadata: VaultMediaMetadata?,
): List<Uri> {
    val found = LinkedHashSet<Uri>()

    // 1. Direct canonical MediaStore URI
    if (uri.scheme.equals("content", ignoreCase = true) && uri.authority == MediaStore.AUTHORITY) {
        val pathSegs = uri.pathSegments
        val isStandardMediaCollection = pathSegs.any { it == "images" || it == "video" || it == "audio" }
        if (isStandardMediaCollection) {
            found.add(uri)
        }
    }

    // 2. Android 13+ Photo Picker & Document URI unwrapping via MediaStore.getMediaUri
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        uri.scheme.equals("content", ignoreCase = true)
    ) {
        runCatching { MediaStore.getMediaUri(appContext, uri) }.getOrNull()?.let { unwrapped ->
            if (unwrapped.authority == MediaStore.AUTHORITY) {
                found.add(unwrapped)
            }
        }
    }

    // 3. com.android.providers.media.documents ("video:123", "image:123", "audio:123")
    if (DocumentsContract.isDocumentUri(appContext, uri) &&
        uri.authority == "com.android.providers.media.documents"
    ) {
        val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull().orEmpty()
        val mediaType = docId.substringBefore(":")
        val idNum = docId.substringAfter(":").toLongOrNull()
        if (idNum != null) {
            when (mediaType) {
                "image" -> found.add(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, idNum))
                "video" -> found.add(ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, idNum))
                "audio" -> found.add(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, idNum))
            }
        }
    }

    // 4. com.android.providers.downloads.documents ("msf:123")
    if (DocumentsContract.isDocumentUri(appContext, uri) &&
        uri.authority == "com.android.providers.downloads.documents"
    ) {
        val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull().orEmpty()
        if (docId.startsWith("msf:")) {
            val idNum = docId.removePrefix("msf:").toLongOrNull()
            if (idNum != null) {
                val candidateTables = listOf(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                )
                for (table in candidateTables) {
                    val candidate = ContentUris.withAppendedId(table, idNum)
                    val exists = runCatching {
                        appContext.contentResolver.query(
                            candidate,
                            arrayOf(MediaStore.MediaColumns._ID),
                            null,
                            null,
                            null,
                        )?.use { it.moveToFirst() } ?: false
                    }.getOrDefault(false)
                    if (exists) found.add(candidate)
                }
            }
        }
    }

    // 5. Path-based lookup using all path aliases (/storage/emulated/0 vs /sdcard vs canonical)
    val filePath = resolvedFile?.absolutePath ?: queryDataColumnPath(uri)
    val mediaTables = listOf(
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
    )
    if (!filePath.isNullOrBlank()) {
        val resolver = appContext.contentResolver
        val aliases = expandPathAliases(filePath)
        val placeholders = aliases.joinToString(",") { "?" }
        @Suppress("DEPRECATION")
        val selection = "${MediaStore.MediaColumns.DATA} IN ($placeholders)"
        val args = aliases.toTypedArray()
        for (table in mediaTables) {
            runCatching {
                resolver.query(table, arrayOf(MediaStore.MediaColumns._ID), selection, args, null)?.use { c ->
                    while (c.moveToNext()) {
                        found.add(ContentUris.withAppendedId(table, c.getLong(0)))
                    }
                }
            }
        }
    }

    // 6. Metadata fallback (DISPLAY_NAME + SIZE) for Photo Picker / redacted-path URIs on Android 11/12
    if (found.isEmpty() && metadata != null && metadata.originalName.isNotBlank() && metadata.originalSizeBytes > 0L) {
        val resolver = appContext.contentResolver
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.SIZE} = ?"
        val args = arrayOf(metadata.originalName, metadata.originalSizeBytes.toString())
        val preferredTables = when (SafVaultRepository.classifyCategory(metadata.originalName, metadata.mimeType)) {
            VaultCategory.VIDEOS -> listOf(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            VaultCategory.PHOTOS -> listOf(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            VaultCategory.FILES -> mediaTables
        }
        for (table in preferredTables) {
            runCatching {
                resolver.query(table, arrayOf(MediaStore.MediaColumns._ID), selection, args, null)?.use { c ->
                    if (c.count == 1 && c.moveToFirst()) {
                        found.add(ContentUris.withAppendedId(table, c.getLong(0)))
                    }
                }
            }
        }
    }

    return found.toList()
}

internal fun SafVaultRepository.scanDeletedPathsAndWait(paths: List<String>) {
    if (paths.isEmpty()) return
    val latch = CountDownLatch(paths.size)
    runCatching {
        MediaScannerConnection.scanFile(
            appContext,
            paths.toTypedArray(),
            null,
        ) { _, _ ->
            latch.countDown()
        }
        latch.await(600L, TimeUnit.MILLISECONDS)
    }
}

internal fun SafVaultRepository.notifyMediaStoreChanged() {
    val resolver = appContext.contentResolver
    runCatching { resolver.notifyChange(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, null) }
    runCatching { resolver.notifyChange(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, null) }
    runCatching { resolver.notifyChange(MediaStore.Files.getContentUri("external"), null) }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching { resolver.notifyChange(MediaStore.Downloads.EXTERNAL_CONTENT_URI, null) }
    }
}

internal fun SafVaultRepository.expandPathAliases(path: String): List<String> {
    val out = LinkedHashSet<String>()
    out.add(path)
    runCatching { File(path).canonicalPath }.getOrNull()?.let { out.add(it) }
    val sdcardPrefix = "/sdcard/"
    val emulatedPrefix = "/storage/emulated/0/"
    if (path.startsWith(sdcardPrefix)) {
        out.add(emulatedPrefix + path.removePrefix(sdcardPrefix))
    } else if (path.startsWith(emulatedPrefix)) {
        out.add(sdcardPrefix + path.removePrefix(emulatedPrefix))
    }
    return out.toList()
}

internal fun SafVaultRepository.resolveLocalFileFromUri(uri: Uri): File? {
    if (uri.scheme.equals("file", ignoreCase = true)) {
        return uri.path?.let(::File)
    }
    if (!uri.scheme.equals("content", ignoreCase = true)) return null

    // 1. Document URI paths
    if (DocumentsContract.isDocumentUri(appContext, uri)) {
        val authority = uri.authority.orEmpty()
        val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull().orEmpty()
        if (authority == "com.android.externalstorage.documents" && docId.contains(":")) {
            val type = docId.substringBefore(":")
            val relPath = docId.substringAfter(":")
            if (type.equals("primary", ignoreCase = true)) {
                @Suppress("DEPRECATION")
                val candidate = File(Environment.getExternalStorageDirectory(), relPath)
                if (candidate.exists()) return candidate
            }
        } else if (authority == "com.android.providers.downloads.documents") {
            if (docId.startsWith("raw:")) {
                val candidate = File(docId.removePrefix("raw:"))
                if (candidate.exists()) return candidate
            } else if (docId.startsWith("msf:")) {
                val idNum = docId.removePrefix("msf:").toLongOrNull()
                if (idNum != null) {
                    val tables = buildList {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            add(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
                        }
                        add(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                        add(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                        add(MediaStore.Files.getContentUri("external"))
                    }
                    for (table in tables) {
                        queryDataColumnFile(ContentUris.withAppendedId(table, idNum))?.let { return it }
                    }
                }
            }
        } else if (authority == "com.android.providers.media.documents" && docId.contains(":")) {
            val mediaType = docId.substringBefore(":")
            val idNum = docId.substringAfter(":").toLongOrNull()
            if (idNum != null) {
                val contentUri = when (mediaType) {
                    "image" -> ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, idNum)
                    "video" -> ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, idNum)
                    "audio" -> ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, idNum)
                    else -> ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), idNum)
                }
                queryDataColumnFile(contentUri)?.let { return it }
            }
        }
    }

    // 2. Android 13+ PhotoPicker URI unwrapping via MediaStore.getMediaUri
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { MediaStore.getMediaUri(appContext, uri) }.getOrNull()?.let { unwrapped ->
            queryDataColumnFile(unwrapped)?.let { return it }
        }
    }

    // 3. Direct MediaStore / PhotoPicker _data lookup
    return queryDataColumnFile(uri)
}

internal fun SafVaultRepository.queryDataColumnPath(uri: Uri): String? {
    return runCatching {
        @Suppress("DEPRECATION")
        val column = MediaStore.MediaColumns.DATA
        appContext.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(column)
                if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
            } else {
                null
            }
        }
    }.getOrNull()
}

internal fun SafVaultRepository.queryDataColumnFile(uri: Uri): File? {
    val path = queryDataColumnPath(uri) ?: return null
    return File(path).takeIf { it.exists() }
}

internal fun SafVaultRepository.resolveUniqueFile(dir: File, desiredName: String): File {
    var candidate = File(dir, desiredName)
    if (!candidate.exists()) return candidate
    val base = desiredName.substringBeforeLast('.', desiredName)
    val ext = desiredName.substringAfterLast('.', "")
    var idx = 1
    while (candidate.exists()) {
        val nextName = if (ext.isNotEmpty()) "${base}_$idx.$ext" else "${base}_$idx"
        candidate = File(dir, nextName)
        idx++
    }
    return candidate
}

internal fun SafVaultRepository.generateEncryptedVaultFileName(): String {
    val token = UUID.randomUUID().toString().replace("-", "").take(16)
    return "v_${token}${VaultCipher.ENCRYPTED_VAULT_EXT}"
}

internal fun SafVaultRepository.sanitizeTargetFileName(rawName: String, fallbackCategory: VaultCategory): String {
    val cleaned = rawName.replace(Regex("""[/\\:*?"<>|]"""), "_").trim()
    if (cleaned.isNotBlank() && !cleaned.startsWith(".")) return cleaned
    val ext = when (fallbackCategory) {
        VaultCategory.PHOTOS -> "jpg"
        VaultCategory.VIDEOS -> "mp4"
        VaultCategory.FILES -> "bin"
    }
    return "vault_${System.currentTimeMillis()}.$ext"
}

internal fun SafVaultRepository.resolveSourceMetadata(
    uri: Uri,
    fallbackCategory: VaultCategory,
): VaultMediaMetadata {
    val defaultExt = when (fallbackCategory) {
        VaultCategory.PHOTOS -> "jpg"
        VaultCategory.VIDEOS -> "mp4"
        VaultCategory.FILES -> "bin"
    }
    val defaultMime = when (fallbackCategory) {
        VaultCategory.PHOTOS -> "image/jpeg"
        VaultCategory.VIDEOS -> "video/mp4"
        VaultCategory.FILES -> "application/octet-stream"
    }
    val defaultPrefix = when (fallbackCategory) {
        VaultCategory.PHOTOS -> "vault_photo"
        VaultCategory.VIDEOS -> "vault_video"
        VaultCategory.FILES -> "vault_file"
    }

    if (uri.scheme.equals("file", ignoreCase = true)) {
        val file = uri.path?.let(::File)
        val name = file?.name?.takeIf { it.isNotBlank() }
            ?: "${defaultPrefix}_${System.currentTimeMillis()}.$defaultExt"
        val size = file?.takeIf { it.exists() }?.length() ?: 0L
        val mime = SafVaultRepository.inferMimeFromFileName(name) ?: defaultMime
        return VaultMediaMetadata(
            originalName = name,
            mimeType = mime,
            originalSizeBytes = size,
        )
    }
    var displayName = "${defaultPrefix}_${System.currentTimeMillis()}.$defaultExt"
    var sizeBytes = 0L
    runCatching {
        appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }
    }
    if (sizeBytes <= 0L) {
        runCatching {
            appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length > 0L) sizeBytes = afd.length
            }
        }
    }
    val resolvedMime = runCatching { appContext.contentResolver.getType(uri) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
        ?: SafVaultRepository.inferMimeFromFileName(displayName)
        ?: defaultMime
    return VaultMediaMetadata(
        originalName = displayName,
        mimeType = resolvedMime,
        originalSizeBytes = sizeBytes,
    )
}
