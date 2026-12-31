package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosScrim
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.util.formatByteSize
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultEncryptedDataSourceFactory
import com.example.vault.data.VaultFileEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal sealed interface VaultPagerPhotoState {
    data object Loading : VaultPagerPhotoState
    data class Loaded(val bitmap: ImageBitmap) : VaultPagerPhotoState
    data object Error : VaultPagerPhotoState
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultProtectedMediaPagerViewer(
    mediaEntries: List<VaultFileEntry>,
    initialUri: String,
    cipher: VaultCipher,
    noScreenshotEnabled: Boolean,
    sessionVolume: Float = 0f,
    onSessionVolumeChange: (Float) -> Unit = {},
    onRestoreEntry: (VaultFileEntry) -> Unit,
    onDeleteEntry: (VaultFileEntry) -> Unit,
    onClose: () -> Unit,
) {
    LaunchedEffect(mediaEntries.isEmpty()) {
        if (mediaEntries.isEmpty()) {
            onClose()
        }
    }
    if (mediaEntries.isEmpty()) return

    val context = LocalContext.current
    val pagerScope = rememberCoroutineScope()
    val sharedDataSourceFactory = remember(context, cipher) {
        VaultEncryptedDataSourceFactory(context.applicationContext, cipher)
    }

    val initialIndex = remember(initialUri, mediaEntries) {
        mediaEntries.indexOfFirst { it.uriString == initialUri }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { mediaEntries.size },
    )

    var showChrome by remember { mutableStateOf(true) }
    var currentPageZoom by remember { mutableFloatStateOf(1f) }
    var isVideoZoomed by remember { mutableStateOf(false) }
    var confirmDeleteUri by remember { mutableStateOf<String?>(null) }
    var showDetailsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.settledPage) {
        currentPageZoom = 1f
        isVideoZoomed = false
        confirmDeleteUri = null
    }

    val safeCurrentPage = pagerState.currentPage.coerceIn(0, mediaEntries.lastIndex)
    val activeEntry = mediaEntries[safeCurrentPage]
    val confirmDeleteActive = confirmDeleteUri == activeEntry.uriString
    val isCurrentPhoto = activeEntry.category != VaultCategory.VIDEOS

    val formattedDate = remember(activeEntry.lastModifiedMs) {
        if (activeEntry.lastModifiedMs > 0L) {
            SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.US).format(Date(activeEntry.lastModifiedMs))
        } else {
            ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("vault_media_pager_viewer"),
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            userScrollEnabled = !isVideoZoomed && currentPageZoom <= 1.02f,
            key = { index -> mediaEntries[index].uriString },
            modifier = Modifier.fillMaxSize(),
        ) { pageIndex ->
            val pageEntry = mediaEntries[pageIndex]
            val isCurrentPage = pageIndex == pagerState.currentPage

            if (pageEntry.category == VaultCategory.VIDEOS) {
                VaultProVideoPlayerPage(
                    entry = pageEntry,
                    cipher = cipher,
                    dataSourceFactory = sharedDataSourceFactory,
                    isActivePage = isCurrentPage,
                    pageIndexLabel = "${pageIndex + 1} / ${mediaEntries.size}",
                    noScreenshotEnabled = noScreenshotEnabled,
                    sessionVolume = sessionVolume,
                    onSessionVolumeChange = onSessionVolumeChange,
                    hasPrevious = pageIndex > 0,
                    hasNext = pageIndex < mediaEntries.lastIndex,
                    onPreviousVideo = {
                        if (pageIndex > 0) {
                            pagerScope.launch { pagerState.animateScrollToPage(pageIndex - 1) }
                        }
                    },
                    onNextVideo = {
                        if (pageIndex < mediaEntries.lastIndex) {
                            pagerScope.launch { pagerState.animateScrollToPage(pageIndex + 1) }
                        }
                    },
                    onZoomStateChanged = { zoomed ->
                        if (isCurrentPage) {
                            isVideoZoomed = zoomed
                        }
                    },
                    onRestoreEntry = { onRestoreEntry(pageEntry) },
                    onDeleteEntry = { onDeleteEntry(pageEntry) },
                    onShowDetails = { showDetailsSheet = true },
                    onClose = onClose,
                )
            } else {
                VaultPagerPhotoPage(
                    entry = pageEntry,
                    cipher = cipher,
                    onScaleChanged = { newScale ->
                        if (isCurrentPage) {
                            currentPageZoom = newScale
                        }
                    },
                    onToggleChrome = { showChrome = !showChrome },
                    onDismissBySwipeDown = onClose,
                    onOpenDetailsBySwipeUp = { showDetailsSheet = true },
                )
            }
        }

        // Top Bar Scrim + Controls (Photos only; Pro Video Player draws its unified Cinema HUD)
        AnimatedVisibility(
            visible = isCurrentPhoto && showChrome,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                PhotosScrim,
                                PhotosScrim.copy(alpha = 0.65f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("vault_close_player_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Close viewer",
                                tint = PhotosTextPrimary,
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeEntry.displayTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = PhotosTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val metaSubtitle = buildString {
                                if (formattedDate.isNotBlank()) {
                                    append(formattedDate)
                                } else {
                                    append(formatByteSize(activeEntry.sizeBytes))
                                }
                                if (noScreenshotEnabled) {
                                    append(" · FLAG_SECURE")
                                }
                            }
                            Text(
                                text = metaSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = PhotosTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = PhotosSurfaceDark.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.6.dp, PhotosOutlineSubtle),
                        ) {
                            Text(
                                text = "${safeCurrentPage + 1} / ${mediaEntries.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PhotosTextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        IconButton(
                            onClick = { showDetailsSheet = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("vault_pager_info_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Details",
                                tint = PhotosTextPrimary,
                            )
                        }
                    }
                }
            }
        }

        // Bottom Floating Pill Action Bar (Photos only; Pro Video Player renders its own console)
        AnimatedVisibility(
            visible = isCurrentPhoto && showChrome,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = PhotosSurfaceDark.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(0.8.dp, PhotosOutlineSubtle),
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        VaultPagerActionItem(
                            icon = Icons.Rounded.Restore,
                            label = "Restore",
                            tint = PhotosAccentBlue,
                            onClick = {
                                confirmDeleteUri = null
                                onRestoreEntry(activeEntry)
                            },
                            testTag = "vault_viewer_restore_button",
                        )

                        VaultPagerActionItem(
                            icon = Icons.Outlined.Info,
                            label = "Info",
                            tint = PhotosTextPrimary,
                            onClick = { showDetailsSheet = true },
                            testTag = "vault_viewer_details_button",
                        )

                        if (confirmDeleteActive) {
                            Button(
                                onClick = {
                                    confirmDeleteUri = null
                                    onDeleteEntry(activeEntry)
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonAlert,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("vault_viewer_confirm_delete_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Confirm delete",
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Confirm",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        } else {
                            VaultPagerActionItem(
                                icon = Icons.Outlined.DeleteOutline,
                                label = "Delete",
                                tint = CrimsonAlert,
                                onClick = { confirmDeleteUri = activeEntry.uriString },
                                testTag = "vault_viewer_delete_button",
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDetailsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDetailsSheet = false },
            sheetState = sheetState,
            containerColor = PhotosSurfaceDark,
            contentColor = PhotosTextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Encrypted File Details",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = PhotosTextPrimary,
                )

                Surface(
                    color = PhotosSurfaceElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.7.dp, PhotosOutlineSubtle.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        VaultDetailRow("Name", activeEntry.displayTitle)
                        HorizontalDivider(color = PhotosOutlineSubtle.copy(alpha = 0.35f))
                        VaultDetailRow(
                            "Type",
                            if (activeEntry.category == VaultCategory.VIDEOS) "Encrypted Video" else "Encrypted Photo",
                        )
                        HorizontalDivider(color = PhotosOutlineSubtle.copy(alpha = 0.35f))
                        VaultDetailRow("Size", formatByteSize(activeEntry.sizeBytes))
                        if (formattedDate.isNotBlank()) {
                            HorizontalDivider(color = PhotosOutlineSubtle.copy(alpha = 0.35f))
                            VaultDetailRow("Date", formattedDate)
                        }
                        HorizontalDivider(color = PhotosOutlineSubtle.copy(alpha = 0.35f))
                        VaultDetailRow("Format", activeEntry.mimeType)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = EmeraldPulse,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (noScreenshotEnabled) {
                            "AES-256 encrypted & screen-capture protected (FLAG_SECURE)"
                        } else {
                            "AES-256 encrypted & isolated from device gallery"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldPulse,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            showDetailsSheet = false
                            onRestoreEntry(activeEntry)
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.9.dp, PhotosOutlineSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = null,
                            tint = PhotosAccentBlue,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore", color = PhotosTextPrimary)
                    }

                    Button(
                        onClick = {
                            showDetailsSheet = false
                            onDeleteEntry(activeEntry)
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonAlert,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Forever", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
