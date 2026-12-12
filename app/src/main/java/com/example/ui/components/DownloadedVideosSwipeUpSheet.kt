package com.example.ui.components

import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DownloadedVideoEntity
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosFloatingPillBg
import com.example.ui.theme.PhotosFloatingPillMuted
import com.example.ui.theme.PhotosFloatingPillSelected
import com.example.ui.theme.PhotosFloatingPillText
import com.example.ui.theme.PhotosMosaicBg
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.util.formatByteSize

private enum class DownloadsDockTab {
    VIDEOS,
    COLLECTIONS,
}

@Composable
fun DownloadedVideosSwipeUpSheet(
    videos: List<DownloadedVideoEntity>,
    drawerProgress: Float,
    maxHeightPx: Float,
    onDragStart: () -> Unit = {},
    onDragByPx: (Float) -> Unit,
    onDragFinish: (Float) -> Unit,
    onCollapse: () -> Unit,
    onDeleteVideo: (DownloadedVideoEntity) -> Unit,
    modifier: Modifier = Modifier,
    syncedDomains: List<String> = emptyList(),
    storedCookieCount: Int = 0,
    isPermanentCookieLock: Boolean = true,
    vaultStatusMessage: String? = null,
    onAutoSyncCookies: (String) -> Unit = {},
    onManualSyncCookies: (String) -> Unit = {},
    onRestoreCookiesToBrowser: () -> Unit = {},
    onTogglePermanentCookieLock: () -> Unit = {},
    onClearCookies: () -> Unit = {},
    onPullFromBrowser: (String) -> Unit = {},
    onDismissVaultStatus: () -> Unit = {},
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val safeInsets = rememberSafeScreenInsets(cutoutExtraTop = 6.dp, minTop = 32.dp, minBottom = 12.dp)

    val listState = rememberLazyListState()
    var activeTab by rememberSaveable { mutableStateOf(DownloadsDockTab.VIDEOS) }
    var previewingVideoId by remember { mutableStateOf<Long?>(null) }
    var showBrowserTab by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var confirmBatchDelete by remember(selectedIds.size) { mutableStateOf(false) }
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedPlatform by remember { mutableStateOf<String?>(null) }
    var isDraggingFastScroll by remember { mutableStateOf(false) }
    var activeDateLabel by remember { mutableStateOf("Downloads") }
    var showMoreMenu by remember { mutableStateOf(false) }
    var embeddedWebView by remember { mutableStateOf<WebView?>(null) }
    val headerHeightPx = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(videos) {
        val validIds = videos.mapTo(HashSet()) { it.id }
        if (selectedIds.any { it !in validIds }) {
            selectedIds = selectedIds.intersect(validIds)
        }
        if (previewingVideoId != null && previewingVideoId !in validIds) {
            previewingVideoId = null
        }
        if (videos.isEmpty()) {
            activeDateLabel = "Downloads"
        }
    }

    val distinctPlatforms = remember(videos) {
        videos.mapNotNull { it.platform.trim().takeIf(String::isNotEmpty) }.distinct()
    }

    LaunchedEffect(distinctPlatforms) {
        if (selectedPlatform != null && selectedPlatform !in distinctPlatforms) {
            selectedPlatform = null
        }
    }

    val filteredVideos = remember(videos, searchQuery, selectedPlatform) {
        val trimmedQuery = searchQuery.trim()
        videos.filter { video ->
            val matchesPlatform = selectedPlatform == null ||
                video.platform.equals(selectedPlatform, ignoreCase = true)
            val matchesQuery = trimmedQuery.isEmpty() ||
                video.title.contains(trimmedQuery, ignoreCase = true) ||
                video.platform.contains(trimmedQuery, ignoreCase = true) ||
                video.qualityLabel.contains(trimmedQuery, ignoreCase = true)
            matchesPlatform && matchesQuery
        }
    }

    val isSelectionActive = !showBrowserTab && activeTab == DownloadsDockTab.VIDEOS && selectedIds.isNotEmpty()
    val totalBytes = remember(videos) { videos.sumOf { it.fileSizeBytes } }

    val currentShowBrowser by rememberUpdatedState(showBrowserTab)
    val currentHasPreview by rememberUpdatedState(previewingVideoId != null)
    val currentHasVideos by rememberUpdatedState(
        activeTab == DownloadsDockTab.VIDEOS && filteredVideos.isNotEmpty(),
    )
    val currentProgress by rememberUpdatedState(drawerProgress)
    val currentDraggingFastScroll by rememberUpdatedState(isDraggingFastScroll)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragByPx by rememberUpdatedState(onDragByPx)
    val currentOnDragFinish by rememberUpdatedState(onDragFinish)

    BackHandler(
        enabled = previewingVideoId != null ||
            showBrowserTab ||
            isSelectionActive ||
            isSearchOpen ||
            activeTab == DownloadsDockTab.COLLECTIONS ||
            drawerProgress > 0.05f,
    ) {
        when {
            previewingVideoId != null -> previewingVideoId = null
            showBrowserTab && embeddedWebView?.canGoBack() == true -> embeddedWebView?.goBack()
            showBrowserTab -> showBrowserTab = false
            isSelectionActive -> selectedIds = emptySet()
            isSearchOpen -> {
                isSearchOpen = false
                searchQuery = ""
            }
            activeTab == DownloadsDockTab.COLLECTIONS -> activeTab = DownloadsDockTab.VIDEOS
            else -> onCollapse()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(listState) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    if (currentShowBrowser || currentHasPreview || currentDraggingFastScroll) {
                        return@awaitEachGesture
                    }

                    val touchSlop = viewConfiguration.touchSlop
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)
                    val sheetTopPx = ((1f - currentProgress) * maxHeightPx).coerceAtLeast(0f)
                    val fallbackHeaderPx = with(density) { 88.dp.toPx() }
                    val effectiveHeaderPx = maxOf(headerHeightPx.floatValue, fallbackHeaderPx)
                    val startInHeader = down.position.y <= sheetTopPx + effectiveHeaderPx
                    var totalDx = 0f
                    var totalDy = 0f
                    var decided = false
                    var draggingSheet = false
                    var activePointerId = down.id

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == activePointerId }
                            ?: event.changes.firstOrNull()
                            ?: break

                        if (!change.pressed) {
                            if (draggingSheet) {
                                change.consume()
                                currentOnDragFinish(velocityTracker.calculateVelocity().y)
                            }
                            break
                        }

                        activePointerId = change.id
                        val delta = change.position - change.previousPosition
                        totalDx += delta.x
                        totalDy += delta.y
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        if (!decided) {
                            val absX = kotlin.math.abs(totalDx)
                            val absY = kotlin.math.abs(totalDy)
                            if (absY > touchSlop || absX > touchSlop) {
                                val isVertical = absY >= absX
                                val atGridTop = !currentHasVideos || (
                                    listState.firstVisibleItemIndex == 0 &&
                                        listState.firstVisibleItemScrollOffset == 0
                                )
                                val pullingDown = totalDy > 0f
                                val midSheet = currentProgress < 0.995f
                                val shouldIntercept = !currentDraggingFastScroll && isVertical && (
                                    startInHeader ||
                                        midSheet ||
                                        (pullingDown && atGridTop)
                                )
                                decided = true
                                draggingSheet = shouldIntercept
                                if (draggingSheet) {
                                    currentOnDragStart()
                                    change.consume()
                                    currentOnDragByPx(totalDy)
                                }
                            }
                        } else if (draggingSheet) {
                            change.consume()
                            currentOnDragByPx(delta.y)
                        }
                    }
                }
            },
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = ((1f - drawerProgress) * maxHeightPx).coerceAtLeast(0f)
                }
                .testTag("downloaded_videos_swipe_sheet"),
            shape = RoundedCornerShape(
                topStart = if (drawerProgress > 0.98f) 0.dp else 28.dp,
                topEnd = if (drawerProgress > 0.98f) 0.dp else 28.dp,
            ),
            color = PhotosMosaicBg,
            border = if (drawerProgress > 0.98f) {
                null
            } else {
                BorderStroke(0.9.dp, PhotosOutlineSubtle)
            },
        ) {
            if (showBrowserTab) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PhotosMosaicBg),
                ) {
                    DownloadedVideosBrowserPanel(
                        syncedDomains = syncedDomains,
                        storedCookieCount = storedCookieCount,
                        isPermanentCookieLock = isPermanentCookieLock,
                        statusMessage = vaultStatusMessage,
                        onAutoSyncCookies = onAutoSyncCookies,
                        onManualSyncCookies = onManualSyncCookies,
                        onRestoreCookiesToBrowser = onRestoreCookiesToBrowser,
                        onTogglePermanentCookieLock = onTogglePermanentCookieLock,
                        onClearCookies = onClearCookies,
                        onPullCurrentPage = { pageUrl ->
                            onPullFromBrowser(pageUrl)
                            onCollapse()
                        },
                        onPullCurrentPageWithMedia = { pageUrl, _, sniffedVideos, _, snapshot, interceptedMedia ->
                            val bestCapturedStream = interceptedMedia
                                .firstOrNull { !it.isLikelyAd && it.url.startsWith("http", ignoreCase = true) }
                                ?.url
                                ?: sniffedVideos.firstOrNull {
                                    it.startsWith("http", ignoreCase = true) &&
                                        !com.example.vault.browser.VaultWebViewMonitor.isLikelyAdMediaUrl(it)
                                }
                                ?: snapshot?.domCandidateUrls?.firstOrNull {
                                    it.startsWith("http", ignoreCase = true) &&
                                        !com.example.vault.browser.VaultWebViewMonitor.isLikelyAdMediaUrl(it)
                                }
                            val target = bestCapturedStream ?: pageUrl
                            if (target.isNotBlank()) {
                                onPullFromBrowser(target)
                                onCollapse()
                            }
                        },
                        onExitBrowser = { showBrowserTab = false },
                        onDismissStatus = onDismissVaultStatus,
                        onBindWebViewRef = { embeddedWebView = it },
                        isVaultPrivateBrowser = false,
                        enableEditableSpeedDials = true,
                        exitButtonLabel = "Downloads",
                    )
                }
            } else {
                val bottomOverlayClearance = safeInsets.bottom + 98.dp
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PhotosMosaicBg),
                ) {
                    when (activeTab) {
                        DownloadsDockTab.VIDEOS -> {
                            when {
                                videos.isEmpty() -> {
                                    DownloadsModernEmptyState(
                                        onOpenBrowser = { showBrowserTab = true },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(top = safeInsets.top + 56.dp, bottom = bottomOverlayClearance),
                                    )
                                }
                                filteredVideos.isEmpty() -> {
                                    DownloadsModernNoMatchState(
                                        onResetFilters = {
                                            searchQuery = ""
                                            selectedPlatform = null
                                        },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(top = safeInsets.top + 56.dp, bottom = bottomOverlayClearance),
                                    )
                                }
                                else -> {
                                    DownloadedVideosPhotosGrid(
                                        videos = filteredVideos,
                                        listState = listState,
                                        selectedIds = selectedIds,
                                        onToggleSelection = { video ->
                                            selectedIds = if (video.id in selectedIds) {
                                                selectedIds - video.id
                                            } else {
                                                selectedIds + video.id
                                            }
                                        },
                                        onOpenVideo = { video -> previewingVideoId = video.id },
                                        onActiveDateChanged = { dateLabel -> activeDateLabel = dateLabel },
                                        onFastScrollDragChanged = { isDraggingFastScroll = it },
                                        contentTopPadding = 0.dp,
                                        contentBottomPadding = bottomOverlayClearance,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }

                        DownloadsDockTab.COLLECTIONS -> {
                            DownloadsCollectionsGrid(
                                videos = videos,
                                totalBytes = totalBytes,
                                selectedPlatform = selectedPlatform,
                                onSelectPlatform = { platform ->
                                    selectedPlatform = platform
                                    activeTab = DownloadsDockTab.VIDEOS
                                },
                                onOpenBrowser = { showBrowserTab = true },
                                contentTopPadding = safeInsets.top + 70.dp,
                                contentBottomPadding = bottomOverlayClearance,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    // Floating top bar over the edge-to-edge mosaic
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(
                                top = safeInsets.top + 6.dp,
                                start = 12.dp,
                                end = 12.dp,
                            )
                            .onSizeChanged {
                                headerHeightPx.floatValue = it.height.toFloat() + with(density) { (safeInsets.top + 16.dp).toPx() }
                            },
                    ) {
                        if (isSelectionActive) {
                            val allSelected = filteredVideos.isNotEmpty() &&
                                filteredVideos.all { it.id in selectedIds }
                            DownloadsSelectionTopBar(
                                selectedCount = selectedIds.size,
                                allSelected = allSelected,
                                onClearSelection = { selectedIds = emptySet() },
                                onToggleSelectAll = {
                                    selectedIds = if (allSelected) {
                                        emptySet()
                                    } else {
                                        filteredVideos.map { it.id }.toSet()
                                    }
                                },
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                // Subtle top-left collapse circle
                                Surface(
                                    color = Color.Black.copy(alpha = 0.44f),
                                    shape = CircleShape,
                                    border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.16f)),
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onCollapse)
                                        .minimumInteractiveComponentSize()
                                        .testTag("collapse_videos_sheet_button"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "Collapse downloads",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }

                                // Centered frosted light date pill matching the Google Photos screenshot
                                val pillTitle = when {
                                    activeTab == DownloadsDockTab.COLLECTIONS -> "Collections"
                                    videos.isEmpty() -> "Downloads"
                                    selectedPlatform != null -> "$selectedPlatform · $activeDateLabel"
                                    else -> activeDateLabel
                                }
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        color = PhotosFloatingPillBg.copy(alpha = 0.94f),
                                        shape = RoundedCornerShape(50),
                                        shadowElevation = 6.dp,
                                        modifier = Modifier
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(50))
                                            .clickable(enabled = selectedPlatform != null) {
                                                selectedPlatform = null
                                            },
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                        ) {
                                            Text(
                                                text = pillTitle,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                ),
                                                color = PhotosFloatingPillText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }

                                // Top-right floating circular More (⋮) pill button
                                Box {
                                    Surface(
                                        color = PhotosFloatingPillBg.copy(alpha = 0.94f),
                                        shape = CircleShape,
                                        shadowElevation = 6.dp,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .clickable { showMoreMenu = true }
                                            .minimumInteractiveComponentSize()
                                            .testTag("downloads_more_menu_button"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.MoreVert,
                                                contentDescription = "Downloads options",
                                                tint = PhotosFloatingPillText,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = showMoreMenu,
                                        onDismissRequest = { showMoreMenu = false },
                                        modifier = Modifier.background(PhotosSurfaceElevated),
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Open Browser", color = PhotosTextPrimary) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.Public,
                                                    contentDescription = null,
                                                    tint = PhotosAccentBlue,
                                                )
                                            },
                                            onClick = {
                                                showMoreMenu = false
                                                showBrowserTab = true
                                            },
                                        )
                                        if (distinctPlatforms.isNotEmpty()) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        "All Sources (${videos.size})",
                                                        color = PhotosTextPrimary,
                                                    )
                                                },
                                                leadingIcon = {
                                                    if (selectedPlatform == null) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = null,
                                                            tint = PhotosAccentBlue,
                                                        )
                                                    }
                                                },
                                                onClick = {
                                                    showMoreMenu = false
                                                    selectedPlatform = null
                                                    activeTab = DownloadsDockTab.VIDEOS
                                                },
                                            )
                                            distinctPlatforms.forEach { platform ->
                                                DropdownMenuItem(
                                                    text = { Text(platform, color = PhotosTextPrimary) },
                                                    leadingIcon = {
                                                        if (selectedPlatform == platform) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Check,
                                                                contentDescription = null,
                                                                tint = PhotosAccentBlue,
                                                            )
                                                        }
                                                    },
                                                    onClick = {
                                                        showMoreMenu = false
                                                        selectedPlatform = platform
                                                        activeTab = DownloadsDockTab.VIDEOS
                                                    },
                                                )
                                            }
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Collapse Downloads", color = PhotosTextSecondary) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = PhotosTextSecondary,
                                                )
                                            },
                                            onClick = {
                                                showMoreMenu = false
                                                onCollapse()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Floating Search panel just above the bottom dock
                    AnimatedVisibility(
                        visible = isSearchOpen && !isSelectionActive && activeTab == DownloadsDockTab.VIDEOS,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                start = 18.dp,
                                end = 18.dp,
                                bottom = safeInsets.bottom + 82.dp,
                            ),
                    ) {
                        Surface(
                            color = PhotosSurfaceElevated.copy(alpha = 0.96f),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
                            shadowElevation = 10.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                            ) {
                                DownloadsFloatingSearchField(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    onClear = {
                                        if (searchQuery.isNotEmpty()) {
                                            searchQuery = ""
                                        } else {
                                            isSearchOpen = false
                                        }
                                    },
                                )
                                if (distinctPlatforms.size > 1) {
                                    DownloadsPlatformFilterRow(
                                        platforms = distinctPlatforms,
                                        selectedPlatform = selectedPlatform,
                                        onSelectPlatform = { selectedPlatform = it },
                                    )
                                }
                            }
                        }
                    }

                    // Bottom floating action bar / Google Photos pill dock + Search circle
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(
                                start = 12.dp,
                                end = 12.dp,
                                bottom = safeInsets.bottom + 12.dp,
                            ),
                    ) {
                        if (isSelectionActive) {
                            val chosenVideos = filteredVideos.filter { it.id in selectedIds }
                            DownloadsBatchActionBottomBar(
                                selectedCount = chosenVideos.size,
                                confirmDelete = confirmBatchDelete,
                                onCancel = { selectedIds = emptySet() },
                                onShare = {
                                    shareDownloadedVideos(context, chosenVideos)
                                    selectedIds = emptySet()
                                },
                                onDelete = {
                                    if (confirmBatchDelete) {
                                        chosenVideos.forEach { onDeleteVideo(it) }
                                        selectedIds = emptySet()
                                        confirmBatchDelete = false
                                    } else {
                                        confirmBatchDelete = true
                                    }
                                },
                            )
                        } else {
                            DownloadsFloatingBottomDock(
                                activeTab = activeTab,
                                isSearchOpen = isSearchOpen,
                                onSelectVideos = { activeTab = DownloadsDockTab.VIDEOS },
                                onSelectCollections = {
                                    isSearchOpen = false
                                    selectedIds = emptySet()
                                    activeTab = DownloadsDockTab.COLLECTIONS
                                },
                                onOpenBrowser = {
                                    isSearchOpen = false
                                    showBrowserTab = true
                                },
                                onToggleSearch = {
                                    activeTab = DownloadsDockTab.VIDEOS
                                    if (isSearchOpen) {
                                        isSearchOpen = false
                                        searchQuery = ""
                                    } else {
                                        isSearchOpen = true
                                    }
                                },
                            )
                        }
                    }
                }
            }

            previewingVideoId?.let { activeId ->
                DownloadedVideosPagerViewer(
                    videos = filteredVideos,
                    initialVideoId = activeId,
                    onShareVideo = { video -> shareDownloadedVideos(context, listOf(video)) },
                    onDeleteVideo = { video -> onDeleteVideo(video) },
                    onDismiss = { previewingVideoId = null },
                )
            }
        }
    }
}

