package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosMosaicBg
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.ui.theme.VaultHeroCardBottom
import com.example.ui.theme.VaultHeroCardMid
import com.example.ui.theme.VaultHeroCardMuted
import com.example.ui.theme.VaultHeroCardTop
import com.example.util.formatByteSize
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultFileEntry
import com.example.vault.data.VaultStorageMode
import com.example.vault.ui.VaultUiState

internal enum class VaultBottomTab {
    LIBRARY,
    TIMELINE,
}

@Composable
internal fun VaultLibraryLightScreen(
    uiState: VaultUiState,
    photoEntries: List<VaultFileEntry>,
    videoEntries: List<VaultFileEntry>,
    fileEntries: List<VaultFileEntry>,
    topSafeInset: Dp,
    onBack: () -> Unit,
    onLockVaultNow: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCategory: (VaultCategory) -> Unit,
    onOpenPrivateBrowser: () -> Unit,
    onOpenImportMenu: () -> Unit,
    onQuickImportFiles: () -> Unit,
    onSwitchToTimeline: () -> Unit,
    transferAndStatusContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalVaultBytes = remember(uiState.entries) {
        uiState.entries.sumOf { it.sizeBytes }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PhotosMosaicBg)
            .testTag("vault_home_library_list"),
        contentPadding = PaddingValues(
            top = topSafeInset + 10.dp,
            bottom = 176.dp,
        ),
    ) {
        item(key = "top_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    color = PhotosSurfaceDark,
                    shape = CircleShape,
                    border = BorderStroke(0.75.dp, PhotosOutlineSubtle),
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack)
                        .minimumInteractiveComponentSize()
                        .testTag("vault_back_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = PhotosTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Surface(
                    color = PhotosSurfaceDark,
                    shape = RoundedCornerShape(50),
                    shadowElevation = 6.dp,
                    border = BorderStroke(0.75.dp, PhotosOutlineSubtle),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onLockVaultNow)
                                .minimumInteractiveComponentSize()
                                .testTag("vault_lock_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Lock vault",
                                tint = PhotosTextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Surface(
                            color = PhotosSurfaceElevated,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onOpenSettings)
                                .minimumInteractiveComponentSize()
                                .testTag("vault_settings_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Vault settings",
                                    tint = PhotosTextPrimary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "page_title") {
            Text(
                text = "Vault",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.9).sp,
                ),
                color = PhotosTextPrimary,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
            )
        }

        item(key = "status_and_transfers") {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                transferAndStatusContent()
            }
        }

        item(key = "hero_carousel") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 14.dp),
            ) {
                item(key = "hero_security_card") {
                    val storageLabelShort = when (uiState.storageMode) {
                        VaultStorageMode.INTERNAL -> "Internal Vault"
                        VaultStorageMode.PHONE_DOWNLOADS -> "Downloads Vault"
                        VaultStorageMode.SAF_EXTERNAL -> "External Folder"
                    }
                    VaultHeroStatsCard(
                        eyebrow = "YOUR VAULT SECURITY",
                        bigMetric = uiState.entries.size.toString(),
                        metricCaption = if (uiState.entries.size == 1) "FILE ENCRYPTED" else "FILES ENCRYPTED",
                        bottomTitle = "AES-256 PROTECTED",
                        bottomSubtitle = "${formatByteSize(totalVaultBytes)} · $storageLabelShort",
                        trailingLabel = "CIPHER",
                        trailingValue = "GCM",
                        showWaveEmblem = true,
                        onClick = onOpenSettings,
                        testTag = "vault_hero_security_card",
                    )
                }

                item(key = "hero_private_browser_card") {
                    VaultHeroStatsCard(
                        eyebrow = "PRIVATE BROWSER",
                        bigMetric = "Incognito",
                        metricCaption = "ZERO HISTORY · AES COOKIES",
                        bottomTitle = "VAULT BROWSER",
                        bottomSubtitle = "${videoEntries.size} videos · ${photoEntries.size} photos",
                        trailingLabel = "SESSION",
                        trailingValue = "OPEN",
                        showWaveEmblem = false,
                        onClick = onOpenPrivateBrowser,
                        testTag = "vault_hero_browser_card",
                    )
                }
            }
        }

        item(key = "category_photos") {
            VaultDarkCategoryRow(
                icon = Icons.Rounded.PhotoLibrary,
                title = "Photos",
                count = photoEntries.size,
                onClick = { onOpenCategory(VaultCategory.PHOTOS) },
                testTag = "vault_category_photos",
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 58.dp, end = 20.dp),
                thickness = 0.8.dp,
                color = PhotosOutlineSubtle.copy(alpha = 0.65f),
            )
        }

        item(key = "category_videos") {
            VaultDarkCategoryRow(
                icon = Icons.Rounded.VideoLibrary,
                title = "Videos",
                count = videoEntries.size,
                onClick = { onOpenCategory(VaultCategory.VIDEOS) },
                testTag = "vault_category_videos",
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 58.dp, end = 20.dp),
                thickness = 0.8.dp,
                color = PhotosOutlineSubtle.copy(alpha = 0.65f),
            )
        }

        item(key = "category_files") {
            VaultDarkCategoryRow(
                icon = Icons.Rounded.FolderCopy,
                title = "Files",
                count = fileEntries.size,
                onClick = { onOpenCategory(VaultCategory.FILES) },
                testTag = "vault_category_files",
            )
        }

        item(key = "quick_collections_header") {
            Text(
                text = "Quick Collections",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                ),
                color = PhotosTextPrimary,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
            )
        }

        item(key = "quick_collections_row_primary") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                VaultSquareCollectionCard(
                    title = "Import Media",
                    subtitle = "Photos, videos & files",
                    onClick = onOpenImportMenu,
                    testTag = "vault_quick_import_tile",
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Import media to vault",
                        tint = PhotosTextPrimary,
                        modifier = Modifier.size(38.dp),
                    )
                }

                VaultSquareCollectionCard(
                    title = "Private Browser",
                    subtitle = "Isolated incognito",
                    onClick = onOpenPrivateBrowser,
                    testTag = "vault_category_private_browser",
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        color = PhotosAccentBlueContainer,
                        shape = CircleShape,
                        border = BorderStroke(0.75.dp, PhotosAccentBlue.copy(alpha = 0.35f)),
                        modifier = Modifier.size(50.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = ImageVector.vectorResource(R.drawable.ic_vault_browser),
                                contentDescription = "Open Private Browser",
                                tint = PhotosAccentBlue,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
        }

        item(key = "quick_collections_row_secondary") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                VaultSquareCollectionCard(
                    title = "Device Files",
                    subtitle = "Move from storage",
                    onClick = onQuickImportFiles,
                    testTag = "vault_utility_import_files",
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = "Import device files",
                        tint = PhotosTextPrimary,
                        modifier = Modifier.size(32.dp),
                    )
                }

                VaultSquareCollectionCard(
                    title = "All Media",
                    subtitle = "${photoEntries.size + videoEntries.size} items in timeline",
                    onClick = onSwitchToTimeline,
                    testTag = "vault_quick_timeline_tile",
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = "Open media timeline",
                        tint = PhotosTextPrimary,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultHeroStatsCard(
    eyebrow: String,
    bigMetric: String,
    metricCaption: String,
    bottomTitle: String,
    bottomSubtitle: String,
    trailingLabel: String,
    trailingValue: String,
    showWaveEmblem: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        color = VaultHeroCardBottom,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .width(304.dp)
            .height(182.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            VaultHeroCardTop,
                            VaultHeroCardMid,
                            VaultHeroCardBottom,
                        ),
                    ),
                ),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            PhotosAccentBlue.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.24f, size.height * 0.16f),
                        radius = size.width * 0.72f,
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.24f, size.height * 0.16f),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = eyebrow,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.1.sp,
                        ),
                        color = VaultHeroCardMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (showWaveEmblem) {
                        Canvas(modifier = Modifier.size(width = 30.dp, height = 22.dp)) {
                            val stroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                            for (i in 0..2) {
                                val y = size.height * (0.22f + i * 0.28f)
                                val path = Path().apply {
                                    moveTo(size.width * 0.1f, y)
                                    quadraticTo(
                                        size.width * 0.5f,
                                        y + 3.2.dp.toPx(),
                                        size.width * 0.9f,
                                        y,
                                    )
                                }
                                drawPath(path = path, color = Color.White, style = stroke)
                            }
                        }
                    } else {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ic_vault_browser),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Column {
                    Text(
                        text = bigMetric,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = if (bigMetric.length <= 5) 34.sp else 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.8).sp,
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = metricCaption,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.sp,
                        ),
                        color = VaultHeroCardMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bottomTitle,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = bottomSubtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = VaultHeroCardMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = trailingLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                letterSpacing = 0.8.sp,
                            ),
                            color = VaultHeroCardMuted,
                        )
                        Text(
                            text = trailingValue,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultDarkCategoryRow(
    icon: ImageVector,
    title: String,
    count: Int,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = PhotosTextPrimary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Normal,
            ),
            color = PhotosTextPrimary,
            modifier = Modifier.weight(1f),
        )
        if (count > 0) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = PhotosTextSecondary,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = PhotosTextSecondary.copy(alpha = 0.75f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun VaultSquareCollectionCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    centerContent: @Composable () -> Unit,
) {
    Column(modifier = modifier) {
        Surface(
            color = PhotosSurfaceDark,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(0.75.dp, PhotosOutlineSubtle.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onClick)
                .testTag(testTag),
        ) {
            Box(contentAlignment = Alignment.Center) {
                centerContent()
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = PhotosTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = PhotosTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun VaultFloatingMiniBar(
    latestEntry: VaultFileEntry?,
    cipher: VaultCipher,
    onOpenEntry: (VaultFileEntry) -> Unit,
    onOpenImportMenu: () -> Unit,
    onLockVaultNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val thumbResult by produceState<VaultCachedThumb?>(
        initialValue = latestEntry?.let { VaultThumbCache.get(it) },
        latestEntry?.uriString,
        latestEntry?.localFilePath,
        latestEntry?.category,
    ) {
        val item = latestEntry
        if (item != null &&
            (item.category == VaultCategory.PHOTOS || item.category == VaultCategory.VIDEOS) &&
            value == null
        ) {
            value = loadVaultMediaThumb(context, cipher, item)
        }
    }

    Surface(
        color = PhotosSurfaceElevated.copy(alpha = 0.96f),
        shape = RoundedCornerShape(30.dp),
        shadowElevation = 10.dp,
        border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(30.dp))
            .clickable {
                if (latestEntry != null) {
                    onOpenEntry(latestEntry)
                } else {
                    onOpenImportMenu()
                }
            }
            .testTag("vault_floating_mini_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val bitmap = thumbResult?.bitmap
            Surface(
                color = if (latestEntry != null) PhotosSurfaceDark else PhotosAccentBlueContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    when {
                        bitmap != null -> {
                            Image(
                                bitmap = bitmap,
                                contentDescription = latestEntry?.displayTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        latestEntry != null -> {
                            Icon(
                                imageVector = when (latestEntry.category) {
                                    VaultCategory.PHOTOS -> Icons.Rounded.PhotoLibrary
                                    VaultCategory.VIDEOS -> Icons.Rounded.VideoLibrary
                                    VaultCategory.FILES -> Icons.Outlined.Description
                                },
                                contentDescription = latestEntry.displayTitle,
                                tint = PhotosAccentBlue,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = "Vault protected",
                                tint = PhotosAccentBlue,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = latestEntry?.displayTitle ?: "Vault Ready",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = PhotosTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (latestEntry != null) {
                        val cat = when (latestEntry.category) {
                            VaultCategory.PHOTOS -> "Photo"
                            VaultCategory.VIDEOS -> "Video"
                            VaultCategory.FILES -> "File"
                        }
                        "${formatByteSize(latestEntry.sizeBytes)} · $cat"
                    } else {
                        "AES-256 · Tap + to encrypt media"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = PhotosTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (latestEntry != null) {
                            onOpenEntry(latestEntry)
                        } else {
                            onOpenImportMenu()
                        }
                    }
                    .minimumInteractiveComponentSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (latestEntry != null) Icons.Rounded.PlayArrow else Icons.Rounded.Add,
                    contentDescription = if (latestEntry != null) "Open latest encrypted item" else "Import media",
                    tint = PhotosTextPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onLockVaultNow)
                    .minimumInteractiveComponentSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Lock vault now",
                    tint = PhotosTextPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
internal fun VaultFiveTabFloatingDock(
    activeTab: VaultBottomTab,
    isSearchOpen: Boolean,
    showCreateMenu: Boolean,
    onSelectLibrary: () -> Unit,
    onSelectTimeline: () -> Unit,
    onOpenPrivateBrowser: () -> Unit,
    onOpenCreateMenu: () -> Unit,
    onDismissCreateMenu: () -> Unit,
    onCreatePhotos: () -> Unit,
    onCreateVideos: () -> Unit,
    onCreateFiles: () -> Unit,
    onToggleSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = PhotosSurfaceElevated.copy(alpha = 0.97f),
        shape = RoundedCornerShape(50),
        shadowElevation = 12.dp,
        border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .testTag("vault_floating_bottom_nav"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VaultFiveTabItem(
                label = "Vault",
                selected = activeTab == VaultBottomTab.LIBRARY && !isSearchOpen,
                icon = if (activeTab == VaultBottomTab.LIBRARY && !isSearchOpen) {
                    Icons.Rounded.Lock
                } else {
                    Icons.Outlined.Lock
                },
                onClick = onSelectLibrary,
                testTag = "vault_nav_library",
                modifier = Modifier.weight(1f),
            )

            VaultFiveTabItem(
                label = "Timeline",
                selected = activeTab == VaultBottomTab.TIMELINE && !isSearchOpen,
                icon = if (activeTab == VaultBottomTab.TIMELINE && !isSearchOpen) {
                    Icons.Rounded.GridView
                } else {
                    Icons.Outlined.GridView
                },
                onClick = onSelectTimeline,
                testTag = "vault_nav_timeline",
                modifier = Modifier.weight(1f),
            )

            VaultFiveTabItem(
                label = "Browser",
                selected = false,
                icon = Icons.Rounded.Public,
                onClick = onOpenPrivateBrowser,
                testTag = "vault_nav_browser",
                modifier = Modifier.weight(1f),
            )

            Box(modifier = Modifier.weight(1f)) {
                VaultFiveTabItem(
                    label = "Add",
                    selected = showCreateMenu,
                    icon = Icons.Rounded.AddBox,
                    onClick = onOpenCreateMenu,
                    testTag = "vault_home_add_button",
                    modifier = Modifier.fillMaxWidth(),
                )

                DropdownMenu(
                    expanded = showCreateMenu,
                    onDismissRequest = onDismissCreateMenu,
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
                        onClick = onCreatePhotos,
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
                        onClick = onCreateVideos,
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
                        onClick = onCreateFiles,
                    )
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
                            onDismissCreateMenu()
                            onOpenPrivateBrowser()
                        },
                    )
                }
            }

            VaultFiveTabItem(
                label = "Search",
                selected = isSearchOpen,
                icon = Icons.Rounded.Search,
                onClick = onToggleSearch,
                testTag = "vault_search_toggle",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun VaultFiveTabItem(
    label: String,
    selected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) PhotosAccentBlueContainer else Color.Transparent,
        shape = RoundedCornerShape(50),
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) PhotosAccentBlue else PhotosTextSecondary,
                modifier = Modifier.size(21.dp),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    letterSpacing = (-0.1).sp,
                ),
                color = if (selected) PhotosTextPrimary else PhotosTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
