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

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private val VaultThumbDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(3)
private val VaultVideoDecodeSemaphore = Semaphore(3)
private val VaultQualityProbeSemaphore = Semaphore(2)
private val VaultTilePlaceholderBrush = Brush.linearGradient(
    colors = listOf(PhotosSurfaceDark, PhotosSurfaceElevated),
)
private val VaultVideoTileTopScrimBrush = Brush.verticalGradient(
    colors = listOf(
        Color.Black.copy(alpha = 0.48f),
        Color.Transparent,
    ),
)

data class VaultCachedThumb(
    val bitmap: ImageBitmap?,
    val durationMs: Long,
)

data class VaultVideoQualityMetrics(
    val width: Int,
    val height: Int,
    val bitrateBps: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
) {
    val pixelArea: Long
        get() = width.coerceAtLeast(0).toLong() * height.coerceAtLeast(0).toLong()

    val minDimension: Int
        get() = minOf(width.coerceAtLeast(0), height.coerceAtLeast(0))

    val effectiveBitrateBps: Long
        get() = when {
            bitrateBps > 0L -> bitrateBps
            durationMs > 0L && sizeBytes > 0L -> (sizeBytes * 8_000L) / durationMs
            else -> 0L
        }
}

object VaultVideoQualityRanker {
    fun isBetterQuality(
        candidate: VaultVideoQualityMetrics,
        currentBest: VaultVideoQualityMetrics,
    ): Boolean {
        val candArea = candidate.pixelArea
        val bestArea = currentBest.pixelArea
        if (candArea != bestArea) return candArea > bestArea

        val candMin = candidate.minDimension
        val bestMin = currentBest.minDimension
        if (candMin != bestMin) return candMin > bestMin

        val candBitrate = candidate.effectiveBitrateBps
        val bestBitrate = currentBest.effectiveBitrateBps
        if (candBitrate != bestBitrate) return candBitrate > bestBitrate

        if (candidate.sizeBytes != currentBest.sizeBytes) {
            return candidate.sizeBytes > currentBest.sizeBytes
        }
        return candidate.lastModifiedMs > currentBest.lastModifiedMs
    }

    fun selectBestIndex(metricsList: List<VaultVideoQualityMetrics>): Int {
        if (metricsList.isEmpty()) return -1
        var bestIdx = 0
        for (i in 1 until metricsList.size) {
            if (isBetterQuality(metricsList[i], metricsList[bestIdx])) {
                bestIdx = i
            }
        }
        return bestIdx
    }
}

internal object VaultThumbCache {
    private val cache = object : LruCache<String, VaultCachedThumb>(180) {}
    private val qualityCache = object : LruCache<String, VaultVideoQualityMetrics>(240) {}

    private fun buildKey(entry: VaultFileEntry): String =
        "${entry.uriString}|${entry.localFilePath.orEmpty()}|${entry.lastModifiedMs}|${entry.sizeBytes}"

    fun get(entry: VaultFileEntry): VaultCachedThumb? = synchronized(cache) {
        cache.get(buildKey(entry))
    }

    fun put(entry: VaultFileEntry, value: VaultCachedThumb) {
        if (value.bitmap != null) {
            synchronized(cache) {
                cache.put(buildKey(entry), value)
            }
        }
    }

    fun getQuality(entry: VaultFileEntry): VaultVideoQualityMetrics? = synchronized(qualityCache) {
        qualityCache.get(buildKey(entry))
    }

    fun putQuality(entry: VaultFileEntry, metrics: VaultVideoQualityMetrics) {
        synchronized(qualityCache) {
            qualityCache.put(buildKey(entry), metrics)
        }
    }
}

sealed interface VaultTimelineItem {
    data class Header(
        val dayKey: Long,
        val title: String,
        val bubbleLabel: String,
        val entries: List<VaultFileEntry>,
    ) : VaultTimelineItem

    data class MediaItem(
        val entry: VaultFileEntry,
        val dayKey: Long,
    ) : VaultTimelineItem
}

internal fun buildVaultTimelineSections(
    entries: List<VaultFileEntry>,
    nowMs: Long = System.currentTimeMillis(),
): List<VaultTimelineItem> {
    if (entries.isEmpty()) return emptyList()

    val sorted = entries.sortedWith(
        compareByDescending<VaultFileEntry> { it.lastModifiedMs }
            .thenBy { it.displayTitle },
    )

    val cal = Calendar.getInstance()
    cal.timeInMillis = nowMs
    val todayKey = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
    cal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterdayKey = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)

    val dayMonthYearFmt = SimpleDateFormat("MMM d, yyyy", Locale.US)
    val monthYearFmt = SimpleDateFormat("MMMM yyyy", Locale.US)

    val grouped = LinkedHashMap<Long, MutableList<VaultFileEntry>>()
    val dayCal = Calendar.getInstance()
    for (entry in sorted) {
        val ts = entry.lastModifiedMs
        val dayKey = if (ts > 0L) {
            dayCal.timeInMillis = ts
            dayCal.get(Calendar.YEAR) * 1000L + dayCal.get(Calendar.DAY_OF_YEAR)
        } else {
            -1L
        }
        grouped.getOrPut(dayKey) { mutableListOf() }.add(entry)
    }

    val result = ArrayList<VaultTimelineItem>(grouped.size + sorted.size)
    for ((dayKey, sectionEntries) in grouped) {
        val sampleTs = sectionEntries.first().lastModifiedMs
        val title = when {
            dayKey < 0L || sampleTs <= 0L -> "Unknown Date"
            dayKey == todayKey -> "Today"
            dayKey == yesterdayKey -> "Yesterday"
            else -> dayMonthYearFmt.format(Date(sampleTs))
        }
        val bubbleLabel = when {
            dayKey < 0L || sampleTs <= 0L -> "Unknown"
            dayKey == todayKey -> "Today"
            else -> monthYearFmt.format(Date(sampleTs))
        }
        result += VaultTimelineItem.Header(
            dayKey = dayKey,
            title = title,
            bubbleLabel = bubbleLabel,
            entries = sectionEntries,
        )
        for (entry in sectionEntries) {
            result += VaultTimelineItem.MediaItem(entry = entry, dayKey = dayKey)
        }
    }
    return result
}

