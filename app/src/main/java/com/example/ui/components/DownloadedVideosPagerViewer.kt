package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.local.DownloadedVideoEntity
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosScrim
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.util.formatByteSize
import com.example.util.formatDurationMs
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadedVideosPagerViewer(
    videos: List<DownloadedVideoEntity>,
    initialVideoId: Long,
    onShareVideo: (DownloadedVideoEntity) -> Unit,
    onDeleteVideo: (DownloadedVideoEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(videos.isEmpty()) {
        if (videos.isEmpty()) {
            onDismiss()
        }
    }
    if (videos.isEmpty()) return

    val initialIndex = remember(initialVideoId, videos) {
        videos.indexOfFirst { it.id == initialVideoId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { videos.size },
    )

    var showChrome by remember { mutableStateOf(true) }
    var confirmDeleteId by remember { mutableStateOf<Long?>(null) }
    var showDetailsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.settledPage) {
        confirmDeleteId = null
    }

    val safeCurrentPage = pagerState.currentPage.coerceIn(0, videos.lastIndex)
    val activeVideo = videos[safeCurrentPage]
    val confirmDeleteActive = confirmDeleteId == activeVideo.id

    val formattedDate = remember(activeVideo.createdAt) {
        if (activeVideo.createdAt > 0L) {
            SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.US).format(Date(activeVideo.createdAt))
        } else {
            ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("downloads_media_pager_viewer"),
    ) {
        HorizontalPager(
            state = pagerState,
            key = { index -> videos[index].id },
            modifier = Modifier.fillMaxSize(),
        ) { pageIndex ->
            val pageVideo = videos[pageIndex]
            val isCurrentPage = pageIndex == pagerState.currentPage
            DownloadsPagerVideoPage(
                video = pageVideo,
                isActivePage = isCurrentPage,
                showChrome = showChrome,
                onToggleChrome = { showChrome = !showChrome },
            )
        }

        AnimatedVisibility(
            visible = showChrome,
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
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("close_player_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Close player",
                                tint = PhotosTextPrimary,
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeVideo.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = PhotosTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subtitle = buildString {
                                if (formattedDate.isNotBlank()) {
                                    append(formattedDate)
                                } else {
                                    append(formatByteSize(activeVideo.fileSizeBytes))
                                }
                                if (activeVideo.qualityLabel.isNotBlank()) {
                                    append(" · ${activeVideo.qualityLabel}")
                                }
                            }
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
                        Surface(
                            color = PhotosSurfaceDark.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.6.dp, PhotosOutlineSubtle),
                        ) {
                            Text(
                                text = "${safeCurrentPage + 1} / ${videos.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PhotosTextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        IconButton(
                            onClick = { showDetailsSheet = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("downloads_pager_info_button"),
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

        AnimatedVisibility(
            visible = showChrome,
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
                        DownloadsPagerActionItem(
                            icon = Icons.Outlined.Share,
                            label = "Share",
                            tint = PhotosAccentBlue,
                            onClick = {
                                confirmDeleteId = null
                                onShareVideo(activeVideo)
                            },
                            testTag = "share_video_${activeVideo.id}",
                        )

                        DownloadsPagerActionItem(
                            icon = Icons.Outlined.Info,
                            label = "Info",
                            tint = PhotosTextPrimary,
                            onClick = { showDetailsSheet = true },
                            testTag = "downloads_viewer_details_button",
                        )

                        if (confirmDeleteActive) {
                            Button(
                                onClick = {
                                    confirmDeleteId = null
                                    onDeleteVideo(activeVideo)
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonAlert,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("delete_video_${activeVideo.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Confirm Delete",
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Confirm",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        } else {
                            DownloadsPagerActionItem(
                                icon = Icons.Outlined.DeleteOutline,
                                label = "Delete",
                                tint = CrimsonAlert,
                                onClick = { confirmDeleteId = activeVideo.id },
                                testTag = "delete_video_${activeVideo.id}",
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
                    text = "Video Details",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = PhotosTextPrimary,
                )

                Surface(
                    color = PhotosSurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(0.7.dp, PhotosOutlineSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DownloadsDetailRow("Title", activeVideo.title)
                        if (activeVideo.platform.isNotBlank()) {
                            HorizontalDivider(color = PhotosOutlineSubtle.copy(alpha = 0.45f))
                            DownloadsDetailRow("Source", activeVideo.platform)
                        }
                        if (activeVideo.qualityLabel.isNotBlank() || activeVideo.resolution.isNotBlank()) {
                            HorizontalDivider(color = PhotosOutlineSubtle.copy(alpha = 0.45f))
                            val qualityInfo = listOf(activeVideo.qualityLabel, activeVideo.resolution)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            DownloadsDetailRow("Quality", qualityInfo)
                        }
                        if (activeVideo.durationMs > 0L) {
                            HorizontalDivider(color = PhotosOutlineSubtle.copy(alpha = 0.45f))
                            DownloadsDetailRow("Duration", formatDurationMs(activeVideo.durationMs))
                        }
                        HorizontalDivider(color = PhotosOutlineSubtle.copy(alpha = 0.45f))
                        DownloadsDetailRow("Size", formatByteSize(activeVideo.fileSizeBytes))
                        if (formattedDate.isNotBlank()) {
                            HorizontalDivider(color = PhotosOutlineSubtle.copy(alpha = 0.45f))
                            DownloadsDetailRow("Saved", formattedDate)
                        }
                        HorizontalDivider(color = PhotosOutlineSubtle.copy(alpha = 0.45f))
                        DownloadsDetailRow("Format", activeVideo.mimeType.ifBlank { "video/mp4" })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            showDetailsSheet = false
                            onShareVideo(activeVideo)
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.9.dp, PhotosOutlineSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            tint = PhotosAccentBlue,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share", color = PhotosTextPrimary)
                    }

                    Button(
                        onClick = {
                            showDetailsSheet = false
                            onDeleteVideo(activeVideo)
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
                        Text("Delete", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun DownloadsPagerActionItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = PhotosTextPrimary,
        )
    }
}

@Composable
private fun DownloadsDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = PhotosTextSecondary,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = PhotosTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun DownloadsPagerVideoPage(
    video: DownloadedVideoEntity,
    isActivePage: Boolean,
    showChrome: Boolean,
    onToggleChrome: () -> Unit,
) {
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (isActivePage) {
            val playableUri = remember(video.id, video.filePath, video.contentUri) {
                resolvePlayableVideoUri(context, video)
            }
            val exoPlayer = remember(playableUri) {
                ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(playableUri))
                    prepare()
                    playWhenReady = true
                }
            }

            DisposableEffect(exoPlayer) {
                onDispose {
                    exoPlayer.stop()
                    exoPlayer.release()
                }
            }

            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        setControllerVisibilityListener(
                            PlayerView.ControllerVisibilityListener { visibility ->
                                if (visibility == android.view.View.VISIBLE && !showChrome) {
                                    onToggleChrome()
                                }
                            },
                        )
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                update = { view ->
                    view.player = exoPlayer
                },
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(bottom = if (showChrome) 86.dp else 0.dp),
            )
        } else {
            Surface(
                color = PhotosSurfaceDark,
                shape = CircleShape,
                modifier = Modifier
                    .size(64.dp)
                    .clickable { onToggleChrome() },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = video.title,
                        tint = PhotosTextPrimary,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
        }
    }
}

internal fun resolvePlayableVideoUri(context: Context, video: DownloadedVideoEntity): Uri {
    val file = File(video.filePath)
    if (file.exists()) {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }
    return Uri.parse(video.contentUri)
}

internal fun shareDownloadedVideos(
    context: Context,
    videos: List<DownloadedVideoEntity>,
) {
    if (videos.isEmpty()) return
    if (videos.size == 1) {
        val video = videos.first()
        val shareUri = resolvePlayableVideoUri(context, video)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = video.mimeType.ifBlank { "video/mp4" }
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Share ${video.title}"),
        )
    } else {
        val uris = ArrayList<Uri>(videos.map { resolvePlayableVideoUri(context, it) })
        val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "video/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Share ${videos.size} videos"),
        )
    }
}
