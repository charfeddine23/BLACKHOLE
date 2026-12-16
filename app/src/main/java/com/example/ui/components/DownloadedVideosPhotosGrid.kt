package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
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
import com.example.data.local.DownloadedVideoEntity
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.util.formatDurationMs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal data class DownloadCachedThumb(
    val bitmap: ImageBitmap?,
    val durationMs: Long,
)

private object DownloadThumbCache {
    private val cache = object : LruCache<String, DownloadCachedThumb>(180) {}

    private fun buildKey(video: DownloadedVideoEntity): String =
        "${video.id}|${video.thumbnailPath.orEmpty()}|${video.filePath}|${video.createdAt}|${video.fileSizeBytes}"

    fun get(video: DownloadedVideoEntity): DownloadCachedThumb? = synchronized(cache) {
        cache.get(buildKey(video))
    }

    fun put(video: DownloadedVideoEntity, value: DownloadCachedThumb) {
        if (value.bitmap != null) {
            synchronized(cache) {
                cache.put(buildKey(video), value)
            }
        }
    }
}

sealed interface DownloadTimelineItem {
    data class Header(
        val dayKey: Long,
        val title: String,
        val bubbleLabel: String,
        val videos: List<DownloadedVideoEntity>,
    ) : DownloadTimelineItem

    data class VideoTile(
        val video: DownloadedVideoEntity,
        val dayKey: Long,
    ) : DownloadTimelineItem
}

internal fun buildDownloadTimelineSections(
    videos: List<DownloadedVideoEntity>,
    nowMs: Long = System.currentTimeMillis(),
): List<DownloadTimelineItem> {
    if (videos.isEmpty()) return emptyList()

    val sorted = videos.sortedWith(
        compareByDescending<DownloadedVideoEntity> { it.createdAt }
            .thenBy { it.title },
    )

    val cal = Calendar.getInstance()
    cal.timeInMillis = nowMs
    val todayKey = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
    cal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterdayKey = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)

    val dayMonthYearFmt = SimpleDateFormat("MMM d, yyyy", Locale.US)
    val monthYearFmt = SimpleDateFormat("MMMM yyyy", Locale.US)

    val grouped = LinkedHashMap<Long, MutableList<DownloadedVideoEntity>>()
    val dayCal = Calendar.getInstance()
    for (video in sorted) {
        val ts = video.createdAt
        val dayKey = if (ts > 0L) {
            dayCal.timeInMillis = ts
            dayCal.get(Calendar.YEAR) * 1000L + dayCal.get(Calendar.DAY_OF_YEAR)
        } else {
            -1L
        }
        grouped.getOrPut(dayKey) { mutableListOf() }.add(video)
    }

    val result = ArrayList<DownloadTimelineItem>(grouped.size + sorted.size)
    for ((dayKey, sectionVideos) in grouped) {
        val sampleTs = sectionVideos.first().createdAt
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
        result += DownloadTimelineItem.Header(
            dayKey = dayKey,
            title = title,
            bubbleLabel = bubbleLabel,
            videos = sectionVideos,
        )
        for (video in sectionVideos) {
            result += DownloadTimelineItem.VideoTile(video = video, dayKey = dayKey)
        }
    }
    return result
}

internal sealed interface DownloadGalleryListRow {
    val key: String
    val dateLabel: String

    data class DateHeader(
        override val key: String,
        override val dateLabel: String,
    ) : DownloadGalleryListRow

    data class GridRow(
        override val key: String,
        override val dateLabel: String,
        val videos: List<DownloadedVideoEntity>,
    ) : DownloadGalleryListRow
}

internal fun buildDownloadGalleryGridRows(
    videos: List<DownloadedVideoEntity>,
    columns: Int = 3,
    nowMs: Long = System.currentTimeMillis(),
): List<DownloadGalleryListRow> {
    if (videos.isEmpty()) return emptyList()
    val safeCols = columns.coerceAtLeast(1)
    val sorted = videos.sortedWith(
        compareByDescending<DownloadedVideoEntity> { it.createdAt }
            .thenBy { it.title },
    )

    val dayCal = Calendar.getInstance()
    val grouped = LinkedHashMap<Long, MutableList<DownloadedVideoEntity>>()
    for (video in sorted) {
        val ts = video.createdAt
        val dayKey = if (ts > 0L) {
            dayCal.timeInMillis = ts
            dayCal.get(Calendar.YEAR) * 1000L + dayCal.get(Calendar.DAY_OF_YEAR)
        } else {
            -1L
        }
        grouped.getOrPut(dayKey) { mutableListOf() }.add(video)
    }

    val rows = ArrayList<DownloadGalleryListRow>()
    for ((dayKey, sectionVideos) in grouped) {
        val label = formatGallerySectionDate(sectionVideos.first().createdAt, nowMs)
        rows += DownloadGalleryListRow.DateHeader(
            key = "dl_hdr_$dayKey",
            dateLabel = label,
        )
        sectionVideos.chunked(safeCols).forEachIndexed { chunkIdx, chunk ->
            rows += DownloadGalleryListRow.GridRow(
                key = "dl_row_${dayKey}_${chunkIdx}_${chunk.first().id}",
                dateLabel = label,
                videos = chunk,
            )
        }
    }
    return rows
}

