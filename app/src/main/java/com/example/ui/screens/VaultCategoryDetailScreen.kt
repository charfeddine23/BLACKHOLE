package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.ImageBitmap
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
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.util.CoverImageStorage
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultFileEntry
import com.example.vault.ui.VaultUiState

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
                contentBottomPadding = (if (isSelectionActive) 92.dp else 28.dp) +
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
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
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        searchPlaceholder = "Search $categoryTitle...",
                        searchInputTestTag = "vault_category_search_input",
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