internal sealed interface VaultGalleryListRow {
    val key: String
    val dateLabel: String

    data class DateHeader(
        override val key: String,
        override val dateLabel: String,
    ) : VaultGalleryListRow

    data class GridRow(
        override val key: String,
        override val dateLabel: String,
        val entries: List<VaultFileEntry>,
    ) : VaultGalleryListRow
}

internal fun buildVaultGalleryGridRows(
    entries: List<VaultFileEntry>,
    columns: Int = 3,
    nowMs: Long = System.currentTimeMillis(),
): List<VaultGalleryListRow> {
    if (entries.isEmpty()) return emptyList()
    val safeCols = columns.coerceAtLeast(1)
    val sorted = entries.sortedWith(
        compareByDescending<VaultFileEntry> { it.lastModifiedMs }
            .thenBy { it.displayTitle },
    )

    val dayCal = Calendar.getInstance()
    val grouped = LinkedHashMap<Long, MutableList<VaultFileEntry>>()
    for (entry in sorted) {
        val ts = entry.lastModifiedMs
        val dayKey = if (ts > 0L) {
            dayCal.timeInMillis = ts
            dayCal.get(Calendar.YEAR) * 1000L + dayCal.get(Calendar.DAY_OF_YEAR)
        } else {
            -1L
        }
        grouped.getOrPut(dayKey) { mutableListOf() }.add(entry)
    }

    val rows = ArrayList<VaultGalleryListRow>()
    for ((dayKey, sectionEntries) in grouped) {
        val label = formatGallerySectionDate(sectionEntries.first().lastModifiedMs, nowMs)
        rows += VaultGalleryListRow.DateHeader(
            key = "vault_hdr_$dayKey",
            dateLabel = label,
        )
        sectionEntries.chunked(safeCols).forEachIndexed { chunkIdx, chunk ->
            rows += VaultGalleryListRow.GridRow(
                key = "vault_row_${dayKey}_${chunkIdx}_${chunk.first().uriString}",
                dateLabel = label,
                entries = chunk,
            )
        }
    }
    return rows
}

