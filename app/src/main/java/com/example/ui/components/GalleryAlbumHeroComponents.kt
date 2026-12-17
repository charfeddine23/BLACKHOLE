package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

internal val GalleryPureBlack = Color(0xFF000000)
internal val GalleryFloatingCapsuleBg = Color(0x9E191B20)
internal val GalleryFloatingCapsuleStroke = Color(0x28FFFFFF)

internal fun formatGallerySectionDate(
    timestampMs: Long,
    nowMs: Long = System.currentTimeMillis(),
): String {
    if (timestampMs <= 0L) return "Recent"
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val todayYear = nowCal.get(Calendar.YEAR)
    val todayKey = todayYear * 1000L + nowCal.get(Calendar.DAY_OF_YEAR)
    nowCal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterdayKey = nowCal.get(Calendar.YEAR) * 1000L + nowCal.get(Calendar.DAY_OF_YEAR)

    val itemCal = Calendar.getInstance().apply { timeInMillis = timestampMs }
    val itemYear = itemCal.get(Calendar.YEAR)
    val itemKey = itemYear * 1000L + itemCal.get(Calendar.DAY_OF_YEAR)

    return when {
        itemKey == todayKey -> "Today"
        itemKey == yesterdayKey -> "Yesterday"
        itemYear == todayYear -> SimpleDateFormat("MMM d", Locale.US).format(Date(timestampMs))
        else -> SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(timestampMs))
    }
}

@Composable
internal fun GalleryAlbumHeroHeader(
    title: String,
    subtitle: String,
    coverBitmap: ImageBitmap?,
    topSafeInset: Dp,
    onCoverClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val heroHeight = 258.dp + topSafeInset
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight)
            .background(GalleryPureBlack)
            .then(
                if (onCoverClick != null) {
                    Modifier.clickable(onClick = onCoverClick)
                } else {
                    Modifier
                },
            ),
    ) {
        if (coverBitmap != null) {
            Image(
                bitmap = coverBitmap,
                contentDescription = "$title cover photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF141825),
                                Color(0xFF1C2032),
                                Color(0xFF0A0C12),
                                GalleryPureBlack,
                            ),
                        ),
                    )
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    ElectricBlue.copy(alpha = 0.20f),
                                    NeonCyan.copy(alpha = 0.14f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.42f),
                                radius = size.minDimension * 0.78f,
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.42f),
                            radius = size.minDimension * 0.78f,
                        )
                    },
            )
        }

        // Subtle top protective gradient for floating controls
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(topSafeInset + 76.dp)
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

        // Smooth bottom gradient dissolving seamlessly into pure #000000
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.36f to Color.Transparent,
                        0.66f to Color.Black.copy(alpha = 0.54f),
                        0.86f to Color.Black.copy(alpha = 0.90f),
                        1.0f to GalleryPureBlack,
                    ),
                ),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.72f),
                        offset = Offset(0f, 2f),
                        blurRadius = 10f,
                    ),
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.65f),
                        offset = Offset(0f, 1f),
                        blurRadius = 6f,
                    ),
                ),
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun GalleryAlbumFloatingTopBar(
    topSafeInset: Dp,
    backContentDescription: String,
    backTestTag: String,
    onBack: () -> Unit,
    primaryActionIcon: ImageVector,
    primaryActionDescription: String,
    primaryActionTestTag: String,
    onPrimaryAction: () -> Unit,
    isSearchOpen: Boolean,
    searchTestTag: String,
    onToggleSearch: () -> Unit,
    moreMenuExpanded: Boolean,
    moreTestTag: String,
    onOpenMoreMenu: () -> Unit,
    onDismissMoreMenu: () -> Unit,
    moreMenuContent: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                top = topSafeInset + 8.dp,
                start = 12.dp,
                end = 12.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack)
                .testTag(backTestTag),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = GalleryFloatingCapsuleBg,
                shape = CircleShape,
                border = BorderStroke(0.6.dp, GalleryFloatingCapsuleStroke),
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = backContentDescription,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }

        Surface(
            color = GalleryFloatingCapsuleBg,
            shape = RoundedCornerShape(50),
            border = BorderStroke(0.6.dp, GalleryFloatingCapsuleStroke),
            shadowElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onPrimaryAction,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(primaryActionTestTag),
                ) {
                    Icon(
                        imageVector = primaryActionIcon,
                        contentDescription = primaryActionDescription,
                        tint = Color.White,
                        modifier = Modifier.size(21.dp),
                    )
                }

                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(searchTestTag),
                ) {
                    Icon(
                        imageVector = if (isSearchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = if (isSearchOpen) "Close search" else "Search",
                        tint = if (isSearchOpen) PhotosAccentBlue else Color.White,
                        modifier = Modifier.size(21.dp),
                    )
                }

                Box {
                    IconButton(
                        onClick = onOpenMoreMenu,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag(moreTestTag),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    DropdownMenu(
                        expanded = moreMenuExpanded,
                        onDismissRequest = onDismissMoreMenu,
                        modifier = Modifier.background(PhotosSurfaceElevated),
                        content = moreMenuContent,
                    )
                }
            }
        }
    }
}

