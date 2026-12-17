package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.delay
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DownloadedVideoEntity
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.util.CoverImageStorage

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
    downloadsCoverPath: String? = null,
    onSetDownloadsCover: (Uri) -> Unit = {},
    onClearDownloadsCover: () -> Unit = {},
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
    var previewingVideoId by remember { mutableStateOf<Long?>(null) }
    var showBrowserTab by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var confirmBatchDelete by remember(selectedIds.size) { mutableStateOf(false) }
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedPlatform by remember { mutableStateOf<String?>(null) }
    var isDraggingFastScroll by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var embeddedWebView by remember { mutableStateOf<WebView?>(null) }
    val heroHeaderPx = remember(density, safeInsets.top) {
        mutableFloatStateOf(with(density) { (safeInsets.top + 258.dp).toPx() })
    }

    var localCoverStatusMessage by remember { mutableStateOf<String?>(null) }

    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { selectedUri: Uri? ->
        if (selectedUri != null) {
            onSetDownloadsCover(selectedUri)
        }
    }

    val coverOpenDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { selectedUri: Uri? ->
        if (selectedUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    selectedUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            onSetDownloadsCover(selectedUri)
        }
    }

    val coverGetContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { selectedUri: Uri? ->
        if (selectedUri != null) {
            onSetDownloadsCover(selectedUri)
        }
    }

    val coverLegacyPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val selectedUri = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data ?: result.data?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        } else {
            null
        }
        if (selectedUri != null) {
            onSetDownloadsCover(selectedUri)
        }
    }

    val launchCoverPicker: () -> Unit = {
        val launchedPhotoPicker = if (ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(context)) {
            runCatching {
                coverPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
                true
            }.getOrDefault(false)
        } else {
            false
        }
        val launched = launchedPhotoPicker ||
            runCatching {
                coverOpenDocLauncher.launch(arrayOf("image/*"))
                true
            }.getOrDefault(false) ||
            runCatching {
                coverGetContentLauncher.launch("image/*")
                true
            }.getOrDefault(false) ||
            runCatching {
                val pickIntent = Intent(
                    Intent.ACTION_PICK,
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                ).apply {
                    type = "image/*"
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                coverLegacyPickerLauncher.launch(pickIntent)
                true
            }.getOrDefault(false)

        if (!launched) {
            localCoverStatusMessage = "No compatible image picker found on this device."
        }
    }

    LaunchedEffect(localCoverStatusMessage) {
        if (!localCoverStatusMessage.isNullOrBlank()) {
            delay(3200)
            localCoverStatusMessage = null
        }
    }

    LaunchedEffect(vaultStatusMessage, showBrowserTab) {
        if (!showBrowserTab && !vaultStatusMessage.isNullOrBlank()) {
            delay(3200)
            onDismissVaultStatus()
        }
    }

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

    val latestVideo = remember(filteredVideos, videos) {
        (filteredVideos.firstOrNull() ?: videos.firstOrNull())
    }

    val heroCoverBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        downloadsCoverPath,
        latestVideo?.id,
        latestVideo?.thumbnailPath,
        latestVideo?.filePath,
    ) {
        val customBitmap = CoverImageStorage.loadCoverBitmap(downloadsCoverPath)?.asImageBitmap()
        value = customBitmap ?: latestVideo?.let { loadDownloadedVideoThumb(context, it).bitmap }
    }

    val isSelectionActive = !showBrowserTab && selectedIds.isNotEmpty()
    val isGridEmpty = videos.isEmpty() || filteredVideos.isEmpty()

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
                    val fallbackHeaderPx = with(density) { 104.dp.toPx() }
                    val effectiveHeaderPx = minOf(heroHeaderPx.floatValue, fallbackHeaderPx * 1.4f)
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
                                    (pullingDown && (startInHeader || atGridTop)) || midSheet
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
            color = GalleryPureBlack,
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
                        .background(GalleryPureBlack),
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
                val bottomContentClearance = safeInsets.bottom + when {
                    isSelectionActive -> 92.dp
                    isSearchOpen -> 112.dp
                    else -> 28.dp
                }
                val countSubtitle = remember(filteredVideos.size, videos.size, selectedPlatform) {
                    val count = filteredVideos.size
                    val unit = if (count == 1) "video" else "videos"
                    if (selectedPlatform != null) {
                        "$selectedPlatform · $count $unit"
                    } else {
                        "$count $unit"
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(GalleryPureBlack),
                ) {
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
                        onFastScrollDragChanged = { isDraggingFastScroll = it },
                        heroContent = {
                            GalleryAlbumHeroHeader(
                                title = "Downloads",
                                subtitle = countSubtitle,
                                coverBitmap = heroCoverBitmap,
                                topSafeInset = safeInsets.top,
                                onCoverClick = { launchCoverPicker() },
                            )
                        },
                        emptyOrNoMatchContent = if (isGridEmpty) {
                            {
                                if (videos.isEmpty()) {
                                    DownloadsModernEmptyState(
                                        onOpenBrowser = { showBrowserTab = true },
                                        onChangeCover = { launchCoverPicker() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 24.dp, bottom = bottomContentClearance),
                                    )
                                } else {
                                    DownloadsModernNoMatchState(
                                        onResetFilters = {
                                            searchQuery = ""
                                            selectedPlatform = null
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 24.dp, bottom = bottomContentClearance),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        contentTopPadding = 0.dp,
                        contentBottomPadding = bottomContentClearance,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Floating top overlay matching Samsung Gallery Album header chrome
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter),
                    ) {
                        if (isSelectionActive) {
                            val allSelected = filteredVideos.isNotEmpty() &&
                                filteredVideos.all { it.id in selectedIds }
                            GallerySelectionFloatingBar(
                                topSafeInset = safeInsets.top,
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
                            GalleryAlbumFloatingTopBar(
                                topSafeInset = safeInsets.top,
                                backContentDescription = "Back to Blackhole",
                                backTestTag = "collapse_videos_sheet_button",
                                onBack = onCollapse,
                                primaryActionIcon = Icons.Outlined.Public,
                                primaryActionDescription = "Open Browser",
                                primaryActionTestTag = "downloaded_sheet_browser_toggle",
                                onPrimaryAction = {
                                    isSearchOpen = false
                                    showBrowserTab = true
                                },
                                isSearchOpen = isSearchOpen,
                                searchTestTag = "downloads_search_toggle",
                                onToggleSearch = {
                                    if (isSearchOpen) {
                                        isSearchOpen = false
                                        searchQuery = ""
                                    } else {
                                        isSearchOpen = true
                                    }
                                },
                                moreMenuExpanded = showMoreMenu,
                                moreTestTag = "downloads_more_menu_button",
                                onOpenMoreMenu = { showMoreMenu = true },
                                onDismissMoreMenu = { showMoreMenu = false },
                                moreMenuContent = {
                                    DropdownMenuItem(
                                        text = { Text("Change cover photo", color = PhotosTextPrimary) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                                contentDescription = null,
                                                tint = PhotosAccentBlue,
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            launchCoverPicker()
                                        },
                                    )
                                    if (!downloadsCoverPath.isNullOrBlank()) {
                                        DropdownMenuItem(
                                            text = { Text("Reset cover photo", color = PhotosTextSecondary) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.RestartAlt,
                                                    contentDescription = null,
                                                    tint = PhotosTextSecondary,
                                                )
                                            },
                                            onClick = {
                                                showMoreMenu = false
                                                onClearDownloadsCover()
                                            },
                                        )
                                    }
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
                                },
                            )
                        }
                    }

                    // Floating Search panel when Search icon is toggled
                    AnimatedVisibility(
                        visible = isSearchOpen && !isSelectionActive,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                start = 14.dp,
                                end = 14.dp,
                                bottom = safeInsets.bottom + 14.dp,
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

                    // Bottom batch action bar when selecting items
                    AnimatedVisibility(
                        visible = isSelectionActive,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                start = 14.dp,
                                end = 14.dp,
                                bottom = safeInsets.bottom + 14.dp,
                            ),
                    ) {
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

                    val activeGalleryStatus = localCoverStatusMessage ?: vaultStatusMessage
                    AnimatedVisibility(
                        visible = !activeGalleryStatus.isNullOrBlank(),
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = safeInsets.bottom + when {
                                    isSelectionActive || isSearchOpen -> 92.dp
                                    else -> 18.dp
                                },
                            ),
                    ) {
                        Surface(
                            color = PhotosSurfaceElevated.copy(alpha = 0.96f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.9.dp, PhotosOutlineSubtle),
                            shadowElevation = 8.dp,
                            modifier = Modifier.testTag("downloads_cover_status_pill"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = activeGalleryStatus.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PhotosTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                IconButton(
                                    onClick = {
                                        localCoverStatusMessage = null
                                        onDismissVaultStatus()
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss status message",
                                        tint = PhotosTextSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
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
            modifier = Modifier.size(48.dp),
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
        color = PhotosSurfaceDark.copy(alpha = 0.96f),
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
    onChangeCover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Color(0xFF0E1016),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(0.8.dp, Color(0xFF202430)),
            modifier = Modifier.widthIn(max = 380.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = PhotosAccentBlueContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.size(62.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.VideoLibrary,
                            contentDescription = "No downloads",
                            tint = PhotosAccentBlue,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No Downloads Yet",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = PhotosTextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pull any copied video link or open the browser to download videos directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PhotosTextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = onChangeCover,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = PhotosTextPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Cover",
                            style = MaterialTheme.typography.labelLarge,
                            color = PhotosTextPrimary,
                            maxLines = 1,
                        )
                    }
                    Button(
                        onClick = onOpenBrowser,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PhotosAccentBlue,
                            contentColor = PhotosOnAccentBlue,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Browser",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    }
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