@Composable
private fun DownloadsFloatingBottomDock(
    activeTab: DownloadsDockTab,
    isSearchOpen: Boolean,
    onSelectVideos: () -> Unit,
    onSelectCollections: () -> Unit,
    onOpenBrowser: () -> Unit,
    onToggleSearch: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            color = PhotosFloatingPillBg.copy(alpha = 0.95f),
            shape = RoundedCornerShape(50),
            shadowElevation = 10.dp,
            modifier = Modifier
                .weight(1f)
                .height(60.dp)
                .testTag("downloads_floating_bottom_dock"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                DownloadsDockCapsuleTab(
                    label = "Videos",
                    selected = activeTab == DownloadsDockTab.VIDEOS,
                    icon = if (activeTab == DownloadsDockTab.VIDEOS) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary,
                    onClick = onSelectVideos,
                    testTag = "downloads_nav_videos",
                    modifier = Modifier.weight(0.86f),
                )
                DownloadsDockCapsuleTab(
                    label = "Collections",
                    selected = activeTab == DownloadsDockTab.COLLECTIONS,
                    icon = if (activeTab == DownloadsDockTab.COLLECTIONS) Icons.Rounded.CollectionsBookmark else Icons.Outlined.CollectionsBookmark,
                    onClick = onSelectCollections,
                    testTag = "downloads_nav_collections",
                    modifier = Modifier.weight(1.28f),
                )
                DownloadsDockCapsuleTab(
                    label = "Browser",
                    selected = false,
                    icon = Icons.Outlined.Public,
                    onClick = onOpenBrowser,
                    testTag = "downloaded_sheet_browser_toggle",
                    modifier = Modifier.weight(0.90f),
                )
            }
        }

        Surface(
            color = if (isSearchOpen) PhotosFloatingPillSelected else PhotosFloatingPillBg.copy(alpha = 0.95f),
            shape = CircleShape,
            shadowElevation = 10.dp,
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleSearch)
                .minimumInteractiveComponentSize()
                .testTag("downloads_search_toggle"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isSearchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = if (isSearchOpen) "Close search" else "Search downloads",
                    tint = PhotosFloatingPillText,
                    modifier = Modifier.size(23.dp),
                )
            }
        }
    }
}

