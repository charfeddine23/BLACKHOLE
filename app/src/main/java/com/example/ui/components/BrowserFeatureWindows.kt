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

internal enum class BrowserFeatureWindow {
    HISTORY,
    DOWNLOADS,
    BOOKMARKS,
    ADD_PAGE_TO,
    SETTINGS,
    AD_BLOCKERS,
    PRIVACY,
    SEARCH_ENGINE,
    TEXT_SIZE,
    VPN,
}

@Composable
internal fun BrowserFeatureWindowHost(
    palette: BrowserThemePalette,
    currentWindow: BrowserFeatureWindow?,
    canNavigateBackInWindow: Boolean,
    onNavigateToWindow: (BrowserFeatureWindow) -> Unit,
    onBackWindow: () -> Unit,
    onCloseAllWindows: () -> Unit,
    // Page context
    isHomeTab: Boolean,
    activePageUrl: String,
    activePageTitle: String,
    isCurrentBookmarked: Boolean,
    isCurrentPinnedToHome: Boolean,
    enableEditableSpeedDials: Boolean,
    activeDetectedVideo: VideoElementTelemetry?,
    statusMessage: String?,
    // Stored data & state
    historyEntries: List<BrowserHistoryEntry>,
    bookmarks: List<BrowserBookmark>,
    downloads: List<BrowserDownloadRecord>,
    adBlockEnabled: Boolean,
    blockedAdsCount: Int,
    isVpnActive: Boolean,
    vpnQueriesResolved: Long = 0L,
    isDesktopMode: Boolean,
    isForceDarkWeb: Boolean,
    isBottomAddressBar: Boolean,
    isPermanentCookieLock: Boolean,
    isVaultPrivateBrowser: Boolean = false,
    isIncognitoTab: Boolean = false,
    syncedDomains: List<String>,
    storedCookieCount: Int,
    searchEngine: BrowserSearchEngine,
    zoomPercent: Int,
    // Actions
    onOpenUrl: (String) -> Unit,
    onRemoveHistoryEntry: (String) -> Unit,
    onClearHistory: () -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onTogglePinToHome: () -> Unit,
    onResetPinnedSites: () -> Unit,
    onPullCurrentPage: () -> Unit,
    onPullCustomUrl: (String) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onClearDownloads: () -> Unit,
    onCopyUrl: () -> Unit,
    onShareUrl: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onSetForceDarkWeb: (Boolean) -> Unit,
    onSetBottomAddressBar: (Boolean) -> Unit,
    onOpenPrivateTab: () -> Unit,
    onSetAdBlockEnabled: (Boolean) -> Unit,
    onReloadCurrentPage: () -> Unit,
    onToggleVpn: () -> Unit,
    onTogglePermanentCookieLock: () -> Unit,
    onManualSyncCookies: () -> Unit,
    onClearCookies: () -> Unit,
    onClearBrowserCache: () -> Unit,
    onSelectSearchEngine: (BrowserSearchEngine) -> Unit,
    onSetZoomPercent: (Int) -> Unit,
    onResetZoom: () -> Unit,
) {
    AnimatedVisibility(
        visible = currentWindow != null,
        enter = fadeIn() + scaleIn(
            initialScale = 0.94f,
            transformOrigin = TransformOrigin.Center,
        ),
        exit = fadeOut() + scaleOut(
            targetScale = 0.94f,
            transformOrigin = TransformOrigin.Center,
        ),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.scrim)
                .statusBarsPadding()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onCloseAllWindows() }
                .padding(horizontal = 14.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(0.85.dp, palette.outline.copy(alpha = 0.5f)),
                tonalElevation = 8.dp,
                shadowElevation = 20.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .heightIn(min = 260.dp, max = 660.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {}
                    .testTag("browser_feature_window_container"),
            ) {
                currentWindow?.let { win ->
                    AnimatedContent(
                        targetState = win,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "browser_feature_window_content",
                    ) { activeWin ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            BrowserFeatureWindowHeader(
                                palette = palette,
                                window = activeWin,
                                canNavigateBack = canNavigateBackInWindow,
                                onBack = onBackWindow,
                                onClose = onCloseAllWindows,
                            )
                            HorizontalDivider(color = palette.outline.copy(alpha = 0.3f), thickness = 0.75.dp)

                            when (activeWin) {
                                BrowserFeatureWindow.HISTORY -> HistoryWindowContent(
                                    palette = palette,
                                    entries = historyEntries,
                                    onOpenUrl = { url ->
                                        onOpenUrl(url)
                                        onCloseAllWindows()
                                    },
                                    onRemoveEntry = onRemoveHistoryEntry,
                                    onClearAll = onClearHistory,
                                )

                                BrowserFeatureWindow.DOWNLOADS -> DownloadsWindowContent(
                                    palette = palette,
                                    isHomeTab = isHomeTab,
                                    activePageUrl = activePageUrl,
                                    activePageTitle = activePageTitle,
                                    activeDetectedVideo = activeDetectedVideo,
                                    statusMessage = statusMessage,
                                    downloads = downloads,
                                    onPullCurrentPage = {
                                        onPullCurrentPage()
                                        onCloseAllWindows()
                                    },
                                    onPullCustomUrl = { custom ->
                                        onPullCustomUrl(custom)
                                        onCloseAllWindows()
                                    },
                                    onOpenUrl = { url ->
                                        onOpenUrl(url)
                                        onCloseAllWindows()
                                    },
                                    onRemoveDownload = onRemoveDownload,
                                    onClearDownloads = onClearDownloads,
                                )

                                BrowserFeatureWindow.BOOKMARKS -> BookmarksWindowContent(
                                    palette = palette,
                                    bookmarks = bookmarks,
                                    isHomeTab = isHomeTab,
                                    isCurrentBookmarked = isCurrentBookmarked,
                                    onBookmarkCurrent = onToggleBookmark,
                                    onOpenUrl = { url ->
                                        onOpenUrl(url)
                                        onCloseAllWindows()
                                    },
                                    onRemoveBookmark = onRemoveBookmark,
                                )

                                BrowserFeatureWindow.ADD_PAGE_TO -> AddPageToWindowContent(
                                    palette = palette,
                                    isHomeTab = isHomeTab,
                                    activePageUrl = activePageUrl,
                                    activePageTitle = activePageTitle,
                                    isCurrentBookmarked = isCurrentBookmarked,
                                    isCurrentPinnedToHome = isCurrentPinnedToHome,
                                    enableEditableSpeedDials = enableEditableSpeedDials,
                                    onToggleBookmark = {
                                        onToggleBookmark()
                                        onCloseAllWindows()
                                    },
                                    onTogglePinToHome = {
                                        onTogglePinToHome()
                                        onCloseAllWindows()
                                    },
                                    onCopyUrl = {
                                        onCopyUrl()
                                        onCloseAllWindows()
                                    },
                                    onShareUrl = {
                                        onShareUrl()
                                        onCloseAllWindows()
                                    },
                                )

                                BrowserFeatureWindow.SETTINGS -> SettingsWindowContent(
                                    palette = palette,
                                    searchEngine = searchEngine,
                                    isDesktopMode = isDesktopMode,
                                    isForceDarkWeb = isForceDarkWeb,
                                    isBottomAddressBar = isBottomAddressBar,
                                    zoomPercent = zoomPercent,
                                    adBlockEnabled = adBlockEnabled,
                                    blockedAdsCount = blockedAdsCount,
                                    isVpnActive = isVpnActive,
                                    isPermanentCookieLock = isPermanentCookieLock,
                                    isVaultPrivateBrowser = isVaultPrivateBrowser,
                                    isIncognitoTab = isIncognitoTab,
                                    storedCookieCount = storedCookieCount,
                                    bookmarksCount = bookmarks.size,
                                    historyCount = historyEntries.size,
                                    downloadsCount = downloads.size,
                                    enableEditableSpeedDials = enableEditableSpeedDials,
                                    onOpenSubWindow = onNavigateToWindow,
                                    onToggleDesktopMode = onToggleDesktopMode,
                                    onSetForceDarkWeb = onSetForceDarkWeb,
                                    onSetBottomAddressBar = onSetBottomAddressBar,
                                    onSetAdBlockEnabled = onSetAdBlockEnabled,
                                    onToggleVpn = onToggleVpn,
                                    onResetPinnedSites = onResetPinnedSites,
                                )

                                BrowserFeatureWindow.AD_BLOCKERS -> AdBlockersWindowContent(
                                    palette = palette,
                                    adBlockEnabled = adBlockEnabled,
                                    blockedAdsCount = blockedAdsCount,
                                    isHomeTab = isHomeTab,
                                    onSetAdBlockEnabled = onSetAdBlockEnabled,
                                    onReloadCurrentPage = {
                                        onReloadCurrentPage()
                                        onCloseAllWindows()
                                    },
                                )

                                BrowserFeatureWindow.PRIVACY -> PrivacyWindowContent(
                                    palette = palette,
                                    isHomeTab = isHomeTab,
                                    isPermanentCookieLock = isPermanentCookieLock,
                                    syncedDomains = syncedDomains,
                                    storedCookieCount = storedCookieCount,
                                    onTogglePermanentCookieLock = onTogglePermanentCookieLock,
                                    onManualSyncCookies = onManualSyncCookies,
                                    onOpenPrivateTab = {
                                        onOpenPrivateTab()
                                        onCloseAllWindows()
                                    },
                                    onClearBrowserCache = onClearBrowserCache,
                                    onClearCookies = onClearCookies,
                                )

                                BrowserFeatureWindow.SEARCH_ENGINE -> SearchEngineWindowContent(
                                    palette = palette,
                                    selected = searchEngine,
                                    onSelect = onSelectSearchEngine,
                                )

                                BrowserFeatureWindow.TEXT_SIZE -> TextSizeWindowContent(
                                    palette = palette,
                                    isHomeTab = isHomeTab,
                                    zoomPercent = zoomPercent,
                                    onSetZoomPercent = onSetZoomPercent,
                                    onResetZoom = onResetZoom,
                                )

                                BrowserFeatureWindow.VPN -> VpnWindowContent(
                                    palette = palette,
                                    isVpnActive = isVpnActive,
                                    queriesResolved = vpnQueriesResolved,
                                    onToggleVpn = onToggleVpn,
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
private fun BrowserFeatureWindowHeader(
    palette: BrowserThemePalette,
    window: BrowserFeatureWindow,
    canNavigateBack: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    val (title, icon, accent) = when (window) {
        BrowserFeatureWindow.HISTORY -> Triple("Browsing History", Icons.Rounded.History, palette.accent)
        BrowserFeatureWindow.DOWNLOADS -> Triple("Downloads & Video Capture", Icons.Rounded.Download, palette.accent)
        BrowserFeatureWindow.BOOKMARKS -> Triple("Bookmarks", Icons.Rounded.Bookmarks, palette.accent)
        BrowserFeatureWindow.ADD_PAGE_TO -> Triple("Add Page To", Icons.Rounded.Add, palette.accent)
        BrowserFeatureWindow.SETTINGS -> Triple("Browser Settings", Icons.Outlined.Settings, palette.accent)
        BrowserFeatureWindow.AD_BLOCKERS -> Triple("Ad & Tracker Blocker", Icons.Rounded.Block, palette.accent)
        BrowserFeatureWindow.PRIVACY -> Triple("Privacy & Cookie Vault", Icons.Rounded.VerifiedUser, EmeraldPulse)
        BrowserFeatureWindow.SEARCH_ENGINE -> Triple("Search Engine", Icons.Outlined.Public, palette.accent)
        BrowserFeatureWindow.TEXT_SIZE -> Triple("Text Size & Zoom", Icons.Rounded.ZoomIn, palette.accent)
        BrowserFeatureWindow.VPN -> Triple("1.1.1.1 DNS VPN", Icons.Rounded.VpnLock, EmeraldPulse)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surfaceElevated.copy(alpha = 0.7f))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canNavigateBack) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("browser_window_back"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = palette.textPrimary,
                )
            }
        } else {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        IconButton(
            onClick = onClose,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("browser_window_close"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close window",
                tint = palette.textSecondary,
            )
        }
    }
}

@Composable
private fun HistoryWindowContent(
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
                                modifier = Modifier.size(36.dp),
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
private fun DownloadsWindowContent(
    palette: BrowserThemePalette,
    isHomeTab: Boolean,
    activePageUrl: String,
    activePageTitle: String,
    activeDetectedVideo: VideoElementTelemetry?,
    statusMessage: String?,
    downloads: List<BrowserDownloadRecord>,
    onPullCurrentPage: () -> Unit,
    onPullCustomUrl: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onClearDownloads: () -> Unit,
) {
    var customUrl by remember { mutableStateOf(if (!isHomeTab) activePageUrl else "") }
    var confirmClear by remember { mutableStateOf(false) }
    val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WindowSectionCard(palette = palette, title = "Capture Video from Current Page") {
            if (!isHomeTab && activePageUrl.startsWith("http", ignoreCase = true)) {
                Text(
                    text = activePageTitle.ifBlank { activePageUrl },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = activePageUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (activeDetectedVideo != null && !activeDetectedVideo.isLikelyAd) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val res = activeDetectedVideo.resolutionLabel.ifBlank { "Video" }
                    val stateTag = if (activeDetectedVideo.isAdvancing || !activeDetectedVideo.paused) {
                        "Playing"
                    } else {
                        "Detected"
                    }
                    Surface(
                        color = EmeraldPulse.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.7.dp, EmeraldPulse.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = "Active Stream · $res · $stateTag",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPulse,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onPullCurrentPage,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("browser_window_download_current"),
                ) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download Highest Quality", fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text = "Open any page with a video or paste a link below to extract and download in highest quality.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        WindowSectionCard(palette = palette, title = "Download via Direct URL") {
            OutlinedTextField(
                value = customUrl,
                onValueChange = { customUrl = it },
                placeholder = { Text("https://...", color = palette.textSecondary.copy(alpha = 0.6f)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.outline,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.accent,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("browser_window_download_url_input"),
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    val trimmed = customUrl.trim()
                    if (trimmed.isNotBlank()) onPullCustomUrl(trimmed)
                },
                enabled = customUrl.trim().isNotBlank(),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("browser_window_download_custom_button"),
            ) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Extract & Download Link", color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
        }

        // Recorded Browser Downloads History
        WindowSectionCard(palette = palette, title = "Browser Downloads Log (${downloads.size})") {
            if (downloads.isEmpty()) {
                Text(
                    text = "No browser downloads recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = if (confirmClear) "Tap again to confirm" else "Clear List",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = CrimsonAlert,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (confirmClear) {
                                    confirmClear = false
                                    onClearDownloads()
                                } else {
                                    confirmClear = true
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    downloads.forEach { rec ->
                        Surface(
                            color = palette.bg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.6.dp, palette.outline.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenUrl(rec.url) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (rec.isVaultProtected) EmeraldPulse.copy(alpha = 0.16f) else palette.accentContainer,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (rec.isVaultProtected) Icons.Rounded.Lock else Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = if (rec.isVaultProtected) EmeraldPulse else palette.accent,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rec.fileName,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sizePart = if (rec.sizeBytes > 0L) " · ${formatByteSize(rec.sizeBytes)}" else ""
                                    Text(
                                        text = "${rec.host} · ${rec.statusLabel}$sizePart · ${formatter.format(Date(rec.createdAtMs))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveDownload(rec.id) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove entry",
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

        if (!statusMessage.isNullOrBlank()) {
            Surface(
                color = palette.accentContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

@Composable
private fun BookmarksWindowContent(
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
                    border = BorderStroke(0.8.dp, palette.accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onBookmarkCurrent() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isCurrentBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.Add,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isCurrentBookmarked) "Saved" else "Save",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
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
                message = if (bookmarks.isEmpty()) "No saved bookmarks yet." else "No matching bookmarks found.",
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.url }) { bm ->
                    Surface(
                        color = palette.surfaceElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.6.dp, palette.outline.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenUrl(bm.url) },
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
                                    text = bm.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = bm.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onRemoveBookmark(bm.url) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove bookmark",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(17.dp),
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
private fun AddPageToWindowContent(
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (isHomeTab) {
            WindowEmptyState(
                palette = palette,
                icon = Icons.Rounded.Add,
                message = "Open any site first to bookmark it or pin it to Home.",
            )
        } else {
            WindowSectionCard(palette = palette, title = "Current Page") {
                Text(
                    text = activePageTitle.ifBlank { activePageUrl },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = activePageUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            WindowActionTile(
                palette = palette,
                icon = Icons.Rounded.Bookmark,
                title = if (isCurrentBookmarked) "Remove Bookmark" else "Add to Bookmarks",
                subtitle = if (isCurrentBookmarked) "Currently saved in bookmarks" else "Save this page for quick access",
                accent = palette.accent,
                onClick = onToggleBookmark,
            )

            if (enableEditableSpeedDials) {
                WindowActionTile(
                    palette = palette,
                    icon = Icons.Rounded.PushPin,
                    title = if (isCurrentPinnedToHome) "Unpin from Home" else "Pin to Start Page",
                    subtitle = if (isCurrentPinnedToHome) "Remove shortcut from Start Page grid" else "Add shortcut with automatic icon",
                    accent = EmeraldPulse,
                    onClick = onTogglePinToHome,
                )
            }

            WindowActionTile(
                palette = palette,
                icon = Icons.Rounded.ContentCopy,
                title = "Copy Page Link",
                subtitle = "Copy URL to clipboard",
                accent = palette.textPrimary,
                onClick = onCopyUrl,
            )

            WindowActionTile(
                palette = palette,
                icon = Icons.Rounded.Share,
                title = "Share Link",
                subtitle = "Send link via share sheet",
                accent = palette.textPrimary,
                onClick = onShareUrl,
            )
        }
    }
}

@Composable
private fun SettingsWindowContent(
    palette: BrowserThemePalette,
    searchEngine: BrowserSearchEngine,
    isDesktopMode: Boolean,
    isForceDarkWeb: Boolean,
    isBottomAddressBar: Boolean,
    zoomPercent: Int,
    adBlockEnabled: Boolean,
    blockedAdsCount: Int,
    isVpnActive: Boolean,
    isPermanentCookieLock: Boolean,
    isVaultPrivateBrowser: Boolean = false,
    isIncognitoTab: Boolean = false,
    storedCookieCount: Int,
    bookmarksCount: Int,
    historyCount: Int,
    downloadsCount: Int,
    enableEditableSpeedDials: Boolean,
    onOpenSubWindow: (BrowserFeatureWindow) -> Unit,
    onToggleDesktopMode: () -> Unit,
    onSetForceDarkWeb: (Boolean) -> Unit,
    onSetBottomAddressBar: (Boolean) -> Unit,
    onSetAdBlockEnabled: (Boolean) -> Unit,
    onToggleVpn: () -> Unit,
    onResetPinnedSites: () -> Unit,
) {
    var confirmResetHome by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WindowSectionCard(palette = palette, title = "Appearance & Browsing") {
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Outlined.Public,
                title = "Default Search Engine",
                subtitle = searchEngine.label,
                onClick = { onOpenSubWindow(BrowserFeatureWindow.SEARCH_ENGINE) },
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.VerticalAlignBottom,
                title = "Bottom Address Bar",
                subtitle = if (isBottomAddressBar) "Bar anchored at bottom for easier reach" else "Bar anchored at top",
                checked = isBottomAddressBar,
                onCheckedChange = onSetBottomAddressBar,
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.DarkMode,
                title = "Force Dark Pages",
                subtitle = if (isForceDarkWeb) "Converts bright websites to dark theme" else "Original website theme",
                checked = isForceDarkWeb,
                onCheckedChange = onSetForceDarkWeb,
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.DesktopWindows,
                title = "Desktop Site Mode",
                subtitle = if (isDesktopMode) "Requesting desktop pages" else "Mobile layout active",
                checked = isDesktopMode,
                onCheckedChange = { onToggleDesktopMode() },
            )
            WindowDivider(palette)
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.ZoomIn,
                title = "Text Size & Page Zoom",
                subtitle = "Current scale: $zoomPercent%",
                onClick = { onOpenSubWindow(BrowserFeatureWindow.TEXT_SIZE) },
            )
        }

        WindowSectionCard(palette = palette, title = "Privacy & Security") {
            WindowSettingNavRow(
                palette = palette,
                icon = if (isVaultPrivateBrowser || isIncognitoTab) Icons.Rounded.VisibilityOff else Icons.Rounded.Shield,
                title = "Browsing Protection Mode",
                subtitle = if (isVaultPrivateBrowser || isIncognitoTab) {
                    "Isolated private session · No history saved"
                } else {
                    "Standard secure browsing"
                },
                onClick = { onOpenSubWindow(BrowserFeatureWindow.PRIVACY) },
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.Block,
                title = "Ad & Tracker Blocker",
                subtitle = if (adBlockEnabled) "$blockedAdsCount ads & trackers blocked" else "Disabled",
                checked = adBlockEnabled,
                onCheckedChange = onSetAdBlockEnabled,
                onRowClick = { onOpenSubWindow(BrowserFeatureWindow.AD_BLOCKERS) },
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.VpnLock,
                title = "1.1.1.1 Cloudflare DNS VPN",
                subtitle = if (isVpnActive) "Tunnel connected & active" else "Disconnected",
                checked = isVpnActive,
                accent = EmeraldPulse,
                onCheckedChange = { onToggleVpn() },
                onRowClick = { onOpenSubWindow(BrowserFeatureWindow.VPN) },
            )
            WindowDivider(palette)
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.VerifiedUser,
                title = "Privacy & Cookie Vault",
                subtitle = "${if (isPermanentCookieLock) "AES-256 encrypted lock" else "Ephemeral session"} · $storedCookieCount items",
                accent = EmeraldPulse,
                onClick = { onOpenSubWindow(BrowserFeatureWindow.PRIVACY) },
            )
        }

        WindowSectionCard(palette = palette, title = "Data & Start Page") {
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.Download,
                title = "Downloads Log",
                subtitle = "$downloadsCount items",
                onClick = { onOpenSubWindow(BrowserFeatureWindow.DOWNLOADS) },
            )
            WindowDivider(palette)
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.Bookmarks,
                title = "Bookmarks",
                subtitle = "$bookmarksCount saved pages",
                onClick = { onOpenSubWindow(BrowserFeatureWindow.BOOKMARKS) },
            )
            WindowDivider(palette)
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.History,
                title = "Browsing History",
                subtitle = "$historyCount visits",
                onClick = { onOpenSubWindow(BrowserFeatureWindow.HISTORY) },
            )
            if (enableEditableSpeedDials) {
                WindowDivider(palette)
                WindowSettingNavRow(
                    palette = palette,
                    icon = Icons.Rounded.PushPin,
                    title = if (confirmResetHome) "Tap again to reset shortcuts" else "Reset Default Start Page Sites",
                    subtitle = "Restore default pinned site grid",
                    accent = if (confirmResetHome) AmberWarning else palette.textSecondary,
                    onClick = {
                        if (confirmResetHome) {
                            confirmResetHome = false
                            onResetPinnedSites()
                        } else {
                            confirmResetHome = true
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AdBlockersWindowContent(
    palette: BrowserThemePalette,
    adBlockEnabled: Boolean,
    blockedAdsCount: Int,
    isHomeTab: Boolean,
    onSetAdBlockEnabled: (Boolean) -> Unit,
    onReloadCurrentPage: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            color = if (adBlockEnabled) palette.accentContainer.copy(alpha = 0.45f) else palette.surfaceElevated,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(
                0.85.dp,
                if (adBlockEnabled) palette.accent.copy(alpha = 0.5f) else palette.outline.copy(alpha = 0.35f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (adBlockEnabled) palette.accentContainer else palette.bg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (adBlockEnabled) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (adBlockEnabled) "Protection Active" else "Protection Paused",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "$blockedAdsCount ad & tracker requests blocked",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (adBlockEnabled) palette.accent else palette.textSecondary,
                    )
                }
                Switch(
                    checked = adBlockEnabled,
                    onCheckedChange = onSetAdBlockEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent,
                    ),
                )
            }
        }

        WindowSectionCard(palette = palette, title = "Blocked Networks & Rules") {
            Text(
                text = "Intercepts ad servers, tracking pixels, VAST/VMAP video ads, DoubleClick, Taboola, and Outbrain requests before they load.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                lineHeight = 20.sp,
            )
        }

        if (!isHomeTab) {
            OutlinedButton(
                onClick = onReloadCurrentPage,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reload Page to Apply", color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PrivacyWindowContent(
    palette: BrowserThemePalette,
    isHomeTab: Boolean,
    isPermanentCookieLock: Boolean,
    syncedDomains: List<String>,
    storedCookieCount: Int,
    onTogglePermanentCookieLock: () -> Unit,
    onManualSyncCookies: () -> Unit,
    onOpenPrivateTab: () -> Unit,
    onClearBrowserCache: () -> Unit,
    onClearCookies: () -> Unit,
) {
    var confirmClearVault by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WindowSectionCard(palette = palette, title = "Cookie Vault & Session Lock") {
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Outlined.Lock,
                title = "AES-256 Encrypted Cookies",
                subtitle = if (isPermanentCookieLock) "Sessions stay encrypted locally" else "Ephemeral mode — cookies never persisted",
                checked = isPermanentCookieLock,
                accent = EmeraldPulse,
                onCheckedChange = { onTogglePermanentCookieLock() },
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onManualSyncCookies,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPulse,
                    contentColor = palette.onAccent,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isHomeTab) "Sync Cookies" else "Sync Site Cookies",
                    fontWeight = FontWeight.Bold,
                )
            }
            if (syncedDomains.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Synced Domains ($storedCookieCount cookies):",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    syncedDomains.forEach { domain ->
                        Surface(
                            color = EmeraldPulse.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.6.dp, EmeraldPulse.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = domain,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPulse,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        WindowActionTile(
            palette = palette,
            icon = Icons.Rounded.VisibilityOff,
            title = "Open New Incognito Tab",
            subtitle = "Isolated session with no saved history or cache",
            accent = BrowserIncognitoAccent,
            onClick = onOpenPrivateTab,
        )

        WindowActionTile(
            palette = palette,
            icon = Icons.Rounded.DeleteSweep,
            title = "Clear Cache & History",
            subtitle = "Remove cached files and browsing history",
            accent = AmberWarning,
            onClick = onClearBrowserCache,
        )

        if (storedCookieCount > 0) {
            WindowActionTile(
                palette = palette,
                icon = Icons.Outlined.DeleteOutline,
                title = if (confirmClearVault) "Tap again to confirm wipe" else "Wipe Encrypted Cookie Vault",
                subtitle = "Delete all stored session cookies ($storedCookieCount)",
                accent = CrimsonAlert,
                onClick = {
                    if (confirmClearVault) {
                        confirmClearVault = false
                        onClearCookies()
                    } else {
                        confirmClearVault = true
                    }
                },
            )
        }
    }
}

@Composable
private fun SearchEngineWindowContent(
    palette: BrowserThemePalette,
    selected: BrowserSearchEngine,
    onSelect: (BrowserSearchEngine) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Choose the default search engine used when typing queries in the address bar.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        BrowserSearchEngine.entries.forEach { engine ->
            val isSelected = engine == selected
            Surface(
                color = if (isSelected) palette.accentContainer.copy(alpha = 0.45f) else palette.surfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = if (isSelected) 1.2.dp else 0.7.dp,
                    color = if (isSelected) palette.accent.copy(alpha = 0.75f) else palette.outline.copy(alpha = 0.35f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelect(engine) }
                    .testTag("browser_search_engine_option_${engine.name.lowercase()}"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) palette.accent else palette.textSecondary,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = engine.label,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSelected) palette.accent else palette.textPrimary,
                        )
                        Text(
                            text = engine.searchTemplate.substringAfter("://").substringBefore("/"),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TextSizeWindowContent(
    palette: BrowserThemePalette,
    isHomeTab: Boolean,
    zoomPercent: Int,
    onSetZoomPercent: (Int) -> Unit,
    onResetZoom: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            color = palette.surfaceElevated,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(0.75.dp, palette.outline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val scaleFactor = (zoomPercent / 100f).coerceIn(0.65f, 1.85f)
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Live Text Preview ($zoomPercent%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Web page typography scales smoothly to match your preferred reading comfort.",
                    fontSize = (14f * scaleFactor).sp,
                    lineHeight = (21f * scaleFactor).sp,
                    color = palette.textPrimary,
                )
            }
        }

        if (isHomeTab) {
            Text(
                text = "Open any web page to apply zoom level directly.",
                style = MaterialTheme.typography.labelSmall,
                color = AmberWarning,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(
                onClick = { onSetZoomPercent((zoomPercent - 20).coerceIn(50, 250)) },
                enabled = !isHomeTab,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceElevated)
                    .testTag("browser_zoom_out_button"),
            ) {
                Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out", tint = palette.textPrimary)
            }

            Slider(
                value = zoomPercent.toFloat(),
                onValueChange = { onSetZoomPercent(it.roundToInt()) },
                valueRange = 50f..250f,
                steps = 9,
                enabled = !isHomeTab,
                colors = SliderDefaults.colors(
                    thumbColor = palette.accent,
                    activeTrackColor = palette.accent,
                    inactiveTrackColor = palette.outline.copy(alpha = 0.35f),
                ),
                modifier = Modifier.weight(1f),
            )

            IconButton(
                onClick = { onSetZoomPercent((zoomPercent + 20).coerceIn(50, 250)) },
                enabled = !isHomeTab,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceElevated)
                    .testTag("browser_zoom_in_button"),
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in", tint = palette.accent)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(75, 100, 125, 150, 200).forEach { preset ->
                val active = zoomPercent == preset
                Surface(
                    color = if (active) palette.accentContainer else palette.surfaceElevated,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        0.8.dp,
                        if (active) palette.accent else palette.outline.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = !isHomeTab) { onSetZoomPercent(preset) },
                ) {
                    Text(
                        text = "$preset%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (active) palette.accent else palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onResetZoom,
            enabled = !isHomeTab && zoomPercent != 100,
            border = BorderStroke(0.9.dp, palette.outline),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("browser_zoom_reset_button"),
        ) {
            Text("Reset to 100%", color = palette.textPrimary)
        }
    }
}

@Composable
private fun VpnWindowContent(
    palette: BrowserThemePalette,
    isVpnActive: Boolean,
    queriesResolved: Long,
    onToggleVpn: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            color = if (isVpnActive) EmeraldPulse.copy(alpha = 0.14f) else palette.surfaceElevated,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(
                0.9.dp,
                if (isVpnActive) EmeraldPulse.copy(alpha = 0.55f) else palette.outline.copy(alpha = 0.4f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(if (isVpnActive) EmeraldPulse.copy(alpha = 0.2f) else palette.bg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isVpnActive) Icons.Rounded.CheckCircle else Icons.Rounded.VpnLock,
                        contentDescription = null,
                        tint = if (isVpnActive) EmeraldPulse else palette.textPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isVpnActive) "Connected to 1.1.1.1 DNS" else "Not Connected to 1.1.1.1 DNS",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = if (isVpnActive) {
                            if (queriesResolved > 0L) {
                                "Encrypted 1.1.1.1 tunnel active · $queriesResolved DNS queries protected"
                            } else {
                                "Encrypted Cloudflare 1.1.1.1 tunnel secures your DNS queries on-device"
                            }
                        } else {
                            "Enable encrypted Cloudflare 1.1.1.1 DNS for stronger privacy and speed"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isVpnActive) EmeraldPulse else palette.textSecondary,
                    )
                }
            }
        }

        Button(
            onClick = onToggleVpn,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isVpnActive) CrimsonAlert else EmeraldPulse,
                contentColor = if (isVpnActive) Color.White else palette.onAccent,
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("browser_window_vpn_toggle"),
        ) {
            Icon(Icons.Rounded.VpnLock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isVpnActive) "Disconnect 1.1.1.1 VPN" else "Connect 1.1.1.1 VPN",
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun WindowSearchField(
    palette: BrowserThemePalette,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.75.dp, palette.outline.copy(alpha = 0.45f)),
        modifier = modifier.height(42.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(palette.accent),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                    inner()
                },
            )
            if (value.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = palette.textSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onValueChange("") },
                )
            }
        }
    }
}

@Composable
private fun WindowSectionCard(
    palette: BrowserThemePalette,
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.65.dp, palette.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.accent,
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun WindowActionTile(
    palette: BrowserThemePalette,
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.65.dp, palette.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textSecondary,
            )
        }
    }
}

@Composable
private fun WindowSettingNavRow(
    palette: BrowserThemePalette,
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color = palette.accent,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun WindowSettingSwitchRow(
    palette: BrowserThemePalette,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color = palette.accent,
    onCheckedChange: (Boolean) -> Unit,
    onRowClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                if (onRowClick != null) onRowClick() else onCheckedChange(!checked)
            }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (checked) accent else palette.textPrimary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = accent,
            ),
        )
    }
}

@Composable
private fun WindowDivider(palette: BrowserThemePalette) {
    HorizontalDivider(
        color = palette.outline.copy(alpha = 0.25f),
        thickness = 0.7.dp,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun WindowEmptyState(
    palette: BrowserThemePalette,
    icon: ImageVector,
    message: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(36.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
    }
}
