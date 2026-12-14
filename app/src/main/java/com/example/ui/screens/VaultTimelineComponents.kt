package com.example.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosMosaicBg
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.util.formatDurationMs
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultEncryptedMediaDataSource
import com.example.vault.data.VaultFileEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class VaultCachedThumb(
    val bitmap: ImageBitmap?,
    val durationMs: Long,
)

internal object VaultThumbCache {
    private val cache = object : LruCache<String, VaultCachedThumb>(180) {}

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

private data class VaultMosaicSlot(
    val entry: VaultFileEntry,
    val weight: Float,
)

private data class VaultMosaicRow(
    val key: String,
    val datePillLabel: String,
    val slots: List<VaultMosaicSlot>,
    val rowHeight: Dp,
)

private fun buildVaultMosaicRows(
    entries: List<VaultFileEntry>,
    isWideScreen: Boolean,
    nowMs: Long = System.currentTimeMillis(),
): List<VaultMosaicRow> {
    if (entries.isEmpty()) return emptyList()

    val sorted = entries.sortedWith(
        compareByDescending<VaultFileEntry> { it.lastModifiedMs }
            .thenBy { it.displayTitle },
    )

    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val todayKey = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
    cal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterdayKey = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
    val pillFmt = SimpleDateFormat("EEE, MMM d", Locale.US)
    val dayCal = Calendar.getInstance()

    fun resolvePillLabel(ts: Long): String {
        if (ts <= 0L) return "Vault"
        dayCal.timeInMillis = ts
        val key = dayCal.get(Calendar.YEAR) * 1000L + dayCal.get(Calendar.DAY_OF_YEAR)
        return when (key) {
            todayKey -> "Today"
            yesterdayKey -> "Yesterday"
            else -> pillFmt.format(Date(ts))
        }
    }

    val rows = ArrayList<VaultMosaicRow>()
    var idx = 0
    var rowCycle = 0
    val maxPerRow = if (isWideScreen) 3 else 2

    while (idx < sorted.size) {
        val remaining = sorted.size - idx
        val takeCount = minOf(maxPerRow, remaining)
        val slice = sorted.subList(idx, idx + takeCount)
        val pillLabel = resolvePillLabel(slice.first().lastModifiedMs)

        val (weights, heightDp) = if (isWideScreen) {
            when (takeCount) {
                1 -> listOf(1f) to 230.dp
                2 -> if (rowCycle % 2 == 0) listOf(0.44f, 0.56f) to 260.dp else listOf(0.56f, 0.44f) to 260.dp
                else -> when (rowCycle % 3) {
                    0 -> listOf(0.32f, 0.38f, 0.30f) to 240.dp
                    1 -> listOf(0.40f, 0.28f, 0.32f) to 260.dp
                    else -> listOf(0.30f, 0.32f, 0.38f) to 250.dp
                }
            }
        } else {
            when (takeCount) {
                1 -> listOf(1f) to 220.dp
                else -> when (rowCycle % 3) {
                    0 -> listOf(0.56f, 0.44f) to 210.dp
                    1 -> listOf(0.42f, 0.58f) to 272.dp
                    else -> listOf(0.58f, 0.42f) to 272.dp
                }
            }
        }

        val slots = slice.mapIndexed { i, e ->
            VaultMosaicSlot(entry = e, weight = weights.getOrElse(i) { 1f })
        }
        rows += VaultMosaicRow(
            key = "vault_row_${slice.joinToString("_") { it.uriString }}",
            datePillLabel = pillLabel,
            slots = slots,
            rowHeight = heightDp,
        )
        idx += takeCount
        rowCycle++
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
    contentTopPadding: Dp = 0.dp,
    contentBottomPadding: Dp = 104.dp,
) {
    if (entries.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(PhotosMosaicBg)
                .padding(top = contentTopPadding, bottom = contentBottomPadding),
            contentAlignment = Alignment.Center,
        ) {
            emptyStateContent()
        }
        return
    }

    val isSelectionMode = selectedUris.isNotEmpty()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    var trackHeightPx by remember { mutableIntStateOf(0) }
    var isDraggingFastScroll by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(PhotosMosaicBg),
    ) {
        val isWideScreen = maxWidth >= 600.dp
        val mosaicRows = remember(entries, isWideScreen) {
            buildVaultMosaicRows(entries, isWideScreen = isWideScreen)
        }

        val scrollFraction by remember(mosaicRows.size) {
            derivedStateOf {
                val visibleCount = listState.layoutInfo.visibleItemsInfo.size
                val maxFirst = (mosaicRows.size - visibleCount).coerceAtLeast(1)
                (listState.firstVisibleItemIndex.toFloat() / maxFirst.toFloat()).coerceIn(0f, 1f)
            }
        }

        val activeDateLabel by remember(mosaicRows) {
            derivedStateOf {
                val firstIdx = listState.firstVisibleItemIndex.coerceIn(0, (mosaicRows.size - 1).coerceAtLeast(0))
                mosaicRows.getOrNull(firstIdx)?.datePillLabel ?: "Vault"
            }
        }

        LaunchedEffect(activeDateLabel) {
            onActiveDateChanged(activeDateLabel)
        }

        val showFastScroller = mosaicRows.size > 6
        val showFastScrollOverlay = showFastScroller && (listState.isScrollInProgress || isDraggingFastScroll)
        val thumbFraction = if (isDraggingFastScroll) dragFraction else scrollFraction

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = contentTopPadding, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("vault_gallery_grid"),
        ) {
            items(
                items = mosaicRows,
                key = { it.key },
            ) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(row.rowHeight),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    row.slots.forEach { slot ->
                        val entry = slot.entry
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
                                .weight(slot.weight)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }

        if (showFastScroller) {
            val thumbHeightPx = with(density) { 48.dp.toPx() }
            val usableTrackPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
            val thumbOffsetYPx = (thumbFraction * usableTrackPx).roundToInt()

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(44.dp)
                    .padding(top = 64.dp, bottom = contentBottomPadding + 8.dp)
                    .onSizeChanged { trackHeightPx = it.height }
                    .pointerInput(mosaicRows.size, trackHeightPx) {
                        detectVerticalDragGestures(
                            onDragStart = { offset ->
                                isDraggingFastScroll = true
                                val frac = (offset.y / trackHeightPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                                dragFraction = frac
                                val target = (frac * (mosaicRows.size - 1)).roundToInt()
                                    .coerceIn(0, (mosaicRows.size - 1).coerceAtLeast(0))
                                coroutineScope.launch { listState.scrollToItem(target) }
                            },
                            onVerticalDrag = { change, _ ->
                                change.consume()
                                val frac = (change.position.y / trackHeightPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                                dragFraction = frac
                                val target = (frac * (mosaicRows.size - 1)).roundToInt()
                                    .coerceIn(0, (mosaicRows.size - 1).coerceAtLeast(0))
                                coroutineScope.launch { listState.scrollToItem(target) }
                            },
                            onDragEnd = { isDraggingFastScroll = false },
                            onDragCancel = { isDraggingFastScroll = false },
                        )
                    },
            ) {
                AnimatedVisibility(
                    visible = showFastScrollOverlay,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset { IntOffset(0, thumbOffsetYPx) },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (activeDateLabel.isNotBlank()) {
                            Surface(
                                color = PhotosSurfaceElevated.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.75.dp, PhotosOutlineSubtle),
                                shadowElevation = 6.dp,
                            ) {
                                Text(
                                    text = activeDateLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = PhotosTextPrimary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Surface(
                            color = if (isDraggingFastScroll) PhotosAccentBlue else PhotosSurfaceElevated,
                            shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                            border = BorderStroke(0.75.dp, PhotosOutlineSubtle),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .width(34.dp)
                                .height(48.dp)
                                .testTag("vault_fast_scroller_thumb"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.UnfoldMore,
                                    contentDescription = "Fast scroll",
                                    tint = if (isDraggingFastScroll) PhotosOnAccentBlue else PhotosTextPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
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
            value = loadVaultMediaThumb(context, cipher, entry)
        }
    }

    val tileScale by animateFloatAsState(
        targetValue = if (isSelected) 0.88f else 1f,
        label = "vault_tile_scale",
    )
    val tileCorner by animateDpAsState(
        targetValue = if (isSelected) 12.dp else 0.dp,
        label = "vault_tile_corner",
    )

    val bitmap = thumbResult?.bitmap
    val durationMs = thumbResult?.durationMs ?: 0L

    Box(
        modifier = modifier
            .background(
                if (isSelected) PhotosAccentBlueContainer.copy(alpha = 0.35f) else PhotosMosaicBg,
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
                        .background(
                            Brush.linearGradient(
                                colors = listOf(PhotosSurfaceDark, PhotosSurfaceElevated),
                            ),
                        ),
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
                        .height(44.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.42f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (durationMs > 0L) {
                        Text(
                            text = formatDurationMs(durationMs),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = "Video ${entry.displayTitle}",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) PhotosOnAccentBlue else Color.Black.copy(alpha = 0.52f),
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
    val loaded = withContext(Dispatchers.IO) {
        if (entry.category == VaultCategory.VIDEOS) {
            decodeVideoThumbAndDuration(context, cipher, entry)
        } else {
            VaultCachedThumb(
                bitmap = decodePhotoThumb(cipher, entry, maxDim = 540),
                durationMs = 0L,
            )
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
        val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(0L)
        VaultCachedThumb(
            bitmap = frame?.asImageBitmap(),
            durationMs = durationMs,
        )
    } catch (_: Throwable) {
        VaultCachedThumb(bitmap = null, durationMs = 0L)
    } finally {
        runCatching { retriever.release() }
    }
}
