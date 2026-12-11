package com.example.ui.components

import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DownloadedVideoEntity
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosBgDark
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.util.formatByteSize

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
    val safeInsets = rememberSafeScreenInsets(cutoutExtraTop = 6.dp, minTop = 32.dp, minBottom = 12.dp)

    val gridState = rememberLazyGridState()
    var previewingVideoId by remember { mutableStateOf<Long?>(null) }
    var showBrowserTab by remember { mutableStateOf(false) }
    var embeddedWebView by remember { mutableStateOf<WebView?>(null) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var confirmBatchDelete by remember(selectedIds.size) { mutableStateOf(false) }
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedPlatform by remember { mutableStateOf<String?>(null) }
    var isDraggingFastScroll by remember { mutableStateOf(false) }
    val headerHeightPx = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(videos) {
        val validIds = videos.mapTo(HashSet()) { it.id }
        if (selectedIds.any { it !in validIds }) {
            selectedIds = selectedIds.intersect(validIds)
        }
        if (previewingVideoId != null && previewingVideoId !in validIds) {
            previewingVideoId = null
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

    val isSelectionActive = !showBrowserTab && selectedIds.isNotEmpty()
    val totalBytes = remember(videos) { videos.sumOf { it.fileSizeBytes } }

    val currentShowBrowser by rememberUpdatedState(showBrowserTab)
    val currentHasPreview by rememberUpdatedState(previewingVideoId != null)
    val currentHasVideos by rememberUpdatedState(filteredVideos.isNotEmpty())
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
            else -> onCollapse()
        }
    }

    // Untranslated outer Box catches vertical downward swipes in stationary screen coordinates
    // so translationY on the sheet Surface never fights or cancels pointer deltas.
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(gridState) {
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
                    val startInHeader = down.position.y <= sheetTopPx + headerHeightPx.floatValue + 48f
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
                                    gridState.firstVisibleItemIndex == 0 &&
                                        gridState.firstVisibleItemScrollOffset == 0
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
            color = PhotosBgDark,
            border = if (drawerProgress > 0.98f) {
                null
            } else {
                BorderStroke(0.9.dp, PhotosOutlineSubtle)
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PhotosBgDark)
                    .padding(top = safeInsets.top, bottom = safeInsets.bottom),
            ) {
                if (!showBrowserTab) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { headerHeightPx.floatValue = it.height.toFloat() },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(PhotosOutlineSubtle),
                        )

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
                            DownloadsModernTopBar(
                                videoCount = videos.size,
                                totalBytes = totalBytes,
                                showSearchAction = videos.isNotEmpty(),
                                isSearchOpen = isSearchOpen,
                                onToggleSearch = {
                                    if (isSearchOpen) {
                                        isSearchOpen = false
                                        searchQuery = ""
                                    } else {
                                        isSearchOpen = true
                                    }
                                },
                                onOpenBrowser = { showBrowserTab = true },
                                onCollapse = onCollapse,
                            )

                            AnimatedVisibility(visible = isSearchOpen && videos.isNotEmpty()) {
                                DownloadsModernSearchBar(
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
                            }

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

                if (showBrowserTab) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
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
                } else if (videos.isEmpty()) {
                    DownloadsModernEmptyState(
                        onOpenBrowser = { showBrowserTab = true },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                } else if (filteredVideos.isEmpty()) {
                    DownloadsModernNoMatchState(
                        onResetFilters = {
                            searchQuery = ""
                            selectedPlatform = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                } else {
                    DownloadedVideosPhotosGrid(
                        videos = filteredVideos,
                        gridState = gridState,
                        selectedIds = selectedIds,
                        onToggleSelection = { video ->
                            selectedIds = if (video.id in selectedIds) {
                                selectedIds - video.id
                            } else {
                                selectedIds + video.id
                            }
                        },
                        onToggleGroupSelection = { groupVideos ->
                            val groupIds = groupVideos.map { it.id }.toSet()
                            val allInGroupSelected = groupIds.isNotEmpty() && groupIds.all { it in selectedIds }
                            selectedIds = if (allInGroupSelected) {
                                selectedIds - groupIds
                            } else {
                                selectedIds + groupIds
                            }
                        },
                        onOpenVideo = { video -> previewingVideoId = video.id },
                        onFastScrollDragChanged = { isDraggingFastScroll = it },
                        contentBottomPadding = if (isSelectionActive) 16.dp else 24.dp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }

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
private fun DownloadsModernTopBar(
    videoCount: Int,
    totalBytes: Long,
    showSearchAction: Boolean,
    isSearchOpen: Boolean,
    onToggleSearch: () -> Unit,
    onOpenBrowser: () -> Unit,
    onCollapse: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Downloads",
                style = MaterialTheme.typography.headlineMedium,
                color = PhotosTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (videoCount == 0) {
                    "No saved videos yet"
                } else {
                    "$videoCount ${if (videoCount == 1) "video" else "videos"} · ${formatByteSize(totalBytes)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = PhotosTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showSearchAction) {
                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("downloads_search_toggle"),
                ) {
                    Icon(
                        imageVector = if (isSearchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = if (isSearchOpen) "Close search" else "Search downloads",
                        tint = if (isSearchOpen) PhotosAccentBlue else PhotosTextPrimary,
                    )
                }
            }

            Surface(
                color = PhotosAccentBlueContainer,
                shape = RoundedCornerShape(50),
                border = BorderStroke(0.75.dp, PhotosAccentBlue.copy(alpha = 0.45f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenBrowser)
                    .minimumInteractiveComponentSize()
                    .testTag("downloaded_sheet_browser_toggle"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Public,
                        contentDescription = "Open Browser",
                        tint = PhotosAccentBlue,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Browser",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = PhotosAccentBlue,
                    )
                }
            }

            IconButton(
                onClick = onCollapse,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("collapse_videos_sheet_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Collapse downloads",
                    tint = PhotosTextPrimary,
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
        color = PhotosSurfaceDark,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.75.dp, PhotosOutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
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
private fun DownloadsModernSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    Surface(
        color = PhotosSurfaceDark,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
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
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = PhotosTextSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClear),
                )
            }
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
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
        color = PhotosSurfaceDark,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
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
                modifier = Modifier.height(46.dp),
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
                    .height(46.dp)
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
                    .height(46.dp)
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