@Composable
internal fun GallerySelectionFloatingBar(
    topSafeInset: Dp,
    selectedCount: Int,
    allSelected: Boolean,
    onClearSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = PhotosSurfaceDark.copy(alpha = 0.95f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(0.75.dp, PhotosOutlineSubtle),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(
                top = topSafeInset + 8.dp,
                start = 12.dp,
                end = 12.dp,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                IconButton(
                    onClick = onClearSelection,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear selection",
                        tint = PhotosTextPrimary,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$selectedCount selected",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = PhotosTextPrimary,
                )
            }

            IconButton(
                onClick = onToggleSelectAll,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SelectAll,
                    contentDescription = if (allSelected) "Deselect all" else "Select all",
                    tint = if (allSelected) PhotosAccentBlue else PhotosTextSecondary,
                )
            }
        }
    }
}

@Composable
internal fun GalleryDateSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.1.sp,
        ),
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 8.dp),
    )
}

@Composable
internal fun GalleryFastScrollerOverlay(
    listState: LazyListState,
    totalItemCount: Int,
    activeDateLabel: String,
    topPadding: Dp,
    bottomPadding: Dp,
    onDragStateChanged: (Boolean) -> Unit,
    thumbTestTag: String,
    modifier: Modifier = Modifier,
) {
    if (totalItemCount <= 8) return

    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    var trackHeightPx by remember { mutableIntStateOf(0) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val visibleCount = listState.layoutInfo.visibleItemsInfo.size
    val maxFirst = (totalItemCount - visibleCount).coerceAtLeast(1)
    val scrollFraction = (listState.firstVisibleItemIndex.toFloat() / maxFirst.toFloat()).coerceIn(0f, 1f)
    val thumbFraction = if (isDragging) dragFraction else scrollFraction
    val visible = listState.isScrollInProgress || isDragging

    val thumbHeightPx = with(density) { 48.dp.toPx() }
    val usableTrackPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
    val thumbOffsetYPx = (thumbFraction * usableTrackPx).roundToInt()

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(48.dp)
            .padding(top = topPadding, bottom = bottomPadding)
            .onSizeChanged { trackHeightPx = it.height }
            .pointerInput(totalItemCount, trackHeightPx) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        onDragStateChanged(true)
                        val frac = (offset.y / trackHeightPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        dragFraction = frac
                        val target = (frac * (totalItemCount - 1)).roundToInt()
                            .coerceIn(0, (totalItemCount - 1).coerceAtLeast(0))
                        coroutineScope.launch { listState.scrollToItem(target) }
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.y / trackHeightPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        dragFraction = frac
                        val target = (frac * (totalItemCount - 1)).roundToInt()
                            .coerceIn(0, (totalItemCount - 1).coerceAtLeast(0))
                        coroutineScope.launch { listState.scrollToItem(target) }
                    },
                    onDragEnd = {
                        isDragging = false
                        onDragStateChanged(false)
                    },
                    onDragCancel = {
                        isDragging = false
                        onDragStateChanged(false)
                    },
                )
            },
    ) {
        AnimatedVisibility(
            visible = visible,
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
                        color = Color(0xCC22242A),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.6.dp, GalleryFloatingCapsuleStroke),
                        shadowElevation = 6.dp,
                    ) {
                        Text(
                            text = activeDateLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                Surface(
                    color = if (isDragging) PhotosAccentBlue else Color(0xCC252830),
                    shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                    border = BorderStroke(0.6.dp, GalleryFloatingCapsuleStroke),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .width(28.dp)
                        .height(48.dp)
                        .testTag(thumbTestTag),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.UnfoldMore,
                            contentDescription = "Fast scroll",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