@Composable
fun VaultPhotosTimelineGrid(
    entries: List<VaultFileEntry>,
    cipher: VaultCipher,
    selectedUris: Set<String>,
    onToggleSelection: (VaultFileEntry) -> Unit,
    onOpenEntry: (VaultFileEntry) -> Unit,
    emptyStateContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    onActiveDateChanged: (String) -> Unit = {},
    heroContent: (@Composable () -> Unit)? = null,
    contentTopPadding: Dp = 0.dp,
    contentBottomPadding: Dp = 32.dp,
) {
    val appContext = LocalContext.current.applicationContext
    val isSelectionMode = selectedUris.isNotEmpty()
    val galleryRows = remember(entries) {
        buildVaultGalleryGridRows(entries = entries, columns = 3)
    }

    val activeDateLabel by remember(galleryRows, heroContent) {
        derivedStateOf {
            val heroOffset = if (heroContent != null) 1 else 0
            val idx = (listState.firstVisibleItemIndex - heroOffset)
                .coerceIn(0, (galleryRows.size - 1).coerceAtLeast(0))
            galleryRows.getOrNull(idx)?.dateLabel ?: "Vault"
        }
    }

    LaunchedEffect(activeDateLabel) {
        onActiveDateChanged(activeDateLabel)
    }

    LaunchedEffect(listState, galleryRows, heroContent) {
        val heroOffset = if (heroContent != null) 1 else 0
        androidx.compose.runtime.snapshotFlow {
            listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        }
            .map { lastIdx -> (lastIdx - heroOffset).coerceAtLeast(0) }
            .distinctUntilChanged()
            .collect { rowIdx ->
                val upcomingEntries = ArrayList<VaultFileEntry>(12)
                for (i in (rowIdx + 1)..minOf(rowIdx + 4, galleryRows.lastIndex)) {
                    val row = galleryRows[i]
                    if (row is VaultGalleryListRow.GridRow) {
                        for (entry in row.entries) {
                            if (VaultThumbCache.get(entry) == null) {
                                upcomingEntries.add(entry)
                            }
                        }
                    }
                }
                if (upcomingEntries.isNotEmpty()) {
                    coroutineScope {
                        upcomingEntries.take(9).forEach { nextEntry ->
                            launch(VaultThumbDispatcher) {
                                loadVaultMediaThumb(appContext, cipher, nextEntry)
                            }
                        }
                    }
                }
            }
    }

    val totalLazyItems = (if (heroContent != null) 1 else 0) +
        if (galleryRows.isEmpty()) 1 else galleryRows.size

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GalleryPureBlack),
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = contentTopPadding, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("vault_gallery_grid"),
        ) {
            if (heroContent != null) {
                item(key = "vault_gallery_hero", contentType = "vault_hero") {
                    heroContent()
                }
            }

            if (galleryRows.isEmpty()) {
                item(key = "vault_gallery_empty", contentType = "vault_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        emptyStateContent()
                    }
                }
            } else {
                items(
                    items = galleryRows,
                    key = { it.key },
                    contentType = { row ->
                        when (row) {
                            is VaultGalleryListRow.DateHeader -> "vault_date_header"
                            is VaultGalleryListRow.GridRow -> "vault_grid_row"
                        }
                    },
                ) { row ->
                    when (row) {
                        is VaultGalleryListRow.DateHeader -> {
                            GalleryDateSectionHeader(title = row.dateLabel)
                        }
                        is VaultGalleryListRow.GridRow -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                row.entries.forEach { entry ->
                                    val isSelected = entry.uriString in selectedUris
                                    VaultPhotosMediaTile(
                                        entry = entry,
                                        cipher = cipher,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = isSelected,
                                        onClick = {
                                            if (isSelectionMode) {
                                                onToggleSelection(entry)
                                            } else {
                                                onOpenEntry(entry)
                                            }
                                        },
                                        onLongClick = { onToggleSelection(entry) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f),
                                    )
                                }
                                repeat((3 - row.entries.size).coerceAtLeast(0)) {
                                    Spacer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        GalleryFastScrollerOverlay(
            listState = listState,
            totalItemCount = totalLazyItems,
            activeDateLabel = activeDateLabel,
            topPadding = 72.dp,
            bottomPadding = contentBottomPadding + 8.dp,
            onDragStateChanged = {},
            thumbTestTag = "vault_fast_scroller_thumb",
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultPhotosMediaTile(
    entry: VaultFileEntry,
    cipher: VaultCipher,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val isVideo = entry.category == VaultCategory.VIDEOS

    val cachedInitial = remember(entry.uriString, entry.localFilePath, entry.lastModifiedMs, entry.sizeBytes) {
        VaultThumbCache.get(entry)
    }

    val thumbResult by produceState<VaultCachedThumb?>(
        initialValue = cachedInitial,
        entry.uriString,
        entry.localFilePath,
        entry.category,
    ) {
        if (value == null) {
            value = loadVaultMediaThumb(appContext, cipher, entry)
        }
    }

    val tileScale by animateFloatAsState(
        targetValue = if (isSelected) 0.88f else 1f,
        label = "vault_tile_scale",
    )
    val tileCorner by animateDpAsState(
        targetValue = if (isSelected) 10.dp else 0.dp,
        label = "vault_tile_corner",
    )

    val bitmap = thumbResult?.bitmap
    val durationMs = thumbResult?.durationMs ?: 0L

    Box(
        modifier = modifier
            .background(
                if (isSelected) PhotosAccentBlueContainer.copy(alpha = 0.35f) else GalleryPureBlack,
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("vault_entry_${entry.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = tileScale
                    scaleY = tileScale
                }
                .clip(RoundedCornerShape(tileCorner))
                .background(PhotosSurfaceDark)
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = 2.dp,
                            color = PhotosAccentBlue,
                            shape = RoundedCornerShape(tileCorner),
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = entry.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(VaultTilePlaceholderBrush),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Rounded.PlayArrow else Icons.Rounded.Image,
                        contentDescription = entry.displayTitle,
                        tint = PhotosTextSecondary.copy(alpha = 0.65f),
                        modifier = Modifier.size(30.dp),
                    )
                }
            }

            if (isVideo) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .align(Alignment.TopCenter)
                        .background(VaultVideoTileTopScrimBrush),
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 5.dp, end = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (durationMs > 0L) {
                        Text(
                            text = formatDurationMs(durationMs),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = "Video ${entry.displayTitle}",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) PhotosOnAccentBlue else Color.Black.copy(alpha = 0.56f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isSelected) "Selected" else "Select",
                    tint = if (isSelected) PhotosAccentBlue else Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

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

private fun decodePhotoThumb(cipher: VaultCipher, entry: VaultFileEntry, maxDim: Int): ImageBitmap? {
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

private fun downscaleThumbIfNeeded(bitmap: Bitmap, maxDim: Int = 400): Bitmap {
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

private fun decodeVideoThumbAndDuration(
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

private fun probeVideoQualityMetrics(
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

private fun captureCrispHeroVideoFrame(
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
