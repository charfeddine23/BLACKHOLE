package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GalleryDateSectionHeader
import com.example.ui.components.GalleryFastScrollerOverlay
import com.example.ui.components.GalleryPureBlack
import com.example.ui.components.formatGallerySectionDate
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextSecondary
import com.example.util.formatDurationMs
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultEncryptedMediaDataSource
import com.example.vault.data.VaultFileEntry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal suspend fun loadVaultMediaThumb(
    context: Context,
    cipher: VaultCipher,
    entry: VaultFileEntry,
): VaultCachedThumb {
    VaultThumbCache.get(entry)?.let { return it }
    val loaded = withContext(VaultThumbDispatcher) {
        VaultVideoDecodeSemaphore.withPermit {
            VaultThumbCache.get(entry)?.let { return@withPermit it }
            if (entry.category == VaultCategory.VIDEOS) {
                decodeVideoThumbAndDuration(context, cipher, entry)
            } else {
                VaultCachedThumb(
                    bitmap = decodePhotoThumb(cipher, entry, maxDim = 420)?.also { it.prepareToDraw() },
                    durationMs = 0L,
                )
            }
        }
    }
    VaultThumbCache.put(entry, loaded)
    return loaded
}

internal fun decodePhotoThumb(cipher: VaultCipher, entry: VaultFileEntry, maxDim: Int): ImageBitmap? {
    val localFile = entry.localFilePath?.let(::File)?.takeIf { it.exists() }
    val uri = Uri.parse(entry.uriString)
    fun openStream() = if (localFile != null) {
        cipher.openDecryptedInputStream(localFile)
    } else {
        cipher.openDecryptedInputStream(uri)
    }

    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream().use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val longest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (longest / sampleSize > maxDim && sampleSize < 32) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        openStream().use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
        }
    }.getOrNull()
}

internal fun downscaleThumbIfNeeded(bitmap: Bitmap, maxDim: Int = 400): Bitmap {
    val longest = maxOf(bitmap.width, bitmap.height)
    if (longest <= maxDim || longest <= 0) return bitmap
    val ratio = maxDim.toFloat() / longest.toFloat()
    val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
    val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    return runCatching {
        Bitmap.createScaledBitmap(bitmap, targetW, targetH, true).also { scaled ->
            if (scaled !== bitmap) bitmap.recycle()
        }
    }.getOrDefault(bitmap)
}

internal fun decodeVideoThumbAndDuration(
    context: Context,
    cipher: VaultCipher,
    entry: VaultFileEntry,
): VaultCachedThumb {
    val retriever = MediaMetadataRetriever()
    return try {
        val localFile = entry.localFilePath?.let(::File)?.takeIf { it.exists() }
        val dataSource = VaultEncryptedMediaDataSource(
            context = context.applicationContext,
            cipher = cipher,
            localFile = localFile,
            uri = Uri.parse(entry.uriString),
        )
        retriever.setDataSource(dataSource)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()
            ?.coerceAtLeast(0L)
            ?: 0L
        val rawFrame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                500_000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                400,
                400,
            ) ?: retriever.getScaledFrameAtTime(
                0L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                400,
                400,
            )
        } else {
            retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L)
        }
        val compactFrame = rawFrame?.let { downscaleThumbIfNeeded(it, 400).asImageBitmap() }
            ?.also { it.prepareToDraw() }
        VaultCachedThumb(
            bitmap = compactFrame,
            durationMs = durationMs,
        )
    } catch (_: Throwable) {
        VaultCachedThumb(bitmap = null, durationMs = 0L)
    } finally {
        runCatching { retriever.release() }
    }
}

internal fun probeVideoQualityMetrics(
    context: Context,
    cipher: VaultCipher,
    entry: VaultFileEntry,
): VaultVideoQualityMetrics {
    VaultThumbCache.getQuality(entry)?.let { return it }
    val retriever = MediaMetadataRetriever()
    val metrics = try {
        val localFile = entry.localFilePath?.let(::File)?.takeIf { it.exists() }
        val dataSource = VaultEncryptedMediaDataSource(
            context = context.applicationContext,
            cipher = cipher,
            localFile = localFile,
            uri = Uri.parse(entry.uriString),
        )
        retriever.setDataSource(dataSource)
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        VaultVideoQualityMetrics(
            width = width,
            height = height,
            bitrateBps = bitrate,
            durationMs = durationMs,
            sizeBytes = entry.sizeBytes,
            lastModifiedMs = entry.lastModifiedMs,
        )
    } catch (_: Throwable) {
        VaultVideoQualityMetrics(
            width = 0,
            height = 0,
            bitrateBps = 0L,
            durationMs = 0L,
            sizeBytes = entry.sizeBytes,
            lastModifiedMs = entry.lastModifiedMs,
        )
    } finally {
        runCatching { retriever.release() }
    }
    VaultThumbCache.putQuality(entry, metrics)
    return metrics
}

internal suspend fun loadHighestQualityVaultVideoCover(
    context: Context,
    cipher: VaultCipher,
    videoEntries: List<VaultFileEntry>,
): ImageBitmap? {
    if (videoEntries.isEmpty()) return null
    return withContext(VaultThumbDispatcher) {
        val metrics = coroutineScope {
            videoEntries.map { entry ->
                async {
                    VaultQualityProbeSemaphore.withPermit {
                        probeVideoQualityMetrics(context, cipher, entry)
                    }
                }
            }.awaitAll()
        }
        val bestIdx = VaultVideoQualityRanker.selectBestIndex(metrics)
        if (bestIdx !in videoEntries.indices) return@withContext null

        // Try best video first, falling back through ranked candidates if frame decode fails
        val rankedIndices = videoEntries.indices.sortedWith { a, b ->
            when {
                a == b -> 0
                VaultVideoQualityRanker.isBetterQuality(metrics[a], metrics[b]) -> -1
                else -> 1
            }
        }
        for (idx in rankedIndices) {
            val candidate = videoEntries[idx]
            val candidateMetrics = metrics[idx]
            val frame = captureCrispHeroVideoFrame(context, cipher, candidate, candidateMetrics.durationMs)
            if (frame != null) return@withContext frame
        }
        null
    }
}

internal fun captureCrispHeroVideoFrame(
    context: Context,
    cipher: VaultCipher,
    entry: VaultFileEntry,
    durationMs: Long,
): ImageBitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        val localFile = entry.localFilePath?.let(::File)?.takeIf { it.exists() }
        val dataSource = VaultEncryptedMediaDataSource(
            context = context.applicationContext,
            cipher = cipher,
            localFile = localFile,
            uri = Uri.parse(entry.uriString),
        )
        retriever.setDataSource(dataSource)
        val targetTimeUs = when {
            durationMs > 4_000L -> (durationMs * 180L).coerceIn(800_000L, 6_000_000L)
            durationMs > 1_000L -> (durationMs * 350L).coerceAtLeast(500_000L)
            else -> 500_000L
        }
        val frame = retriever.getFrameAtTime(targetTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(0L)
        frame?.asImageBitmap()
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}
