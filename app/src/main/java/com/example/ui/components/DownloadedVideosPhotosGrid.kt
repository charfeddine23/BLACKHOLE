package com.example.ui.components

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DownloadedVideoEntity
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosBgDark
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.util.formatDurationMs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class DownloadCachedThumb(
    val bitmap: ImageBitmap?,
    val durationMs: Long,
)

private object DownloadThumbCache {
    private val cache = object : LruCache<String, DownloadCachedThumb>(160) {}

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

@Composable
internal fun DownloadedVideosPhotosGrid(
    videos: List<DownloadedVideoEntity>,
    gridState: LazyGridState,
    selectedIds: Set<Long>,
    onToggleSelection: (DownloadedVideoEntity) -> Unit,
    onToggleGroupSelection: (List<DownloadedVideoEntity>) -> Unit,
    onOpenVideo: (DownloadedVideoEntity) -> Unit,
    onFastScrollDragChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    contentBottomPadding: Dp = 20.dp,
) {
    val timelineItems = remember(videos) { buildDownloadTimelineSections(videos) }
    val isSelectionMode = selectedIds.isNotEmpty()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    var trackHeightPx by remember { mutableIntStateOf(0) }
    var isDraggingFastScroll by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isDraggingFastScroll) {
        onFastScrollDragChanged(isDraggingFastScroll)
    }

    val scrollFraction by remember(timelineItems.size) {
        derivedStateOf {
            val total = (timelineItems.size - 1).coerceAtLeast(1)
            val visibleCount = gridState.layoutInfo.visibleItemsInfo.size
            val maxFirst = (timelineItems.size - visibleCount).coerceAtLeast(1)
            (gridState.firstVisibleItemIndex.toFloat() / maxFirst.toFloat())
                .coerceIn(0f, 1f)
                .takeIf { total > 0 } ?: 0f
        }
    }

    val activeBubbleLabel by remember(timelineItems) {
        derivedStateOf {
            val firstIdx = gridState.firstVisibleItemIndex.coerceIn(0, (timelineItems.size - 1).coerceAtLeast(0))
            var label = ""
            for (i in firstIdx downTo 0) {
                val item = timelineItems[i]
                if (item is DownloadTimelineItem.Header) {
                    label = item.bubbleLabel
                    break
                }
            }
            if (label.isBlank()) {
                (timelineItems.firstOrNull() as? DownloadTimelineItem.Header)?.bubbleLabel.orEmpty()
            } else {
                label
            }
        }
    }

    val showFastScroller = videos.size > 12 && timelineItems.isNotEmpty()
    val showFastScrollOverlay = showFastScroller && (gridState.isScrollInProgress || isDraggingFastScroll)
    val thumbFraction = if (isDraggingFastScroll) dragFraction else scrollFraction

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(PhotosBgDark),
    ) {
        val columnCount = when {
            maxWidth >= 840.dp -> 5
            maxWidth >= 600.dp -> 4
            else -> 3
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columnCount),
            state = gridState,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = contentBottomPadding),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("downloads_photos_grid"),
        ) {
            items(
                items = timelineItems,
                key = { item ->
                    when (item) {
                        is DownloadTimelineItem.Header -> "dl_hdr_${item.dayKey}"
                        is DownloadTimelineItem.VideoTile -> "dl_vid_${item.video.id}"
                    }
                },
                span = { item ->
                    when (item) {
                        is DownloadTimelineItem.Header -> GridItemSpan(maxLineSpan)
                        is DownloadTimelineItem.VideoTile -> GridItemSpan(1)
                    }
                },
            ) { item ->
                when (item) {
                    is DownloadTimelineItem.Header -> {
                        val allGroupSelected = item.videos.isNotEmpty() &&
                            item.videos.all { it.id in selectedIds }
                        DownloadDateSectionHeader(
                            title = item.title,
                            count = item.videos.size,
                            isSelectionMode = isSelectionMode,
                            allSelected = allGroupSelected,
                            onToggleGroupSelection = { onToggleGroupSelection(item.videos) },
                        )
                    }
                    is DownloadTimelineItem.VideoTile -> {
                        val video = item.video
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
                    .width(48.dp)
                    .padding(top = 12.dp, bottom = contentBottomPadding + 12.dp)
                    .onSizeChanged { trackHeightPx = it.height }
                    .pointerInput(timelineItems.size, trackHeightPx) {
                        detectVerticalDragGestures(
                            onDragStart = { offset ->
                                isDraggingFastScroll = true
                                val frac = (offset.y / trackHeightPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                                dragFraction = frac
                                val target = (frac * (timelineItems.size - 1)).roundToInt()
                                    .coerceIn(0, (timelineItems.size - 1).coerceAtLeast(0))
                                coroutineScope.launch { gridState.scrollToItem(target) }
                            },
                            onVerticalDrag = { change, _ ->
                                change.consume()
                                val frac = (change.position.y / trackHeightPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                                dragFraction = frac
                                val target = (frac * (timelineItems.size - 1)).roundToInt()
                                    .coerceIn(0, (timelineItems.size - 1).coerceAtLeast(0))
                                coroutineScope.launch { gridState.scrollToItem(target) }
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
                        if (activeBubbleLabel.isNotBlank()) {
                            Surface(
                                color = PhotosSurfaceElevated,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.75.dp, PhotosOutlineSubtle),
                                shadowElevation = 6.dp,
                            ) {
                                Text(
                                    text = activeBubbleLabel,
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
                                .width(36.dp)
                                .height(48.dp)
                                .testTag("downloads_fast_scroller_thumb"),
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

@Composable
private fun DownloadDateSectionHeader(
    title: String,
    count: Int,
    isSelectionMode: Boolean,
    allSelected: Boolean,
    onToggleGroupSelection: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 0.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = PhotosTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = PhotosTextSecondary,
            )
        }

        if (isSelectionMode) {
            IconButton(
                onClick = onToggleGroupSelection,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = if (allSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (allSelected) "Deselect $title" else "Select all in $title",
                    tint = if (allSelected) PhotosAccentBlue else PhotosTextSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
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
        targetValue = if (isSelected) 0.90f else 1f,
        label = "download_tile_scale",
    )
    val tileCorner by animateDpAsState(
        targetValue = if (isSelected) 16.dp else 12.dp,
        label = "download_tile_corner",
    )

    val bitmap = thumbResult?.bitmap
    val durationMs = (thumbResult?.durationMs ?: 0L).takeIf { it > 0L } ?: video.durationMs

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.92f)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isSelected) PhotosAccentBlueContainer.copy(alpha = 0.35f) else Color.Transparent,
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
                .border(
                    width = if (isSelected) 1.5.dp else 0.6.dp,
                    color = if (isSelected) PhotosAccentBlue else PhotosOutlineSubtle.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(tileCorner),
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
                        modifier = Modifier.size(30.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.58f),
                            ),
                        ),
                    ),
            )

            Surface(
                color = Color.Black.copy(alpha = 0.62f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play ${video.title}",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp),
                    )
                    if (durationMs > 0L) {
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = formatDurationMs(durationMs),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = Color.White,
                        )
                    }
                }
            }

            if (video.qualityLabel.isNotBlank() && !isSelectionMode) {
                Surface(
                    color = PhotosSurfaceElevated.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    Text(
                        text = video.qualityLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = PhotosTextPrimary,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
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

private suspend fun loadDownloadedVideoThumb(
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
                    while (longest / sampleSize > 420 && sampleSize < 32) {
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
