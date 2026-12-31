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
internal fun BrowserFeatureWindowHeader(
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