@Composable
private fun DownloadsDockCapsuleTab(
    label: String,
    selected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) PhotosFloatingPillSelected else Color.Transparent,
        shape = RoundedCornerShape(50),
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) PhotosFloatingPillText else PhotosFloatingPillMuted,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.5.sp,
                    letterSpacing = (-0.2).sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (selected) PhotosFloatingPillText else PhotosFloatingPillMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DownloadsCollectionsGrid(
    videos: List<DownloadedVideoEntity>,
    totalBytes: Long,
    selectedPlatform: String?,
    onSelectPlatform: (String?) -> Unit,
    onOpenBrowser: () -> Unit,
    contentTopPadding: androidx.compose.ui.unit.Dp,
    contentBottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val grouped = remember(videos) {
        videos.groupBy { it.platform.trim().ifEmpty { "Direct" } }
            .entries
            .sortedByDescending { it.value.size }
            .map { (platform, items) ->
                Triple(platform, items.size, items.sumOf { it.fileSizeBytes })
            }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = contentTopPadding,
            bottom = contentBottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.testTag("downloads_collections_grid"),
    ) {
        item(key = "all_downloads") {
            DownloadsCollectionCard(
                title = "All Videos",
                countBadge = videos.size.toString(),
                subtitle = if (videos.isEmpty()) "Empty" else formatByteSize(totalBytes),
                icon = Icons.Outlined.VideoLibrary,
                highlighted = selectedPlatform == null,
                onClick = { onSelectPlatform(null) },
            )
        }
        item(key = "open_browser_card") {
            DownloadsCollectionCard(
                title = "Web Browser",
                countBadge = "Capture",
                subtitle = "Pull streams & reels",
                icon = Icons.Outlined.Public,
                highlighted = false,
                onClick = onOpenBrowser,
            )
        }

        if (grouped.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "sources_hdr") {
                Text(
                    text = "By Source",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = PhotosTextSecondary,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp),
                )
            }

            items(grouped, key = { it.first }) { (platform, count, bytes) ->
                DownloadsCollectionCard(
                    title = platform,
                    countBadge = count.toString(),
                    subtitle = "$count ${if (count == 1) "video" else "videos"} · ${formatByteSize(bytes)}",
                    icon = Icons.Outlined.FolderCopy,
                    highlighted = selectedPlatform.equals(platform, ignoreCase = true),
                    onClick = { onSelectPlatform(platform) },
                )
            }
        }
    }
}

