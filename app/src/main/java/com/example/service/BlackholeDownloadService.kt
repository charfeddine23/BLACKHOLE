package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.example.MainActivity
import com.example.R
import com.example.data.local.BlackholeDatabase
import com.example.data.local.DownloadedVideoEntity
import com.example.data.repository.VideoVaultRepository
import com.example.engine.UniversalDownloader
import com.example.engine.cookies.CookieVaultManager
import com.example.engine.extractor.MetaVideoPowerExtractor
import com.example.engine.extractor.VideoStreamExtractor
import com.example.engine.extractor.WebViewStreamSniffer
import com.example.engine.media.HlsSegmentDownloader
import com.example.engine.media.LocalMediaMuxer
import com.example.engine.media.TurboHttpDownloader
import com.example.engine.model.ExtractedStream
import com.example.engine.model.ExtractionResult
import com.example.engine.model.PlatformBadge
import com.example.engine.network.ClientSpoofer
import com.example.engine.service.DownloadStateCoordinator
import com.example.util.formatMb
import com.example.util.formatSecondsMmSs
import com.example.util.formatTransferSpeed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class BlackholeDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cookieVault: CookieVaultManager by lazy { CookieVaultManager.getInstance(applicationContext) }
    private val okHttpClient: OkHttpClient by lazy { VideoStreamExtractor.createWithVault(cookieVault) }
    private val sniffer: WebViewStreamSniffer by lazy { WebViewStreamSniffer(applicationContext, cookieVault) }
    private val extractor: VideoStreamExtractor by lazy { VideoStreamExtractor(okHttpClient, sniffer, cookieVault) }
    private val universalDownloader: UniversalDownloader by lazy {
        UniversalDownloader(
            context = applicationContext,
            cookieVault = cookieVault,
            httpClient = okHttpClient,
            webViewSniffer = sniffer,
            streamExtractor = extractor,
        )
    }
    private val hlsDownloader: HlsSegmentDownloader by lazy { HlsSegmentDownloader(okHttpClient) }
    private val repository: VideoVaultRepository by lazy {
        val db = BlackholeDatabase.getInstance(applicationContext)
        VideoVaultRepository(applicationContext, db.downloadedVideoDao())
    }

    private var activeJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isServiceRunning.set(true)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_PULL -> {
                DownloadStateCoordinator.cancelRequested = true
                activeJob?.cancel()
                val current = DownloadStateCoordinator.telemetry.value
                DownloadStateCoordinator.resetToArmedOrIdle(current.sourceUrl, current.platform)
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_PULL -> {
                val targetUrl = intent.getStringExtra(EXTRA_URL).orEmpty().trim()
                if (targetUrl.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val platform = PlatformBadge.fromUrl(targetUrl)
                startForegroundWithNotification(
                    buildNotification(
                        title = "Blackhole Core Active",
                        text = "Routing ${platform.label} through Universal Smart Router...",
                        progress = 0,
                        indeterminate = true,
                    ),
                )
                activeJob?.cancel()
                activeJob = serviceScope.launch {
                    executeGravityPull(targetUrl, platform)
                }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun executeGravityPull(sourceUrl: String, platform: PlatformBadge) {
        DownloadStateCoordinator.setAbsorbing(sourceUrl, platform)
        try {
            val routed = universalDownloader.routeAndExtract(sourceUrl)
            val resolvedPlatform = routed.platform
            when (val extraction = routed.result) {
                is ExtractionResult.NeedsAuth -> {
                    DownloadStateCoordinator.setNeedsAuth(
                        sourceUrl = routed.canonicalUrl,
                        platform = resolvedPlatform,
                        reason = extraction.reason,
                        authUrl = extraction.url,
                    )
                    postTerminalNotification("Session Required", extraction.reason)
                }

                is ExtractionResult.Error -> {
                    DownloadStateCoordinator.setError(routed.canonicalUrl, resolvedPlatform, extraction.message)
                    postTerminalNotification("Blackhole Extraction Failed", extraction.message)
                }

                is ExtractionResult.Success -> {
                    val candidatesToTry = extraction.candidates.ifEmpty { listOf(extraction.bestStream) }.take(6)
                    val fallbackAudioUrl = extraction.candidates.firstNotNullOfOrNull { it.audioStreamUrl }
                    var completed = false
                    var silentBackup: Pair<File, ExtractedStream>? = null
                    for ((index, candidate) in candidatesToTry.withIndex()) {
                        val remainingMayHaveAudio = candidatesToTry.drop(index + 1).any {
                            !it.audioStreamUrl.isNullOrBlank() || MetaVideoPowerExtractor.isMetaProgressiveUrl(it.streamUrl)
                        }
                        val saved = streamAndSaveVideo(
                            sourceUrl = routed.canonicalUrl,
                            stream = candidate,
                            fallbackAudioUrl = fallbackAudioUrl,
                            rejectSilentMetaVideo = remainingMayHaveAudio,
                            onSilentBackup = { file, st ->
                                if (silentBackup == null) {
                                    silentBackup = file to st
                                } else {
                                    runCatching { file.delete() }
                                }
                            },
                        )
                        if (saved) {
                            completed = true
                            silentBackup?.first?.let { runCatching { it.delete() } }
                            silentBackup = null
                            break
                        }
                    }
                    if (!completed && silentBackup != null) {
                        val (backupFile, backupStream) = silentBackup!!
                        if (backupFile.exists() && backupFile.length() > 4_096L) {
                            finalizeDownloadedFile(routed.canonicalUrl, backupStream, backupFile)
                            completed = true
                        } else {
                            runCatching { backupFile.delete() }
                        }
                        silentBackup = null
                    }
                    if (!completed && DownloadStateCoordinator.telemetry.value.phase !=
                        com.example.engine.model.DownloadPhase.ERROR
                    ) {
                        DownloadStateCoordinator.setError(
                            routed.canonicalUrl,
                            extraction.bestStream.platform,
                            "Stream yielded 0 bytes or was rejected by upstream server.",
                        )
                        postTerminalNotification(
                            "Blackhole Download Failed",
                            "Stream rejected by upstream server. Try Browser login in DOWNLOADED VIDEOS.",
                        )
                    }
                }
            }
        } catch (_: CancellationException) {
            DownloadStateCoordinator.resetToArmedOrIdle(sourceUrl, platform)
        } catch (e: Exception) {
            DownloadStateCoordinator.setError(
                sourceUrl,
                platform,
                e.message ?: "Unexpected gravity pull failure",
            )
            postTerminalNotification("Blackhole Pull Interrupted", e.message ?: "Download failed")
        } finally {
            stopForegroundCompat()
            stopSelf()
        }
    }

    private suspend fun streamAndSaveVideo(
        sourceUrl: String,
        stream: ExtractedStream,
        fallbackAudioUrl: String? = null,
        rejectSilentMetaVideo: Boolean = false,
        onSilentBackup: ((File, ExtractedStream) -> Unit)? = null,
    ): Boolean {
        val isImage = stream.mimeType.startsWith("image/", ignoreCase = true)
        val extension = if (stream.isHls) "mp4" else extensionForMime(stream.mimeType)
        val safeFileBase = stream.title
            .replace(Regex("""[^A-Za-z0-9_\-]"""), "_")
            .trim('_')
            .take(40)
            .ifBlank { "Blackhole" }
        val fileName = "${safeFileBase}_${System.currentTimeMillis()}.$extension"

        val vaultDir = File(filesDir, "blackhole_videos").apply { mkdirs() }
        val localFile = File(vaultDir, fileName)
        val mergedHeaders = ClientSpoofer.buildDownloadHeaders(
            streamUrl = stream.streamUrl,
            streamHeaders = stream.headers,
        )

        val succeeded = when {
            stream.isHls -> {
                downloadHlsStream(sourceUrl, stream, mergedHeaders, localFile)
            }

            !isImage && !stream.audioStreamUrl.isNullOrBlank() -> {
                downloadAndMuxSplitStreams(
                    sourceUrl = sourceUrl,
                    stream = stream,
                    audioUrl = stream.audioStreamUrl,
                    headers = mergedHeaders,
                    outputFile = localFile,
                )
            }

            else -> {
                downloadProgressiveStream(
                    sourceUrl = sourceUrl,
                    stream = stream,
                    streamUrl = stream.streamUrl,
                    headers = mergedHeaders,
                    outputFile = localFile,
                    allowImages = isImage,
                )
            }
        }

        val minBytes = if (isImage) 1_024L else 4_096L
        if (!succeeded || !localFile.exists() || localFile.length() <= minBytes) {
            localFile.delete()
            return false
        }

        // Guard: If progressive/HLS stream unexpectedly lacked an audio track, mux fallback audio or try next candidate
        if (!isImage &&
            stream.audioStreamUrl.isNullOrBlank() &&
            (stream.platform == PlatformBadge.INSTAGRAM ||
                stream.platform == PlatformBadge.FACEBOOK ||
                stream.platform == PlatformBadge.YOUTUBE) &&
            !LocalMediaMuxer.hasAudioTrack(localFile)
        ) {
            var recoveredAudio = false
            if (!fallbackAudioUrl.isNullOrBlank()) {
                val tempDir = File(cacheDir, "mux_staging").apply { mkdirs() }
                val audioTemp = File(tempDir, "audio_fix_${System.currentTimeMillis()}.mp4")
                val muxedTemp = File(tempDir, "muxed_fix_${System.currentTimeMillis()}.mp4")
                try {
                    val audioDownloaded = streamToFile(fallbackAudioUrl, mergedHeaders, audioTemp) { _, _ -> }
                    if (audioDownloaded &&
                        LocalMediaMuxer.mergeVideoAndAudio(localFile, audioTemp, muxedTemp) &&
                        LocalMediaMuxer.hasAudioTrack(muxedTemp)
                    ) {
                        muxedTemp.copyTo(localFile, overwrite = true)
                        recoveredAudio = true
                    }
                } finally {
                    runCatching { audioTemp.delete() }
                    runCatching { muxedTemp.delete() }
                }
            }
            if (!recoveredAudio && rejectSilentMetaVideo) {
                if (onSilentBackup != null) {
                    onSilentBackup(localFile, stream)
                } else {
                    localFile.delete()
                }
                return false
            }
        }

        finalizeDownloadedFile(sourceUrl, stream, localFile)
        return true
    }

    private suspend fun finalizeDownloadedFile(
        sourceUrl: String,
        stream: ExtractedStream,
        localFile: File,
    ) {
        val fileName = localFile.name
        val isImage = stream.mimeType.startsWith("image/", ignoreCase = true)
        val exportedUri = exportToMediaStoreIfSupported(localFile, fileName, stream.mimeType)
        val contentUri = exportedUri ?: FileProvider.getUriForFile(
            applicationContext,
            "${packageName}.fileprovider",
            localFile,
        )

        val metadata = if (isImage) {
            LocalVideoMeta(durationMs = 0L, resolution = stream.qualityLabel, thumbnailPath = localFile.absolutePath)
        } else {
            extractLocalVideoMetadata(localFile, stream.qualityLabel)
        }
        val entity = DownloadedVideoEntity(
            title = stream.title,
            sourceUrl = sourceUrl,
            streamUrl = stream.streamUrl,
            platform = stream.platform.label,
            qualityLabel = stream.qualityLabel,
            resolution = metadata.resolution,
            mimeType = stream.mimeType.ifBlank { "video/mp4" },
            fileSizeBytes = localFile.length(),
            durationMs = metadata.durationMs,
            contentUri = contentUri.toString(),
            filePath = localFile.absolutePath,
            thumbnailPath = metadata.thumbnailPath,
        )
        val insertedId = repository.insertVideo(entity)

        DownloadStateCoordinator.setCompleted(
            sourceUrl = sourceUrl,
            title = stream.title,
            platform = stream.platform,
            qualityLabel = stream.qualityLabel,
            totalBytes = localFile.length(),
            videoId = insertedId,
        )
        postTerminalNotification(
            title = "Captured in Vault",
            text = "${stream.title} (${stream.qualityLabel})",
        )
    }

    private suspend fun downloadHlsStream(
        sourceUrl: String,
        stream: ExtractedStream,
        headers: Map<String, String>,
        outputFile: File,
    ): Boolean {
        var lastNotificationTick = 0L
        return hlsDownloader.downloadHlsToFile(
            playlistUrl = stream.streamUrl,
            headers = headers,
            outputFile = outputFile,
            isCancelled = { DownloadStateCoordinator.cancelRequested },
            onProgress = { downloaded, estimatedTotal, speed ->
                val eta = if (estimatedTotal > downloaded && speed > 0L) {
                    (estimatedTotal - downloaded) / speed
                } else {
                    -1L
                }
                DownloadStateCoordinator.updateDownloading(
                    sourceUrl = sourceUrl,
                    title = stream.title,
                    platform = stream.platform,
                    qualityLabel = stream.qualityLabel,
                    bytesDownloaded = downloaded,
                    totalBytes = estimatedTotal,
                    speedBytesPerSec = speed,
                    etaSeconds = eta,
                )
                val now = System.currentTimeMillis()
                if (now - lastNotificationTick >= 700L) {
                    val pct = if (estimatedTotal > 0L) {
                        ((downloaded * 100L) / estimatedTotal).toInt().coerceIn(0, 100)
                    } else {
                        0
                    }
                    updateProgressNotification(
                        title = stream.title,
                        text = buildNotificationTelemetryLine(stream.qualityLabel, pct, speed, eta, downloaded),
                        progress = pct,
                        indeterminate = estimatedTotal <= 0L,
                    )
                    lastNotificationTick = now
                }
            },
            audioPlaylistUrl = stream.audioStreamUrl,
        )
    }

    private suspend fun downloadAndMuxSplitStreams(
        sourceUrl: String,
        stream: ExtractedStream,
        audioUrl: String,
        headers: Map<String, String>,
        outputFile: File,
    ): Boolean = coroutineScope {
        val tempDir = File(cacheDir, "mux_staging").apply { mkdirs() }
        val videoTemp = File(tempDir, "video_${System.currentTimeMillis()}.mp4")
        val audioTemp = File(tempDir, "audio_${System.currentTimeMillis()}.mp4")

        val videoBytes = AtomicLong(0L)
        val audioBytes = AtomicLong(0L)
        val videoTotal = AtomicLong(0L)
        val audioTotal = AtomicLong(0L)
        val lastUiTick = AtomicLong(System.currentTimeMillis())
        val lastTickBytes = AtomicLong(0L)
        val lastNotifTick = AtomicLong(0L)

        fun reportCombinedProgress() {
            val now = System.currentTimeMillis()
            val prevTick = lastUiTick.get()
            val elapsed = now - prevTick
            if (elapsed >= 220L && lastUiTick.compareAndSet(prevTick, now)) {
                val downloaded = videoBytes.get() + audioBytes.get()
                val total = (videoTotal.get() + audioTotal.get()).takeIf { it > 0L } ?: -1L
                val prevBytes = lastTickBytes.getAndSet(downloaded)
                val speed = if (elapsed > 0L) ((downloaded - prevBytes) * 1000L) / elapsed else 0L
                val eta = if (total > downloaded && speed > 0L) (total - downloaded) / speed else -1L

                DownloadStateCoordinator.updateDownloading(
                    sourceUrl = sourceUrl,
                    title = stream.title,
                    platform = stream.platform,
                    qualityLabel = stream.qualityLabel,
                    bytesDownloaded = downloaded,
                    totalBytes = total,
                    speedBytesPerSec = speed,
                    etaSeconds = eta,
                )

                val prevNotif = lastNotifTick.get()
                if (now - prevNotif >= 700L && lastNotifTick.compareAndSet(prevNotif, now)) {
                    val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                    updateProgressNotification(
                        title = stream.title,
                        text = buildNotificationTelemetryLine(stream.qualityLabel, pct, speed, eta, downloaded),
                        progress = pct,
                        indeterminate = total <= 0L,
                    )
                }
            }
        }

        try {
            val videoDeferred = async(Dispatchers.IO) {
                streamToFile(stream.streamUrl, headers, videoTemp) { read, total ->
                    videoBytes.set(read)
                    if (total > 0L) videoTotal.set(total)
                    reportCombinedProgress()
                }
            }
            val audioDeferred = async(Dispatchers.IO) {
                streamToFile(audioUrl, headers, audioTemp) { read, total ->
                    audioBytes.set(read)
                    if (total > 0L) audioTotal.set(total)
                    reportCombinedProgress()
                }
            }

            val videoOk = videoDeferred.await()
            val audioOk = audioDeferred.await()
            if (!videoOk) return@coroutineScope false

            if (!audioOk || !audioTemp.exists() || audioTemp.length() <= 0L) {
                if (LocalMediaMuxer.hasAudioTrack(videoTemp)) {
                    videoTemp.copyTo(outputFile, overwrite = true)
                    return@coroutineScope true
                }
                return@coroutineScope false
            }

            DownloadStateCoordinator.setMerging(
                sourceUrl = sourceUrl,
                title = stream.title,
                platform = stream.platform,
                qualityLabel = stream.qualityLabel,
                totalBytes = videoTemp.length() + audioTemp.length(),
            )
            updateProgressNotification(
                title = stream.title,
                text = "Merging ${stream.qualityLabel} video + audio...",
                progress = 96,
                indeterminate = true,
            )

            val muxed = LocalMediaMuxer.mergeVideoAndAudio(videoTemp, audioTemp, outputFile)
            if (!muxed) {
                if (LocalMediaMuxer.hasAudioTrack(videoTemp)) {
                    videoTemp.copyTo(outputFile, overwrite = true)
                    return@coroutineScope true
                }
                return@coroutineScope false
            }
            outputFile.exists() && outputFile.length() > 0L
        } finally {
            runCatching { videoTemp.delete() }
            runCatching { audioTemp.delete() }
        }
    }

    private suspend fun downloadProgressiveStream(
        sourceUrl: String,
        stream: ExtractedStream,
        streamUrl: String,
        headers: Map<String, String>,
        outputFile: File,
        allowImages: Boolean = false,
    ): Boolean {
        var lastUiTick = System.currentTimeMillis()
        var lastTickBytes = 0L
        var lastNotifTick = 0L

        return streamToFile(streamUrl, headers, outputFile, allowImages) { bytesDownloaded, reportedTotal ->
            val totalBytes = reportedTotal.takeIf { it > 0L } ?: stream.estimatedBytes
            val now = System.currentTimeMillis()
            val elapsedMs = now - lastUiTick
            if (elapsedMs >= 200L) {
                val deltaBytes = bytesDownloaded - lastTickBytes
                val speed = if (elapsedMs > 0) (deltaBytes * 1000L) / elapsedMs else 0L
                val eta = if (totalBytes > 0 && speed > 0) {
                    (totalBytes - bytesDownloaded).coerceAtLeast(0L) / speed
                } else {
                    -1L
                }
                DownloadStateCoordinator.updateDownloading(
                    sourceUrl = sourceUrl,
                    title = stream.title,
                    platform = stream.platform,
                    qualityLabel = stream.qualityLabel,
                    bytesDownloaded = bytesDownloaded,
                    totalBytes = totalBytes,
                    speedBytesPerSec = speed,
                    etaSeconds = eta,
                )
                lastUiTick = now
                lastTickBytes = bytesDownloaded

                if (now - lastNotifTick >= 700L) {
                    val pct = if (totalBytes > 0) {
                        ((bytesDownloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                    } else {
                        0
                    }
                    updateProgressNotification(
                        title = stream.title,
                        text = buildNotificationTelemetryLine(stream.qualityLabel, pct, speed, eta, bytesDownloaded),
                        progress = pct,
                        indeterminate = totalBytes <= 0L,
                    )
                    lastNotifTick = now
                }
            }
        }
    }

    private suspend fun streamToFile(
        url: String,
        headers: Map<String, String>,
        destination: File,
        allowImages: Boolean = false,
        onBytes: (downloaded: Long, contentLength: Long) -> Unit,
    ): Boolean {
        return TurboHttpDownloader.downloadToFile(
            client = okHttpClient,
            url = url,
            headers = headers,
            destination = destination,
            isCancelled = { DownloadStateCoordinator.cancelRequested },
            onBytes = onBytes,
            allowImages = allowImages,
        )
    }

    private fun buildNotificationTelemetryLine(
        qualityLabel: String,
        percent: Int,
        speedBytesPerSec: Long,
        etaSeconds: Long,
        downloadedBytes: Long,
    ): String {
        val etaPart = if (etaSeconds > 0L) " · ETA ${formatSecondsMmSs(etaSeconds)}" else ""
        return if (percent > 0) {
            "$qualityLabel · $percent% · ${formatTransferSpeed(speedBytesPerSec)}$etaPart"
        } else {
            "$qualityLabel · ${formatMb(downloadedBytes)} · ${formatTransferSpeed(speedBytesPerSec)}"
        }
    }

    private fun exportToMediaStoreIfSupported(
        sourceFile: File,
        displayName: String,
        mimeType: String,
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val resolver = applicationContext.contentResolver
        val isImage = mimeType.startsWith("image/", ignoreCase = true)
        val collection = if (isImage) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val values = ContentValues().apply {
            if (isImage) {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType.ifBlank { "image/jpeg" })
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Blackhole")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, mimeType.ifBlank { "video/mp4" })
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Blackhole")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val itemUri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return null
        return runCatching {
            resolver.openOutputStream(itemUri)?.use { out: OutputStream ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: error("MediaStore output stream null")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            itemUri
        }.onFailure {
            runCatching { resolver.delete(itemUri, null, null) }
        }.getOrNull()
    }

    private data class LocalVideoMeta(
        val durationMs: Long,
        val resolution: String,
        val thumbnailPath: String?,
    )

    private fun extractLocalVideoMetadata(videoFile: File, fallbackQuality: String): LocalVideoMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoFile.absolutePath)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val resolution = if (width > 0 && height > 0) "${width}x${height}" else fallbackQuality

            val frameTimeUs = if (duration > 1500L) 1_000_000L else 0L
            val bitmap = retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L)

            val thumbPath = if (bitmap != null) {
                val thumbDir = File(filesDir, "blackhole_thumbs").apply { mkdirs() }
                val thumbFile = File(thumbDir, "${videoFile.nameWithoutExtension}.jpg")
                FileOutputStream(thumbFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
                }
                bitmap.recycle()
                thumbFile.absolutePath
            } else {
                null
            }
            LocalVideoMeta(durationMs = duration, resolution = resolution, thumbnailPath = thumbPath)
        } catch (_: Exception) {
            LocalVideoMeta(durationMs = 0L, resolution = fallbackQuality, thumbnailPath = null)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun startForegroundWithNotification(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val progressChannel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_desc)
            }
            manager.createNotificationChannel(progressChannel)
        }
    }

    private fun buildNotification(
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean,
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BlackholeDownloadService::class.java).apply { action = ACTION_CANCEL_PULL },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.action_cancel), cancelIntent)
            .build()
    }

    private fun updateProgressNotification(
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean,
    ) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(title, text, progress, indeterminate))
    }

    private fun postTerminalNotification(title: String, text: String) {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(TERMINAL_NOTIFICATION_ID, notification)
    }

    private fun extensionForMime(mimeType: String): String = when {
        mimeType.contains("webp", ignoreCase = true) -> "webp"
        mimeType.contains("png", ignoreCase = true) -> "png"
        mimeType.contains("jpeg", ignoreCase = true) || mimeType.contains("jpg", ignoreCase = true) -> "jpg"
        mimeType.contains("webm", ignoreCase = true) -> "webm"
        mimeType.contains("quicktime", ignoreCase = true) -> "mov"
        mimeType.contains("matroska", ignoreCase = true) -> "mkv"
        else -> "mp4"
    }

    override fun onDestroy() {
        isServiceRunning.set(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "blackhole_downloads"
        private const val NOTIFICATION_ID = 4091
        private const val TERMINAL_NOTIFICATION_ID = 4092

        const val ACTION_START_PULL = "com.example.action.START_PULL"
        const val ACTION_CANCEL_PULL = "com.example.action.CANCEL_PULL"
        const val EXTRA_URL = "extra_url"

        private val isServiceRunning = AtomicBoolean(false)

        fun startGravityPull(context: Context, url: String) {
            val intent = Intent(context, BlackholeDownloadService::class.java).apply {
                action = ACTION_START_PULL
                putExtra(EXTRA_URL, url)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun cancelGravityPull(context: Context) {
            DownloadStateCoordinator.cancelRequested = true
            if (!isServiceRunning.get()) {
                val current = DownloadStateCoordinator.telemetry.value
                DownloadStateCoordinator.resetToArmedOrIdle(current.sourceUrl, current.platform)
                return
            }
            val intent = Intent(context, BlackholeDownloadService::class.java).apply {
                action = ACTION_CANCEL_PULL
            }
            runCatching {
                context.startService(intent)
            }.onFailure {
                val current = DownloadStateCoordinator.telemetry.value
                DownloadStateCoordinator.resetToArmedOrIdle(current.sourceUrl, current.platform)
            }
        }
    }
}
