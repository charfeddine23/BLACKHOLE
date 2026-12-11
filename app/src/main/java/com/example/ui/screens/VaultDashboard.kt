package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Restore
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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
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
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultFileEntry
import com.example.vault.data.VaultTransferStage
import com.example.vault.ui.VaultTransferUiState
import com.example.vault.ui.VaultUiState
import java.util.Locale

private enum class VaultBottomTab {
    TIMELINE,
    COLLECTIONS,
}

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
) {
    var activeTab by rememberSaveable { mutableStateOf(VaultBottomTab.TIMELINE) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBatchDelete by remember(selectedUris.size) { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }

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

    val isSelectionActive = selectedUris.isNotEmpty() && activeTab == VaultBottomTab.TIMELINE

    BackHandler(enabled = isSelectionActive || activeTab == VaultBottomTab.COLLECTIONS) {
        if (isSelectionActive) {
            selectedUris = emptySet()
        } else {
            activeTab = VaultBottomTab.TIMELINE
        }
    }

    val videosTotalBytes = remember(videoEntries) { videoEntries.sumOf { it.sizeBytes } }
    val photosTotalBytes = remember(photoEntries) { photoEntries.sumOf { it.sizeBytes } }
    val filesTotalBytes = remember(fileEntries) { fileEntries.sumOf { it.sizeBytes } }

    val collectionTiles = remember(videoEntries, photoEntries, fileEntries) {
        listOf(
            VaultHomeTileItem(
                key = VaultCategory.PHOTOS.name,
                title = "الصور",
                countBadge = photoEntries.size.toString(),
                subtitleText = if (photoEntries.isNotEmpty()) {
                    "${photoEntries.size} صورة · ${formatByteSize(photosTotalBytes)}"
                } else {
                    "فارغ"
                },
                icon = Icons.Outlined.PhotoLibrary,
                testTag = "vault_category_photos",
                onClick = { onOpenCategory(VaultCategory.PHOTOS) },
            ),
            VaultHomeTileItem(
                key = VaultCategory.VIDEOS.name,
                title = "الفيديوهات",
                countBadge = videoEntries.size.toString(),
                subtitleText = if (videoEntries.isNotEmpty()) {
                    "${videoEntries.size} فيديو · ${formatByteSize(videosTotalBytes)}"
                } else {
                    "فارغ"
                },
                icon = Icons.Outlined.VideoLibrary,
                testTag = "vault_category_videos",
                onClick = { onOpenCategory(VaultCategory.VIDEOS) },
            ),
            VaultHomeTileItem(
                key = VaultCategory.FILES.name,
                title = "الملفات",
                countBadge = fileEntries.size.toString(),
                subtitleText = if (fileEntries.isNotEmpty()) {
                    "${fileEntries.size} ملف · ${formatByteSize(filesTotalBytes)}"
                } else {
                    "فارغ"
                },
                icon = Icons.Rounded.FolderCopy,
                testTag = "vault_category_files",
                onClick = { onOpenCategory(VaultCategory.FILES) },
            ),
            VaultHomeTileItem(
                key = "PRIVATE_BROWSER",
                title = "Private Browser",
                countBadge = "AES",
                subtitleText = "تصفح وتحميل مشفر",
                icon = Icons.Rounded.VisibilityOff,
                testTag = "vault_category_private_browser",
                onClick = onOpenPrivateBrowser,
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PhotosBgDark),
    ) {
        if (isSelectionActive) {
            val allSelected = timelineEntries.isNotEmpty() &&
                timelineEntries.all { it.uriString in selectedUris }
            VaultSelectionTopBar(
                selectedCount = selectedUris.size,
                allSelected = allSelected,
                onClearSelection = { selectedUris = emptySet() },
                onToggleSelectAll = {
                    selectedUris = if (allSelected) {
                        emptySet()
                    } else {
                        timelineEntries.map { it.uriString }.toSet()
                    }
                },
            )
        } else {
            VaultPhotosTopBar(
                title = if (activeTab == VaultBottomTab.TIMELINE) "الخزنة" else "المجموعات",
                subtitle = "${uiState.entries.size} عنصر مشفر AES-256",
                onBack = onBack,
                onLockVaultNow = onLockVaultNow,
                onOpenSettings = onOpenSettings,
                trailingAddContent = {
                    Box {
                        IconButton(
                            onClick = { showAddMenu = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("vault_home_add_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "إضافة إلى الخزنة",
                                tint = PhotosTextPrimary,
                            )
                        }
                        DropdownMenu(
                            expanded = showAddMenu,
                            onDismissRequest = { showAddMenu = false },
                            modifier = Modifier.background(PhotosSurfaceElevated),
                        ) {
                            DropdownMenuItem(
                                text = { Text("إضافة صور", color = PhotosTextPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoLibrary,
                                        contentDescription = null,
                                        tint = PhotosAccentBlue,
                                    )
                                },
                                onClick = {
                                    showAddMenu = false
                                    onQuickImport(VaultCategory.PHOTOS, false)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("إضافة فيديوهات", color = PhotosTextPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.VideoLibrary,
                                        contentDescription = null,
                                        tint = PhotosAccentBlue,
                                    )
                                },
                                onClick = {
                                    showAddMenu = false
                                    onQuickImport(VaultCategory.VIDEOS, false)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("إضافة ملفات من الهاتف", color = PhotosTextPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.FolderOpen,
                                        contentDescription = null,
                                        tint = PhotosAccentBlue,
                                    )
                                },
                                onClick = {
                                    showAddMenu = false
                                    onQuickImport(VaultCategory.FILES, true)
                                },
                            )
                        }
                    }
                },
            )
        }

        VaultTransferAndStatusSection(
            uiState = uiState,
            onCancelTransfer = onCancelTransfer,
            onDismissStatus = onDismissStatus,
            onRequestAllFilesAccess = onRequestAllFilesAccess,
            onRetryDeletePendingOriginals = onRetryDeletePendingOriginals,
            onDismissPendingOriginals = onDismissPendingOriginals,
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when (activeTab) {
                VaultBottomTab.TIMELINE -> {
                    VaultPhotosTimelineGrid(
                        entries = timelineEntries,
                        cipher = cipher,
                        selectedUris = selectedUris,
                        onToggleSelection = { entry ->
                            selectedUris = if (entry.uriString in selectedUris) {
                                selectedUris - entry.uriString
                            } else {
                                selectedUris + entry.uriString
                            }
                        },
                        onToggleGroupSelection = { groupEntries ->
                            val groupUris = groupEntries.map { it.uriString }.toSet()
                            val allInGroupSelected = groupUris.isNotEmpty() && groupUris.all { it in selectedUris }
                            selectedUris = if (allInGroupSelected) {
                                selectedUris - groupUris
                            } else {
                                selectedUris + groupUris
                            }
                        },
                        onOpenEntry = onOpenEntry,
                        emptyStateContent = {
                            VaultTimelineEmptyState(
                                onAddPhotos = { onQuickImport(VaultCategory.PHOTOS, false) },
                                onAddVideos = { onQuickImport(VaultCategory.VIDEOS, false) },
                            )
                        },
                    )
                }
                VaultBottomTab.COLLECTIONS -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("vault_home_folders_grid"),
                    ) {
                        items(collectionTiles, key = { it.key }) { tile ->
                            VaultCollectionTile(
                                title = tile.title,
                                countBadge = tile.countBadge,
                                subtitleText = tile.subtitleText,
                                icon = tile.icon,
                                onClick = tile.onClick,
                                modifier = Modifier.testTag(tile.testTag),
                            )
                        }

                        item(span = { GridItemSpan(maxLineSpan) }, key = "utilities_hdr") {
                            Text(
                                text = "أدوات سريعة",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = PhotosTextSecondary,
                                modifier = Modifier.padding(top = 12.dp, bottom = 2.dp, start = 4.dp),
                            )
                        }

                        item(span = { GridItemSpan(maxLineSpan) }, key = "utility_import_files") {
                            VaultCollectionUtilityRow(
                                title = "تصفح وإضافة من ملفات الهاتف",
                                subtitle = "استيراد وتشفير ملفات ومستندات أو وسائط مباشرة",
                                icon = Icons.Outlined.FolderOpen,
                                onClick = { onQuickImport(VaultCategory.FILES, true) },
                                testTag = "vault_utility_import_files",
                            )
                        }

                        item(span = { GridItemSpan(maxLineSpan) }, key = "utility_settings") {
                            VaultCollectionUtilityRow(
                                title = "إعدادات الخزنة والأمان",
                                subtitle = "منع التصوير، الصلاحيات، ومكان حفظ الملفات المشفرة",
                                icon = Icons.Outlined.Settings,
                                onClick = onOpenSettings,
                                testTag = "vault_utility_settings",
                            )
                        }
                    }
                }
            }
        }

        if (isSelectionActive) {
            val chosenItems = timelineEntries.filter { it.uriString in selectedUris }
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
            NavigationBar(
                containerColor = PhotosSurfaceDark,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets.navigationBars,
                modifier = Modifier.fillMaxWidth(),
            ) {
                NavigationBarItem(
                    selected = activeTab == VaultBottomTab.TIMELINE,
                    onClick = { activeTab = VaultBottomTab.TIMELINE },
                    icon = {
                        Icon(
                            imageVector = if (activeTab == VaultBottomTab.TIMELINE) {
                                Icons.Rounded.PhotoLibrary
                            } else {
                                Icons.Outlined.PhotoLibrary
                            },
                            contentDescription = "الصور",
                        )
                    },
                    label = {
                        Text(
                            text = "الصور",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PhotosAccentBlue,
                        selectedTextColor = PhotosTextPrimary,
                        indicatorColor = PhotosAccentBlueContainer,
                        unselectedIconColor = PhotosTextSecondary,
                        unselectedTextColor = PhotosTextSecondary,
                    ),
                    modifier = Modifier.testTag("vault_bottom_nav_photos"),
                )
                NavigationBarItem(
                    selected = activeTab == VaultBottomTab.COLLECTIONS,
                    onClick = {
                        selectedUris = emptySet()
                        activeTab = VaultBottomTab.COLLECTIONS
                    },
                    icon = {
                        Icon(
                            imageVector = if (activeTab == VaultBottomTab.COLLECTIONS) {
                                Icons.Rounded.CollectionsBookmark
                            } else {
                                Icons.Outlined.CollectionsBookmark
                            },
                            contentDescription = "المجموعات",
                        )
                    },
                    label = {
                        Text(
                            text = "المجموعات",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PhotosAccentBlue,
                        selectedTextColor = PhotosTextPrimary,
                        indicatorColor = PhotosAccentBlueContainer,
                        unselectedIconColor = PhotosTextSecondary,
                        unselectedTextColor = PhotosTextSecondary,
                    ),
                    modifier = Modifier.testTag("vault_bottom_nav_collections"),
                )
            }
        }
    }
}

private data class VaultHomeTileItem(
    val key: String,
    val title: String,
    val countBadge: String,
    val subtitleText: String,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit,
)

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
) {
    val categoryEntries = remember(uiState.entries, category) {
        uiState.entries.filter { it.category == category }
    }

    var selectedUris by remember(category) { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBatchDelete by remember(category, selectedUris.size) { mutableStateOf(false) }

    val isSelectionActive = selectedUris.isNotEmpty()

    BackHandler(enabled = isSelectionActive) {
        selectedUris = emptySet()
    }

    val categoryTitle = when (category) {
        VaultCategory.PHOTOS -> "الصور"
        VaultCategory.VIDEOS -> "الفيديوهات"
        VaultCategory.FILES -> "الملفات"
    }
    val addFromGalleryLabel = when (category) {
        VaultCategory.PHOTOS -> "إضافة صور"
        VaultCategory.VIDEOS -> "إضافة فيديوهات"
        VaultCategory.FILES -> "إضافة من المعرض"
    }

    val isMediaGalleryOnly = category == VaultCategory.VIDEOS || category == VaultCategory.PHOTOS

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PhotosBgDark),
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
                            contentDescription = "العودة",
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
                            text = "${categoryEntries.size} عنصر مشفر",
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
                    if (!isMediaGalleryOnly) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("vault_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "إعدادات الخزنة",
                                tint = PhotosTextSecondary,
                            )
                        }
                    }
                }
            }
        }

        if (!isMediaGalleryOnly && !isSelectionActive) {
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
                        contentDescription = "تصفح ملفات الهاتف",
                        tint = PhotosAccentBlue,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "تصفح ملفات الهاتف وإضافتها",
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

        if (isMediaGalleryOnly) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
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
                    onToggleGroupSelection = { groupEntries ->
                        val groupUris = groupEntries.map { it.uriString }.toSet()
                        val allInGroupSelected = groupUris.isNotEmpty() && groupUris.all { it in selectedUris }
                        selectedUris = if (allInGroupSelected) {
                            selectedUris - groupUris
                        } else {
                            selectedUris + groupUris
                        }
                    },
                    onOpenEntry = onOpenEntry,
                    contentBottomPadding = if (isSelectionActive) 16.dp else 28.dp,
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
                                    "لا توجد فيديوهات في الخزنة"
                                } else {
                                    "لا توجد صور في الخزنة"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = PhotosTextPrimary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "أضف وسائط من معرض الهاتف لتشفيرها وإخفائها هنا.",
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
                )
            }
        } else if (categoryEntries.isEmpty()) {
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
                        text = "لا توجد ملفات محفوظة بعد",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = PhotosTextPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "اضغط على زر الإضافة لاختيار ونقل الملفات لتشفيرها وإخفائها من الهاتف كلياً.",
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
                            text = "إضافة ملف من الهاتف",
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
        } else if (isMediaGalleryOnly || categoryEntries.isNotEmpty()) {
            Spacer(modifier = Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun VaultPhotosTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onLockVaultNow: () -> Unit,
    onOpenSettings: () -> Unit,
    trailingAddContent: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("vault_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "العودة",
                    tint = PhotosTextPrimary,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = PhotosTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = PhotosTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            trailingAddContent()
            IconButton(
                onClick = onLockVaultNow,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("vault_lock_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "قفل الخزنة",
                    tint = PhotosTextSecondary,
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
                    contentDescription = "إعدادات الخزنة",
                    tint = PhotosTextSecondary,
                )
            }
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
        color = PhotosSurfaceDark,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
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
                        contentDescription = "إلغاء التحديد",
                        tint = PhotosTextPrimary,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "تم تحديد $selectedCount",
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
                    contentDescription = if (allSelected) "إلغاء تحديد الكل" else "تحديد الكل",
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
        color = PhotosSurfaceDark,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(50),
                border = BorderStroke(0.9.dp, PhotosOutlineSubtle),
                modifier = Modifier.height(48.dp),
            ) {
                Text("إلغاء", color = PhotosTextPrimary)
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
                    text = "استعادة ($selectedCount)",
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
                    text = if (confirmDelete) "تأكيد ($selectedCount)" else "حذف ($selectedCount)",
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
            text = "لا توجد صور أو فيديوهات في الخزنة",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = PhotosTextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "ستظهر صورك وفيديوهاتك المشفرة هنا مرتبة حسب التاريخ مثل صور Google.",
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
                Text("إضافة صور", fontWeight = FontWeight.Bold)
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
                Text("فيديوهات", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun VaultCollectionTile(
    title: String,
    countBadge: String,
    subtitleText: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = PhotosSurfaceDark,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.6.dp, PhotosOutlineSubtle.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.12f)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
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
                    text = subtitleText,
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
private fun VaultCollectionUtilityRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        color = PhotosSurfaceDark,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.6.dp, PhotosOutlineSubtle.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = PhotosSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = PhotosAccentBlue,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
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
                    .background(PhotosBgDark.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "محدد" else "تحديد",
                        tint = if (isSelected) PhotosAccentBlue else PhotosTextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "مشفر",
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
    val transfer = uiState.transferState
    if (transfer is VaultTransferUiState.Running) {
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            color = PhotosSurfaceDark,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.8.dp, PhotosAccentBlue.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("vault_transfer_progress_card"),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val actionTitle = when (transfer.stage) {
                        VaultTransferStage.PREPARING -> "تجهيز الملف للتشفير..."
                        VaultTransferStage.MOVING -> "جاري تشفير ونقل: ${transfer.label}"
                        VaultTransferStage.FINALIZING, VaultTransferStage.COMPLETED -> "تأمين التشفير وحذف الأصل من الهاتف..."
                    }
                    Text(
                        text = actionTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = PhotosTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(transfer.progress * 100f).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = PhotosAccentBlue,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { transfer.progress.coerceIn(0f, 1f) },
                    color = PhotosAccentBlue,
                    trackColor = PhotosOutlineSubtle.copy(alpha = 0.4f),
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
                        color = PhotosTextSecondary,
                    )
                    Text(
                        text = "إلغاء",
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
                color = (if (uiState.isErrorStatus) CrimsonAlert else PhotosAccentBlue).copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    0.8.dp,
                    (if (uiState.isErrorStatus) CrimsonAlert else PhotosAccentBlue).copy(alpha = 0.45f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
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
                        color = if (uiState.isErrorStatus) CrimsonAlert else PhotosTextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismissStatus,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إغلاق التنبيه",
                            tint = PhotosTextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }

    if (uiState.pendingUnremovedOriginals.isNotEmpty()) {
        Surface(
            color = CrimsonAlert.copy(alpha = 0.14f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.95.dp, CrimsonAlert.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("vault_pending_originals_card"),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "نسخ أصلية ما زالت على الهاتف (${uiState.pendingUnremovedOriginals.size})",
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
                            contentDescription = "تجاهل",
                            tint = PhotosTextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (!uiState.hasAllFilesAccess) {
                        "لتشفير وحذف الأصل من الهاتف كلياً، فعّل صلاحية \"كل الملفات\" وسيتم الحذف تلقائياً فور عودتك."
                    } else {
                        "الصلاحية مفعّلة الآن — اضغط لحذف النسخ الأصلية المتبقية من الهاتف نهائياً."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = PhotosTextPrimary,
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
                            "تفعيل صلاحية كل الملفات وحذف الأصل الآن"
                        } else {
                            "حذف النسخ الأصلية من الهاتف الآن"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}
