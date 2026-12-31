package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.webkit.WebView
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BrowserPreferencesStore
import com.example.data.local.BrowserSearchEngine
import com.example.data.local.SiteLogoFetcher
import com.example.vault.browser.EphemeralSessionManager
import kotlinx.coroutines.launch

import com.example.data.local.BrowserBookmark
import com.example.data.local.BrowserDownloadRecord
import com.example.data.local.BrowserHistoryEntry
import com.example.data.local.BrowserPinnedSite
import com.example.vault.browser.VideoElementTelemetry

@Composable
internal fun BrowserPanelOverlays(
    palette: BrowserThemePalette,
    context: Context,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    browserPrefs: BrowserPreferencesStore,
    ephemeralSessionManager: EphemeralSessionManager,
    activeTab: BrowserTabState,
    tabs: List<BrowserTabState>,
    activeTabIndex: Int,
    activeWebView: WebView?,
    webViews: Map<String, WebView>,
    tabThumbnails: Map<String, Bitmap>,
    tabFavicons: Map<String, Bitmap>,
    sniffedVideoUrlsByTab: Map<String, List<String>>,
    activeDetectedVideo: VideoElementTelemetry?,
    isVaultPrivateBrowser: Boolean,
    enableEditableSpeedDials: Boolean,
    isCurrentBookmarked: Boolean,
    isCurrentPinnedToHome: Boolean,
    isDesktopMode: Boolean,
    isForceDarkWeb: Boolean,
    isBottomAddressBar: Boolean,
    isVpnActive: Boolean,
    vpnQueriesResolved: Long,
    adBlockEnabled: Boolean,
    blockedAdsCount: Int,
    isPermanentCookieLock: Boolean,
    syncedDomains: List<String>,
    storedCookieCount: Int,
    searchEngine: BrowserSearchEngine,
    zoomPercent: Int,
    historyEntries: List<BrowserHistoryEntry>,
    bookmarks: List<BrowserBookmark>,
    browserDownloads: List<BrowserDownloadRecord>,
    pinnedSites: List<BrowserPinnedSite>,
    statusMessage: String?,
    localStatusBanner: String?,
    showMenuSheet: Boolean,
    showSiteInfoSheet: Boolean,
    showTabsBarTray: Boolean,
    activeSubTray: BrowserSubTray?,
    contextMenuTarget: BrowserContextMenuTarget?,
    readerArticle: ReaderModeArticle?,
    featureWindowStack: List<BrowserFeatureWindow>,
    activeFeatureWindow: BrowserFeatureWindow?,
    onShowMenuSheetChange: (Boolean) -> Unit,
    onShowSiteInfoSheetChange: (Boolean) -> Unit,
    onShowTabsBarTrayChange: (Boolean) -> Unit,
    onActiveSubTrayChange: (BrowserSubTray?) -> Unit,
    onContextMenuTargetChange: (BrowserContextMenuTarget?) -> Unit,
    onReaderArticleChange: (ReaderModeArticle?) -> Unit,
    onLocalStatusBannerChange: (String?) -> Unit,
    onSelectTab: (Int) -> Unit,
    onCloseTab: (Int) -> Unit,
    onCloseAllTabs: (Boolean) -> Unit,
    onOpenNewTab: (initialUrl: String, incognito: Boolean) -> Unit,
    onOpenFeatureWindow: (BrowserFeatureWindow) -> Unit,
    onPopFeatureWindow: () -> Unit,
    onCloseAllFeatureWindows: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleVpn: () -> Unit,
    onExtractReaderMode: () -> Unit,
    onTriggerPull: (String?) -> Unit,
    onCaptureTabThumbnail: (String, WebView?) -> Unit,
    onOpenUrl: (String) -> Unit,
    onClearSiteCookies: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String, String) -> Unit,
    onEnqueueDownload: (dlUrl: String, userAgent: String?, contentDisposition: String?, mimetype: String?) -> Unit,
    onTogglePermanentCookieLock: () -> Unit,
    onManualSyncCookies: (String) -> Unit,
    onClearCookies: () -> Unit,
    onPullCurrentPage: (String) -> Unit,
    onApplyZoomPercent: (Int) -> Unit,
    onResetZoom: () -> Unit,
) {
        // 1. Samsung Browser Beta Floating Menu Popover
        BrowserWorldMenuSheet(
            visible = showMenuSheet,
            palette = palette,
            isHomeTab = activeTab.isHome,
            isVaultPrivateBrowser = isVaultPrivateBrowser,
            isCurrentBookmarked = isCurrentBookmarked,
            isCurrentPinnedToHome = isCurrentPinnedToHome,
            isDesktopMode = isDesktopMode,
            isForceDarkWeb = isForceDarkWeb,
            isBottomAddressBar = isBottomAddressBar,
            adBlockEnabled = adBlockEnabled,
            hasActiveVideoDetected = !activeTab.isHome && (
                sniffedVideoUrlsByTab[activeTab.id].orEmpty().isNotEmpty() ||
                    (activeDetectedVideo != null && !activeDetectedVideo!!.isLikelyAd)
                ),
            onDismiss = { onShowMenuSheetChange(false) },
            onReload = { webViews[activeTab.id]?.reload() },
            onToggleBookmark = {
                val url = webViews[activeTab.id]?.url ?: activeTab.url
                val title = webViews[activeTab.id]?.title ?: activeTab.title
                val added = browserPrefs.toggleBookmark(url, title)
                onLocalStatusBannerChange(if (added) "Saved to Bookmarks" else "Removed from Bookmarks")
            },
            onCaptureOrDownload = { onTriggerPull(null) },
            onShareUrl = { onShareUrl(webViews[activeTab.id]?.url ?: activeTab.url, activeTab.title) },
            onOpenSiteInfo = { onShowSiteInfoSheetChange(true) },
            onOpenAdBlockers = { onOpenFeatureWindow(BrowserFeatureWindow.AD_BLOCKERS) },
            onOpenPrivacy = { onOpenFeatureWindow(BrowserFeatureWindow.PRIVACY) },
            onOpenAddPageTo = { onOpenFeatureWindow(BrowserFeatureWindow.ADD_PAGE_TO) },
            onOpenTextSize = { onOpenFeatureWindow(BrowserFeatureWindow.TEXT_SIZE) },
            onNewTab = { onOpenNewTab(HOME_TAB_URL, isVaultPrivateBrowser) },
            onNewPrivateTab = { onOpenNewTab(HOME_TAB_URL, true) },
            onOpenHistory = { onOpenFeatureWindow(BrowserFeatureWindow.HISTORY) },
            onOpenDownloads = { onOpenFeatureWindow(BrowserFeatureWindow.DOWNLOADS) },
            onOpenBookmarks = { onOpenFeatureWindow(BrowserFeatureWindow.BOOKMARKS) },
            onOpenReaderMode = { onExtractReaderMode() },
            onOpenFindInPage = {
                onActiveSubTrayChange(if (activeSubTray == BrowserSubTray.FIND) null else BrowserSubTray.FIND)
            },
            onToggleDesktopMode = { onToggleDesktopMode() },
            onToggleForceDarkWeb = { browserPrefs.setForceDarkWeb(it) },
            onToggleBottomAddressBar = { browserPrefs.setBottomAddressBar(it) },
            onTogglePinToHome = {
                val url = webViews[activeTab.id]?.url ?: activeTab.url
                val title = webViews[activeTab.id]?.title ?: activeTab.title
                if (isCurrentPinnedToHome) {
                    val existing = browserPrefs.pinnedSites.value.firstOrNull {
                        it.url.trim().trimEnd('/').equals(url.trim().trimEnd('/'), ignoreCase = true)
                    }
                    if (existing != null && browserPrefs.deletePinnedSite(existing.id)) {
                        onLocalStatusBannerChange("Removed from Start Page")
                    }
                } else {
                    val added = browserPrefs.addPinnedSite(title, url)
                    if (added != null) {
                        onLocalStatusBannerChange("Pinned to Start Page")
                        if (added.logoPath.isNullOrBlank()) {
                            coroutineScope.launch {
                                val fetched = SiteLogoFetcher.fetchAndCacheLogo(
                                    context = context,
                                    siteUrl = added.url,
                                    forceRefresh = true,
                                )
                                if (!fetched.isNullOrBlank()) {
                                    browserPrefs.updatePinnedSiteLogo(added.id, fetched)
                                }
                            }
                        }
                    }
                }
            },
            onOpenSettings = { onOpenFeatureWindow(BrowserFeatureWindow.SETTINGS) },
        )

        // 2. Site Info & Privacy Shield Sheet
        BrowserSiteInfoSheet(
            visible = showSiteInfoSheet,
            palette = palette,
            isHomeTab = activeTab.isHome,
            pageUrl = activeTab.url,
            isIncognitoTab = activeTab.isIncognito,
            isVaultPrivateBrowser = isVaultPrivateBrowser,
            isPermanentCookieLock = isPermanentCookieLock,
            adBlockEnabled = adBlockEnabled,
            blockedAdsCount = blockedAdsCount,
            isVpnActive = isVpnActive,
            storedCookieCount = storedCookieCount,
            onDismiss = { onShowSiteInfoSheetChange(false) },
            onSetAdBlockEnabled = { browserPrefs.setAdBlockEnabled(it) },
            onToggleVpn = { onToggleVpn() },
            onClearSiteCookies = { url -> onClearSiteCookies(url) },
            onSyncSiteCookies = { url -> onManualSyncCookies(url) },
            onClearAllSession = {
                ephemeralSessionManager.clearSessionData(activeWebView)
                onLocalStatusBannerChange("Session data & cookies cleared")
            },
        )

        // 3. Long-Press WebView Link/Image Context Menu Sheet
        BrowserContextMenuSheet(
            target = contextMenuTarget,
            palette = palette,
            isVaultPrivateBrowser = isVaultPrivateBrowser,
            onDismiss = { onContextMenuTargetChange(null) },
            onOpenInNewTab = { url, incognito -> onOpenNewTab(url, incognito) },
            onCopyLink = { url -> onCopyUrl(url) },
            onShareLink = { url -> onShareUrl(url, activeTab.title) },
            onSaveImage = { imageUrl ->
                onEnqueueDownload(
                    imageUrl, null, null, "image/*",
                )
            },
        )

        // 4. Distraction-Free Reader Mode Overlay
        BrowserReaderModeSheet(
            article = readerArticle,
            palette = palette,
            onDismiss = { onReaderArticleChange(null) },
        )

        // 5. Fullscreen Tabs Overview Grid Overlay
        val tabPreviews = tabs.mapIndexed { idx, tab ->
            BrowserTabPreviewItem(
                index = idx,
                id = tab.id,
                title = tab.title,
                url = tab.url,
                isHome = tab.isHome,
                isIncognito = tab.isIncognito,
                isActive = idx == activeTabIndex,
                thumbnail = tabThumbnails[tab.id],
                favicon = tabFavicons[tab.id],
            )
        }
        BrowserTabsOverviewOverlay(
            visible = showTabsBarTray,
            tabs = tabPreviews,
            activeThumbnail = tabThumbnails[activeTab.id],
            onSelectTab = { selectedIdx ->
                if (!activeTab.isHome && selectedIdx != activeTabIndex) {
                    onCaptureTabThumbnail(activeTab.id, webViews[activeTab.id])
                }
                onSelectTab(selectedIdx.coerceIn(0, tabs.lastIndex))
                onShowTabsBarTrayChange(false)
            },
            onCloseTab = { idx -> onCloseTab(idx) },
            onAddTab = { incognito -> onOpenNewTab(HOME_TAB_URL, incognito) },
            onCloseAllTabs = { incognitoOnly -> onCloseAllTabs(incognitoOnly) },
            onDismiss = { onShowTabsBarTrayChange(false) },
            isVaultPrivateBrowser = isVaultPrivateBrowser,
        )

        // 6. Browser Feature Windows (History, Downloads, Bookmarks, Settings, AdBlock, Privacy, SearchEngine, TextSize, VPN)
        BrowserFeatureWindowHost(
            palette = palette,
            currentWindow = activeFeatureWindow,
            canNavigateBackInWindow = featureWindowStack.size > 1,
            onNavigateToWindow = { onOpenFeatureWindow(it) },
            onBackWindow = { onPopFeatureWindow() },
            onCloseAllWindows = { onCloseAllFeatureWindows() },
            isHomeTab = activeTab.isHome,
            activePageUrl = activeWebView?.url ?: activeTab.url,
            activePageTitle = activeWebView?.title ?: activeTab.title,
            isCurrentBookmarked = isCurrentBookmarked,
            isCurrentPinnedToHome = isCurrentPinnedToHome,
            enableEditableSpeedDials = enableEditableSpeedDials,
            activeDetectedVideo = activeDetectedVideo,
            statusMessage = statusMessage ?: localStatusBanner,
            historyEntries = historyEntries,
            bookmarks = bookmarks,
            downloads = browserDownloads,
            adBlockEnabled = adBlockEnabled,
            blockedAdsCount = blockedAdsCount,
            isVpnActive = isVpnActive,
            vpnQueriesResolved = vpnQueriesResolved,
            isDesktopMode = isDesktopMode,
            isForceDarkWeb = isForceDarkWeb,
            isBottomAddressBar = isBottomAddressBar,
            isPermanentCookieLock = isPermanentCookieLock,
            isVaultPrivateBrowser = isVaultPrivateBrowser,
            isIncognitoTab = activeTab.isIncognito,
            syncedDomains = syncedDomains,
            storedCookieCount = storedCookieCount,
            searchEngine = searchEngine,
            zoomPercent = zoomPercent,
            onOpenUrl = { onOpenUrl(it) },
            onRemoveHistoryEntry = { browserPrefs.removeHistoryEntry(it) },
            onClearHistory = { browserPrefs.clearHistory() },
            onRemoveBookmark = { browserPrefs.removeBookmark(it) },
            onToggleBookmark = {
                val url = webViews[activeTab.id]?.url ?: activeTab.url
                val title = webViews[activeTab.id]?.title ?: activeTab.title
                val added = browserPrefs.toggleBookmark(url, title)
                onLocalStatusBannerChange(if (added) "Saved to Bookmarks" else "Removed from Bookmarks")
            },
            onTogglePinToHome = {
                val url = webViews[activeTab.id]?.url ?: activeTab.url
                val title = webViews[activeTab.id]?.title ?: activeTab.title
                if (isCurrentPinnedToHome) {
                    val existing = browserPrefs.pinnedSites.value.firstOrNull {
                        it.url.trim().trimEnd('/').equals(url.trim().trimEnd('/'), ignoreCase = true)
                    }
                    if (existing != null && browserPrefs.deletePinnedSite(existing.id)) {
                        onLocalStatusBannerChange("Removed from Start Page")
                    }
                } else {
                    val added = browserPrefs.addPinnedSite(title, url)
                    if (added != null) {
                        onLocalStatusBannerChange("Pinned to Start Page")
                    }
                }
            },
            onResetPinnedSites = {
                browserPrefs.resetPinnedSitesToDefault()
                onLocalStatusBannerChange("Default pinned sites restored")
            },
            onPullCurrentPage = { onTriggerPull(null) },
            onPullCustomUrl = { custom -> onTriggerPull(custom) },
            onRemoveDownload = { browserPrefs.removeBrowserDownload(it) },
            onClearDownloads = { browserPrefs.clearBrowserDownloads() },
            onCopyUrl = { onCopyUrl(webViews[activeTab.id]?.url ?: activeTab.url) },
            onShareUrl = { onShareUrl(webViews[activeTab.id]?.url ?: activeTab.url, activeTab.title) },
            onToggleDesktopMode = { onToggleDesktopMode() },
            onSetForceDarkWeb = { browserPrefs.setForceDarkWeb(it) },
            onSetBottomAddressBar = { browserPrefs.setBottomAddressBar(it) },
            onOpenPrivateTab = { onOpenNewTab(HOME_TAB_URL, true) },
            onSetAdBlockEnabled = { browserPrefs.setAdBlockEnabled(it) },
            onReloadCurrentPage = { webViews[activeTab.id]?.reload() },
            onToggleVpn = { onToggleVpn() },
            onTogglePermanentCookieLock = { onTogglePermanentCookieLock() },
            onManualSyncCookies = {
                val target = webViews[activeTab.id]?.url?.takeIf { it.startsWith("http", ignoreCase = true) }
                    ?: "https://www.instagram.com/"
                onManualSyncCookies(target)
            },
            onClearCookies = { onClearCookies() },
            onClearBrowserCache = {
                webViews.values.forEach { wv -> wv.clearCache(true) }
                browserPrefs.clearHistory()
                onLocalStatusBannerChange("Cache and browsing history cleared")
            },
            onSelectSearchEngine = { browserPrefs.setSearchEngine(it) },
            onSetZoomPercent = { onApplyZoomPercent(it) },
            onResetZoom = { onResetZoom() },
        )

}
