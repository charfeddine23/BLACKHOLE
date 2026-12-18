package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.extractor.InstagramUrlHelper
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ChromeSilver
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.GlassStrokeBright
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PlasmaViolet
import com.example.util.formatByteSize
import com.example.vault.instagram.InstagramDownloadUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Material 3 ModalBottomSheet for BlackHole's cookie-free Instagram Reels/Post resolver &
 * Vault downloader:
 * - Accepts shared/pasted/browser URLs, sanitizes via [InstagramUrlHelper]
 * - Displays canonical URL, live 5-second cooldown indicator, and zero-cookie shield
 * - Previews resolved thumbnail, title, duration, and quality before downloading to Vault
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstagramResolverSheet(
    initialUrl: String,
    state: InstagramDownloadUiState,
    cooldownRemainingSec: Int,
    backendBaseUrl: String,
    onResolveUrl: (String) -> Unit,
    onSelectCarouselItem: (Int) -> Unit = {},
    onDownloadToVault: () -> Unit,
    onCancelDownload: () -> Unit,
    onSaveBackendBaseUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var urlInput by remember(initialUrl) { mutableStateOf(initialUrl) }
    var showBackendConfig by remember { mutableStateOf(false) }
    var backendInput by remember(backendBaseUrl) { mutableStateOf(backendBaseUrl) }

    LaunchedEffect(initialUrl) {
        if (initialUrl.isNotBlank()) {
            urlInput = initialUrl
        }
    }

    val liveNormalized = remember(urlInput) {
        InstagramUrlHelper.extractAndNormalizeFromText(urlInput)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0A111D),
        contentColor = ChromeSilver,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(GlassStrokeBright.copy(alpha = 0.35f)),
            )
        },
        modifier = Modifier.testTag("instagram_resolver_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(NeonCyan.copy(alpha = 0.24f), PlasmaViolet.copy(alpha = 0.26f)),
                                ),
                            )
                            .border(0.8.dp, NeonCyan.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Instagram Safe Vault Resolver",
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Instagram Safe Resolver",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ChromeSilver,
                        )
                        Text(
                            text = "Zero Cookies Shared Externally · Smart Vault Resolver",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPulse,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ig_sheet_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Instagram resolver",
                        tint = MutedSlate,
                    )
                }
            }

            // Cooldown & Backend Status Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = if (cooldownRemainingSec > 0) Color(0xFF231B12) else Color(0xFF0E1D23),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        0.75.dp,
                        if (cooldownRemainingSec > 0) AmberWarning.copy(alpha = 0.6f) else EmeraldPulse.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = if (cooldownRemainingSec > 0) AmberWarning else EmeraldPulse,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (cooldownRemainingSec > 0) {
                                "Cooldown: ${cooldownRemainingSec}s"
                            } else {
                                "Ready (5s rate guard)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cooldownRemainingSec > 0) AmberWarning else ChromeSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    onClick = { showBackendConfig = !showBackendConfig },
                    color = Color(0xFF121C2D),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.75.dp, GlassStrokeBright.copy(alpha = 0.32f)),
                    modifier = Modifier.testTag("ig_backend_toggle_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Configure FastAPI server",
                            tint = NeonCyan,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (backendBaseUrl.isBlank()) "Local Mode" else "FastAPI Set",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                        )
                        Icon(
                            imageVector = if (showBackendConfig) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MutedSlate,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            // Collapsible FastAPI Endpoint Config
            AnimatedVisibility(visible = showBackendConfig) {
                Surface(
                    color = Color(0xFF0E1727),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.8.dp, GlassStrokeBright.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "FastAPI yt-dlp Backend Base URL (POST /api/instagram/resolve)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ChromeSilver,
                        )
                        OutlinedTextField(
                            value = backendInput,
                            onValueChange = { backendInput = it },
                            placeholder = { Text("http://10.0.2.2:8000/", color = MutedSlate) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = GlassStrokeBright.copy(alpha = 0.28f),
                                focusedTextColor = ChromeSilver,
                                unfocusedTextColor = ChromeSilver,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ig_backend_url_input"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = {
                                    backendInput = "http://10.0.2.2:8000/"
                                    onSaveBackendBaseUrl("http://10.0.2.2:8000/")
                                },
                            ) {
                                Text("Use Emulator (10.0.2.2:8000)", color = PlasmaViolet, fontSize = 11.sp)
                            }
                            Button(
                                onClick = {
                                    onSaveBackendBaseUrl(backendInput.trim())
                                    showBackendConfig = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonCyan,
                                    contentColor = ObsidianVoid,
                                ),
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text("Save", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // URL Input & Canonical Preview
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text("Instagram Reel / Post / TV Link") },
                placeholder = { Text("https://www.instagram.com/reel/...", color = MutedSlate) },
                singleLine = true,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val pasted = readClipboardText(context)
                            if (!pasted.isNullOrBlank()) {
                                urlInput = pasted
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ig_paste_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = "Paste Instagram link from clipboard",
                            tint = NeonCyan,
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = GlassStrokeBright.copy(alpha = 0.28f),
                    focusedTextColor = ChromeSilver,
                    unfocusedTextColor = ChromeSilver,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ig_url_input"),
            )

            if (!liveNormalized.isNullOrBlank()) {
                Surface(
                    color = Color(0xFF0E1826),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.6.dp, NeonCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Canonical: $liveNormalized",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                        ),
                        color = NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }

            // Resolve Trigger Button (hidden only during active Downloading / SavedToVault)
            if (state !is InstagramDownloadUiState.Downloading &&
                state !is InstagramDownloadUiState.SavedToVault
            ) {
                Button(
                    onClick = { onResolveUrl(urlInput) },
                    enabled = liveNormalized != null &&
                        cooldownRemainingSec == 0 &&
                        state !is InstagramDownloadUiState.Resolving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = ObsidianVoid,
                        disabledContainerColor = Color(0xFF1A2537),
                        disabledContentColor = MutedSlate,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("ig_resolve_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            state is InstagramDownloadUiState.Resolving -> "Resolving Instagram Media..."
                            cooldownRemainingSec > 0 -> "Cooldown Active (${cooldownRemainingSec}s)"
                            else -> "Resolve & Preview Media"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // State-specific UI Body
            when (state) {
                is InstagramDownloadUiState.Idle -> {
                    Text(
                        text = "Tracking parameters (?igsh, ?utm_source) are stripped automatically and zero personal cookies leave your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate,
                    )
                }

                is InstagramDownloadUiState.Resolving -> {
                    Surface(
                        color = Color(0xFF101929),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.8.dp, NeonCyan.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                color = NeonCyan,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(28.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Resolving Instagram media & metadata...",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = ChromeSilver,
                                )
                                Text(
                                    text = state.normalizedUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                is InstagramDownloadUiState.PreviewReady -> {
                    InstagramPreviewCard(
                        preview = state,
                        onSelectCarouselItem = onSelectCarouselItem,
                        onDownloadToVault = onDownloadToVault,
                    )
                }

                is InstagramDownloadUiState.Downloading -> {
                    Surface(
                        color = Color(0xFF101929),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.9.dp, NeonCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Downloading & Encrypting into Vault...",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ChromeSilver,
                            )
                            Text(
                                text = state.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            LinearProgressIndicator(
                                progress = { state.progress.coerceIn(0f, 1f) },
                                color = EmeraldPulse,
                                trackColor = Color(0xFF1B273A),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${(state.progress * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPulse,
                                )
                                val sizeLabel = if (state.totalBytes > 0L) {
                                    "${formatByteSize(state.bytesDownloaded)} / ${formatByteSize(state.totalBytes)}"
                                } else {
                                    formatByteSize(state.bytesDownloaded)
                                }
                                Text(
                                    text = sizeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSlate,
                                )
                            }
                            OutlinedButton(
                                onClick = onCancelDownload,
                                border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("ig_cancel_download_button"),
                            ) {
                                Text("Cancel", color = CrimsonAlert)
                            }
                        }
                    }
                }

                is InstagramDownloadUiState.SavedToVault -> {
                    Surface(
                        color = Color(0xFF0E231E),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, EmeraldPulse.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Saved to encrypted Vault",
                                tint = EmeraldPulse,
                                modifier = Modifier.size(34.dp),
                            )
                            Text(
                                text = "Saved & Encrypted in BlackHole Vault",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ChromeSilver,
                            )
                            Text(
                                text = state.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldPulse,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPulse,
                                    contentColor = ObsidianVoid,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("ig_saved_done_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Done", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                is InstagramDownloadUiState.Error -> {
                    Surface(
                        color = Color(0xFF1D1119),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.9.dp, CrimsonAlert.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = CrimsonAlert,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = state.httpCode?.let { "Error (HTTP $it)" } ?: "Resolution Error",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CrimsonAlert,
                                )
                            }
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = ChromeSilver,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstagramPreviewCard(
    preview: InstagramDownloadUiState.PreviewReady,
    onSelectCarouselItem: (Int) -> Unit,
    onDownloadToVault: () -> Unit,
) {
    val cacheKey = remember(preview.thumbnailUrl, preview.streamUrl) {
        "${preview.thumbnailUrl.orEmpty()}|${preview.streamUrl}"
    }
    val thumbBitmap by produceState<ImageBitmap?>(
        initialValue = candidateThumbCache.get(cacheKey),
        key1 = cacheKey,
    ) {
        if (value != null) return@produceState
        val loaded = withContext(Dispatchers.IO) {
            loadCandidatePreviewBitmap(
                thumbnailUrl = preview.thumbnailUrl,
                streamUrl = preview.streamUrl,
                headers = mapOf("Referer" to "https://www.instagram.com/"),
            )
        }
        if (loaded != null) {
            candidateThumbCache.put(cacheKey, loaded)
            value = loaded
        }
    }

    Surface(
        color = Color(0xFF101929),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.9.dp, NeonCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 88.dp, height = 112.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A111C))
                        .border(0.75.dp, GlassStrokeBright.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (thumbBitmap != null) {
                        Image(
                            bitmap = thumbBitmap!!,
                            contentDescription = "Instagram video thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = if (preview.isImage) Icons.Rounded.Photo else Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = NeonCyan.copy(alpha = 0.65f),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    if (preview.durationSeconds > 0.0) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp),
                        ) {
                            Text(
                                text = formatIgDuration(preview.durationSeconds),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = preview.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = ChromeSilver,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            color = NeonCyan.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = preview.qualityLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        Surface(
                            color = EmeraldPulse.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = when {
                                    preview.isImage -> "PHOTO"
                                    preview.isHls -> "HLS → MP4"
                                    else -> "MP4"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPulse,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Text(
                        text = preview.sourceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (preview.carouselItems.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    preview.carouselItems.forEachIndexed { idx, item ->
                        val isSelected = idx == preview.selectedCarouselIndex
                        Surface(
                            color = if (isSelected) NeonCyan.copy(alpha = 0.18f) else Color(0xFF0A1220),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) NeonCyan else GlassStrokeBright.copy(alpha = 0.25f),
                            ),
                            modifier = Modifier
                                .clickable { onSelectCarouselItem(idx) }
                                .testTag("ig_carousel_item_$idx"),
                        ) {
                            Text(
                                text = "${if (item.isImage) "Photo" else "Clip"} ${idx + 1} · ${item.qualityLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (isSelected) NeonCyan else ChromeSilver,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onDownloadToVault,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPulse,
                    contentColor = ObsidianVoid,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("ig_download_to_vault_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Download & Save to Vault", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun readClipboardText(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = cm.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
}

private fun formatIgDuration(seconds: Double): String {
    val total = seconds.roundToInt().coerceAtLeast(0)
    val mins = total / 60
    val secs = total % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
