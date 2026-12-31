package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BrowserBookmark
import com.example.data.local.BrowserDownloadRecord
import com.example.data.local.BrowserHistoryEntry
import com.example.data.local.BrowserSearchEngine
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BrowserIncognitoAccent
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.util.formatByteSize
import com.example.vault.browser.VideoElementTelemetry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun HistoryWindowContent(
    palette: BrowserThemePalette,
    entries: List<BrowserHistoryEntry>,
    onOpenUrl: (String) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    val filtered = remember(entries, query) {
        val q = query.trim()
        if (q.isEmpty()) entries
        else entries.filter {
            it.title.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true)
        }
    }
    val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WindowSearchField(
                palette = palette,
                value = query,
                onValueChange = { query = it },
                placeholder = "Search history...",
                modifier = Modifier.weight(1f),
            )
            if (entries.isNotEmpty()) {
                Surface(
                    color = if (confirmClear) CrimsonAlert else CrimsonAlert.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.8.dp, CrimsonAlert.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (confirmClear) {
                                confirmClear = false
                                onClearAll()
                            } else {
                                confirmClear = true
                            }
                        }
                        .testTag("browser_history_clear_all"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (confirmClear) "Confirm" else "Clear All",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (confirmClear) Color.White else CrimsonAlert,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            WindowEmptyState(
                palette = palette,
                icon = Icons.Rounded.History,
                message = if (entries.isEmpty()) "No browsing history recorded yet." else "No matching history entries.",
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.url + it.visitedAtMs }) { item ->
                    Surface(
                        color = palette.surfaceElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.6.dp, palette.outline.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenUrl(item.url) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = item.title.take(1).uppercase().ifBlank { "H" },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.accent,
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${formatter.format(Date(item.visitedAtMs))} · ${item.url}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onRemoveEntry(item.url) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove from history",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BookmarksWindowContent(
    palette: BrowserThemePalette,
    bookmarks: List<BrowserBookmark>,
    isHomeTab: Boolean,
    isCurrentBookmarked: Boolean,
    onBookmarkCurrent: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(bookmarks, query) {
        val q = query.trim()
        if (q.isEmpty()) bookmarks
        else bookmarks.filter {
            it.title.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WindowSearchField(
                palette = palette,
                value = query,
                onValueChange = { query = it },
                placeholder = "Search bookmarks...",
                modifier = Modifier.weight(1f),
            )
            if (!isHomeTab) {
                Surface(
                    color = if (isCurrentBookmarked) palette.accentContainer else palette.surfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.8.dp, palette.accent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onBookmarkCurrent() }
                        .testTag("browser_bookmark_current_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isCurrentBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.Add,
                            contentDescription = if (isCurrentBookmarked) "Remove bookmark" else "Bookmark page",
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isCurrentBookmarked) "Saved" else "Save",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            WindowEmptyState(
                palette = palette,
                icon = Icons.Rounded.Bookmarks,
                message = if (bookmarks.isEmpty()) "No bookmarks saved yet." else "No matching bookmarks.",
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.url }) { bookmark ->
                    Surface(
                        color = palette.surfaceElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.6.dp, palette.outline.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenUrl(bookmark.url) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bookmark.title.ifBlank { bookmark.url },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = bookmark.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onRemoveBookmark(bookmark.url) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove bookmark",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AddPageToWindowContent(
    palette: BrowserThemePalette,
    isHomeTab: Boolean,
    activePageUrl: String,
    activePageTitle: String,
    isCurrentBookmarked: Boolean,
    isCurrentPinnedToHome: Boolean,
    enableEditableSpeedDials: Boolean,
    onToggleBookmark: () -> Unit,
    onTogglePinToHome: () -> Unit,
    onCopyUrl: () -> Unit,
    onShareUrl: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!isHomeTab && activePageUrl.isNotBlank()) {
            WindowSectionCard(palette = palette, title = "Current page") {
                Text(
                    text = activePageTitle.ifBlank { "Current page" },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = activePageUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (isHomeTab) {
            WindowEmptyState(
                palette = palette,
                icon = Icons.Outlined.Public,
                message = "Open a webpage first to save, pin, or share it.",
            )
        } else {
            WindowActionTile(
                palette = palette,
                icon = Icons.Rounded.Bookmark,
                title = if (isCurrentBookmarked) "Remove from Bookmarks" else "Add to Bookmarks",
                subtitle = if (isCurrentBookmarked) "Saved in your bookmarks list" else "Save this page for quick access",
                accent = palette.accent,
                onClick = onToggleBookmark,
            )
            if (enableEditableSpeedDials) {
                WindowActionTile(
                    palette = palette,
                    icon = Icons.Rounded.PushPin,
                    title = if (isCurrentPinnedToHome) "Unpin from Home" else "Pin to Home Screen",
                    subtitle = if (isCurrentPinnedToHome) "Currently shown on start page" else "Show shortcut on start page",
                    accent = EmeraldPulse,
                    onClick = onTogglePinToHome,
                )
            }
            WindowActionTile(
                palette = palette,
                icon = Icons.Rounded.ContentCopy,
                title = "Copy Link",
                subtitle = "Copy page URL to clipboard",
                accent = AmberWarning,
                onClick = onCopyUrl,
            )
            WindowActionTile(
                palette = palette,
                icon = Icons.Rounded.Share,
                title = "Share Page",
                subtitle = "Send link via another app",
                accent = palette.accent,
                onClick = onShareUrl,
            )
        }
    }
}
