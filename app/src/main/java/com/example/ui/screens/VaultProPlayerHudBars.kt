package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.SurfaceTexture
import android.net.Uri
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.ui.theme.AbyssalSurface
import com.example.ui.theme.ChromeSilver
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.GlassStrokeBright
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.util.formatByteSize
import com.example.util.formatDurationMs
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultEncryptedDataSourceFactory
import com.example.vault.data.VaultFileEntry
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

import androidx.compose.foundation.layout.BoxScope

@Composable
internal fun BoxScope.VaultProPlayerHudBars(
    entry: VaultFileEntry,
    pageIndexLabel: String,
    noScreenshotEnabled: Boolean,
    sessionVolume: Float,
    lastNonZeroVolume: Float,
    onSessionVolumeChange: (Float) -> Unit,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPreviousVideo: () -> Unit,
    onNextVideo: () -> Unit,
    onRestoreEntry: () -> Unit,
    onDeleteEntry: () -> Unit,
    onShowDetails: () -> Unit,
    onClose: () -> Unit,
    videoWidth: Int,
    videoHeight: Int,
    aspectMode: VaultVideoAspectMode,
    confirmDeleteInline: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    isControlsVisible: Boolean,
    isDraggingSeek: Boolean,
    isLandscapeRotated: Boolean,
    isLoopEnabled: Boolean,
    isMirrored: Boolean,
    isPlaying: Boolean,
    isScreenLocked: Boolean,
    isSpeedBarOpen: Boolean,
    playbackSpeed: Float,
    seekDragPosMs: Long,
    showOverflowMenu: Boolean,
    showRemainingTime: Boolean,
    zoomScale: Float,
    onShowOverflowMenuChange: (Boolean) -> Unit,
    onConfirmDeleteInlineChange: (Boolean) -> Unit,
    onLockScreen: () -> Unit,
    onControlsVisibleChange: (Boolean) -> Unit,
    onSpeedBarOpenChange: (Boolean) -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onShowRemainingTimeChange: (Boolean) -> Unit,
    onDraggingSeekChange: (Boolean) -> Unit,
    onSeekDragPosMsChange: (Long) -> Unit,
    onCurrentPosMsChange: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onLoopEnabledChange: (Boolean) -> Unit,
    onMirroredChange: (Boolean) -> Unit,
    onAspectModeChange: (VaultVideoAspectMode) -> Unit,
    onShowUnlockButtonOnLockChange: (Boolean) -> Unit,
    onSkipBy: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleOrientationFlip: () -> Unit,
    onResetZoom: () -> Unit,
    onZoomScaleChange: (Float) -> Unit,
    onTriggerHud: (VaultPlayerHudOverlayKind, String, Float) -> Unit,
) {
        // 8. Top Pro Cinema HUD Bar
        AnimatedVisibility(
            visible = isControlsVisible && !isScreenLocked,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TopHudScrim)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vault_close_player_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Close player",
                            tint = ChromeSilver,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                    ) {
                        Text(
                            text = entry.displayTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ChromeSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = buildString {
                            if (videoWidth > 0 && videoHeight > 0) {
                                val resLabel = "${minOf(videoWidth, videoHeight)}p"
                                append(resLabel)
                                append(" · ")
                            }
                            append(formatByteSize(entry.sizeBytes))
                            if (noScreenshotEnabled) {
                                append(" · FLAG_SECURE")
                            }
                            append(" · ")
                            append(pageIndexLabel)
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Vault-only quick Mute / Volume chip (starts 0% on Vault entry!)
                    Surface(
                        color = if (sessionVolume <= 0.01f) {
                            CrimsonAlert.copy(alpha = 0.22f)
                        } else {
                            AbyssalSurface.copy(alpha = 0.85f)
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            0.8.dp,
                            if (sessionVolume <= 0.01f) CrimsonAlert.copy(alpha = 0.55f) else GlassStrokeBright,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                if (sessionVolume <= 0.01f) {
                                    val restored = lastNonZeroVolume.coerceIn(0.25f, 1f)
                                    onSessionVolumeChange(restored)
                                    onTriggerHud(
                                        VaultPlayerHudOverlayKind.VOLUME,
                                        "Vault Sound ${(restored * 100).roundToInt()}%",
                                        restored,
                                    )
                                } else {
                                    onSessionVolumeChange(0f)
                                    onTriggerHud(VaultPlayerHudOverlayKind.VOLUME, "Vault Sound 0%", 0f)
                                }
                            }
                            .testTag("vault_player_volume_toggle"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (sessionVolume <= 0.01f) {
                                    Icons.AutoMirrored.Rounded.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = "Toggle Vault sound",
                                tint = if (sessionVolume <= 0.01f) CrimsonAlert else NeonCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${(sessionVolume * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ChromeSilver,
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = {
                                onConfirmDeleteInlineChange(false)
                                onShowOverflowMenuChange(true)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("vault_player_more_menu"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Video options",
                                tint = ChromeSilver,
                            )
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = {
                                onShowOverflowMenuChange(false)
                                onConfirmDeleteInlineChange(false)
                            },
                            containerColor = PhotosSurfaceElevated,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Details & Security Info", color = ChromeSilver) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Info, contentDescription = null, tint = NeonCyan)
                                },
                                onClick = {
                                    onShowOverflowMenuChange(false)
                                    onShowDetails()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Restore to Device Gallery", color = ChromeSilver) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, tint = PhotosAccentBlue)
                                },
                                onClick = {
                                    onShowOverflowMenuChange(false)
                                    onRestoreEntry()
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (confirmDeleteInline) "Tap Again to Delete Forever" else "Delete Forever",
                                        color = CrimsonAlert,
                                        fontWeight = if (confirmDeleteInline) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = CrimsonAlert)
                                },
                                onClick = {
                                    if (confirmDeleteInline) {
                                        onShowOverflowMenuChange(false)
                                        onConfirmDeleteInlineChange(false)
                                        onDeleteEntry()
                                    } else {
                                        onConfirmDeleteInlineChange(true)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        // 9. Center Cinema Transport Cluster
        AnimatedVisibility(
            visible = isControlsVisible && !isScreenLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ProTransportCircleButton(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous video",
                    enabled = hasPrevious,
                    onClick = onPreviousVideo,
                    size = 48.dp,
                )

                ProTransportCircleButton(
                    icon = Icons.Rounded.Replay10,
                    contentDescription = "Rewind 10 seconds",
                    enabled = true,
                    onClick = { onSkipBy(-10_000L) },
                    size = 52.dp,
                )

                Surface(
                    color = ObsidianVoid.copy(alpha = 0.78f),
                    shape = CircleShape,
                    border = BorderStroke(1.2.dp, NeonCyan.copy(alpha = 0.75f)),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .clickable { onTogglePlayPause() }
                        .testTag("vault_player_play_pause_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = ChromeSilver,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }

                ProTransportCircleButton(
                    icon = Icons.Rounded.Forward10,
                    contentDescription = "Forward 10 seconds",
                    enabled = true,
                    onClick = { onSkipBy(10_000L) },
                    size = 52.dp,
                )

                ProTransportCircleButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Next video",
                    enabled = hasNext,
                    onClick = onNextVideo,
                    size = 48.dp,
                )
            }
        }

        // 10. Bottom Pro Cinema Console (Speed Picker, Precision Seekbar, Volume Strip & Pro Quick Deck)
        AnimatedVisibility(
            visible = isControlsVisible && !isScreenLocked,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BottomHudScrim)
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Expandable Precision Speed Selector Strip
                AnimatedVisibility(visible = isSpeedBarOpen) {
                    Surface(
                        color = AbyssalSurface.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.9.dp, GlassStrokeBright),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PLAYER_SPEED_PRESETS.forEach { preset ->
                                val selected = abs(playbackSpeed - preset) < 0.02f
                                Surface(
                                    color = if (selected) NeonCyan else ObsidianVoid.copy(alpha = 0.8f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(
                                        0.75.dp,
                                        if (selected) NeonCyan else GlassStrokeBright,
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            onPlaybackSpeedChange(preset)
                                            onTriggerHud(
                                                VaultPlayerHudOverlayKind.INFO_BADGE,
                                                "Speed ${formatSpeedChip(preset)}",
                                                0f,
                                            )
                                        },
                                ) {
                                    Text(
                                        text = formatSpeedChip(preset),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = if (selected) ObsidianVoid else ChromeSilver,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                            IconButton(onClick = { onSpeedBarOpenChange(false) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close speed selector",
                                    tint = MutedSlate,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // Scrubbing Live Timestamp Preview
                if (isDraggingSeek && durationMs > 0L) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            color = AbyssalSurface.copy(alpha = 0.94f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.9.dp, NeonCyan.copy(alpha = 0.65f)),
                        ) {
                            Text(
                                text = "${formatDurationMs(seekDragPosMs)} / ${formatDurationMs(durationMs)}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Seekbar + Elapsed / Remaining Timestamps
                val shownPosMs = if (isDraggingSeek) seekDragPosMs else currentPosMs
                val sliderFraction = if (durationMs > 0L) {
                    (shownPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = formatDurationMs(shownPosMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                        ),
                        color = ChromeSilver,
                    )

                    Slider(
                        value = sliderFraction,
                        onValueChange = { fraction ->
                            if (durationMs > 0L) {
                                onDraggingSeekChange(true)
                                onSeekDragPosMsChange((fraction * durationMs).toLong().coerceIn(0L, durationMs))
                            }
                        },
                        onValueChangeFinished = {
                            if (durationMs > 0L && isDraggingSeek) {
                                onSeekTo(seekDragPosMs)
                                onCurrentPosMsChange(seekDragPosMs)
                            }
                            onDraggingSeekChange(false)
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = NeonCyan,
                            inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_player_seekbar"),
                    )

                    Text(
                        text = if (showRemainingTime && durationMs > 0L) {
                            "-${formatDurationMs((durationMs - shownPosMs).coerceAtLeast(0L))}"
                        } else {
                            formatDurationMs(durationMs)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                        ),
                        color = MutedSlate,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onShowRemainingTimeChange(!showRemainingTime) }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                }

                // Inline Vault-Only Sound Slider (0%..100%, isolated from Phone Volume)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (sessionVolume <= 0.01f) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = "Vault player volume",
                        tint = if (sessionVolume <= 0.01f) CrimsonAlert else NeonCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Slider(
                        value = sessionVolume,
                        onValueChange = { onSessionVolumeChange(it.coerceIn(0f, 1f)) },
                        colors = SliderDefaults.colors(
                            thumbColor = ChromeSilver,
                            activeTrackColor = ElectricBlue,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .testTag("vault_player_volume_slider"),
                    )
                    Text(
                        text = "Vault ${(sessionVolume * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (sessionVolume <= 0.01f) CrimsonAlert else ChromeSilver,
                    )
                }

                // Bottom Pro Feature Dock (Speed, Aspect, Zoom Reset, Mirror, Flip Screen, Loop, Screen Lock)
                Surface(
                    color = AbyssalSurface.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(0.9.dp, GlassStrokeBright),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProControlChip(
                            icon = Icons.Rounded.Speed,
                            label = formatSpeedChip(playbackSpeed),
                            active = isSpeedBarOpen || abs(playbackSpeed - 1.0f) > 0.02f,
                            onClick = { onSpeedBarOpenChange(!isSpeedBarOpen) },
                            testTag = "vault_player_speed_button",
                        )

                        ProControlChip(
                            icon = Icons.Rounded.AspectRatio,
                            label = aspectMode.label,
                            active = aspectMode != VaultVideoAspectMode.FIT,
                            onClick = {
                                val next = VaultVideoAspectMode.entries[
                                    (aspectMode.ordinal + 1) % VaultVideoAspectMode.entries.size
                                ]
                                onAspectModeChange(next)
                                onTriggerHud(VaultPlayerHudOverlayKind.INFO_BADGE, next.label, 0f)
                            },
                            testTag = "vault_player_aspect_button",
                        )

                        ProControlChip(
                            icon = Icons.Rounded.ZoomOutMap,
                            label = if (zoomScale > 1.08f) {
                                "${((zoomScale * 10f).roundToInt() / 10f)}x"
                            } else {
                                "Zoom"
                            },
                            active = zoomScale > 1.08f,
                            onClick = {
                                if (zoomScale > 1.08f) {
                                    onResetZoom()
                                } else {
                                    onZoomScaleChange(2.0f)
                                    onTriggerHud(VaultPlayerHudOverlayKind.INFO_BADGE, "2.0x Zoom", 0f)
                                }
                            },
                            testTag = "vault_player_zoom_button",
                        )

                        ProControlChip(
                            icon = Icons.Rounded.ScreenRotation,
                            label = if (isLandscapeRotated) "Portrait" else "Flip",
                            active = isLandscapeRotated,
                            onClick = { onToggleOrientationFlip() },
                            testTag = "vault_player_rotate_button",
                        )

                        ProControlChip(
                            icon = Icons.Rounded.Flip,
                            label = "Mirror",
                            active = isMirrored,
                            onClick = {
                                onMirroredChange(!isMirrored)
                                onTriggerHud(
                                    VaultPlayerHudOverlayKind.INFO_BADGE,
                                    if (isMirrored) "Mirrored" else "Normal",
                                    0f,
                                )
                            },
                            testTag = "vault_player_mirror_button",
                        )

                        ProControlChip(
                            icon = if (isLoopEnabled) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            label = "Loop",
                            active = isLoopEnabled,
                            onClick = {
                                onLoopEnabledChange(!isLoopEnabled)
                                onTriggerHud(
                                    VaultPlayerHudOverlayKind.INFO_BADGE,
                                    if (isLoopEnabled) "Loop On" else "Loop Off",
                                    0f,
                                )
                            },
                            testTag = "vault_player_loop_button",
                        )

                        ProControlChip(
                            icon = Icons.Rounded.LockOpen,
                            label = "Lock",
                            active = false,
                            onClick = {
                                onLockScreen()
                                onControlsVisibleChange(false)
                                onShowUnlockButtonOnLockChange(true)
                            },
                            testTag = "vault_player_lock_button",
                        )
                    }
                }
            }
        }

}
