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

internal enum class VaultVideoAspectMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    STRETCH("Stretch"),
}

internal enum class VaultPlayerHudOverlayKind {
    VOLUME,
    BRIGHTNESS,
    SEEK_SKIP,
    INFO_BADGE,
}

internal val PLAYER_SPEED_PRESETS = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f)

internal val TopHudScrim = Brush.verticalGradient(
    colors = listOf(
        Color(0xE605070B),
        Color(0x8805070B),
        Color.Transparent,
    ),
)

internal val BottomHudScrim = Brush.verticalGradient(
    colors = listOf(
        Color.Transparent,
        Color(0x9905070B),
        Color(0xF005070B),
    ),
)

@Composable
internal fun BoxScope.VaultProPlayerOverlays(
    isBuffering: Boolean,
    isDraggingSeek: Boolean,
    isLongPressBoost: Boolean,
    effectiveSpeed: Float,
    transientHudKind: VaultPlayerHudOverlayKind?,
    transientHudText: String,
    transientHudProgress: Float,
    zoomScale: Float,
    isScreenLocked: Boolean,
    isControlsVisible: Boolean,
    showUnlockButtonOnLock: Boolean,
    onResetZoom: () -> Unit,
    onUnlock: () -> Unit,
    onTriggerHud: (VaultPlayerHudOverlayKind, String, Float) -> Unit,
) {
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
                    .clickable { onResetZoom() },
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
                        onUnlock()
                        onTriggerHud(VaultPlayerHudOverlayKind.INFO_BADGE, "Unlocked", 0f)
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

}

@Composable
internal fun ProTransportCircleButton(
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
internal fun ProControlChip(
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

internal fun formatSpeedChip(speed: Float): String {
    return if ((speed * 100f).roundToInt() % 100 == 0) {
        "${speed.roundToInt()}.0x"
    } else if ((speed * 100f).roundToInt() % 10 == 0) {
        "${(speed * 10f).roundToInt() / 10.0}x"
    } else {
        "${(speed * 100f).roundToInt() / 100.0}x"
    }
}

internal tailrec fun Context.findPlayerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findPlayerActivity()
    else -> null
}
