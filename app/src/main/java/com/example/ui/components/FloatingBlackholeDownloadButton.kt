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

/**
 * Floating, draggable Blackhole download sphere overlaid on top of the Vault Private Browser.
 * Tapping it captures the active playing video from the web page in highest quality and stores it
 * directly encrypted (AES-256) inside the Vault Videos folder.
 */
@Composable
fun FloatingBlackholeDownloadOverlay(
    downloadState: VaultBrowserDownloadState,
    sniffedCandidatesCount: Int,
    isPageActive: Boolean,
    onTapBlackhole: () -> Unit,
    onCancelDownload: () -> Unit,
    onDismissStatus: () -> Unit,
    modifier: Modifier = Modifier,
    activeDetectedVideo: VideoElementTelemetry? = null,
    rateLimiterStatus: RateLimiterUiStatus = RateLimiterUiStatus(),
    onSelectCandidate: (ResolvedMediaCandidate) -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val buttonSizeDp = 56.dp

    val smoothProgress by animateFloatAsState(
        targetValue = downloadState.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220, easing = LinearEasing),
        label = "floating_bh_progress",
    )

    val primaryGlow = when (downloadState.phase) {
        VaultBrowserDownloadPhase.COMPLETED -> EmeraldPulse
        VaultBrowserDownloadPhase.ERROR -> CrimsonAlert
        VaultBrowserDownloadPhase.CANDIDATE_PICKER -> PlasmaViolet
        VaultBrowserDownloadPhase.INSPECTING,
        VaultBrowserDownloadPhase.EXTRACTING,
        VaultBrowserDownloadPhase.DOWNLOADING,
        VaultBrowserDownloadPhase.MERGING,
        VaultBrowserDownloadPhase.ENCRYPTING,
        -> NeonCyan
        VaultBrowserDownloadPhase.IDLE -> when {
            activeDetectedVideo != null && !activeDetectedVideo.isLikelyAd -> EmeraldPulse
            sniffedCandidatesCount > 0 || isPageActive -> NeonCyan
            else -> ElectricBlue
        }
    }

    Box(modifier = modifier.fillMaxSize()) {

        // Active detected <video> telemetry indicator when idle on a live page
        val showActiveVideoBadge = downloadState.phase == VaultBrowserDownloadPhase.IDLE &&
            isPageActive &&
            activeDetectedVideo != null &&
            !activeDetectedVideo.isLikelyAd
        AnimatedVisibility(
            visible = showActiveVideoBadge,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            val video = activeDetectedVideo
            if (video != null) {
                Surface(
                    color = Color(0xFF0A111D).copy(alpha = 0.88f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.75.dp, EmeraldPulse.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("vault_browser_active_video_indicator"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (!video.paused && video.isAdvancing) EmeraldPulse else NeonCyan),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val resPart = video.resolutionLabel.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                        val modePart = when {
                            video.isBlobOrMediaSource -> " · MSE/HLS"
                            !video.paused && video.isAdvancing -> " · Playing"
                            else -> ""
                        }
                        Text(
                            text = "Active Video$resPart$modePart",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = ChromeSilver,
                        )
                    }
                }
            }
        }

        // Top compact telemetry pill OR CandidatePicker whenever resolving/downloading/reporting status
        AnimatedVisibility(
            visible = downloadState.phase != VaultBrowserDownloadPhase.IDLE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Surface(
                color = Color(0xFF0A111D).copy(alpha = 0.94f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(0.9.dp, primaryGlow.copy(alpha = 0.55f)),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_browser_download_status_pill"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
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
                            Icon(
                                imageVector = if (downloadState.phase == VaultBrowserDownloadPhase.COMPLETED) {
                                    Icons.Rounded.Lock
                                } else {
                                    Icons.Rounded.ArrowDownward
                                },
                                contentDescription = null,
                                tint = primaryGlow,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = downloadState.message
                                    ?: downloadState.title.ifBlank { "Video Vault" },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ChromeSilver,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        if (downloadState.isActive) {
                            val pctText = "${(smoothProgress * 100f).roundToInt()}%"
                            val speedText = if (downloadState.speedBytesPerSec > 0L) {
                                " · ${formatTransferSpeed(downloadState.speedBytesPerSec)}"
                            } else {
                                ""
                            }
                            Text(
                                text = "$pctText$speedText",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = NeonCyan,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(CrimsonAlert.copy(alpha = 0.16f))
                                    .clickable { onCancelDownload() }
                                    .testTag("vault_browser_cancel_download_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel download",
                                    tint = CrimsonAlert,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .clickable { onDismissStatus() }
                                    .testTag("vault_browser_dismiss_download_status"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss alert",
                                    tint = MutedSlate,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }

                    if (downloadState.phase == VaultBrowserDownloadPhase.CANDIDATE_PICKER &&
                        downloadState.pickerCandidates.isNotEmpty()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 390.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            downloadState.pickerCandidates.forEachIndexed { idx, cand ->
                                val cleanUrlPreview = cand.stream.streamUrl
                                    .substringAfter("://")
                                    .take(52)
                                val sizePart = if (cand.stream.estimatedBytes > 0L) {
                                    " · ${formatByteSize(cand.stream.estimatedBytes)}"
                                } else {
                                    ""
                                }
                                Surface(
                                    color = if (cand.isActiveVideoMatch) Color(0xFF10242B) else Color(0xFF121C2E),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (cand.isActiveVideoMatch) 1.dp else 0.75.dp,
                                        color = if (cand.isActiveVideoMatch) {
                                            EmeraldPulse.copy(alpha = 0.68f)
                                        } else {
                                            NeonCyan.copy(alpha = 0.34f)
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectCandidate(cand) }
                                        .testTag("vault_browser_candidate_pick_$idx"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 9.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        CandidateVideoThumbnail(
                                            candidate = cand,
                                            index = idx + 1,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = cand.stream.title.ifBlank { "Video Stream #${idx + 1}" },
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = ChromeSilver,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (cand.isActiveVideoMatch) {
                                                    Surface(
                                                        color = EmeraldPulse.copy(alpha = 0.18f),
                                                        shape = RoundedCornerShape(50),
                                                    ) {
                                                        Text(
                                                            text = "Active",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                            ),
                                                            color = EmeraldPulse,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "${cand.stream.qualityLabel} · ${if (cand.stream.isHls) "HLS" else "MP4"}$sizePart · ${cand.matchReason}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = NeonCyan,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = cleanUrlPreview,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                                color = MutedSlate,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(EmeraldPulse.copy(alpha = 0.14f))
                                                .border(0.75.dp, EmeraldPulse.copy(alpha = 0.45f), CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowDownward,
                                                contentDescription = "Download this stream",
                                                tint = EmeraldPulse,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (downloadState.isActive) {
                        LinearProgressIndicator(
                            progress = { smoothProgress.coerceAtLeast(0.05f) },
                            color = primaryGlow,
                            trackColor = GlassStrokeBright.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                        )
                    }
                }
            }
        }

        // Fixed Bottom-Left Download Button (no floating drag, no orbiting blue ring)
        Surface(
            color = Color(0xEE0B121F),
            shape = CircleShape,
            border = BorderStroke(
                width = 1.dp,
                color = GlassStrokeBright.copy(alpha = 0.28f),
            ),
            shadowElevation = 8.dp,
            modifier = Modifier
                .align(AbsoluteAlignment.BottomLeft)
                .absolutePadding(left = 14.dp, bottom = 14.dp)
                .minimumInteractiveComponentSize()
                .size(buttonSizeDp)
                .clip(CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (downloadState.isActive) {
                        onCancelDownload()
                    } else {
                        onTapBlackhole()
                    }
                }
                .semantics {
                    contentDescription = "Save video to Vault"
                }
                .testTag("floating_blackhole_download_button"),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                if (downloadState.isActive) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val inset = 3.dp.toPx()
                        val dim = size.minDimension - inset * 2f
                        drawArc(
                            color = primaryGlow,
                            startAngle = -90f,
                            sweepAngle = (smoothProgress.coerceAtLeast(0.06f)) * 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(dim, dim),
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }

                // Center Glyph inside Download button
                AnimatedContent(
                    targetState = downloadState.phase,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "floating_bh_center_icon",
                ) { phase ->
                    when (phase) {
                        VaultBrowserDownloadPhase.COMPLETED -> {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Download complete",
                                tint = EmeraldPulse,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        VaultBrowserDownloadPhase.INSPECTING,
                        VaultBrowserDownloadPhase.EXTRACTING,
                        VaultBrowserDownloadPhase.DOWNLOADING,
                        VaultBrowserDownloadPhase.MERGING,
                        VaultBrowserDownloadPhase.ENCRYPTING,
                        -> {
                            val pctLabel = if (phase == VaultBrowserDownloadPhase.INSPECTING) {
                                "•••"
                            } else {
                                "${(smoothProgress * 100f).roundToInt()}%"
                            }
                            Text(
                                text = pctLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = ChromeSilver,
                            )
                        }
                        else -> {
                            if (rateLimiterStatus.remainingCooldownSeconds > 0 && !downloadState.isActive) {
                                Text(
                                    text = "${rateLimiterStatus.remainingCooldownSeconds}s",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (rateLimiterStatus.isBackoffActive) CrimsonAlert else NeonCyan,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Save video to Vault",
                                    tint = primaryGlow,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                        }
                    }
                }

                // Small detected media counter badge if streams detected on page
                if (sniffedCandidatesCount > 0 && downloadState.phase == VaultBrowserDownloadPhase.IDLE) {
                    Surface(
                        color = EmeraldPulse,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size(17.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = sniffedCandidatesCount.coerceAtMost(9).toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = ObsidianVoid,
                            )
                        }
                    }
                }
            }
        }
    }
}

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

private fun decodeSampledBitmap(bytes: ByteArray, targetWidth: Int): Bitmap? {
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

private fun scaleDownBitmap(source: Bitmap, maxDim: Int): Bitmap {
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
