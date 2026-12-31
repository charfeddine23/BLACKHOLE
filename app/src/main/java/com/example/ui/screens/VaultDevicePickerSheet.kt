package com.example.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.theme.PlasmaViolet
import com.example.util.formatByteSize
import com.example.util.formatDurationMs
import com.example.vault.data.DeviceMediaItem
import com.example.vault.data.VaultCategory
import com.example.vault.ui.VaultDevicePickerUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun VaultDevicePickerSheet(
    pickerState: VaultDevicePickerUiState,
    hasMediaAccess: Boolean,
    hasAllFilesAccess: Boolean,
    onClose: () -> Unit,
    onNavigateUpDirectory: () -> Unit,
    onOpenDirectory: (String) -> Unit,
    onSwitchBrowseMode: (Boolean) -> Unit,
    onToggleSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onConfirmMoveSelected: () -> Unit,
    onRequestMediaPermission: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onOpenSystemPickerFallback: () -> Unit,
) {
    val accent = when (pickerState.category) {
        VaultCategory.PHOTOS -> PhotosAccentBlue
        VaultCategory.VIDEOS -> PlasmaViolet
        VaultCategory.FILES -> EmeraldPulse
    }

    var selectedFolderFilter by remember(pickerState.category, pickerState.browseFoldersMode) {
        mutableStateOf<String?>(null)
    }

    val folderNames = remember(pickerState.items, pickerState.browseFoldersMode) {
        if (pickerState.browseFoldersMode) {
            emptyList()
        } else {
            pickerState.items.map { it.folderName }.distinct().take(12)
        }
    }

    val visibleItems = remember(pickerState.items, selectedFolderFilter, pickerState.browseFoldersMode) {
        if (pickerState.browseFoldersMode || selectedFolderFilter == null) {
            pickerState.items
        } else {
            pickerState.items.filter { it.folderName == selectedFolderFilter }
        }
    }

    Surface(
        color = PhotosBgDark,
        modifier = Modifier
            .fillMaxSize()
            .testTag("vault_device_picker_sheet"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = {
                            if (pickerState.canNavigateUp) {
                                onNavigateUpDirectory()
                            } else {
                                onClose()
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vault_picker_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (pickerState.canNavigateUp) "Previous folder" else "Close",
                            tint = PhotosTextPrimary,
                        )
                    }
                    Column {
                        Text(
                            text = when {
                                pickerState.browseFoldersMode -> "Device Storage"
                                pickerState.category == VaultCategory.PHOTOS -> "Device Photos"
                                pickerState.category == VaultCategory.VIDEOS -> "Device Videos"
                                else -> "Device Files"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = PhotosTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Select items to move & encrypt into Vault",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onOpenSystemPickerFallback,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vault_picker_system_fallback_button"),
                ) {
                    Text(
                        text = "System Picker",
                        style = MaterialTheme.typography.labelSmall,
                        color = PhotosTextPrimary,
                    )
                }
            }

            // Mode Tabs: Gallery vs Phone Folders
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PickerModeChip(
                    label = "Gallery & Media",
                    icon = Icons.Outlined.PhotoLibrary,
                    selected = !pickerState.browseFoldersMode,
                    accent = accent,
                    onClick = { onSwitchBrowseMode(false) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_picker_mode_gallery"),
                )
                PickerModeChip(
                    label = "Device Folders",
                    icon = Icons.Outlined.FolderOpen,
                    selected = pickerState.browseFoldersMode,
                    accent = accent,
                    onClick = { onSwitchBrowseMode(true) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_picker_mode_folders"),
                )
            }

            // Media Permission Banner only when media read permission is not yet granted
            if (!hasMediaAccess) {
                Surface(
                    color = PhotosSurfaceDark,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(0.85.dp, accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Allow media access to browse photos, videos, and files here.",
                                style = MaterialTheme.typography.labelSmall,
                                color = PhotosTextPrimary,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onRequestMediaPermission,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = PhotosOnAccentBlue,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("vault_picker_grant_permission_button"),
                        ) {
                            Text(
                                text = "Grant Media Access",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }

            // Subheader: Breadcrumb or Folder Filters
            if (pickerState.browseFoldersMode) {
                pickerState.currentDirectoryPath?.let { path ->
                    Surface(
                        color = PhotosSurfaceDark,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = path,
                                style = MaterialTheme.typography.labelSmall,
                                color = PhotosTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (pickerState.canNavigateUp) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Up ↑",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onNavigateUpDirectory() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            } else if (folderNames.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterPill(
                            label = "All",
                            selected = selectedFolderFilter == null,
                            accent = accent,
                            onClick = { selectedFolderFilter = null },
                        )
                    }
                    items(folderNames) { folder ->
                        FilterPill(
                            label = folder,
                            selected = selectedFolderFilter == folder,
                            accent = accent,
                            onClick = { selectedFolderFilter = folder },
                        )
                    }
                }
            }

            // Content Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    pickerState.isLoading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = accent)
                        }
                    }
                    visibleItems.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = PhotosTextSecondary,
                                modifier = Modifier.size(44.dp),
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (!hasMediaAccess) {
                                    "Grant permission to view device files here"
                                } else {
                                    "No items found in this folder"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = PhotosTextPrimary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            if (!hasMediaAccess) {
                                Button(
                                    onClick = onRequestMediaPermission,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent,
                                        contentColor = PhotosOnAccentBlue,
                                    ),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("Grant Permission", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onOpenSystemPickerFallback,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("Open System Picker", color = PhotosTextPrimary)
                                }
                            }
                        }
                    }
                    pickerState.browseFoldersMode -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 100.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(visibleItems, key = { it.id }) { item ->
                                val selected = item.uriString in pickerState.selectedUris
                                DeviceFolderGridTile(
                                    item = item,
                                    selected = selected,
                                    accent = accent,
                                    onClick = {
                                        if (item.isDirectory && item.filePath != null) {
                                            onOpenDirectory(item.filePath)
                                        } else {
                                            onToggleSelect(item.uriString)
                                        }
                                    },
                                )
                            }
                        }
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 100.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(visibleItems, key = { it.id }) { item ->
                                val selected = item.uriString in pickerState.selectedUris
                                DeviceGalleryGridItem(
                                    item = item,
                                    selected = selected,
                                    accent = accent,
                                    onClick = { onToggleSelect(item.uriString) },
                                )
                            }
                        }
                    }
                }
            }

            // Sticky Move Selected Footer Bar
            if (pickerState.selectedUris.isNotEmpty()) {
                Surface(
                    color = PhotosSurfaceDark,
                    border = BorderStroke(0.85.dp, PhotosOutlineSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onClearSelection,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.85.dp, PhotosOutlineSubtle),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Cancel (${pickerState.selectedUris.size})", color = PhotosTextPrimary)
                        }
                        Button(
                            onClick = onConfirmMoveSelected,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = PhotosOnAccentBlue,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("vault_confirm_move_selected_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.DriveFileMove,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Move & Encrypt (${pickerState.selectedUris.size})",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }
    }
}
