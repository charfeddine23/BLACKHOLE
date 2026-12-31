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
internal fun DownloadingSection(
    state: VaultInspectorUiState.Downloading,
    onCancel: () -> Unit,
) {
    val pct = (state.progress.coerceIn(0f, 1f) * 100f).roundToInt()
    Surface(
        color = PhotosSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.9.dp, PhotosAccentBlue.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = state.metadata.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = PhotosTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = PhotosAccentBlue,
                )
            }
            LinearProgressIndicator(
                progress = { state.progress.coerceIn(0.03f, 1f) },
                color = PhotosAccentBlue,
                trackColor = PhotosOutlineSubtle,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = state.stageLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = PhotosTextSecondary,
                )
                val stats = buildString {
                    if (state.bytesDownloaded > 0L) append(formatByteSize(state.bytesDownloaded))
                    if (state.totalBytes > 0L) append(" / ${formatByteSize(state.totalBytes)}")
                    if (state.speedBytesPerSec > 0L) append(" · ${formatTransferSpeed(state.speedBytesPerSec)}")
                }
                if (stats.isNotBlank()) {
                    Text(
                        text = stats,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPulse,
                    )
                }
            }
            OutlinedButton(
                onClick = onCancel,
                border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("inspector_cancel_download_button"),
            ) {
                Text("Cancel Download", color = CrimsonAlert, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
internal fun CompletedSection(
    title: String,
    onDone: () -> Unit,
) {
    Surface(
        color = PhotosSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, EmeraldPulse.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = EmeraldPulse,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = "Encrypted & Saved to Vault",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = PhotosTextPrimary,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldPulse,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Button(
                onClick = onDone,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPulse,
                    contentColor = ObsidianVoid,
                ),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize(),
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun ErrorOrDrmSection(
    isDrm: Boolean,
    title: String,
    reason: String,
    initialUrl: String,
    debugDetails: String,
    rateLimiterStatus: RateLimiterUiStatus,
    onRetryUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var retryUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    val accent = if (isDrm) PlasmaViolet else CrimsonAlert

    Surface(
        color = PhotosSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
            }
            Text(
                text = reason,
                style = MaterialTheme.typography.bodySmall,
                color = PhotosTextPrimary,
            )
            if (debugDetails.isNotBlank()) {
                Text(
                    text = debugDetails,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                    ),
                    color = PhotosTextSecondary,
                )
            }
            OutlinedTextField(
                value = retryUrl,
                onValueChange = { retryUrl = it },
                label = { Text("Edit or paste another stream URL") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PhotosAccentBlue,
                    unfocusedBorderColor = PhotosOutlineSubtle,
                    focusedTextColor = PhotosTextPrimary,
                    unfocusedTextColor = PhotosTextPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inspector_retry_url_input"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, PhotosOutlineSubtle),
                    modifier = Modifier
                        .weight(0.4f)
                        .minimumInteractiveComponentSize()
                        .testTag("inspector_cancel_button"),
                ) {
                    Text("Close", color = PhotosTextPrimary)
                }
                Button(
                    onClick = { onRetryUrl(retryUrl) },
                    enabled = rateLimiterStatus.canStartRequest,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PhotosAccentBlue,
                        contentColor = PhotosOnAccentBlue,
                        disabledContainerColor = PhotosSurfaceDark,
                        disabledContentColor = PhotosTextSecondary,
                    ),
                    modifier = Modifier
                        .weight(0.6f)
                        .minimumInteractiveComponentSize()
                        .testTag("inspector_retry_inspect_button"),
                ) {
                    val label = if (rateLimiterStatus.remainingCooldownSeconds > 0) {
                        "Wait ${rateLimiterStatus.remainingCooldownSeconds}s"
                    } else {
                        "Retry Scan"
                    }
                    Text(label, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

internal fun formatDurationSeconds(seconds: Double): String {
    val total = seconds.roundToInt().coerceAtLeast(0)
    val hrs = total / 3600
    val mins = (total % 3600) / 60
    val secs = total % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