@Composable
private fun DownloadsCollectionCard(
    title: String,
    countBadge: String,
    subtitle: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = PhotosSurfaceDark,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (highlighted) 1.dp else 0.6.dp,
            color = if (highlighted) PhotosAccentBlue.copy(alpha = 0.7f) else PhotosOutlineSubtle.copy(alpha = 0.45f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.12f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = PhotosAccentBlueContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = PhotosAccentBlue,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Surface(
                    color = PhotosSurfaceElevated,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = countBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PhotosTextPrimary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    ),
                    color = PhotosTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = PhotosTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DownloadsSelectionTopBar(
    selectedCount: Int,
    allSelected: Boolean,
    onClearSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
) {
    Surface(
        color = PhotosSurfaceDark.copy(alpha = 0.94f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(0.75.dp, PhotosOutlineSubtle),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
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
private fun DownloadsFloatingSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = PhotosTextSecondary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search by title, source, or quality...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PhotosTextSecondary,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = PhotosTextPrimary),
                cursorBrush = SolidColor(PhotosAccentBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("downloads_search_input"),
            )
        }
        IconButton(
            onClick = onClear,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Clear search",
                tint = PhotosTextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun DownloadsPlatformFilterRow(
    platforms: List<String>,
    selectedPlatform: String?,
    onSelectPlatform: (String?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item(key = "all_platforms") {
            DownloadsFilterPill(
                label = "All",
                selected = selectedPlatform == null,
                onClick = { onSelectPlatform(null) },
            )
        }
        items(platforms, key = { it }) { platform ->
            DownloadsFilterPill(
                label = platform,
                selected = selectedPlatform == platform,
                onClick = {
                    onSelectPlatform(if (selectedPlatform == platform) null else platform)
                },
            )
        }
    }
}

@Composable
private fun DownloadsFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) PhotosAccentBlueContainer else PhotosSurfaceDark,
        shape = RoundedCornerShape(50),
        border = BorderStroke(
            width = 0.75.dp,
            color = if (selected) PhotosAccentBlue.copy(alpha = 0.6f) else PhotosOutlineSubtle,
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) PhotosAccentBlue else PhotosTextSecondary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun DownloadsBatchActionBottomBar(
    selectedCount: Int,
    confirmDelete: Boolean,
    onCancel: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = PhotosSurfaceDark.copy(alpha = 0.95f),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(50),
                border = BorderStroke(0.9.dp, PhotosOutlineSubtle),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Cancel", color = PhotosTextPrimary)
            }

            Button(
                onClick = onShare,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PhotosAccentBlue,
                    contentColor = PhotosOnAccentBlue,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("downloads_batch_share_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Share ($selectedCount)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            }

            Button(
                onClick = onDelete,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CrimsonAlert,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("downloads_batch_delete_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (confirmDelete) "Confirm ($selectedCount)" else "Delete ($selectedCount)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun DownloadsModernEmptyState(
    onOpenBrowser: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = PhotosSurfaceDark,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
            modifier = Modifier.widthIn(max = 380.dp),
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = PhotosAccentBlueContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.size(68.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.VideoLibrary,
                            contentDescription = "No downloads",
                            tint = PhotosAccentBlue,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "No Downloads Yet",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = PhotosTextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Swipe down to pull any copied video link, or open the built-in browser to capture media directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PhotosTextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onOpenBrowser,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PhotosAccentBlue,
                        contentColor = PhotosOnAccentBlue,
                    ),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Public,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Open Browser",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadsModernNoMatchState(
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                color = PhotosSurfaceElevated,
                shape = CircleShape,
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = PhotosTextSecondary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "No Matching Videos",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = PhotosTextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedButton(
                onClick = onResetFilters,
                shape = RoundedCornerShape(50),
                border = BorderStroke(0.9.dp, PhotosOutlineSubtle),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Show All Downloads", color = PhotosAccentBlue)
            }
        }
    }
}
