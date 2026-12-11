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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
    isDesktopMode: Boolean,
    isForceDarkWeb: Boolean,
    isBottomAddressBar: Boolean,
    isPermanentCookieLock: Boolean,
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
        BrowserFeatureWindow.HISTORY -> Triple("سجل التصفح", Icons.Rounded.History, palette.accent)
        BrowserFeatureWindow.DOWNLOADS -> Triple("التنزيلات والتقاط الفيديو", Icons.Rounded.Download, palette.accent)
        BrowserFeatureWindow.BOOKMARKS -> Triple("الإشارات المرجعية", Icons.Rounded.Bookmarks, palette.accent)
        BrowserFeatureWindow.ADD_PAGE_TO -> Triple("إضافة الصفحة إلى", Icons.Rounded.Add, palette.accent)
        BrowserFeatureWindow.SETTINGS -> Triple("إعدادات المتصفح", Icons.Outlined.Settings, palette.accent)
        BrowserFeatureWindow.AD_BLOCKERS -> Triple("مانع الإعلانات والتتبع", Icons.Rounded.Block, palette.accent)
        BrowserFeatureWindow.PRIVACY -> Triple("الخصوصية وخزنة الكوكيز", Icons.Rounded.VerifiedUser, EmeraldPulse)
        BrowserFeatureWindow.SEARCH_ENGINE -> Triple("محرك البحث", Icons.Outlined.Public, palette.accent)
        BrowserFeatureWindow.TEXT_SIZE -> Triple("حجم النص والتكبير", Icons.Rounded.ZoomIn, palette.accent)
        BrowserFeatureWindow.VPN -> Triple("نفق 1.1.1.1 DNS VPN", Icons.Rounded.VpnLock, EmeraldPulse)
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
                    contentDescription = "رجوع",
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
                contentDescription = "إغلاق النافذة",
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
    val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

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
                placeholder = "ابحث في السجل...",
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
                            text = if (confirmClear) "تأكيد" else "مسح الكل",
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
                message = if (entries.isEmpty()) "لا يوجد سجل تصفح مسجل حتى الآن." else "لا توجد نتائج مطابقة في السجل.",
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
                                    contentDescription = "حذف من السجل",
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
    val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WindowSectionCard(palette = palette, title = "التقاط الفيديو من الصفحة الحالية") {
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
                    val res = activeDetectedVideo.resolutionLabel.ifBlank { "فيديو" }
                    val stateTag = if (activeDetectedVideo.isAdvancing || !activeDetectedVideo.paused) {
                        "قيد التشغيل"
                    } else {
                        "تم الاكتشاف"
                    }
                    Surface(
                        color = EmeraldPulse.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.7.dp, EmeraldPulse.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = "بث نشط · $res · $stateTag",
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
                    Text("تحميل بأعلى جودة", fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text = "افتح أي صفحة تحتوي على فيديو أو الصق الرابط بالأسفل للاستخراج والتحميل بأعلى جودة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        WindowSectionCard(palette = palette, title = "التحميل عبر رابط مباشر") {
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
                Text("استخراج وتحميل الرابط", color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
        }

        // Recorded Browser Downloads History
        WindowSectionCard(palette = palette, title = "سجل تنزيلات المتصفح (${downloads.size})") {
            if (downloads.isEmpty()) {
                Text(
                    text = "لا توجد تنزيلات مسجلة من المتصفح بعد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = if (confirmClear) "اضغط مجدداً لتأكيد المسح" else "مسح القائمة",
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
                                        contentDescription = "إزالة السجل",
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
                placeholder = "ابحث في الصفحات المحفوظة...",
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
                            text = if (isCurrentBookmarked) "محفوظة" else "حفظ",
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
                message = if (bookmarks.isEmpty()) "لا توجد صفحات محفوظة بعد." else "لا توجد صفحات محفوظة مطابقة.",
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
                                    contentDescription = "حذف الصفحة المحفوظة",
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
                message = "افتح أي موقع أولاً لحفظه في الإشارات المرجعية أو تثبيته في الرئيسية.",
            )
        } else {
            WindowSectionCard(palette = palette, title = "الصفحة الحالية") {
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
                title = if (isCurrentBookmarked) "إزالة من الإشارات المرجعية" else "حفظ في الإشارات المرجعية",
                subtitle = if (isCurrentBookmarked) "محفوظة حالياً في المفضلة" else "إضافة الصفحة إلى قائمة المفضلة",
                accent = palette.accent,
                onClick = onToggleBookmark,
            )

            if (enableEditableSpeedDials) {
                WindowActionTile(
                    palette = palette,
                    icon = Icons.Rounded.PushPin,
                    title = if (isCurrentPinnedToHome) "إزالة من الصفحة الرئيسية" else "تثبيت في الصفحة الرئيسية",
                    subtitle = if (isCurrentPinnedToHome) "حذف الاختصار من شبكة المواقع" else "إضافة اختصار سريع مع الشعار تلقائياً",
                    accent = EmeraldPulse,
                    onClick = onTogglePinToHome,
                )
            }

            WindowActionTile(
                palette = palette,
                icon = Icons.Rounded.ContentCopy,
                title = "نسخ رابط الصفحة",
                subtitle = "نسخ الرابط إلى الحافظة",
                accent = palette.textPrimary,
                onClick = onCopyUrl,
            )

            WindowActionTile(
                palette = palette,
                icon = Icons.Rounded.Share,
                title = "مشاركة الرابط",
                subtitle = "إرسال الرابط عبر تطبيقات المشاركة",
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
        WindowSectionCard(palette = palette, title = "المظهر والتصفح") {
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Outlined.Public,
                title = "محرك البحث الافتراضي",
                subtitle = searchEngine.label,
                onClick = { onOpenSubWindow(BrowserFeatureWindow.SEARCH_ENGINE) },
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.VerticalAlignBottom,
                title = "شريط العنوان في الأسفل",
                subtitle = if (isBottomAddressBar) "الشريط في أسفل الشاشة لسهولة الوصول" else "الشريط في أعلى الشاشة",
                checked = isBottomAddressBar,
                onCheckedChange = onSetBottomAddressBar,
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.DarkMode,
                title = "فرض الوضع الداكن للمواقع",
                subtitle = if (isForceDarkWeb) "تحويل الصفحات الفاتحة إلى الوضع الليلي" else "الوضع الأصلي للموقع",
                checked = isForceDarkWeb,
                onCheckedChange = onSetForceDarkWeb,
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.DesktopWindows,
                title = "عرض إصدار سطح المكتب",
                subtitle = if (isDesktopMode) "طلب صفحات الكمبيوتر مفعّل" else "وضع الهاتف نشط",
                checked = isDesktopMode,
                onCheckedChange = { onToggleDesktopMode() },
            )
            WindowDivider(palette)
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.ZoomIn,
                title = "حجم النص وتكبير الصفحة",
                subtitle = "المقياس الحالي: $zoomPercent%",
                onClick = { onOpenSubWindow(BrowserFeatureWindow.TEXT_SIZE) },
            )
        }

        WindowSectionCard(palette = palette, title = "الخصوصية والحماية") {
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.Block,
                title = "مانع الإعلانات والتتبع",
                subtitle = if (adBlockEnabled) "تم حظر $blockedAdsCount إعلان/متتبع" else "معطّل",
                checked = adBlockEnabled,
                onCheckedChange = onSetAdBlockEnabled,
                onRowClick = { onOpenSubWindow(BrowserFeatureWindow.AD_BLOCKERS) },
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.VpnLock,
                title = "نفق 1.1.1.1 Cloudflare DNS VPN",
                subtitle = if (isVpnActive) "النفق متصل ونشط" else "غير متصل",
                checked = isVpnActive,
                accent = EmeraldPulse,
                onCheckedChange = { onToggleVpn() },
                onRowClick = { onOpenSubWindow(BrowserFeatureWindow.VPN) },
            )
            WindowDivider(palette)
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.VerifiedUser,
                title = "الخصوصية وخزنة الكوكيز",
                subtitle = "${if (isPermanentCookieLock) "قفل مشفر AES-256" else "جلسة مؤقتة"} · $storedCookieCount ملف",
                accent = EmeraldPulse,
                onClick = { onOpenSubWindow(BrowserFeatureWindow.PRIVACY) },
            )
        }

        WindowSectionCard(palette = palette, title = "البيانات والصفحة الرئيسية") {
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.Download,
                title = "سجل التنزيلات",
                subtitle = "$downloadsCount عنصر",
                onClick = { onOpenSubWindow(BrowserFeatureWindow.DOWNLOADS) },
            )
            WindowDivider(palette)
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.Bookmarks,
                title = "الإشارات المرجعية",
                subtitle = "$bookmarksCount صفحة محفوظة",
                onClick = { onOpenSubWindow(BrowserFeatureWindow.BOOKMARKS) },
            )
            WindowDivider(palette)
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.History,
                title = "سجل التصفح",
                subtitle = "$historyCount زيارة",
                onClick = { onOpenSubWindow(BrowserFeatureWindow.HISTORY) },
            )
            if (enableEditableSpeedDials) {
                WindowDivider(palette)
                WindowSettingNavRow(
                    palette = palette,
                    icon = Icons.Rounded.PushPin,
                    title = if (confirmResetHome) "اضغط مجدداً لاستعادة الافتراضي" else "استعادة المواقع المثبتة الافتراضية",
                    subtitle = "إعادة ضبط اختصارات الصفحة الرئيسية",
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
                        text = if (adBlockEnabled) "الحماية نشطة" else "الحماية متوقفة",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "تم حظر $blockedAdsCount طلب إعلان وتتبع",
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

        WindowSectionCard(palette = palette, title = "الشبكات والقواعد المحظورة") {
            Text(
                text = "يقوم مانع الإعلانات باعتراض خوادم الإعلانات وبكسلات التتبع وطلبات الفيديو الدعائية (VAST/VMAP) و DoubleClick و Taboola و Outbrain قبل تحميلها.",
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
                Text("إعادة تحميل الصفحة لتطبيق التغيير", color = palette.accent, fontWeight = FontWeight.SemiBold)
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
        WindowSectionCard(palette = palette, title = "خزنة الكوكيز وقفل الجلسة") {
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Outlined.Lock,
                title = "حفظ الكوكيز بتشفير AES-256",
                subtitle = if (isPermanentCookieLock) "تبقى الجلسات محفوظة ومشفرة محلياً" else "جلسة مؤقتة فقط بدون حفظ الكوكيز",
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
                    text = if (isHomeTab) "مزامنة الكوكيز" else "مزامنة كوكيز هذا الموقع",
                    fontWeight = FontWeight.Bold,
                )
            }
            if (syncedDomains.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "النطاقات المتزامنة ($storedCookieCount ملف تعريف):",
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
            title = "فتح تبويب خفي جديد",
            subtitle = "جلسة معزولة بدون حفظ سجل أو كاش",
            accent = BrowserIncognitoAccent,
            onClick = onOpenPrivateTab,
        )

        WindowActionTile(
            palette = palette,
            icon = Icons.Rounded.DeleteSweep,
            title = "مسح الذاكرة المؤقتة والسجل",
            subtitle = "إزالة ملفات الكاش وسجل التصفح المخزن",
            accent = AmberWarning,
            onClick = onClearBrowserCache,
        )

        if (storedCookieCount > 0) {
            WindowActionTile(
                palette = palette,
                icon = Icons.Outlined.DeleteOutline,
                title = if (confirmClearVault) "اضغط مجدداً لتأكيد المسح" else "مسح خزنة الكوكيز المشفرة",
                subtitle = "حذف جميع ملفات الكوكيز المحفوظة ($storedCookieCount)",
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
            text = "اختر محرك البحث الافتراضي المستخدم عند الكتابة في شريط العنوان.",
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
                    text = "معاينة فورية للنص ($zoomPercent%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "يتغير حجم نصوص صفحات الويب بسلاسة ليناسب راحتك أثناء القراءة والتصفح.",
                    fontSize = (14f * scaleFactor).sp,
                    lineHeight = (21f * scaleFactor).sp,
                    color = palette.textPrimary,
                )
            }
        }

        if (isHomeTab) {
            Text(
                text = "افتح أي صفحة موقع لتطبيق نسبة التكبير مباشرة.",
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
                Icon(Icons.Rounded.ZoomOut, contentDescription = "تصغير النص", tint = palette.textPrimary)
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
                Icon(Icons.Rounded.ZoomIn, contentDescription = "تكبير النص", tint = palette.accent)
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
            Text("إعادة ضبط إلى 100%", color = palette.textPrimary)
        }
    }
}

@Composable
private fun VpnWindowContent(
    palette: BrowserThemePalette,
    isVpnActive: Boolean,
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
                        text = if (isVpnActive) "متصل بـ 1.1.1.1 DNS" else "غير متصل بـ 1.1.1.1 DNS",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = if (isVpnActive) {
                            "نفق Cloudflare 1.1.1.1 المشفر يحمي استعلامات التصفح على جهازك"
                        } else {
                            "فعّل التشفير عبر Cloudflare 1.1.1.1 DNS لخصوصية وسرعة أفضل"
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
                text = if (isVpnActive) "قطع الاتصال بـ 1.1.1.1 VPN" else "الاتصال بـ 1.1.1.1 VPN",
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
                    contentDescription = "مسح البحث",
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
