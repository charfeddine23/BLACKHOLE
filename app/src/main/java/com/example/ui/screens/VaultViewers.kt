package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosBgDark
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.util.formatByteSize
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultTempShareHelper
import com.example.vault.ui.VaultPlaybackSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun VaultProtectedFileViewer(
    session: VaultPlaybackSession,
    cipher: VaultCipher,
    noScreenshotEnabled: Boolean,
    onBeforeExternalOpen: () -> Unit,
    onReportOpenError: (String) -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var launchedMessage by remember { mutableStateOf<String?>(null) }
    var preparingExternalOpen by remember { mutableStateOf(false) }
    var launchedExternalViewer by remember(session.uriString) { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, session.uriString) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && launchedExternalViewer) {
                launchedExternalViewer = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!launchedExternalViewer) {
                VaultTempShareHelper.clearTempShareCache(context.applicationContext)
            }
        }
    }

    val isTextPreviewable = remember(session.displayTitle, session.mimeType) {
        val ext = session.displayTitle.substringAfterLast('.', "").lowercase()
        session.mimeType.startsWith("text/", ignoreCase = true) ||
            session.mimeType.contains("json", ignoreCase = true) ||
            session.mimeType.contains("xml", ignoreCase = true) ||
            ext in setOf("txt", "json", "csv", "log", "md", "xml", "yml", "yaml")
    }
    val textSnippet by produceState<String?>(
        initialValue = null,
        session.uriString,
        session.localFile?.absolutePath,
        isTextPreviewable,
    ) {
        value = if (!isTextPreviewable) {
            null
        } else {
            withContext(Dispatchers.IO) {
                readSessionTextSnippet(cipher, session)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PhotosBgDark)
            .navigationBarsPadding()
            .testTag("vault_file_viewer"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            VaultViewerHeaderBar(
                title = session.displayTitle,
                subtitle = if (noScreenshotEnabled) "AES-256 Encrypted · FLAG_SECURE" else "AES-256 Encrypted",
                onRestore = onRestore,
                onDelete = onDelete,
                onClose = onClose,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    color = PhotosSurfaceDark,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(0.8.dp, PhotosOutlineSubtle.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = PhotosAccentBlueContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Description,
                                        contentDescription = null,
                                        tint = PhotosAccentBlue,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.displayTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = PhotosTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${session.mimeType} · ${formatByteSize(session.sizeBytes, "0 KB")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PhotosTextSecondary,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = EmeraldPulse,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (noScreenshotEnabled) {
                                    "AES-256 encrypted & hidden from device · FLAG_SECURE"
                                } else {
                                    "AES-256 encrypted & hidden from device"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPulse,
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            enabled = !preparingExternalOpen,
                            onClick = {
                                preparingExternalOpen = true
                                scope.launch {
                                    val openResult = runCatching {
                                        val exportFile = withContext(Dispatchers.IO) {
                                            VaultTempShareHelper.prepareDecryptedTempFile(
                                                context = context.applicationContext,
                                                cipher = cipher,
                                                localFile = session.localFile,
                                                uri = Uri.parse(session.uriString),
                                                desiredName = session.displayTitle,
                                            )
                                        }
                                        val shareUri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            exportFile,
                                        )
                                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(shareUri, session.mimeType)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        onBeforeExternalOpen()
                                        launchedExternalViewer = true
                                        context.startActivity(
                                            Intent.createChooser(viewIntent, session.displayTitle),
                                        )
                                    }
                                    preparingExternalOpen = false
                                    if (openResult.isFailure) {
                                        onReportOpenError(
                                            openResult.exceptionOrNull()?.message
                                                ?: "No installed app can open this file type.",
                                        )
                                    } else {
                                        launchedMessage = "Temporarily decrypted for viewing while the vault copy stays encrypted."
                                    }
                                }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PhotosAccentBlue,
                                contentColor = PhotosOnAccentBlue,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("vault_open_external_file_button"),
                        ) {
                            if (preparingExternalOpen) {
                                CircularProgressIndicator(
                                    color = PhotosOnAccentBlue,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Open file externally",
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Open in External App",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }

                        if (!launchedMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = launchedMessage.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPulse,
                            )
                        }
                    }
                }

                if (textSnippet != null) {
                    Surface(
                        color = PhotosSurfaceDark,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.75.dp, PhotosOutlineSubtle.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                        ) {
                            Text(
                                text = textSnippet.orEmpty().ifBlank { "(Empty text file)" },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = PhotosTextPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultViewerHeaderBar(
    title: String,
    subtitle: String,
    onRestore: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onClose: () -> Unit,
) {
    var confirmDelete by remember(title) { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = PhotosTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldPulse,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onRestore != null) {
                IconButton(
                    onClick = onRestore,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vault_viewer_restore_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = "Restore to device",
                        tint = PhotosAccentBlue,
                    )
                }
            }
            if (onDelete != null) {
                if (confirmDelete) {
                    Surface(
                        color = CrimsonAlert,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                confirmDelete = false
                                onDelete()
                            }
                            .minimumInteractiveComponentSize()
                            .testTag("vault_viewer_confirm_delete_button"),
                    ) {
                        Text(
                            text = "Confirm",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                } else {
                    IconButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vault_viewer_delete_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete permanently",
                            tint = CrimsonAlert,
                        )
                    }
                }
            }
            Surface(
                color = CrimsonAlert.copy(alpha = 0.2f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(0.9.dp, CrimsonAlert),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onClose() }
                    .minimumInteractiveComponentSize()
                    .testTag("vault_close_player_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close viewer",
                        tint = CrimsonAlert,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Close",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
            }
        }
    }
}

private fun readSessionTextSnippet(
    cipher: VaultCipher,
    session: VaultPlaybackSession,
): String? {
    val localFile = session.localFile?.takeIf { it.exists() }
    val uri = Uri.parse(session.uriString)
    return runCatching {
        val stream = if (localFile != null) {
            cipher.openDecryptedInputStream(localFile)
        } else {
            cipher.openDecryptedInputStream(uri)
        }
        stream.bufferedReader().use { reader ->
            val chars = CharArray(16_384)
            val read = reader.read(chars)
            if (read > 0) String(chars, 0, read) else ""
        }
    }.getOrNull()
}
