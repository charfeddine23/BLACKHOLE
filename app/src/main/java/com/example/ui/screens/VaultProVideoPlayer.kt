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

private enum class VaultVideoAspectMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    STRETCH("Stretch"),
}

private enum class VaultPlayerHudOverlayKind {
    VOLUME,
    BRIGHTNESS,
    SEEK_SKIP,
    INFO_BADGE,
}

private val PLAYER_SPEED_PRESETS = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f)

private val TopHudScrim = Brush.verticalGradient(
    colors = listOf(
        Color(0xE605070B),
        Color(0x8805070B),
        Color.Transparent,
    ),
)

private val BottomHudScrim = Brush.verticalGradient(
    colors = listOf(
        Color.Transparent,
        Color(0x9905070B),
        Color(0xF005070B),
    ),
)

@OptIn(UnstableApi::class)
@Composable
fun VaultProVideoPlayerPage(
    entry: VaultFileEntry,
    cipher: VaultCipher,
    dataSourceFactory: VaultEncryptedDataSourceFactory,
    isActivePage: Boolean,
    pageIndexLabel: String,
    noScreenshotEnabled: Boolean,
    sessionVolume: Float,
    onSessionVolumeChange: (Float) -> Unit,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPreviousVideo: () -> Unit,
    onNextVideo: () -> Unit,
    onZoomStateChanged: (Boolean) -> Unit,
    onRestoreEntry: () -> Unit,
    onDeleteEntry: () -> Unit,
    onShowDetails: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val hostActivity = remember(context) { context.findPlayerActivity() }

    val posterThumb by produceState<ImageBitmap?>(
        initialValue = VaultThumbCache.get(entry)?.bitmap,
        entry.uriString,
        entry.localFilePath,
    ) {
        if (value == null) {
            value = loadVaultMediaThumb(context.applicationContext, cipher, entry).bitmap
        }
    }

    if (!isActivePage) {
        LaunchedEffect(Unit) {
            onZoomStateChanged(false)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            posterThumb?.let { thumb ->
                Image(
                    bitmap = thumb,
                    contentDescription = entry.displayTitle,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f)),
                )
            }
            Surface(
                color = AbyssalSurface.copy(alpha = 0.85f),
                shape = CircleShape,
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                modifier = Modifier.size(66.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = entry.displayTitle,
                        tint = ChromeSilver,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
        }
        return
    }

    val localFile = remember(entry.localFilePath) {
        entry.localFilePath?.let(::File)?.takeIf { it.exists() }
    }
    val mediaUri = remember(entry.uriString, localFile) {
        localFile?.let { Uri.fromFile(it) } ?: Uri.parse(entry.uriString)
    }

    var playbackSpeed by remember(entry.uriString) { mutableFloatStateOf(1.0f) }
    var isLongPressBoost by remember(entry.uriString) { mutableStateOf(false) }
    var isLoopEnabled by remember(entry.uriString) { mutableStateOf(false) }
    var isMirrored by remember(entry.uriString) { mutableStateOf(false) }
    var aspectMode by remember(entry.uriString) { mutableStateOf(VaultVideoAspectMode.FIT) }
    var zoomScale by remember(entry.uriString) { mutableFloatStateOf(1.0f) }
    var panX by remember(entry.uriString) { mutableFloatStateOf(0f) }
    var panY by remember(entry.uriString) { mutableFloatStateOf(0f) }
    var isControlsVisible by remember(entry.uriString) { mutableStateOf(true) }
    var isSpeedBarOpen by remember(entry.uriString) { mutableStateOf(false) }
    var isScreenLocked by remember(entry.uriString) { mutableStateOf(false) }
    var showUnlockButtonOnLock by remember(entry.uriString) { mutableStateOf(true) }
    var showOverflowMenu by remember(entry.uriString) { mutableStateOf(false) }
    var confirmDeleteInline by remember(entry.uriString) { mutableStateOf(false) }
    var showRemainingTime by remember(entry.uriString) { mutableStateOf(false) }
    var isLandscapeRotated by remember { mutableStateOf(false) }
    var lastNonZeroVolume by remember { mutableFloatStateOf(if (sessionVolume > 0.02f) sessionVolume else 0.75f) }

    // Brightness state (window-local only, restored on exit)
    val initialWindowBrightness = remember(hostActivity) {
        val b = hostActivity?.window?.attributes?.screenBrightness ?: -1f
        if (b in 0f..1f) b else 0.55f
    }
    var windowBrightness by remember { mutableFloatStateOf(initialWindowBrightness) }
    var brightnessTouched by remember { mutableStateOf(false) }

    LaunchedEffect(sessionVolume) {
        if (sessionVolume > 0.02f) {
            lastNonZeroVolume = sessionVolume
        }
    }

    // Restore original Activity screen orientation & brightness when leaving the pro player
    DisposableEffect(hostActivity) {
        val origOrientation = hostActivity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val origBrightness = hostActivity?.window?.attributes?.screenBrightness ?: -1f
        onDispose {
            hostActivity?.requestedOrientation = origOrientation
            hostActivity?.window?.let { win ->
                val attrs = win.attributes
                attrs.screenBrightness = origBrightness
                win.attributes = attrs
            }
        }
    }

    // Live ExoPlayer instance with low-latency buffering for encrypted .bhlock playback
    val player = remember(mediaUri) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 4_000,
                /* maxBufferMs = */ 16_000,
                /* bufferForPlaybackMs = */ 150,
                /* bufferForPlaybackAfterRebufferMs = */ 350,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .build()
            .apply {
                volume = sessionVolume.coerceIn(0f, 1f)
                repeatMode = Player.REPEAT_MODE_OFF
                setMediaItem(MediaItem.fromUri(mediaUri))
                prepare()
                playWhenReady = true
            }
    }

    var isPlaying by remember(player) { mutableStateOf(player.isPlaying) }
    var isBuffering by remember(player) { mutableStateOf(true) }
    var firstFrameRendered by remember(player) { mutableStateOf(false) }
    var durationMs by remember(player) { mutableLongStateOf(0L) }
    var currentPosMs by remember(player) { mutableLongStateOf(0L) }
    var bufferedPosMs by remember(player) { mutableLongStateOf(0L) }
    var videoWidth by remember(player) { mutableIntStateOf(0) }
    var videoHeight by remember(player) { mutableIntStateOf(0) }
    var pixelRatio by remember(player) { mutableFloatStateOf(1f) }
    var isDraggingSeek by remember(player) { mutableStateOf(false) }
    var seekDragPosMs by remember(player) { mutableLongStateOf(0L) }

    // Transient HUD Feedback Pills (Volume, Brightness, Seek +/-10s, Info Toast)
    var transientHudKind by remember { mutableStateOf<VaultPlayerHudOverlayKind?>(null) }
    var transientHudText by remember { mutableStateOf("") }
    var transientHudProgress by remember { mutableFloatStateOf(0f) }
    var transientHudNonce by remember { mutableIntStateOf(0) }

    fun triggerHud(
        kind: VaultPlayerHudOverlayKind,
        text: String,
        progress: Float = 0f,
    ) {
        transientHudKind = kind
        transientHudText = text
        transientHudProgress = progress
        transientHudNonce += 1
    }

    LaunchedEffect(transientHudNonce) {
        if (transientHudKind != null) {
            delay(1150L)
            transientHudKind = null
        }
    }

    // Apply Vault-isolated volume cleanly without touching AudioManager system volume
    LaunchedEffect(player, sessionVolume) {
        player.volume = sessionVolume.coerceIn(0f, 1f)
    }

    // Apply Playback Speed (including 2.0x/3.0x temporary hold boost)
    val effectiveSpeed = remember(playbackSpeed, isLongPressBoost) {
        if (isLongPressBoost) {
            if (playbackSpeed >= 1.95f) 3.0f else 2.0f
        } else {
            playbackSpeed
        }
    }
    LaunchedEffect(player, effectiveSpeed) {
        player.setPlaybackParameters(PlaybackParameters(effectiveSpeed))
    }

    // Apply Repeat mode
    LaunchedEffect(player, isLoopEnabled) {
        player.repeatMode = if (isLoopEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    // Apply Window Brightness when modified by gesture
    LaunchedEffect(hostActivity, windowBrightness, brightnessTouched) {
        if (brightnessTouched) {
            hostActivity?.window?.let { win ->
                val attrs = win.attributes
                attrs.screenBrightness = windowBrightness.coerceIn(0.02f, 1f)
                win.attributes = attrs
            }
        }
    }

    // Inform pager about zoom state so pan doesn't accidentally swipe pages
    LaunchedEffect(zoomScale) {
        onZoomStateChanged(zoomScale > 1.04f)
    }

    // Auto-hide HUD while actively playing
    LaunchedEffect(isControlsVisible, isPlaying, isDraggingSeek, isSpeedBarOpen, showOverflowMenu, isScreenLocked) {
        if (isControlsVisible && isPlaying && !isDraggingSeek && !isSpeedBarOpen && !showOverflowMenu && !isScreenLocked) {
            delay(3600L)
            isControlsVisible = false
        }
    }

    LaunchedEffect(isScreenLocked, showUnlockButtonOnLock) {
        if (isScreenLocked && showUnlockButtonOnLock) {
            delay(2600L)
            showUnlockButtonOnLock = false
        }
    }

    // Player Event Listener & Resource Release
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) isBuffering = false
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
                    val d = player.duration
                    if (d > 0L && d != androidx.media3.common.C.TIME_UNSET) {
                        durationMs = d
                    }
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoWidth = videoSize.width
                    videoHeight = videoSize.height
                    pixelRatio = videoSize.pixelWidthHeightRatio.takeIf { it > 0f } ?: 1f
                }
            }

            override fun onRenderedFirstFrame() {
                firstFrameRendered = true
                isBuffering = false
            }
        }
        player.addListener(listener)
        onDispose {
            onZoomStateChanged(false)
            player.removeListener(listener)
            player.stop()
            player.release()
        }
    }

    // Smooth 60ms timeline polling while playing or controls visible
    LaunchedEffect(player, isPlaying, isControlsVisible) {
        while (true) {
            if (!isDraggingSeek) {
                currentPosMs = player.currentPosition.coerceAtLeast(0L)
                bufferedPosMs = player.bufferedPosition.coerceAtLeast(0L)
                val d = player.duration
                if (d > 0L && d != androidx.media3.common.C.TIME_UNSET) {
                    durationMs = d
                }
            }
            delay(if (isControlsVisible || isPlaying) 60L else 250L)
        }
    }

    val latestSessionVolume by rememberUpdatedState(sessionVolume)
    val latestBrightness by rememberUpdatedState(windowBrightness)
    val latestZoomScale by rememberUpdatedState(zoomScale)
    val latestPanX by rememberUpdatedState(panX)
    val latestPanY by rememberUpdatedState(panY)
    val latestScreenLocked by rememberUpdatedState(isScreenLocked)
    val latestControlsVisible by rememberUpdatedState(isControlsVisible)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestDurationMs by rememberUpdatedState(durationMs)

    fun skipBy(deltaMs: Long) {
        val total = latestDurationMs
        val target = if (total > 0L) {
            (player.currentPosition + deltaMs).coerceIn(0L, total)
        } else {
            (player.currentPosition + deltaMs).coerceAtLeast(0L)
        }
        player.seekTo(target)
        currentPosMs = target
        val sec = (abs(deltaMs) / 1000L)
        val sign = if (deltaMs >= 0L) "+" else "-"
        triggerHud(VaultPlayerHudOverlayKind.SEEK_SKIP, "$sign${sec}s")
    }

    fun togglePlayPause() {
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
            player.playWhenReady = true
            player.play()
        } else if (player.isPlaying) {
            player.pause()
        } else {
            player.playWhenReady = true
            player.play()
        }
    }

    fun toggleOrientationFlip() {
        val nextLandscape = !isLandscapeRotated
        isLandscapeRotated = nextLandscape
        hostActivity?.requestedOrientation = if (nextLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        triggerHud(
            VaultPlayerHudOverlayKind.INFO_BADGE,
            if (nextLandscape) "Landscape" else "Auto Portrait",
        )
    }

    fun resetZoom() {
        zoomScale = 1f
        panX = 0f
        panY = 0f
        onZoomStateChanged(false)
        triggerHud(VaultPlayerHudOverlayKind.INFO_BADGE, "1.0x Reset")
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("vault_pro_video_player"),
    ) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val videoAspect = remember(videoWidth, videoHeight, pixelRatio) {
            if (videoWidth > 0 && videoHeight > 0) {
                (videoWidth.toFloat() * pixelRatio) / videoHeight.toFloat()
            } else {
                16f / 9f
            }
        }
        val targetAspect = when (aspectMode) {
            VaultVideoAspectMode.FIT -> videoAspect
            VaultVideoAspectMode.FILL -> videoAspect
            VaultVideoAspectMode.RATIO_16_9 -> 16f / 9f
            VaultVideoAspectMode.RATIO_4_3 -> 4f / 3f
            VaultVideoAspectMode.STRETCH -> containerW / containerH
        }
        val containerAspect = containerW / containerH
        val (baseRenderW, baseRenderH) = remember(containerW, containerH, targetAspect, aspectMode) {
            when (aspectMode) {
                VaultVideoAspectMode.STRETCH -> containerW to containerH
                VaultVideoAspectMode.FILL -> {
                    if (containerAspect > targetAspect) {
                        containerW to (containerW / targetAspect)
                    } else {
                        (containerH * targetAspect) to containerH
                    }
                }
                else -> {
                    if (containerAspect > targetAspect) {
                        (containerH * targetAspect) to containerH
                    } else {
                        containerW to (containerW / targetAspect)
                    }
                }
            }
        }
        val renderWDp = with(density) { baseRenderW.toDp() }
        val renderHDp = with(density) { baseRenderH.toDp() }

        // 1. Hardware-Composited Video Texture Surface + Poster Cache Bridge
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(0.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(renderWDp, renderHDp)
                    .graphicsLayer {
                        scaleX = zoomScale * (if (isMirrored) -1f else 1f)
                        scaleY = zoomScale
                        translationX = panX
                        translationY = panY
                    },
            ) {
                var boundTexture by remember(player) { mutableStateOf<TextureView?>(null) }

                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            isOpaque = false
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                    player.setVideoTextureView(this@apply)
                                }

                                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                    player.clearVideoTextureView(this@apply)
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                            }
                            player.setVideoTextureView(this)
                            boundTexture = this
                        }
                    },
                    update = { tv ->
                        if (boundTexture !== tv) {
                            player.setVideoTextureView(tv)
                            boundTexture = tv
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                DisposableEffect(player) {
                    onDispose {
                        boundTexture?.let { player.clearVideoTextureView(it) }
                    }
                }
            }

            if (!firstFrameRendered && posterThumb != null) {
                Image(
                    bitmap = posterThumb!!,
                    contentDescription = entry.displayTitle,
                    contentScale = if (aspectMode == VaultVideoAspectMode.FILL) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier
                        .size(renderWDp, renderHDp)
                        .graphicsLayer {
                            scaleX = zoomScale * (if (isMirrored) -1f else 1f)
                            scaleY = zoomScale
                            translationX = panX
                            translationY = panY
                        },
                )
            }
        }

        // 2. Unified Gesture Surface (Pinch-Zoom/Pan, Double-Tap Seek, Long-Press 2x Boost, Left/Right Vertical Swipes)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(entry.uriString) {
                    detectTapGestures(
                        onTap = {
                            if (latestScreenLocked) {
                                showUnlockButtonOnLock = !showUnlockButtonOnLock
                            } else {
                                if (isSpeedBarOpen) {
                                    isSpeedBarOpen = false
                                } else {
                                    isControlsVisible = !latestControlsVisible
                                }
                            }
                        },
                        onDoubleTap = { offset ->
                            if (latestScreenLocked) {
                                showUnlockButtonOnLock = true
                                return@detectTapGestures
                            }
                            val fracX = offset.x / size.width.toFloat().coerceAtLeast(1f)
                            when {
                                fracX < 0.34f -> skipBy(-10_000L)
                                fracX > 0.66f -> skipBy(10_000L)
                                latestZoomScale > 1.08f -> resetZoom()
                                else -> {
                                    togglePlayPause()
                                    triggerHud(
                                        VaultPlayerHudOverlayKind.INFO_BADGE,
                                        if (latestIsPlaying) "Paused" else "Playing",
                                    )
                                }
                            }
                        },
                        onLongPress = {
                            if (!latestScreenLocked && player.isPlaying) {
                                isLongPressBoost = true
                            }
                        },
                        onPress = {
                            try {
                                awaitRelease()
                            } finally {
                                isLongPressBoost = false
                            }
                        },
                    )
                }
                .pointerInput(entry.uriString) {
                    val vSensitivityPx = with(density) { 210.dp.toPx() }.coerceAtLeast(120f)
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startXFrac = down.position.x / size.width.toFloat().coerceAtLeast(1f)
                        var mode = 0 // 0=undecided, 1=pinch/pan, 2=vertical-brightness, 3=vertical-volume
                        var accDx = 0f
                        var accDy = 0f
                        var startBrightness = latestBrightness
                        var startVolume = latestSessionVolume

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.count { it.pressed }
                            if (pressed == 0) {
                                isLongPressBoost = false
                                break
                            }
                            if (latestScreenLocked) continue

                            if (pressed >= 2) {
                                isLongPressBoost = false
                                mode = 1
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroidSize = event.calculateCentroidSize(useCurrent = true)
                                if (abs(zoomChange - 1f) > 0.002f || centroidSize > 0f) {
                                    val nextScale = (latestZoomScale * zoomChange).coerceIn(0.75f, 5.0f)
                                    zoomScale = nextScale
                                    if (nextScale > 1.04f) {
                                        val maxPanX = (size.width * (nextScale - 1f)) * 0.55f
                                        val maxPanY = (size.height * (nextScale - 1f)) * 0.55f
                                        panX = (latestPanX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                        panY = (latestPanY + panChange.y).coerceIn(-maxPanY, maxPanY)
                                    } else {
                                        panX = 0f
                                        panY = 0f
                                    }
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                continue
                            }

                            val change = event.changes.firstOrNull() ?: continue
                            val delta = change.position - change.previousPosition

                            if (latestZoomScale > 1.04f) {
                                mode = 1
                                val maxPanX = (size.width * (latestZoomScale - 1f)) * 0.55f
                                val maxPanY = (size.height * (latestZoomScale - 1f)) * 0.55f
                                panX = (latestPanX + delta.x).coerceIn(-maxPanX, maxPanX)
                                panY = (latestPanY + delta.y).coerceIn(-maxPanY, maxPanY)
                                if (change.positionChanged()) change.consume()
                                continue
                            }

                            if (mode == 0) {
                                accDx += delta.x
                                accDy += delta.y
                                val absX = abs(accDx)
                                val absY = abs(accDy)
                                if (absY > viewConfiguration.touchSlop * 1.4f && absY > absX * 1.35f) {
                                    isLongPressBoost = false
                                    mode = if (startXFrac < 0.45f) 2 else 3
                                    startBrightness = latestBrightness
                                    startVolume = latestSessionVolume
                                } else if (absX > viewConfiguration.touchSlop * 1.6f && absX > absY * 1.3f) {
                                    // Let HorizontalPager handle video switching smoothly
                                    break
                                }
                            }

                            if (mode == 2 && delta.y != 0f) {
                                brightnessTouched = true
                                val newB = (latestBrightness - (delta.y / vSensitivityPx)).coerceIn(0.02f, 1f)
                                windowBrightness = newB
                                val pct = (newB * 100f).roundToInt()
                                triggerHud(VaultPlayerHudOverlayKind.BRIGHTNESS, "Brightness $pct%", newB)
                                change.consume()
                            } else if (mode == 3 && delta.y != 0f) {
                                val newVol = (latestSessionVolume - (delta.y / vSensitivityPx)).coerceIn(0f, 1f)
                                onSessionVolumeChange(newVol)
                                val pct = (newVol * 100f).roundToInt()
                                triggerHud(
                                    VaultPlayerHudOverlayKind.VOLUME,
                                    if (pct == 0) "Vault Sound 0%" else "Vault Sound $pct%",
                                    newVol,
                                )
                                change.consume()
                            }
                        }
                    }
                },
        )

        // 3. Buffering Spinner
        if (isBuffering && !isDraggingSeek) {
            CircularProgressIndicator(
                color = NeonCyan,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .size(44.dp)
                    .align(Alignment.Center),
            )
        }

        // 4. Long-Press 2x/3x Boost Floating Pill
        AnimatedVisibility(
            visible = isLongPressBoost,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        ) {
            Surface(
                color = ObsidianVoid.copy(alpha = 0.88f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "${formatSpeedChip(effectiveSpeed)} Fast-Forward",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = ChromeSilver,
                    )
                }
            }
        }

        // 5. Center HUD Feedback Badge (Brightness / Vault Volume / Skip / Mode)
        AnimatedVisibility(
            visible = transientHudKind != null && !isLongPressBoost,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            val kind = transientHudKind
            Surface(
                color = ObsidianVoid.copy(alpha = 0.86f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, GlassStrokeBright),
                shadowElevation = 10.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val hudIcon = when (kind) {
                        VaultPlayerHudOverlayKind.BRIGHTNESS -> Icons.Rounded.BrightnessHigh
                        VaultPlayerHudOverlayKind.VOLUME -> if (transientHudProgress <= 0.01f) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        }
                        VaultPlayerHudOverlayKind.SEEK_SKIP -> if (transientHudText.startsWith("-")) {
                            Icons.Rounded.Replay10
                        } else {
                            Icons.Rounded.Forward10
                        }
                        else -> Icons.Rounded.AspectRatio
                    }
                    Icon(
                        imageVector = hudIcon,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = transientHudText,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = ChromeSilver,
                    )
                    if (kind == VaultPlayerHudOverlayKind.BRIGHTNESS || kind == VaultPlayerHudOverlayKind.VOLUME) {
                        Box(
                            modifier = Modifier
                                .width(126.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.18f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(transientHudProgress.coerceIn(0f, 1f))
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(ElectricBlue, NeonCyan),
                                        ),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        // 6. Floating Zoom Reset Chip when zoomed in
        AnimatedVisibility(
            visible = zoomScale > 1.08f && !isScreenLocked && !isControlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Surface(
                color = ObsidianVoid.copy(alpha = 0.85f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(0.9.dp, NeonCyan.copy(alpha = 0.6f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { resetZoom() },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomOutMap,
                        contentDescription = "Reset zoom",
                        tint = NeonCyan,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "${((zoomScale * 10f).roundToInt() / 10f)}x · Reset",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChromeSilver,
                    )
                }
            }
        }

        // 7. Lock Mode Floating Unlock Pill
        AnimatedVisibility(
            visible = isScreenLocked && showUnlockButtonOnLock,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(start = 16.dp, top = 16.dp),
        ) {
            Surface(
                color = ObsidianVoid.copy(alpha = 0.88f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable {
                        isScreenLocked = false
                        isControlsVisible = true
                        triggerHud(VaultPlayerHudOverlayKind.INFO_BADGE, "Unlocked")
                    }
                    .testTag("vault_player_unlock_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Unlock player controls",
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Locked · Tap to unlock",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = ChromeSilver,
                    )
                }
            }
        }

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
                                    triggerHud(
                                        VaultPlayerHudOverlayKind.VOLUME,
                                        "Vault Sound ${(restored * 100).roundToInt()}%",
                                        restored,
                                    )
                                } else {
                                    onSessionVolumeChange(0f)
                                    triggerHud(VaultPlayerHudOverlayKind.VOLUME, "Vault Sound 0%", 0f)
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
                                confirmDeleteInline = false
                                showOverflowMenu = true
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
                                showOverflowMenu = false
                                confirmDeleteInline = false
                            },
                            containerColor = PhotosSurfaceElevated,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Details & Security Info", color = ChromeSilver) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Info, contentDescription = null, tint = NeonCyan)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onShowDetails()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Restore to Device Gallery", color = ChromeSilver) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, tint = PhotosAccentBlue)
                                },
                                onClick = {
                                    showOverflowMenu = false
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
                                        showOverflowMenu = false
                                        confirmDeleteInline = false
                                        onDeleteEntry()
                                    } else {
                                        confirmDeleteInline = true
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
                    onClick = { skipBy(-10_000L) },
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
                        .clickable { togglePlayPause() }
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
                    onClick = { skipBy(10_000L) },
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
                                            playbackSpeed = preset
                                            triggerHud(
                                                VaultPlayerHudOverlayKind.INFO_BADGE,
                                                "Speed ${formatSpeedChip(preset)}",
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
                            IconButton(onClick = { isSpeedBarOpen = false }) {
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
                                isDraggingSeek = true
                                seekDragPosMs = (fraction * durationMs).toLong().coerceIn(0L, durationMs)
                            }
                        },
                        onValueChangeFinished = {
                            if (durationMs > 0L && isDraggingSeek) {
                                player.seekTo(seekDragPosMs)
                                currentPosMs = seekDragPosMs
                            }
                            isDraggingSeek = false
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
                            ) { showRemainingTime = !showRemainingTime }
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
                            onClick = { isSpeedBarOpen = !isSpeedBarOpen },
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
                                aspectMode = next
                                triggerHud(VaultPlayerHudOverlayKind.INFO_BADGE, next.label)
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
                                    resetZoom()
                                } else {
                                    zoomScale = 2.0f
                                    triggerHud(VaultPlayerHudOverlayKind.INFO_BADGE, "2.0x Zoom")
                                }
                            },
                            testTag = "vault_player_zoom_button",
                        )

                        ProControlChip(
                            icon = Icons.Rounded.ScreenRotation,
                            label = if (isLandscapeRotated) "Portrait" else "Flip",
                            active = isLandscapeRotated,
                            onClick = { toggleOrientationFlip() },
                            testTag = "vault_player_rotate_button",
                        )

                        ProControlChip(
                            icon = Icons.Rounded.Flip,
                            label = "Mirror",
                            active = isMirrored,
                            onClick = {
                                isMirrored = !isMirrored
                                triggerHud(
                                    VaultPlayerHudOverlayKind.INFO_BADGE,
                                    if (isMirrored) "Mirrored" else "Normal",
                                )
                            },
                            testTag = "vault_player_mirror_button",
                        )

                        ProControlChip(
                            icon = if (isLoopEnabled) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            label = "Loop",
                            active = isLoopEnabled,
                            onClick = {
                                isLoopEnabled = !isLoopEnabled
                                triggerHud(
                                    VaultPlayerHudOverlayKind.INFO_BADGE,
                                    if (isLoopEnabled) "Loop On" else "Loop Off",
                                )
                            },
                            testTag = "vault_player_loop_button",
                        )

                        ProControlChip(
                            icon = Icons.Rounded.LockOpen,
                            label = "Lock",
                            active = false,
                            onClick = {
                                isScreenLocked = true
                                isControlsVisible = false
                                showUnlockButtonOnLock = true
                            },
                            testTag = "vault_player_lock_button",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProTransportCircleButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp,
) {
    Surface(
        color = AbyssalSurface.copy(alpha = if (enabled) 0.72f else 0.35f),
        shape = CircleShape,
        border = BorderStroke(0.8.dp, if (enabled) GlassStrokeBright else Color.Transparent),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(size)
            .clip(CircleShape)
            .then(
                if (enabled) Modifier.clickable(onClick = onClick) else Modifier,
            ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) ChromeSilver else MutedSlate.copy(alpha = 0.45f),
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun ProControlChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) NeonCyan.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) NeonCyan else ChromeSilver,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.5.sp,
            ),
            color = if (active) NeonCyan else MutedSlate,
            maxLines = 1,
        )
    }
}

private fun formatSpeedChip(speed: Float): String {
    return if ((speed * 100f).roundToInt() % 100 == 0) {
        "${speed.roundToInt()}.0x"
    } else if ((speed * 100f).roundToInt() % 10 == 0) {
        "${(speed * 10f).roundToInt() / 10.0}x"
    } else {
        "${(speed * 100f).roundToInt() / 100.0}x"
    }
}

private tailrec fun Context.findPlayerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findPlayerActivity()
    else -> null
}
