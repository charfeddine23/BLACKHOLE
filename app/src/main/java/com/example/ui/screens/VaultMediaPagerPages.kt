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

@Composable
internal fun VaultPagerActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = PhotosTextPrimary,
        )
    }
}

@Composable
internal fun VaultDetailRow(label: String, value: String) {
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

@Composable
internal fun VaultPagerPhotoPage(
    entry: VaultFileEntry,
    cipher: VaultCipher,
    onScaleChanged: (Float) -> Unit,
    onToggleChrome: () -> Unit,
    onDismissBySwipeDown: () -> Unit,
    onOpenDetailsBySwipeUp: () -> Unit,
) {
    val photoState by produceState<VaultPagerPhotoState>(
        initialValue = VaultPagerPhotoState.Loading,
        entry.uriString,
        entry.localFilePath,
    ) {
        val decoded = withContext(Dispatchers.IO) {
            decodeFullScreenPhotoBitmap(cipher, entry, maxDim = 2560)
        }
        value = if (decoded != null) {
            VaultPagerPhotoState.Loaded(decoded)
        } else {
            VaultPagerPhotoState.Error
        }
    }

    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 140.dp.toPx() }
    val detailsThresholdPx = with(density) { 95.dp.toPx() }

    var scale by remember(entry.uriString) { mutableFloatStateOf(1f) }
    var offsetX by remember(entry.uriString) { mutableFloatStateOf(0f) }
    var offsetY by remember(entry.uriString) { mutableFloatStateOf(0f) }
    var verticalSwipeY by remember(entry.uriString) { mutableFloatStateOf(0f) }

    val animatedDragY by animateFloatAsState(
        targetValue = verticalSwipeY,
        label = "pager_vertical_drag",
    )

    val updateScale: (Float) -> Unit = { next ->
        scale = next
        onScaleChanged(next)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(entry.uriString) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            updateScale(1f)
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            updateScale(2.5f)
                        }
                    },
                )
            }
            .pointerInput(entry.uriString) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var verticalDragLocked = false
                    var accumulatedVertical = 0f
                    var accumulatedHorizontal = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount == 0) {
                            if (verticalDragLocked) {
                                if (verticalSwipeY > dismissThresholdPx) {
                                    onDismissBySwipeDown()
                                } else if (verticalSwipeY < -detailsThresholdPx) {
                                    verticalSwipeY = 0f
                                    onOpenDetailsBySwipeUp()
                                } else {
                                    verticalSwipeY = 0f
                                }
                            }
                            break
                        }

                        if (pressedCount >= 2) {
                            verticalDragLocked = false
                            verticalSwipeY = 0f
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                            updateScale(nextScale)
                            if (nextScale > 1.02f) {
                                offsetX += panChange.x
                                offsetY += panChange.y
                            } else {
                                offsetX = 0f
                                offsetY = 0f
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (scale > 1.02f) {
                            val panChange = event.calculatePan()
                            if (panChange.x != 0f || panChange.y != 0f) {
                                offsetX += panChange.x
                                offsetY += panChange.y
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } else {
                            val change = event.changes.firstOrNull() ?: continue
                            val delta = change.position - change.previousPosition
                            if (!verticalDragLocked) {
                                accumulatedVertical += delta.y
                                accumulatedHorizontal += delta.x
                                val totalV = abs(accumulatedVertical)
                                val totalH = abs(accumulatedHorizontal)
                                if (totalV > viewConfiguration.touchSlop && totalV > totalH * 1.2f) {
                                    verticalDragLocked = true
                                }
                            }
                            if (verticalDragLocked && delta.y != 0f) {
                                verticalSwipeY = (verticalSwipeY + delta.y).coerceIn(-220f, 520f)
                                change.consume()
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        when (val state = photoState) {
            VaultPagerPhotoState.Loading -> {
                CircularProgressIndicator(
                    color = PhotosAccentBlue,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(38.dp),
                )
            }
            is VaultPagerPhotoState.Loaded -> {
                val dragAlpha = (1f - (abs(animatedDragY) / 900f)).coerceIn(0.35f, 1f)
                Image(
                    bitmap = state.bitmap,
                    contentDescription = entry.displayTitle,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .offset { IntOffset(0, animatedDragY.roundToInt()) }
                        .alpha(dragAlpha)
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY,
                        ),
                )
            }
            VaultPagerPhotoState.Error -> {
                Text(
                    text = "Unable to decrypt photo for preview. Please verify file integrity.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PhotosTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
    }
}

internal fun decodeFullScreenPhotoBitmap(
    cipher: VaultCipher,
    entry: VaultFileEntry,
    maxDim: Int,
): ImageBitmap? {
    val localFile = entry.localFilePath?.let(::File)?.takeIf { it.exists() }
    val uri = Uri.parse(entry.uriString)
    fun openStream() = if (localFile != null) {
        cipher.openDecryptedInputStream(localFile)
    } else {
        cipher.openDecryptedInputStream(uri)
    }

    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream().use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val longest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (longest / sampleSize > maxDim && sampleSize < 32) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        openStream().use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
        }
    }.getOrNull()
}