@Composable
internal fun DownloadedVideosPhotosGrid(
    videos: List<DownloadedVideoEntity>,
    listState: LazyListState,
    selectedIds: Set<Long>,
    onToggleSelection: (DownloadedVideoEntity) -> Unit,
    onOpenVideo: (DownloadedVideoEntity) -> Unit,
    onActiveDateChanged: (String) -> Unit = {},
    onFastScrollDragChanged: (Boolean) -> Unit = {},
    heroContent: (@Composable () -> Unit)? = null,
    emptyOrNoMatchContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    contentTopPadding: Dp = 0.dp,
    contentBottomPadding: Dp = 32.dp,
) {
    val isSelectionMode = selectedIds.isNotEmpty()
    val galleryRows = remember(videos) {
        buildDownloadGalleryGridRows(videos = videos, columns = 3)
    }

    val activeDateLabel by remember(galleryRows, heroContent) {
        derivedStateOf {
            val heroOffset = if (heroContent != null) 1 else 0
            val idx = (listState.firstVisibleItemIndex - heroOffset)
                .coerceIn(0, (galleryRows.size - 1).coerceAtLeast(0))
            galleryRows.getOrNull(idx)?.dateLabel ?: "Downloads"
        }
    }

    LaunchedEffect(activeDateLabel) {
        onActiveDateChanged(activeDateLabel)
    }

    val totalLazyItems = (if (heroContent != null) 1 else 0) +
        if (galleryRows.isEmpty() && emptyOrNoMatchContent != null) 1 else galleryRows.size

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
                .testTag("downloads_photos_grid"),
        ) {
            if (heroContent != null) {
                item(key = "downloads_gallery_hero") {
                    heroContent()
                }
            }

            if (galleryRows.isEmpty() && emptyOrNoMatchContent != null) {
                item(key = "downloads_empty_or_nomatch") {
                    emptyOrNoMatchContent()
                }
            } else {
                items(
                    items = galleryRows,
                    key = { it.key },
                ) { row ->
                    when (row) {
                        is DownloadGalleryListRow.DateHeader -> {
                            GalleryDateSectionHeader(title = row.dateLabel)
                        }
                        is DownloadGalleryListRow.GridRow -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                row.videos.forEach { video ->
                                    val isSelected = video.id in selectedIds
                                    DownloadPhotosVideoTile(
                                        video = video,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = isSelected,
                                        onClick = {
                                            if (isSelectionMode) {
                                                onToggleSelection(video)
                                            } else {
                                                onOpenVideo(video)
                                            }
                                        },
                                        onLongClick = { onToggleSelection(video) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f),
                                    )
                                }
                                repeat((3 - row.videos.size).coerceAtLeast(0)) {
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
            onDragStateChanged = onFastScrollDragChanged,
            thumbTestTag = "downloads_fast_scroller_thumb",
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadPhotosVideoTile(
    video: DownloadedVideoEntity,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val cachedInitial = remember(video.id, video.thumbnailPath, video.filePath, video.createdAt, video.fileSizeBytes) {
        DownloadThumbCache.get(video)
    }

    val thumbResult by produceState<DownloadCachedThumb?>(
        initialValue = cachedInitial,
        video.id,
        video.thumbnailPath,
        video.filePath,
    ) {
        if (value == null) {
            value = loadDownloadedVideoThumb(context, video)
        }
    }

    val tileScale by animateFloatAsState(
        targetValue = if (isSelected) 0.88f else 1f,
        label = "download_tile_scale",
    )
    val tileCorner by animateDpAsState(
        targetValue = if (isSelected) 10.dp else 0.dp,
        label = "download_tile_corner",
    )

    val bitmap = thumbResult?.bitmap
    val durationMs = (thumbResult?.durationMs ?: 0L).takeIf { it > 0L } ?: video.durationMs

    Box(
        modifier = modifier
            .background(
                if (isSelected) PhotosAccentBlueContainer.copy(alpha = 0.35f) else GalleryPureBlack,
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("video_card_${video.id}"),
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
                    contentDescription = video.title,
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
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = video.title,
                        tint = PhotosAccentBlue.copy(alpha = 0.7f),
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.45f),
                                Color.Transparent,
                            ),
                        ),
                    ),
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
                    contentDescription = "Play ${video.title}",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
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

internal suspend fun loadDownloadedVideoThumb(
    context: Context,
    video: DownloadedVideoEntity,
): DownloadCachedThumb {
    DownloadThumbCache.get(video)?.let { return it }
    val loaded = withContext(Dispatchers.IO) {
        val decodedThumb = video.thumbnailPath
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
            ?.takeIf { it.exists() }
            ?.let { thumbFile ->
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(thumbFile.absolutePath, bounds)
                    val longest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                    var sampleSize = 1
                    while (longest / sampleSize > 540 && sampleSize < 32) {
                        sampleSize *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    BitmapFactory.decodeFile(thumbFile.absolutePath, opts)?.asImageBitmap()
                }.getOrNull()
            }

        if (decodedThumb != null) {
            DownloadCachedThumb(bitmap = decodedThumb, durationMs = video.durationMs)
        } else {
            extractVideoFrameAndDuration(context, video)
        }
    }
    DownloadThumbCache.put(video, loaded)
    return loaded
}

private fun extractVideoFrameAndDuration(
    context: Context,
    video: DownloadedVideoEntity,
): DownloadCachedThumb {
    val retriever = MediaMetadataRetriever()
    return try {
        val localFile = video.filePath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
        if (localFile != null) {
            retriever.setDataSource(localFile.absolutePath)
        } else if (video.contentUri.isNotBlank()) {
            retriever.setDataSource(context.applicationContext, Uri.parse(video.contentUri))
        } else {
            return DownloadCachedThumb(bitmap = null, durationMs = video.durationMs)
        }
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()
            ?.coerceAtLeast(0L)
            ?: video.durationMs
        val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(0L)
        DownloadCachedThumb(
            bitmap = frame?.asImageBitmap(),
            durationMs = durationMs,
        )
    } catch (_: Throwable) {
        DownloadCachedThumb(bitmap = null, durationMs = video.durationMs)
    } finally {
        runCatching { retriever.release() }
    }
}
