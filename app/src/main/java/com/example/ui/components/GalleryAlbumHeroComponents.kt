package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Cancel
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import kotlinx.coroutines.delay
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
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    searchPlaceholder: String = "Search...",
    searchInputTestTag: String = "gallery_top_search_input",
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current

    val expandProgress by animateFloatAsState(
        targetValue = if (isSearchOpen) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = 380f,
        ),
        label = "capsule_search_expand",
    )
    val clampedProgress = expandProgress.coerceIn(0f, 1f)

    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            delay(70)
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        } else {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                top = topSafeInset + 8.dp,
                start = 12.dp,
                end = 12.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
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

        Spacer(modifier = Modifier.width(8.dp))

        BoxWithConstraints(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            val collapsedWidth = minOf(maxWidth, 152.dp)
            val currentWidth = lerp(collapsedWidth, maxWidth, clampedProgress)
            val containerBg = lerpColor(
                GalleryFloatingCapsuleBg,
                PhotosSurfaceElevated.copy(alpha = 0.94f),
                clampedProgress,
            )
            val containerBorder = lerpColor(
                GalleryFloatingCapsuleStroke,
                PhotosAccentBlue.copy(alpha = 0.45f),
                clampedProgress,
            )
            val collapsedAlpha = (1f - clampedProgress * 2.6f).coerceIn(0f, 1f)
            val searchAlpha = ((clampedProgress - 0.16f) / 0.84f).coerceIn(0f, 1f)
            val slideOffsetPx = with(density) { 12.dp.toPx() } * (1f - clampedProgress)

            Surface(
                color = containerBg,
                shape = RoundedCornerShape(50),
                border = BorderStroke(0.65.dp, containerBorder),
                shadowElevation = lerp(4.dp, 8.dp, clampedProgress),
                modifier = Modifier
                    .width(currentWidth)
                    .height(48.dp)
                    .clip(RoundedCornerShape(50)),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (clampedProgress < 0.96f) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(horizontal = 4.dp)
                                .graphicsLayer {
                                    alpha = collapsedAlpha
                                    val s = 0.92f + 0.08f * collapsedAlpha
                                    scaleX = s
                                    scaleY = s
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onPrimaryAction,
                                enabled = !isSearchOpen,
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
                                enabled = !isSearchOpen,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag(if (!isSearchOpen) searchTestTag else "${searchTestTag}_collapsed"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Search",
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp),
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = onOpenMoreMenu,
                                    enabled = !isSearchOpen,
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

                    if (isSearchOpen || clampedProgress > 0.04f) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 14.dp, end = 2.dp)
                                .graphicsLayer {
                                    alpha = searchAlpha
                                    translationX = slideOffsetPx
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = PhotosAccentBlue,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = searchPlaceholder,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PhotosTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = PhotosTextPrimary,
                                    ),
                                    cursorBrush = SolidColor(PhotosAccentBlue),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                        .testTag(searchInputTestTag),
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("${searchInputTestTag}_clear"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Cancel,
                                        contentDescription = "Clear search text",
                                        tint = PhotosTextSecondary,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = onToggleSearch,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag(if (isSearchOpen) searchTestTag else "${searchTestTag}_close"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close search",
                                    tint = Color.White,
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
