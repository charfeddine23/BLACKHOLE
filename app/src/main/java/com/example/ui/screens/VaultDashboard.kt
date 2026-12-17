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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GalleryAlbumFloatingTopBar
import com.example.ui.components.GalleryAlbumHeroHeader
import com.example.ui.components.GalleryPureBlack
import com.example.ui.components.GallerySelectionFloatingBar
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.util.CoverImageStorage
import com.example.util.formatByteSize
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultFileEntry
import com.example.vault.data.VaultTransferStage
import com.example.vault.ui.VaultTransferUiState
import com.example.vault.ui.VaultUiState
import java.util.Locale

private enum class VaultMediaFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
}

@Composable
fun VaultHomeCategoriesDashboard(
    uiState: VaultUiState,
    cipher: VaultCipher,
    vaultCoverPath: String?,
    onBack: () -> Unit,
    onPickCoverPhoto: () -> Unit,
    onClearVaultCover: () -> Unit,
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
    topSafeInset: Dp = 0.dp,
) {
    val context = LocalContext.current
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBatchDelete by remember(selectedUris.size) { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var mediaFilter by remember { mutableStateOf(VaultMediaFilter.ALL) }
    val timelineListState = rememberLazyListState()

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

    val filteredTimelineEntries = remember(timelineEntries, searchQuery, mediaFilter) {
        val trimmed = searchQuery.trim()
        timelineEntries.filter { entry ->
            val matchesFilter = when (mediaFilter) {
                VaultMediaFilter.ALL -> true
                VaultMediaFilter.PHOTOS -> entry.category == VaultCategory.PHOTOS
                VaultMediaFilter.VIDEOS -> entry.category == VaultCategory.VIDEOS
            }
            val matchesQuery = trimmed.isEmpty() ||
                entry.displayTitle.contains(trimmed, ignoreCase = true) ||
                entry.category.name.contains(trimmed, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val videoSignature = remember(videoEntries) {
        videoEntries.joinToString("|") { "${it.uriString}:${it.sizeBytes}:${it.lastModifiedMs}" }
    }
    val latestPhotoOrMedia = remember(photoEntries, filteredTimelineEntries, timelineEntries) {
        photoEntries.maxByOrNull { it.lastModifiedMs }
            ?: filteredTimelineEntries.maxByOrNull { it.lastModifiedMs }
            ?: timelineEntries.maxByOrNull { it.lastModifiedMs }
    }

    val heroCoverBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        vaultCoverPath,
        videoSignature,
        latestPhotoOrMedia?.uriString,
        latestPhotoOrMedia?.localFilePath,
    ) {
        val custom = CoverImageStorage.loadCoverBitmap(vaultCoverPath)?.asImageBitmap()
        if (custom != null) {
            value = custom
            return@produceState
        }
        val bestVideoCover = if (videoEntries.isNotEmpty()) {
            loadHighestQualityVaultVideoCover(context, cipher, videoEntries)
        } else {
            null
        }
        value = bestVideoCover ?: latestPhotoOrMedia?.let { loadVaultMediaThumb(context, cipher, it).bitmap }
    }

    val isSelectionActive = selectedUris.isNotEmpty()

    BackHandler(enabled = isSelectionActive || isSearchOpen || mediaFilter != VaultMediaFilter.ALL) {
        when {
            isSelectionActive -> selectedUris = emptySet()
            isSearchOpen -> {
                isSearchOpen = false
                searchQuery = ""
            }
            else -> mediaFilter = VaultMediaFilter.ALL
        }
    }

    val countSubtitle = remember(
        filteredTimelineEntries.size,
        fileEntries.size,
        mediaFilter,
    ) {
        val mediaCount = filteredTimelineEntries.size
        val base = when (mediaFilter) {
            VaultMediaFilter.ALL -> "$mediaCount ${if (mediaCount == 1) "item" else "items"}"
            VaultMediaFilter.PHOTOS -> "$mediaCount ${if (mediaCount == 1) "photo" else "photos"}"
            VaultMediaFilter.VIDEOS -> "$mediaCount ${if (mediaCount == 1) "video" else "videos"}"
        }
        if (mediaFilter == VaultMediaFilter.ALL && fileEntries.isNotEmpty()) {
            "$base · ${fileEntries.size} files"
        } else {
            base
        }
    }

    val bottomContentClearance = when {
        isSelectionActive -> 108.dp
        isSearchOpen -> 128.dp
        else -> 36.dp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GalleryPureBlack),
    ) {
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
            heroContent = {
                GalleryAlbumHeroHeader(
                    title = "Vault",
                    subtitle = countSubtitle,
                    coverBitmap = heroCoverBitmap,
                    topSafeInset = topSafeInset,
                    onCoverClick = onPickCoverPhoto,
                )
            },
            contentTopPadding = 0.dp,
            contentBottomPadding = bottomContentClearance,
            emptyStateContent = {
                if (timelineEntries.isEmpty()) {
                    VaultTimelineEmptyState(
                        fileCount = fileEntries.size,
                        onAddPhotos = { onQuickImport(VaultCategory.PHOTOS, false) },
                        onAddVideos = { onQuickImport(VaultCategory.VIDEOS, false) },
                        onImportFiles = { onQuickImport(VaultCategory.FILES, true) },
                        onOpenFiles = { onOpenCategory(VaultCategory.FILES) },
                        onChangeCover = onPickCoverPhoto,
                    )
                } else {
                    VaultNoSearchMatchState(
                        onResetSearch = {
                            searchQuery = ""
                            mediaFilter = VaultMediaFilter.ALL
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Floating top chrome matching Samsung Gallery Album header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
        ) {
            if (isSelectionActive) {
                val allSelected = filteredTimelineEntries.isNotEmpty() &&
                    filteredTimelineEntries.all { it.uriString in selectedUris }
                GallerySelectionFloatingBar(
                    topSafeInset = topSafeInset,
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
                GalleryAlbumFloatingTopBar(
                    topSafeInset = topSafeInset,
                    backContentDescription = "Exit Vault",
                    backTestTag = "vault_back_button",
                    onBack = onBack,
                    primaryActionIcon = Icons.Rounded.VisibilityOff,
                    primaryActionDescription = "Open Private Browser",
                    primaryActionTestTag = "vault_private_browser_button",
                    onPrimaryAction = onOpenPrivateBrowser,
                    isSearchOpen = isSearchOpen,
                    searchTestTag = "vault_search_toggle",
                    onToggleSearch = {
                        if (isSearchOpen) {
                            isSearchOpen = false
                            searchQuery = ""
                        } else {
                            isSearchOpen = true
                        }
                    },
                    moreMenuExpanded = showMoreMenu,
                    moreTestTag = "vault_more_menu_button",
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
                                onPickCoverPhoto()
                            },
                        )
                        if (!vaultCoverPath.isNullOrBlank()) {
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
                                    onClearVaultCover()
                                },
                            )
                        }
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
                            text = {
                                Text(
                                    "Encrypted Files (${fileEntries.size})",
                                    color = PhotosTextPrimary,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.FolderCopy,
                                    contentDescription = null,
                                    tint = PhotosAccentBlue,
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                onOpenCategory(VaultCategory.FILES)
                            },
                        )
                        if (timelineEntries.isNotEmpty()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "All Media (${timelineEntries.size})",
                                        color = PhotosTextPrimary,
                                    )
                                },
                                leadingIcon = {
                                    if (mediaFilter == VaultMediaFilter.ALL) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = PhotosAccentBlue,
                                        )
                                    }
                                },
                                onClick = {
                                    showMoreMenu = false
                                    mediaFilter = VaultMediaFilter.ALL
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Photos Only (${photoEntries.size})",
                                        color = PhotosTextPrimary,
                                    )
                                },
                                leadingIcon = {
                                    if (mediaFilter == VaultMediaFilter.PHOTOS) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = PhotosAccentBlue,
                                        )
                                    }
                                },
                                onClick = {
                                    showMoreMenu = false
                                    mediaFilter = VaultMediaFilter.PHOTOS
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Videos Only (${videoEntries.size})",
                                        color = PhotosTextPrimary,
                                    )
                                },
                                leadingIcon = {
                                    if (mediaFilter == VaultMediaFilter.VIDEOS) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = PhotosAccentBlue,
                                        )
                                    }
                                },
                                onClick = {
                                    showMoreMenu = false
                                    mediaFilter = VaultMediaFilter.VIDEOS
                                },
                            )
                        }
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
                    },
                )
            }

            Box(modifier = Modifier.padding(horizontal = 12.dp)) {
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

        // Bottom floating chrome: Batch action bar OR Search panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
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
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search encrypted photos & videos...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = PhotosTextSecondary,
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = PhotosTextPrimary,
                                        ),
                                        cursorBrush = SolidColor(PhotosAccentBlue),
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

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                VaultMediaFilter.entries.forEach { option ->
                                    item(key = option.name) {
                                        val selected = mediaFilter == option
                                        Surface(
                                            color = if (selected) PhotosAccentBlueContainer else PhotosSurfaceDark,
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(
                                                0.75.dp,
                                                if (selected) PhotosAccentBlue.copy(alpha = 0.6f) else PhotosOutlineSubtle,
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .clickable { mediaFilter = option },
                                        ) {
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                ),
                                                color = if (selected) PhotosAccentBlue else PhotosTextSecondary,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VaultCategoryDetailScreen(
    category: VaultCategory,
    uiState: VaultUiState,
    cipher: VaultCipher,
    vaultCoverPath: String?,
    onBackToCategories: () -> Unit,
    onPickCoverPhoto: () -> Unit,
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
    val context = LocalContext.current
    val categoryEntries = remember(uiState.entries, category) {
        uiState.entries.filter { it.category == category }
    }

    var selectedUris by remember(category) { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBatchDelete by remember(category, selectedUris.size) { mutableStateOf(false) }
    var isSearchOpen by remember(category) { mutableStateOf(false) }
    var searchQuery by remember(category) { mutableStateOf("") }
    var showMoreMenu by remember(category) { mutableStateOf(false) }

    val filteredCategoryEntries = remember(categoryEntries, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            categoryEntries
        } else {
            categoryEntries.filter { it.displayTitle.contains(trimmed, ignoreCase = true) }
        }
    }

    val isSelectionActive = selectedUris.isNotEmpty()

    BackHandler(enabled = isSelectionActive || isSearchOpen) {
        when {
            isSelectionActive -> selectedUris = emptySet()
            isSearchOpen -> {
                isSearchOpen = false
                searchQuery = ""
            }
        }
    }

    val categoryTitle = when (category) {
        VaultCategory.PHOTOS -> "Vault Photos"
        VaultCategory.VIDEOS -> "Vault Videos"
        VaultCategory.FILES -> "Encrypted Files"
    }
    val addFromGalleryLabel = when (category) {
        VaultCategory.PHOTOS -> "Add Photos"
        VaultCategory.VIDEOS -> "Add Videos"
        VaultCategory.FILES -> "Add from Gallery"
    }

    val isMediaGalleryOnly = category == VaultCategory.VIDEOS || category == VaultCategory.PHOTOS

    if (isMediaGalleryOnly) {
        val categorySignature = remember(categoryEntries) {
            categoryEntries.joinToString("|") { "${it.uriString}:${it.sizeBytes}:${it.lastModifiedMs}" }
        }
        val latestEntry = remember(filteredCategoryEntries, categoryEntries) {
            (filteredCategoryEntries.maxByOrNull { it.lastModifiedMs }
                ?: categoryEntries.maxByOrNull { it.lastModifiedMs })
        }
        val heroCoverBitmap by produceState<ImageBitmap?>(
            initialValue = null,
            vaultCoverPath,
            category,
            categorySignature,
            latestEntry?.uriString,
        ) {
            val custom = CoverImageStorage.loadCoverBitmap(vaultCoverPath)?.asImageBitmap()
            if (custom != null) {
                value = custom
                return@produceState
            }
            val bestVideoCover = if (category == VaultCategory.VIDEOS && categoryEntries.isNotEmpty()) {
                loadHighestQualityVaultVideoCover(context, cipher, categoryEntries)
            } else {
                null
            }
            value = bestVideoCover ?: latestEntry?.let { loadVaultMediaThumb(context, cipher, it).bitmap }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GalleryPureBlack),
        ) {
            VaultPhotosTimelineGrid(
                entries = filteredCategoryEntries,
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
                heroContent = {
                    GalleryAlbumHeroHeader(
                        title = categoryTitle,
                        subtitle = "${filteredCategoryEntries.size} ${if (filteredCategoryEntries.size == 1) "item" else "items"}",
                        coverBitmap = heroCoverBitmap,
                        topSafeInset = topSafeInset,
                        onCoverClick = onPickCoverPhoto,
                    )
                },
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
                    .align(Alignment.TopCenter),
            ) {
                if (isSelectionActive) {
                    val allSelected = filteredCategoryEntries.isNotEmpty() &&
                        filteredCategoryEntries.all { it.uriString in selectedUris }
                    GallerySelectionFloatingBar(
                        topSafeInset = topSafeInset,
                        selectedCount = selectedUris.size,
                        allSelected = allSelected,
                        onClearSelection = { selectedUris = emptySet() },
                        onToggleSelectAll = {
                            selectedUris = if (allSelected) {
                                emptySet()
                            } else {
                                filteredCategoryEntries.map { it.uriString }.toSet()
                            }
                        },
                    )
                } else {
                    GalleryAlbumFloatingTopBar(
                        topSafeInset = topSafeInset,
                        backContentDescription = "Back",
                        backTestTag = "vault_back_button",
                        onBack = onBackToCategories,
                        primaryActionIcon = Icons.Rounded.AddPhotoAlternate,
                        primaryActionDescription = addFromGalleryLabel,
                        primaryActionTestTag = "vault_add_from_gallery_button",
                        onPrimaryAction = onPickFromGallery,
                        isSearchOpen = isSearchOpen,
                        searchTestTag = "vault_category_search_toggle",
                        onToggleSearch = {
                            if (isSearchOpen) {
                                isSearchOpen = false
                                searchQuery = ""
                            } else {
                                isSearchOpen = true
                            }
                        },
                        moreMenuExpanded = showMoreMenu,
                        moreTestTag = "vault_category_more_menu",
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
                                    onPickCoverPhoto()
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
                                    onPickFromPhoneFiles()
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
                        },
                    )
                }

                Box(modifier = Modifier.padding(horizontal = 12.dp)) {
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

            if (isSelectionActive) {
                val chosenItems = filteredCategoryEntries.filter { it.uriString in selectedUris }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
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
            } else if (isSearchOpen) {
                Surface(
                    color = PhotosSurfaceElevated.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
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
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search $categoryTitle...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PhotosTextSecondary,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = PhotosTextPrimary),
                                cursorBrush = SolidColor(PhotosAccentBlue),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        IconButton(
                            onClick = {
                                if (searchQuery.isNotEmpty()) searchQuery = "" else isSearchOpen = false
                            },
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
            }
        }
        return
    }

    // Encrypted Files sub-screen in matching pure-black theme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GalleryPureBlack)
            .padding(top = topSafeInset),
    ) {
        if (isSelectionActive) {
            val allSelected = categoryEntries.isNotEmpty() &&
                categoryEntries.all { it.uriString in selectedUris }
            GallerySelectionFloatingBar(
                topSafeInset = 0.dp,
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
                        onClick = onPickFromPhoneFiles,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = PhotosAccentBlueContainer,
                            contentColor = PhotosAccentBlue,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("vault_add_from_phone_files_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = "Import files",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add Files",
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

        Box(modifier = Modifier.padding(horizontal = 12.dp)) {
            VaultTransferAndStatusSection(
                uiState = uiState,
                onCancelTransfer = onCancelTransfer,
                onDismissStatus = onDismissStatus,
                onRequestAllFilesAccess = onRequestAllFilesAccess,
                onRetryDeletePendingOriginals = onRetryDeletePendingOriginals,
                onDismissPendingOriginals = onDismissPendingOriginals,
            )
        }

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
                        text = "Tap the button below to select and encrypt files so they are hidden from your phone.",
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
private fun VaultBatchActionBottomBar(
    selectedCount: Int,
    confirmDelete: Boolean,
    onCancel: () -> Unit,
    onRestore: () -> Unit,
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
    fileCount: Int,
    onAddPhotos: () -> Unit,
    onAddVideos: () -> Unit,
    onImportFiles: () -> Unit,
    onOpenFiles: () -> Unit,
    onChangeCover: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Surface(
            color = Color(0xFF0E1016),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(0.8.dp, Color(0xFF202430)),
            modifier = Modifier.widthIn(max = 380.dp),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = PhotosAccentBlueContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.size(62.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = PhotosAccentBlue,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Vault Media Is Empty",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = PhotosTextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Import photos, videos, or device files to encrypt them inside your private album.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PhotosTextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = onAddPhotos,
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
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Photos", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onAddVideos,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = PhotosSurfaceElevated,
                            contentColor = PhotosTextPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VideoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Videos", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = if (fileCount > 0) onOpenFiles else onImportFiles,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = PhotosTextPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (fileCount > 0) "Files ($fileCount)" else "Files",
                            color = PhotosTextPrimary,
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = onChangeCover,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = PhotosAccentBlue,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cover", color = PhotosAccentBlue, maxLines = 1)
                    }
                }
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
                    .background(GalleryPureBlack.copy(alpha = 0.75f)),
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
) {
    val cardSurface = PhotosSurfaceDark.copy(alpha = 0.94f)
    val primaryText = PhotosTextPrimary
    val secondaryText = PhotosTextSecondary
    val accentColor = PhotosAccentBlue
    val outlineColor = PhotosOutlineSubtle

    val transfer = uiState.transferState
    if (transfer is VaultTransferUiState.Running) {
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            color = cardSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.55f)),
            shadowElevation = 6.dp,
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
                    trackColor = outlineColor.copy(alpha = 0.4f),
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
                    } else {
                        PhotosAccentBlue.copy(alpha = 0.55f)
                    },
                ),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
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
                        modifier = Modifier.size(48.dp),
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
            shadowElevation = 6.dp,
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
                        modifier = Modifier.size(48.dp),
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
