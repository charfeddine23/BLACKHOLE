package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ChromeSilver
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.GlassStrokeBright
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosBgDark
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.ui.theme.PlasmaViolet
import com.example.util.formatByteSize
import com.example.util.formatTransferSpeed
import com.example.vault.browser.InspectedStreamMetadata
import com.example.vault.browser.RateLimiterUiStatus
import com.example.vault.browser.VaultInspectorUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun PreviewReadySection(
    metadata: InspectedStreamMetadata,
    ytDlpBackendUrl: String,
    rateLimiterStatus: RateLimiterUiStatus,
    onSelectCandidate: (Int) -> Unit,
    onReInspectUrl: (String) -> Unit,
    onConfirmDownload: (overrideStreamUrl: String?) -> Unit,
    onSaveYtDlpBackendUrl: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var editableUrl by remember(metadata.resolvedStreamUrl, metadata.selectedCandidateIndex) {
        mutableStateOf(metadata.resolvedStreamUrl)
    }
    var showDiagnostics by remember { mutableStateOf(false) }
    var backendInput by remember(ytDlpBackendUrl) { mutableStateOf(ytDlpBackendUrl) }

    LaunchedEffect(metadata.resolvedStreamUrl) {
        editableUrl = metadata.resolvedStreamUrl
    }

    val selectedCandidate = metadata.selectedCandidate
    val previewHeaders = (selectedCandidate?.stream?.headers ?: mapOf("Referer" to metadata.referer))
        .filterKeys { !it.equals("Cookie", ignoreCase = true) }
    val heroCacheKey = remember(metadata.thumbnailUrl, metadata.resolvedStreamUrl) {
        "${metadata.thumbnailUrl.orEmpty()}|${metadata.resolvedStreamUrl}"
    }
    val heroBitmap by produceState<ImageBitmap?>(
        initialValue = candidateThumbCache.get(heroCacheKey),
        key1 = heroCacheKey,
    ) {
        if (value != null) return@produceState
        val loaded = withContext(Dispatchers.IO) {
            loadCandidatePreviewBitmap(
                thumbnailUrl = metadata.thumbnailUrl,
                streamUrl = metadata.resolvedStreamUrl,
                headers = previewHeaders,
            )
        }
        if (loaded != null) {
            candidateThumbCache.put(heroCacheKey, loaded)
            value = loaded
        }
    }

    // 1. Hero Video Thumbnail & Metadata Card
    Surface(
        color = Color(0xFF101929),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.9.dp, EmeraldPulse.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF070D17), Color(0xFF14213A)),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (heroBitmap != null) {
                    Image(
                        bitmap = heroBitmap!!,
                        contentDescription = metadata.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x33050912), Color.Transparent, Color(0xBB050912)),
                                ),
                            ),
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(NeonCyan.copy(alpha = 0.16f))
                                .border(1.dp, NeonCyan.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            text = "Selected Stream Preview",
                            style = MaterialTheme.typography.labelSmall,
                            color = PhotosTextSecondary,
                        )
                    }
                }

                // Top-start Quality & Format pill
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (metadata.qualityLabel.isNotBlank()) {
                        Surface(
                            color = ObsidianVoid.copy(alpha = 0.86f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.7.dp, NeonCyan.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = metadata.qualityLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Surface(
                        color = ObsidianVoid.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = if (selectedCandidate?.stream?.isHls == true) "HLS" else "MP4",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ChromeSilver,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                // Bottom-end Duration badge
                if (metadata.durationSeconds > 0.5) {
                    Surface(
                        color = ObsidianVoid.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = formatDurationSeconds(metadata.durationSeconds),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ChromeSilver,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = metadata.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = ChromeSilver,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = EmeraldPulse.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = EmeraldPulse,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "Isolated Cookie-Free Session · Clean URL",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = EmeraldPulse,
                            )
                        }
                    }
                    if (selectedCandidate?.stream?.estimatedBytes ?: 0L > 0L) {
                        Text(
                            text = formatByteSize(selectedCandidate!!.stream.estimatedBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = PhotosAccentBlue,
                        )
                    }
                }
                Text(
                    text = "Page: ${metadata.pageUrl}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = PhotosTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    // 2. Detected Candidate Stream Picker (when >1 links exist, or clear active selector)
    if (metadata.candidates.size > 1) {
        Text(
            text = "Detected Streams (${metadata.candidates.size}) — Pick Video:",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = PhotosAccentBlue,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PhotosBgDark)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            metadata.candidates.forEachIndexed { idx, cand ->
                val isSelected = idx == metadata.selectedCandidateIndex
                Surface(
                    color = if (isSelected) PhotosAccentBlueContainer else PhotosSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.3.dp else 0.75.dp,
                        color = if (isSelected) EmeraldPulse else PhotosOutlineSubtle,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectCandidate(idx) }
                        .testTag("inspector_candidate_item_$idx"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CandidateVideoThumbnail(candidate = cand, index = idx + 1)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = cand.stream.title.ifBlank { "Video Stream #${idx + 1}" },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = PhotosTextPrimary,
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
                                text = buildString {
                                    append(cand.stream.qualityLabel)
                                    append(" · ")
                                    append(if (cand.stream.isHls) "HLS" else "MP4")
                                    if (cand.durationSeconds > 0.5) {
                                        append(" · ")
                                        append(formatDurationSeconds(cand.durationSeconds))
                                    }
                                    if (cand.stream.estimatedBytes > 0L) {
                                        append(" · ")
                                        append(formatByteSize(cand.stream.estimatedBytes))
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = PhotosAccentBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = cand.matchReason,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = PhotosTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = EmeraldPulse,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // 3. Editable Stream / Page URL Override
    OutlinedTextField(
        value = editableUrl,
        onValueChange = { editableUrl = it },
        label = { Text("Stream or Page URL (edit or paste direct link)") },
        singleLine = true,
        trailingIcon = {
            IconButton(
                onClick = { onReInspectUrl(editableUrl) },
                enabled = rateLimiterStatus.canStartRequest,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("inspector_reinspect_button"),
            ) {
                if (rateLimiterStatus.remainingCooldownSeconds > 0) {
                    Text(
                        text = "${rateLimiterStatus.remainingCooldownSeconds}s",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PhotosTextSecondary,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Re-inspect URL",
                        tint = PhotosAccentBlue,
                    )
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PhotosAccentBlue,
            unfocusedBorderColor = PhotosOutlineSubtle,
            focusedTextColor = PhotosTextPrimary,
            unfocusedTextColor = PhotosTextPrimary,
            focusedLabelColor = PhotosAccentBlue,
            unfocusedLabelColor = PhotosTextSecondary,
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inspector_url_override_input"),
    )

    // 4. Collapsible Verification Trace & yt-dlp Retrofit Backend Config
    Surface(
        color = PhotosSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.6.dp, PhotosOutlineSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { showDiagnostics = !showDiagnostics }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Verification Diagnostics & yt-dlp Server",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = PhotosTextSecondary,
                )
                Icon(
                    imageVector = if (showDiagnostics) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = PhotosTextSecondary,
                )
            }
            AnimatedVisibility(visible = showDiagnostics) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (metadata.debugTrace.isNotBlank()) {
                        Text(
                            text = metadata.debugTrace,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                            ),
                            color = PhotosAccentBlue.copy(alpha = 0.9f),
                        )
                    }
                    OutlinedTextField(
                        value = backendInput,
                        onValueChange = { backendInput = it },
                        label = { Text("Optional yt-dlp Server (Retrofit Base URL)") },
                        placeholder = { Text("https://extractor.example.com/") },
                        singleLine = true,
                        trailingIcon = {
                            TextButton(
                                onClick = {
                                    onSaveYtDlpBackendUrl(backendInput)
                                    onReInspectUrl(metadata.pageUrl)
                                },
                            ) {
                                Text("Save", color = EmeraldPulse)
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PlasmaViolet,
                            unfocusedBorderColor = PhotosOutlineSubtle,
                            focusedTextColor = PhotosTextPrimary,
                            unfocusedTextColor = PhotosTextPrimary,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inspector_ytdlp_backend_input"),
                    )
                }
            }
        }
    }

    // 5. Explicit Confirm & Cancel Actions
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedButton(
            onClick = onCancel,
            border = BorderStroke(1.dp, PhotosOutlineSubtle),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .weight(0.38f)
                .height(50.dp)
                .testTag("inspector_cancel_button"),
        ) {
            Text(
                text = "Cancel",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = PhotosTextPrimary,
            )
        }
        Button(
            onClick = { onConfirmDownload(editableUrl) },
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldPulse,
                contentColor = ObsidianVoid,
            ),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .weight(0.62f)
                .height(50.dp)
                .testTag("inspector_confirm_download_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.ArrowDownward,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Download to Vault",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}
