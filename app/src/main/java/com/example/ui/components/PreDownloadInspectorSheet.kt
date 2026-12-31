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

/**
 * Material 3 Pre-Download Inspector & Session-Aware Confirmation ModalBottomSheet.
 * Prevents wrong-video downloads by displaying fresh video metadata, thumbnail preview, duration,
 * resolved URL, Logcat verification details, candidate chooser, and manual URL override BEFORE
 * initiating the Vault download + AES-256 encryption pipeline.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreDownloadInspectorSheet(
    state: VaultInspectorUiState,
    ytDlpBackendUrl: String,
    onSelectCandidate: (Int) -> Unit,
    onReInspectUrl: (String) -> Unit,
    onConfirmDownload: (overrideStreamUrl: String?) -> Unit,
    onSaveYtDlpBackendUrl: (String) -> Unit,
    onCancelOrDismiss: () -> Unit,
    rateLimiterStatus: RateLimiterUiStatus = RateLimiterUiStatus(),
) {
    if (state is VaultInspectorUiState.Idle) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onCancelOrDismiss,
        sheetState = sheetState,
        containerColor = PhotosSurfaceDark,
        contentColor = PhotosTextPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(PhotosOutlineSubtle),
            )
        },
        modifier = Modifier.testTag("pre_download_inspector_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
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
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(PhotosAccentBlueContainer)
                            .border(0.8.dp, PhotosAccentBlue.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = PhotosAccentBlue,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Inspect Video Stream",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = PhotosTextPrimary,
                        )
                        Text(
                            text = "Live preview & stream verification before encrypting to Vault",
                            style = MaterialTheme.typography.labelSmall,
                            color = PhotosTextSecondary,
                        )
                    }
                }
                IconButton(
                    onClick = onCancelOrDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("inspector_close_icon_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close inspector",
                        tint = PhotosTextSecondary,
                    )
                }
            }

            when (state) {
                is VaultInspectorUiState.Inspecting -> {
                    InspectingSection(
                        pageUrl = state.pageUrl,
                        hasActiveVideo = state.snapshot?.activeVideo != null,
                        onCancel = onCancelOrDismiss,
                    )
                }

                is VaultInspectorUiState.PreviewReady -> {
                    PreviewReadySection(
                        metadata = state.metadata,
                        ytDlpBackendUrl = ytDlpBackendUrl,
                        rateLimiterStatus = rateLimiterStatus,
                        onSelectCandidate = onSelectCandidate,
                        onReInspectUrl = onReInspectUrl,
                        onConfirmDownload = onConfirmDownload,
                        onSaveYtDlpBackendUrl = onSaveYtDlpBackendUrl,
                        onCancel = onCancelOrDismiss,
                    )
                }

                is VaultInspectorUiState.Downloading -> {
                    DownloadingSection(
                        state = state,
                        onCancel = onCancelOrDismiss,
                    )
                }

                is VaultInspectorUiState.Completed -> {
                    CompletedSection(
                        title = state.title,
                        onDone = onCancelOrDismiss,
                    )
                }

                is VaultInspectorUiState.Failed -> {
                    ErrorOrDrmSection(
                        isDrm = false,
                        title = "Could Not Inspect Stream",
                        reason = state.reason,
                        initialUrl = state.lastUrlInput,
                        debugDetails = state.debugDetails,
                        rateLimiterStatus = rateLimiterStatus,
                        onRetryUrl = onReInspectUrl,
                        onDismiss = onCancelOrDismiss,
                    )
                }

                is VaultInspectorUiState.UnsupportedOrDrm -> {
                    ErrorOrDrmSection(
                        isDrm = true,
                        title = "DRM / Unsupported Stream",
                        reason = state.reason,
                        initialUrl = state.pageUrl,
                        debugDetails = state.debugDetails,
                        rateLimiterStatus = rateLimiterStatus,
                        onRetryUrl = onReInspectUrl,
                        onDismiss = onCancelOrDismiss,
                    )
                }

                VaultInspectorUiState.Idle -> Unit
            }
        }
    }
}

@Composable
internal fun InspectingSection(
    pageUrl: String,
    hasActiveVideo: Boolean,
    onCancel: () -> Unit,
) {
    Surface(
        color = PhotosSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.8.dp, PhotosAccentBlue.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                color = PhotosAccentBlue,
                strokeWidth = 3.dp,
                modifier = Modifier.size(38.dp),
            )
            Text(
                text = if (hasActiveVideo) {
                    "Analyzing active video stream & session..."
                } else {
                    "Scanning page for playable video streams..."
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = PhotosTextPrimary,
            )
            if (pageUrl.isNotBlank()) {
                Text(
                    text = pageUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = PhotosTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, PhotosOutlineSubtle),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("inspector_cancel_button"),
            ) {
                Text("Cancel", color = PhotosTextPrimary)
            }
        }
    }
}
