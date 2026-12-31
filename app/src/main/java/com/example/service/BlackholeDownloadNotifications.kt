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

internal fun BlackholeDownloadService.buildNotificationTelemetryLine(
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

internal fun BlackholeDownloadService.exportToMediaStoreIfSupported(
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

internal data class LocalVideoMeta(
    val durationMs: Long,
    val resolution: String,
    val thumbnailPath: String?,
)

internal fun BlackholeDownloadService.extractLocalVideoMetadata(videoFile: File, fallbackQuality: String): LocalVideoMeta {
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

internal fun BlackholeDownloadService.startForegroundWithNotification(notification: Notification) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        startForeground(
            BlackholeDownloadService.NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    } else {
        startForeground(BlackholeDownloadService.NOTIFICATION_ID, notification)
    }
}

internal fun BlackholeDownloadService.stopForegroundCompat() {
    stopForeground(android.app.Service.STOP_FOREGROUND_REMOVE)
}

internal fun BlackholeDownloadService.ensureNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = getSystemService(NotificationManager::class.java)
        val progressChannel = NotificationChannel(
            BlackholeDownloadService.CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_desc)
        }
        manager.createNotificationChannel(progressChannel)
    }
}

internal fun BlackholeDownloadService.buildNotification(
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
        Intent(this, BlackholeDownloadService::class.java).apply { action = BlackholeDownloadService.ACTION_CANCEL_PULL },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    return NotificationCompat.Builder(this, BlackholeDownloadService.CHANNEL_ID)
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

internal fun BlackholeDownloadService.updateProgressNotification(
    title: String,
    text: String,
    progress: Int,
    indeterminate: Boolean,
) {
    val manager = getSystemService(NotificationManager::class.java)
    manager.notify(BlackholeDownloadService.NOTIFICATION_ID, buildNotification(title, text, progress, indeterminate))
}

internal fun BlackholeDownloadService.postTerminalNotification(title: String, text: String) {
    val openIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val notification = NotificationCompat.Builder(this, BlackholeDownloadService.CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_sys_download_done)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(openIntent)
        .setAutoCancel(true)
        .build()
    val manager = getSystemService(NotificationManager::class.java)
    manager.notify(BlackholeDownloadService.TERMINAL_NOTIFICATION_ID, notification)
}

internal fun BlackholeDownloadService.extensionForMime(mimeType: String): String = when {
    mimeType.contains("webp", ignoreCase = true) -> "webp"
    mimeType.contains("png", ignoreCase = true) -> "png"
    mimeType.contains("jpeg", ignoreCase = true) || mimeType.contains("jpg", ignoreCase = true) -> "jpg"
    mimeType.contains("webm", ignoreCase = true) -> "webm"
    mimeType.contains("quicktime", ignoreCase = true) -> "mov"
    mimeType.contains("matroska", ignoreCase = true) -> "mkv"
    else -> "mp4"
}
