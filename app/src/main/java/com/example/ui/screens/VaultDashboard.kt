package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosFloatingPillBg
import com.example.ui.theme.PhotosFloatingPillText
import com.example.ui.theme.PhotosMosaicBg
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.ui.theme.VaultLightBg
import com.example.ui.theme.VaultLightDivider
import com.example.ui.theme.VaultLightInk
import com.example.ui.theme.VaultLightMutedInk
import com.example.ui.theme.VaultLightPillBg
import com.example.ui.theme.VaultLightTileBg
import com.example.util.formatByteSize
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultFileEntry
import com.example.vault.data.VaultTransferStage
import com.example.vault.ui.VaultTransferUiState
import com.example.vault.ui.VaultUiState
import java.util.Locale

@Composable
fun VaultHomeCategoriesDashboard(
    uiState: VaultUiState,
    cipher: VaultCipher,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockVaultNow: () -> Unit,
    onOpenCategory: (VaultCategory) -> Unit,
    onOpenPrivateBrowser: () -> Unit,
    onQuickImport: (VaultCategory, Boolean) -> Unit,
    onOpenEntry: (VaultFileEntry) -> Unit,
    onRestoreEntries: (List<VaultFileEntry>) -> Unit,
    onDeleteEntries: (List<VaultFileEntry>) -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onRetryDeletePendingOriginals: () -> Unit,
    onDismissPendingOriginals: () -> Unit,
    onCancelTransfer: () -> Unit,
    onDismissStatus: () -> Unit,
    onLightThemeActiveChanged: (Boolean) -> Unit = {},
    topSafeInset: Dp = 0.dp,
) {
    var activeTab by rememberSaveable { mutableStateOf(VaultBottomTab.LIBRARY) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBatchDelete by remember(selectedUris.size) { mutableStateOf(false) }
    var showCreateMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeDateLabel by remember { mutableStateOf("Vault") }
    val timelineListState = rememberLazyListState()

    val isLightMode = activeTab == VaultBottomTab.LIBRARY
    LaunchedEffect(isLightMode) {
        onLightThemeActiveChanged(isLightMode)
    }

    val videoEntries = remember(uiState.entries) {
        uiState.entries.filter { it.category == VaultCategory.VIDEOS }
    }
    val photoEntries = remember(uiState.entries) {
        uiState.entries.filter { it.category == VaultCategory.PHOTOS }
    }
    val fileEntries = remember(uiState.entries) {
        uiState.entries.filter { it.category == VaultCategory.FILES }
    }
    val timelineEntries = remember(uiState.entries) {
        uiState.entries.filter {
            it.category == VaultCategory.PHOTOS || it.category == VaultCategory.VIDEOS
        }
    }
    val latestEntry = remember(uiState.entries) {
        uiState.entries.maxByOrNull { it.lastModifiedMs }
    }

    LaunchedEffect(timelineEntries) {
        if (timelineEntries.isEmpty()) {
            activeDateLabel = "Vault"
        }
    }

    val filteredTimelineEntries = remember(timelineEntries, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            timelineEntries
        } else {
            timelineEntries.filter { entry ->
                entry.displayTitle.contains(trimmed, ignoreCase = true) ||
                    entry.category.name.contains(trimmed, ignoreCase = true)
            }
        }
    }

    val isSelectionActive = selectedUris.isNotEmpty() && activeTab == VaultBottomTab.TIMELINE

    BackHandler(enabled = isSelectionActive || isSearchOpen || activeTab == VaultBottomTab.TIMELINE) {
        when {
            isSelectionActive -> selectedUris = emptySet()
            isSearchOpen -> {
                isSearchOpen = false
                searchQuery = ""
            }
            else -> activeTab = VaultBottomTab.LIBRARY
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isLightMode) VaultLightBg else PhotosMosaicBg),
    ) {
        when (activeTab) {
            VaultBottomTab.LIBRARY -> {
                VaultLibraryLightScreen(
                    uiState = uiState,
                    photoEntries = photoEntries,
                    videoEntries = videoEntries,
                    fileEntries = fileEntries,
                    topSafeInset = topSafeInset,
                    onBack = onBack,
                    onLockVaultNow = onLockVaultNow,
                    onOpenSettings = onOpenSettings,
                    onOpenCategory = onOpenCategory,
                    onOpenPrivateBrowser = onOpenPrivateBrowser,
                    onOpenImportMenu = { showCreateMenu = true },
                    onQuickImportFiles = { onQuickImport(VaultCategory.FILES, true) },
                    onSwitchToTimeline = {
                        isSearchOpen = false
                        activeTab = VaultBottomTab.TIMELINE
                    },
                    transferAndStatusContent = {
                        VaultTransferAndStatusSection(
                            uiState = uiState,
                            onCancelTransfer = onCancelTransfer,
                            onDismissStatus = onDismissStatus,
                            onRequestAllFilesAccess = onRequestAllFilesAccess,
                            onRetryDeletePendingOriginals = onRetryDeletePendingOriginals,
                            onDismissPendingOriginals = onDismissPendingOriginals,
                            lightTheme = true,
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            VaultBottomTab.TIMELINE -> {
                if (timelineEntries.isNotEmpty() && filteredTimelineEntries.isEmpty()) {
                    VaultNoSearchMatchState(
                        onResetSearch = { searchQuery = "" },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topSafeInset + 68.dp, bottom = 108.dp),
                    )
                } else {
                    VaultPhotosTimelineGrid(
                        entries = filteredTimelineEntries,
                        cipher = cipher,
                        selectedUris = selectedUris,
                        onToggleSelection = { entry ->
                            selectedUris = if (entry.uriString in selectedUris) {
                                selectedUris - entry.uriString
                            } else {
                                selectedUris + entry.uriString
                            }
                        },
                        onOpenEntry = onOpenEntry,
                        listState = timelineListState,
                        onActiveDateChanged = { dateLabel -> activeDateLabel = dateLabel },
                        contentTopPadding = 0.dp,
                        contentBottomPadding = 122.dp,
                        emptyStateContent = {
                            VaultTimelineEmptyState(
                                onAddPhotos = { onQuickImport(VaultCategory.PHOTOS, false) },
                                onAddVideos = { onQuickImport(VaultCategory.VIDEOS, false) },
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Top floating overlay for dark Timeline view
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = topSafeInset + 6.dp, start = 12.dp, end = 12.dp),
                ) {
                    if (isSelectionActive) {
                        val allSelected = filteredTimelineEntries.isNotEmpty() &&
                            filteredTimelineEntries.all { it.uriString in selectedUris }
                        VaultSelectionTopBar(
                            selectedCount = selectedUris.size,
                            allSelected = allSelected,
                            onClearSelection = { selectedUris = emptySet() },
                            onToggleSelectAll = {
                                selectedUris = if (allSelected) {
                                    emptySet()
                                } else {
                                    filteredTimelineEntries.map { it.uriString }.toSet()
                                }
                            },
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.44f),
                                shape = CircleShape,
                                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable { activeTab = VaultBottomTab.LIBRARY }
                                    .minimumInteractiveComponentSize()
                                    .testTag("vault_back_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back to Vault",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }

                            val pillTitle = if (timelineEntries.isEmpty()) "Timeline" else activeDateLabel
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    color = PhotosFloatingPillBg.copy(alpha = 0.94f),
                                    shape = RoundedCornerShape(50),
                                    shadowElevation = 6.dp,
                                    modifier = Modifier.height(42.dp),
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
                                        .testTag("vault_more_menu_button"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Vault options",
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
                                        text = { Text("Add Photos", color = PhotosTextPrimary) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.PhotoLibrary,
                                                contentDescription = null,
                                                tint = PhotosAccentBlue,
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onQuickImport(VaultCategory.PHOTOS, false)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Add Videos", color = PhotosTextPrimary) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.VideoLibrary,
                                                contentDescription = null,
                                                tint = PhotosAccentBlue,
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onQuickImport(VaultCategory.VIDEOS, false)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Import Device Files", color = PhotosTextPrimary) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.FolderOpen,
                                                contentDescription = null,
                                                tint = PhotosAccentBlue,
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onQuickImport(VaultCategory.FILES, true)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Private Browser", color = PhotosTextPrimary) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.VisibilityOff,
                                                contentDescription = null,
                                                tint = PhotosAccentBlue,
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onOpenPrivateBrowser()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Vault Settings", color = PhotosTextPrimary) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Settings,
                                                contentDescription = null,
                                                tint = PhotosTextSecondary,
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onOpenSettings()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Lock Vault Now", color = CrimsonAlert) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = CrimsonAlert,
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onLockVaultNow()
                                        },
                                    )
                                }
                            }
                        }
                    }

                    VaultTransferAndStatusSection(
                        uiState = uiState,
                        onCancelTransfer = onCancelTransfer,
                        onDismissStatus = onDismissStatus,
                        onRequestAllFilesAccess = onRequestAllFilesAccess,
                        onRetryDeletePendingOriginals = onRetryDeletePendingOriginals,
                        onDismissPendingOriginals = onDismissPendingOriginals,
                    )
                }
            }
        }

        // Bottom floating chrome: Batch action bar OR Search bar + Mini Preview bar + 5-tab floating pill dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isSelectionActive) {
                val chosenItems = filteredTimelineEntries.filter { it.uriString in selectedUris }
                VaultBatchActionBottomBar(
                    selectedCount = chosenItems.size,
                    confirmDelete = confirmBatchDelete,
                    onCancel = { selectedUris = emptySet() },
                    onRestore = {
                        selectedUris = emptySet()
                        onRestoreEntries(chosenItems)
                    },
                    onDelete = {
                        if (confirmBatchDelete) {
                            selectedUris = emptySet()
                            confirmBatchDelete = false
                            onDeleteEntries(chosenItems)
                        } else {
                            confirmBatchDelete = true
                        }
                    },
                )
            } else {
                AnimatedVisibility(
                    visible = isSearchOpen,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                ) {
                    Surface(
                        color = if (isLightMode) VaultLightPillBg.copy(alpha = 0.98f) else PhotosSurfaceElevated.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(28.dp),
                        border = BorderStroke(
                            0.8.dp,
                            if (isLightMode) VaultLightDivider else PhotosOutlineSubtle,
                        ),
                        shadowElevation = 10.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = if (isLightMode) VaultLightMutedInk else PhotosTextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search encrypted photos & videos...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isLightMode) VaultLightMutedInk else PhotosTextSecondary,
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = {
                                        searchQuery = it
                                        if (activeTab != VaultBottomTab.TIMELINE) {
                                            activeTab = VaultBottomTab.TIMELINE
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = if (isLightMode) VaultLightInk else PhotosTextPrimary,
                                    ),
                                    cursorBrush = SolidColor(if (isLightMode) VaultLightInk else PhotosAccentBlue),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vault_search_input"),
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (searchQuery.isNotEmpty()) {
                                        searchQuery = ""
                                    } else {
                                        isSearchOpen = false
                                    }
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = if (isLightMode) VaultLightMutedInk else PhotosTextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = activeTab == VaultBottomTab.LIBRARY && !isSearchOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    VaultFloatingMiniBar(
                        latestEntry = latestEntry,
                        cipher = cipher,
                        onOpenEntry = onOpenEntry,
                        onOpenImportMenu = { showCreateMenu = true },
                        onLockVaultNow = onLockVaultNow,
                    )
                }

                VaultFiveTabFloatingDock(
                    activeTab = activeTab,
                    isSearchOpen = isSearchOpen,
                    showCreateMenu = showCreateMenu,
                    onSelectLibrary = {
                        isSearchOpen = false
                        searchQuery = ""
                        selectedUris = emptySet()
                        activeTab = VaultBottomTab.LIBRARY
                    },
                    onSelectTimeline = {
                        selectedUris = emptySet()
                        activeTab = VaultBottomTab.TIMELINE
                    },
                    onOpenPrivateBrowser = {
                        showCreateMenu = false
                        onOpenPrivateBrowser()
                    },
                    onOpenCreateMenu = { showCreateMenu = true },
                    onDismissCreateMenu = { showCreateMenu = false },
                    onCreatePhotos = {
                        showCreateMenu = false
                        onQuickImport(VaultCategory.PHOTOS, false)
                    },
                    onCreateVideos = {
                        showCreateMenu = false
                        onQuickImport(VaultCategory.VIDEOS, false)
                    },
                    onCreateFiles = {
                        showCreateMenu = false
                        onQuickImport(VaultCategory.FILES, true)
                    },
                    onToggleSearch = {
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

@Composable
fun VaultCategoryDetailScreen(
    category: VaultCategory,
    uiState: VaultUiState,
    cipher: VaultCipher,
    onBackToCategories: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickFromGallery: () -> Unit,
    onPickFromPhoneFiles: () -> Unit,
    onCancelTransfer: () -> Unit,
    onOpenEntry: (VaultFileEntry) -> Unit,
    onRestoreEntries: (List<VaultFileEntry>) -> Unit,
    onDeleteEntries: (List<VaultFileEntry>) -> Unit,
    onDismissStatus: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onRetryDeletePendingOriginals: () -> Unit,
    onDismissPendingOriginals: () -> Unit,
    topSafeInset: Dp = 0.dp,
) {
    val categoryEntries = remember(uiState.entries, category) {
        uiState.entries.filter { it.category == category }
    }

    var selectedUris by remember(category) { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBatchDelete by remember(category, selectedUris.size) { mutableStateOf(false) }
    var activeDateLabel by remember(category) { mutableStateOf("") }

    val isSelectionActive = selectedUris.isNotEmpty()

    BackHandler(enabled = isSelectionActive) {
        selectedUris = emptySet()
    }

    val categoryTitle = when (category) {
        VaultCategory.PHOTOS -> "Photos"
        VaultCategory.VIDEOS -> "Videos"
        VaultCategory.FILES -> "Files"
    }
    val addFromGalleryLabel = when (category) {
        VaultCategory.PHOTOS -> "Add Photos"
        VaultCategory.VIDEOS -> "Add Videos"
        VaultCategory.FILES -> "Add from Gallery"
    }

    val isMediaGalleryOnly = category == VaultCategory.VIDEOS || category == VaultCategory.PHOTOS

    if (isMediaGalleryOnly) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PhotosMosaicBg),
        ) {
            VaultPhotosTimelineGrid(
                entries = categoryEntries,
                cipher = cipher,
                selectedUris = selectedUris,
                onToggleSelection = { entry ->
                    selectedUris = if (entry.uriString in selectedUris) {
                        selectedUris - entry.uriString
                    } else {
                        selectedUris + entry.uriString
                    }
                },
                onOpenEntry = onOpenEntry,
                onActiveDateChanged = { label -> activeDateLabel = label },
                contentTopPadding = 0.dp,
                contentBottomPadding = if (isSelectionActive) 104.dp else 32.dp,
                emptyStateContent = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(28.dp),
                    ) {
                        Surface(
                            color = PhotosSurfaceDark,
                            shape = CircleShape,
                            modifier = Modifier.size(72.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (category == VaultCategory.VIDEOS) {
                                        Icons.Outlined.VideoLibrary
                                    } else {
                                        Icons.Outlined.PhotoLibrary
                                    },
                                    contentDescription = null,
                                    tint = PhotosAccentBlue,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (category == VaultCategory.VIDEOS) {
                                "No Videos in Vault"
                            } else {
                                "No Photos in Vault"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = PhotosTextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Import media from your device to encrypt and hide it securely.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PhotosTextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = onPickFromGallery,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PhotosAccentBlue,
                                contentColor = PhotosOnAccentBlue,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("vault_empty_add_from_gallery_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = addFromGalleryLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = topSafeInset + 6.dp, start = 12.dp, end = 12.dp),
            ) {
                if (isSelectionActive) {
                    val allSelected = categoryEntries.isNotEmpty() &&
                        categoryEntries.all { it.uriString in selectedUris }
                    VaultSelectionTopBar(
                        selectedCount = selectedUris.size,
                        allSelected = allSelected,
                        onClearSelection = { selectedUris = emptySet() },
                        onToggleSelectAll = {
                            selectedUris = if (allSelected) {
                                emptySet()
                            } else {
                                categoryEntries.map { it.uriString }.toSet()
                            }
                        },
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.44f),
                            shape = CircleShape,
                            border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onBackToCategories)
                                .minimumInteractiveComponentSize()
                                .testTag("vault_back_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        val pillLabel = if (categoryEntries.isNotEmpty() && activeDateLabel.isNotBlank()) {
                            "$categoryTitle · $activeDateLabel"
                        } else {
                            categoryTitle
                        }
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                color = PhotosFloatingPillBg.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(50),
                                shadowElevation = 6.dp,
                                modifier = Modifier.height(42.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                ) {
                                    Text(
                                        text = pillLabel,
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

                        Surface(
                            color = PhotosFloatingPillBg.copy(alpha = 0.94f),
                            shape = CircleShape,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onPickFromGallery)
                                .minimumInteractiveComponentSize()
                                .testTag("vault_add_from_gallery_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = addFromGalleryLabel,
                                    tint = PhotosFloatingPillText,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }

                VaultTransferAndStatusSection(
                    uiState = uiState,
                    onCancelTransfer = onCancelTransfer,
                    onDismissStatus = onDismissStatus,
                    onRequestAllFilesAccess = onRequestAllFilesAccess,
                    onRetryDeletePendingOriginals = onRetryDeletePendingOriginals,
                    onDismissPendingOriginals = onDismissPendingOriginals,
                )
            }

            if (isSelectionActive) {
                val chosenItems = categoryEntries.filter { it.uriString in selectedUris }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
                ) {
                    VaultBatchActionBottomBar(
                        selectedCount = chosenItems.size,
                        confirmDelete = confirmBatchDelete,
                        onCancel = { selectedUris = emptySet() },
                        onRestore = {
                            selectedUris = emptySet()
                            onRestoreEntries(chosenItems)
                        },
                        onDelete = {
                            if (confirmBatchDelete) {
                                selectedUris = emptySet()
                                confirmBatchDelete = false
                                onDeleteEntries(chosenItems)
                            } else {
                                confirmBatchDelete = true
                            }
                        },
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PhotosMosaicBg)
            .padding(top = topSafeInset),
    ) {
        if (isSelectionActive) {
            val allSelected = categoryEntries.isNotEmpty() &&
                categoryEntries.all { it.uriString in selectedUris }
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                VaultSelectionTopBar(
                    selectedCount = selectedUris.size,
                    allSelected = allSelected,
                    onClearSelection = { selectedUris = emptySet() },
                    onToggleSelectAll = {
                        selectedUris = if (allSelected) {
                            emptySet()
                        } else {
                            categoryEntries.map { it.uriString }.toSet()
                        }
                    },
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(
                        onClick = onBackToCategories,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vault_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = PhotosTextPrimary,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = categoryTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = PhotosTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${categoryEntries.size} encrypted items",
                            style = MaterialTheme.typography.labelSmall,
                            color = PhotosTextSecondary,
                            maxLines = 1,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(
                        onClick = onPickFromGallery,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = PhotosAccentBlueContainer,
                            contentColor = PhotosAccentBlue,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("vault_add_from_gallery_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = addFromGalleryLabel,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = addFromGalleryLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vault_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Vault settings",
                            tint = PhotosTextSecondary,
                        )
                    }
                }
            }
        }

        if (!isSelectionActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onPickFromPhoneFiles,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.9.dp, PhotosOutlineSubtle),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("vault_add_from_phone_files_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = "Browse device files",
                        tint = PhotosAccentBlue,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Browse & Import Device Files",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = PhotosTextPrimary,
                        maxLines = 1,
                    )
                }
            }
        }

        VaultTransferAndStatusSection(
            uiState = uiState,
            onCancelTransfer = onCancelTransfer,
            onDismissStatus = onDismissStatus,
            onRequestAllFilesAccess = onRequestAllFilesAccess,
            onRetryDeletePendingOriginals = onRetryDeletePendingOriginals,
            onDismissPendingOriginals = onDismissPendingOriginals,
        )

        if (categoryEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(28.dp)
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        color = PhotosSurfaceDark,
                        shape = CircleShape,
                        modifier = Modifier.size(72.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.FolderCopy,
                                contentDescription = null,
                                tint = PhotosAccentBlue,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No Protected Files Yet",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = PhotosTextPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap the button below to select and encrypt files so they are completely hidden from your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PhotosTextSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onPickFromPhoneFiles,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PhotosAccentBlue,
                            contentColor = PhotosOnAccentBlue,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("vault_empty_add_from_gallery_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Add Device Files",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 10.dp,
                    bottom = if (isSelectionActive) 16.dp else 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("vault_gallery_grid"),
            ) {
                items(categoryEntries, key = { it.uriString }) { item ->
                    val isSelected = item.uriString in selectedUris
                    val toggleSelection = {
                        selectedUris = if (isSelected) {
                            selectedUris - item.uriString
                        } else {
                            selectedUris + item.uriString
                        }
                    }
                    VaultGalleryFileTile(
                        entry = item,
                        isSelectionMode = isSelectionActive,
                        isSelected = isSelected,
                        onClick = {
                            if (isSelectionActive) toggleSelection() else onOpenEntry(item)
                        },
                        onLongClick = toggleSelection,
                    )
                }
            }
        }

        if (isSelectionActive) {
            val chosenItems = categoryEntries.filter { it.uriString in selectedUris }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                VaultBatchActionBottomBar(
                    selectedCount = chosenItems.size,
                    confirmDelete = confirmBatchDelete,
                    onCancel = { selectedUris = emptySet() },
                    onRestore = {
                        selectedUris = emptySet()
                        onRestoreEntries(chosenItems)
                    },
                    onDelete = {
                        if (confirmBatchDelete) {
                            selectedUris = emptySet()
                            confirmBatchDelete = false
                            onDeleteEntries(chosenItems)
                        } else {
                            confirmBatchDelete = true
                        }
                    },
                )
            }
        } else if (categoryEntries.isNotEmpty()) {
            Spacer(modifier = Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun VaultSelectionTopBar(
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
private fun VaultBatchActionBottomBar(
    selectedCount: Int,
    confirmDelete: Boolean,
    onCancel: () -> Unit,
    onRestore: () -> Unit,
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
                onClick = onRestore,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PhotosAccentBlue,
                    contentColor = PhotosOnAccentBlue,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("vault_gallery_batch_restore_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Restore ($selectedCount)",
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
                    .testTag("vault_gallery_batch_delete_button"),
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
private fun VaultTimelineEmptyState(
    onAddPhotos: () -> Unit,
    onAddVideos: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(28.dp),
    ) {
        Surface(
            color = PhotosSurfaceDark,
            shape = CircleShape,
            modifier = Modifier.size(76.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    tint = PhotosAccentBlue,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "No Photos or Videos in Vault",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = PhotosTextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Your encrypted photos and videos will appear here organized chronologically by date.",
            style = MaterialTheme.typography.bodySmall,
            color = PhotosTextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onAddPhotos,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PhotosAccentBlue,
                    contentColor = PhotosOnAccentBlue,
                ),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Photos", fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
                onClick = onAddVideos,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = PhotosSurfaceElevated,
                    contentColor = PhotosTextPrimary,
                ),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.VideoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Videos", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun VaultNoSearchMatchState(
    onResetSearch: () -> Unit,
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
                text = "No Matching Vault Items",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = PhotosTextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedButton(
                onClick = onResetSearch,
                shape = RoundedCornerShape(50),
                border = BorderStroke(0.9.dp, PhotosOutlineSubtle),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Show All Vault Items", color = PhotosAccentBlue)
            }
        }
    }
}



@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultGalleryFileTile(
    entry: VaultFileEntry,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val extLabel = remember(entry.displayTitle) {
        entry.displayTitle.substringAfterLast('.', "").uppercase(Locale.US).take(5)
    }

    Surface(
        color = if (isSelected) PhotosAccentBlueContainer.copy(alpha = 0.45f) else PhotosSurfaceDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 0.7.dp,
            color = if (isSelected) PhotosAccentBlue else PhotosOutlineSubtle.copy(alpha = 0.4f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.95f)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("vault_entry_${entry.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(PhotosMosaicBg.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "Selected" else "Select",
                        tint = if (isSelected) PhotosAccentBlue else PhotosTextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Encrypted",
                        tint = EmeraldPulse,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Surface(
                    color = PhotosAccentBlueContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (extLabel.isNotBlank()) {
                            Text(
                                text = extLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = PhotosAccentBlue,
                                maxLines = 1,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = entry.displayTitle,
                                tint = PhotosAccentBlue,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(7.dp))
                Text(
                    text = entry.displayTitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = PhotosTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatByteSize(entry.sizeBytes),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = PhotosTextSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun VaultTransferAndStatusSection(
    uiState: VaultUiState,
    onCancelTransfer: () -> Unit,
    onDismissStatus: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onRetryDeletePendingOriginals: () -> Unit,
    onDismissPendingOriginals: () -> Unit,
    lightTheme: Boolean = false,
) {
    val cardSurface = if (lightTheme) VaultLightTileBg else PhotosSurfaceDark.copy(alpha = 0.94f)
    val primaryText = if (lightTheme) VaultLightInk else PhotosTextPrimary
    val secondaryText = if (lightTheme) VaultLightMutedInk else PhotosTextSecondary
    val accentColor = if (lightTheme) VaultLightInk else PhotosAccentBlue
    val outlineColor = if (lightTheme) VaultLightDivider else PhotosOutlineSubtle

    val transfer = uiState.transferState
    if (transfer is VaultTransferUiState.Running) {
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            color = cardSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.8.dp, accentColor.copy(alpha = if (lightTheme) 0.25f else 0.55f)),
            shadowElevation = if (lightTheme) 2.dp else 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vault_transfer_progress_card"),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val actionTitle = when (transfer.stage) {
                        VaultTransferStage.PREPARING -> "Preparing file for encryption..."
                        VaultTransferStage.MOVING -> "Encrypting & moving: ${transfer.label}"
                        VaultTransferStage.FINALIZING, VaultTransferStage.COMPLETED -> "Securing cipher & removing original..."
                    }
                    Text(
                        text = actionTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(transfer.progress * 100f).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { transfer.progress.coerceIn(0f, 1f) },
                    color = accentColor,
                    trackColor = outlineColor.copy(alpha = if (lightTheme) 0.9f else 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${formatByteSize(transfer.bytesProcessed)} / ${formatByteSize(transfer.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryText,
                    )
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = CrimsonAlert,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onCancelTransfer() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }

    AnimatedVisibility(visible = !uiState.statusMessage.isNullOrBlank()) {
        uiState.statusMessage?.let { msg ->
            Surface(
                color = cardSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    0.8.dp,
                    if (uiState.isErrorStatus) {
                        CrimsonAlert.copy(alpha = 0.55f)
                    } else if (lightTheme) {
                        VaultLightDivider
                    } else {
                        PhotosAccentBlue.copy(alpha = 0.55f)
                    },
                ),
                shadowElevation = if (lightTheme) 2.dp else 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.isErrorStatus) CrimsonAlert else primaryText,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismissStatus,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss notice",
                            tint = secondaryText,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }

    if (uiState.pendingUnremovedOriginals.isNotEmpty()) {
        Surface(
            color = cardSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.95.dp, CrimsonAlert.copy(alpha = 0.65f)),
            shadowElevation = if (lightTheme) 2.dp else 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .testTag("vault_pending_originals_card"),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Original Copies Still on Device (${uiState.pendingUnremovedOriginals.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = CrimsonAlert,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismissPendingOriginals,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = secondaryText,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (!uiState.hasAllFilesAccess) {
                        "Grant All Files Access so originals are permanently deleted right after encryption."
                    } else {
                        "Permission granted — tap below to permanently delete remaining original copies."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = primaryText,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (!uiState.hasAllFilesAccess) {
                            onRequestAllFilesAccess()
                        } else {
                            onRetryDeletePendingOriginals()
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonAlert,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("vault_fix_pending_originals_button"),
                ) {
                    Text(
                        text = if (!uiState.hasAllFilesAccess) {
                            "Enable All Files Access & Delete Originals"
                        } else {
                            "Delete Original Copies Now"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}
