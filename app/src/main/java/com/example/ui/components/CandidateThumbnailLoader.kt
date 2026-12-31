package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.Base64
import android.util.LruCache
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ChromeSilver
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.GlassStrokeBright
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PlasmaViolet
import com.example.util.formatByteSize
import com.example.util.formatTransferSpeed
import com.example.vault.browser.RateLimiterUiStatus
import com.example.vault.browser.ResolvedMediaCandidate
import com.example.vault.browser.VideoElementTelemetry
import com.example.vault.data.VaultBrowserDownloadPhase
import com.example.vault.data.VaultBrowserDownloadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

internal val candidateThumbCache = object : LruCache<String, ImageBitmap>(36) {}

@Composable
internal fun CandidateVideoThumbnail(
    candidate: ResolvedMediaCandidate,
    index: Int,
) {
    val cacheKey = remember(candidate.stream.streamUrl, candidate.thumbnailUrl) {
        "${candidate.thumbnailUrl.orEmpty()}|${candidate.stream.streamUrl}"
    }
    val thumbnail by produceState<ImageBitmap?>(
        initialValue = candidateThumbCache.get(cacheKey),
        key1 = cacheKey,
    ) {
        if (value != null) return@produceState
        val loaded = withContext(Dispatchers.IO) {
            loadCandidatePreviewBitmap(
                thumbnailUrl = candidate.thumbnailUrl,
                streamUrl = candidate.stream.streamUrl,
                headers = candidate.stream.headers,
            )
        }
        if (loaded != null) {
            candidateThumbCache.put(cacheKey, loaded)
            value = loaded
        }
    }

    val accent = if (candidate.isActiveVideoMatch) EmeraldPulse else NeonCyan

    Box(
        modifier = Modifier
            .width(96.dp)
            .height(60.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0A1322),
                        Color(0xFF142138),
                    ),
                ),
            )
            .border(
                width = 0.85.dp,
                color = if (candidate.isActiveVideoMatch) accent.copy(alpha = 0.65f) else GlassStrokeBright.copy(alpha = 0.25f),
                shape = RoundedCornerShape(10.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (thumbnail != null) {
            Image(
                bitmap = thumbnail!!,
                contentDescription = candidate.stream.title.ifBlank { "Video preview #$index" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Subtle bottom gradient vignette so quality badge remains crisp over bright frames
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x88050A14),
                            ),
                        ),
                    ),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.9f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Top-start index badge
        Surface(
            color = ObsidianVoid.copy(alpha = 0.82f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(4.dp),
        ) {
            Text(
                text = "$index",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }

        // Bottom-end resolution badge
        if (candidate.stream.qualityLabel.isNotBlank()) {
            Surface(
                color = ObsidianVoid.copy(alpha = 0.82f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp),
            ) {
                Text(
                    text = candidate.stream.qualityLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = ChromeSilver,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
    }
}

internal suspend fun loadCandidatePreviewBitmap(
    thumbnailUrl: String?,
    streamUrl: String,
    headers: Map<String, String>,
): ImageBitmap? {
    // 1. Decode inline canvas-captured data URI if present
    if (!thumbnailUrl.isNullOrBlank() && thumbnailUrl.startsWith("data:image/", ignoreCase = true)) {
        val base64Part = thumbnailUrl.substringAfter("base64,", "")
        if (base64Part.isNotBlank()) {
            runCatching {
                val decoded = Base64.decode(base64Part, Base64.DEFAULT)
                val bmp = BitmapFactory.decodeByteArray(decoded, 0, decoded.size)
                if (bmp != null) return bmp.asImageBitmap()
            }
        }
    }

    // 2. Fetch remote poster / YouTube / og:image thumbnail using session headers
    if (!thumbnailUrl.isNullOrBlank() &&
        (thumbnailUrl.startsWith("http://", ignoreCase = true) || thumbnailUrl.startsWith("https://", ignoreCase = true))
    ) {
        val fetched = withTimeoutOrNull(3800L) {
            runCatching {
                val conn = (URL(thumbnailUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3000
                    readTimeout = 3500
                    instanceFollowRedirects = true
                    headers.forEach { (k, v) ->
                        if (k.isNotBlank() && v.isNotBlank()) setRequestProperty(k, v)
                    }
                    if (!headers.keys.any { it.equals("User-Agent", ignoreCase = true) }) {
                        setRequestProperty(
                            "User-Agent",
                            com.example.vault.browser.SafeWebViewConfig.STANDARD_ANDROID_CHROME_USER_AGENT,
                        )
                    }
                }
                try {
                    val cType = conn.contentType.orEmpty().lowercase()
                    if (conn.responseCode in 200..299 && !cType.startsWith("video/") && !cType.startsWith("text/html")) {
                        val bytes = conn.inputStream.use { input ->
                            val out = java.io.ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            var total = 0
                            while (total < 2 * 1024 * 1024) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                                total += read
                            }
                            out.toByteArray()
                        }
                        if (bytes.isNotEmpty()) {
                            decodeSampledBitmap(bytes, targetWidth = 280)?.asImageBitmap()
                        } else {
                            null
                        }
                    } else {
                        null
                    }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
        if (fetched != null) return fetched
    }

    // 3. Extract a real preview frame directly from the video stream (.mp4 / .m3u8) with cookies & referer
    if (streamUrl.startsWith("http://", ignoreCase = true) || streamUrl.startsWith("https://", ignoreCase = true)) {
        return withTimeoutOrNull(4500L) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(streamUrl, headers)
                val frame = retriever.getFrameAtTime(600_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
                frame?.let { scaleDownBitmap(it, maxDim = 280).asImageBitmap() }
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
    return null
}

internal fun decodeSampledBitmap(bytes: ByteArray, targetWidth: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    if (bounds.outWidth > targetWidth * 2) {
        val halfW = bounds.outWidth / 2
        while (halfW / sample >= targetWidth) {
            sample *= 2
        }
    }
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.let {
        scaleDownBitmap(it, targetWidth)
    }
}

internal fun scaleDownBitmap(source: Bitmap, maxDim: Int): Bitmap {
    val w = source.width
    val h = source.height
    if (w <= maxDim && h <= maxDim) return source
    val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
    val nw = (w * scale).roundToInt().coerceAtLeast(1)
    val nh = (h * scale).roundToInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(source, nw, nh, true)
    if (scaled !== source) {
        source.recycle()
    }
    return scaled
}
