package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.SurfaceTexture
import android.net.Uri
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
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
import com.example.ui.theme.NeonCyan
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultEncryptedDataSourceFactory
import com.example.vault.data.VaultFileEntry
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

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

        VaultProPlayerOverlays(
            isBuffering = isBuffering,
            isDraggingSeek = isDraggingSeek,
            isLongPressBoost = isLongPressBoost,
            effectiveSpeed = effectiveSpeed,
            transientHudKind = transientHudKind,
            transientHudText = transientHudText,
            transientHudProgress = transientHudProgress,
            zoomScale = zoomScale,
            isScreenLocked = isScreenLocked,
            isControlsVisible = isControlsVisible,
            showUnlockButtonOnLock = showUnlockButtonOnLock,
            onResetZoom = { resetZoom() },
            onUnlock = {
                isScreenLocked = false
                isControlsVisible = true
            },
            onTriggerHud = { k, t, p -> triggerHud(k, t, p) },
        )

        VaultProPlayerHudBars(
            entry = entry,
            pageIndexLabel = pageIndexLabel,
            noScreenshotEnabled = noScreenshotEnabled,
            sessionVolume = sessionVolume,
            lastNonZeroVolume = lastNonZeroVolume,
            onSessionVolumeChange = onSessionVolumeChange,
            hasPrevious = hasPrevious,
            hasNext = hasNext,
            onPreviousVideo = onPreviousVideo,
            onNextVideo = onNextVideo,
            onRestoreEntry = onRestoreEntry,
            onDeleteEntry = onDeleteEntry,
            onShowDetails = onShowDetails,
            onClose = onClose,
            videoWidth = videoWidth,
            videoHeight = videoHeight,
            aspectMode = aspectMode,
            confirmDeleteInline = confirmDeleteInline,
            currentPosMs = currentPosMs,
            durationMs = durationMs,
            isControlsVisible = isControlsVisible,
            isDraggingSeek = isDraggingSeek,
            isLandscapeRotated = isLandscapeRotated,
            isLoopEnabled = isLoopEnabled,
            isMirrored = isMirrored,
            isPlaying = isPlaying,
            isScreenLocked = isScreenLocked,
            isSpeedBarOpen = isSpeedBarOpen,
            playbackSpeed = playbackSpeed,
            seekDragPosMs = seekDragPosMs,
            showOverflowMenu = showOverflowMenu,
            showRemainingTime = showRemainingTime,
            zoomScale = zoomScale,
            onShowOverflowMenuChange = { showOverflowMenu = it },
            onConfirmDeleteInlineChange = { confirmDeleteInline = it },
            onLockScreen = { isScreenLocked = true },
            onControlsVisibleChange = { isControlsVisible = it },
            onSpeedBarOpenChange = { isSpeedBarOpen = it },
            onPlaybackSpeedChange = { playbackSpeed = it },
            onShowRemainingTimeChange = { showRemainingTime = it },
            onDraggingSeekChange = { isDraggingSeek = it },
            onSeekDragPosMsChange = { seekDragPosMs = it },
            onCurrentPosMsChange = { currentPosMs = it },
            onSeekTo = { player.seekTo(it) },
            onLoopEnabledChange = { isLoopEnabled = it },
            onMirroredChange = { isMirrored = it },
            onAspectModeChange = { aspectMode = it },
            onShowUnlockButtonOnLockChange = { showUnlockButtonOnLock = it },
            onSkipBy = { skipBy(it) },
            onTogglePlayPause = { togglePlayPause() },
            onToggleOrientationFlip = { toggleOrientationFlip() },
            onResetZoom = { resetZoom() },
            onZoomScaleChange = { zoomScale = it },
            onTriggerHud = { k, t, p -> triggerHud(k, t, p) },
        )
    }
}

