package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.GalleryAlbumFloatingTopBar
import com.example.ui.components.GalleryAlbumHeroHeader
import com.example.ui.components.GalleryFloatingCapsuleBg
import com.example.ui.components.GalleryFloatingCapsuleStroke
import com.example.ui.components.GalleryPureBlack
import com.example.ui.components.GallerySelectionFloatingBar
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.util.CoverImageStorage
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultFileEntry
import com.example.vault.ui.VaultUiState

internal enum class VaultMediaFilter(val label: String) {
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

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomContentClearance = (if (isSelectionActive) 92.dp else 28.dp) + navBarBottom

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
                    primaryActionIcon = ImageVector.vectorResource(R.drawable.ic_vault_browser),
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
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    searchPlaceholder = "Search Vault...",
                    searchInputTestTag = "vault_search_input",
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
                                    imageVector = ImageVector.vectorResource(R.drawable.ic_vault_browser),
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

            AnimatedVisibility(
                visible = isSearchOpen && !isSelectionActive,
                enter = fadeIn() + expandVertically(
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 400f),
                ),
                exit = fadeOut() + shrinkVertically(
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 440f),
                ),
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                ) {
                    VaultMediaFilter.entries.forEach { option ->
                        item(key = option.name) {
                            val selected = mediaFilter == option
                            Surface(
                                color = if (selected) PhotosAccentBlueContainer else GalleryFloatingCapsuleBg,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    0.75.dp,
                                    if (selected) PhotosAccentBlue.copy(alpha = 0.7f) else GalleryFloatingCapsuleStroke,
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { mediaFilter = option },
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (selected) PhotosAccentBlue else Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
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
        }

        // Bottom floating chrome: Batch action bar when selecting items
        if (isSelectionActive) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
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
            }
        }
    }
}
