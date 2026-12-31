package com.example.ui.components

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.net.VpnService
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BrowserOmniboxUrlResolver
import com.example.data.local.BrowserPreferencesStore
import com.example.data.local.BrowserProfile
import com.example.data.local.BrowserSearchEngine
import com.example.data.local.SiteLogoFetcher
import com.example.engine.network.CloudflareDnsVpnService
import com.example.vault.browser.EphemeralSessionManager
import com.example.vault.browser.InterceptedMediaRequest
import com.example.vault.browser.RateLimiterUiStatus
import com.example.vault.browser.VaultWebSnapshot
import com.example.vault.browser.VaultWebViewMonitor
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun DownloadedVideosBrowserPanel(
    syncedDomains: List<String>,
    storedCookieCount: Int,
    isPermanentCookieLock: Boolean,
    statusMessage: String?,
    onAutoSyncCookies: (String) -> Unit,
    onManualSyncCookies: (String) -> Unit,
    onRestoreCookiesToBrowser: () -> Unit,
    onTogglePermanentCookieLock: () -> Unit,
    onClearCookies: () -> Unit,
    onPullCurrentPage: (String) -> Unit,
    onExitBrowser: () -> Unit,
    onDismissStatus: () -> Unit,
    onBindWebViewRef: (WebView?) -> Unit,
    modifier: Modifier = Modifier,
    isVaultPrivateBrowser: Boolean = false,
    enableEditableSpeedDials: Boolean = true,
    exitButtonLabel: String = "Videos",
    onBeforeExternalFlow: () -> Unit = {},
    onDirectDownloadIntercepted: ((url: String, mimeType: String?) -> Boolean)? = null,
    webViewMonitor: VaultWebViewMonitor = remember { VaultWebViewMonitor() },
    ephemeralSessionManager: EphemeralSessionManager = remember {
        EphemeralSessionManager(initialEphemeralMode = !isPermanentCookieLock)
    },
    rateLimiterStatus: RateLimiterUiStatus = RateLimiterUiStatus(),
    onPullCurrentPageWithMedia: ((
        pageUrl: String,
        activeWebView: WebView?,
        sniffedVideoUrls: List<String>,
        sniffedAudioUrls: List<String>,
        snapshot: VaultWebSnapshot?,
        interceptedMedia: List<InterceptedMediaRequest>,
    ) -> Unit)? = null,
    viewportOverlayContent: @Composable BoxScope.(
        currentPageUrl: String,
        isHomeTab: Boolean,
        activeWebView: WebView?,
        sniffedVideoUrls: List<String>,
        sniffedAudioUrls: List<String>,
        getInterceptedMedia: () -> List<InterceptedMediaRequest>,
    ) -> Unit = { _, _, _, _, _, _ -> },
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val omniboxFocusRequester = remember { FocusRequester() }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    val browserProfile = if (isVaultPrivateBrowser) BrowserProfile.VAULT else BrowserProfile.STANDARD
    val browserPrefs = remember(context, browserProfile) {
        BrowserPreferencesStore.getInstance(context, browserProfile)
    }
    val hasAcceptedOnboarding by browserPrefs.hasAcceptedOnboarding.collectAsStateWithLifecycle()
    val heroBannerDismissed by browserPrefs.heroBannerDismissed.collectAsStateWithLifecycle()
    val bookmarks by browserPrefs.bookmarks.collectAsStateWithLifecycle()
    val historyEntries by browserPrefs.history.collectAsStateWithLifecycle()
    val browserDownloads by browserPrefs.browserDownloads.collectAsStateWithLifecycle()
    val adBlockEnabled by browserPrefs.adBlockEnabled.collectAsStateWithLifecycle()
    val searchEngine by browserPrefs.searchEngine.collectAsStateWithLifecycle()
    val pinnedSites by browserPrefs.pinnedSites.collectAsStateWithLifecycle()
    val isBottomAddressBar by browserPrefs.bottomAddressBar.collectAsStateWithLifecycle()
    val isForceDarkWeb by browserPrefs.forceDarkWeb.collectAsStateWithLifecycle()
    val latestForceDarkWeb by rememberUpdatedState(isForceDarkWeb)

    val isVpnActive by CloudflareDnsVpnService.isVpnActive.collectAsStateWithLifecycle()
    val vpnErrorMessage by CloudflareDnsVpnService.vpnErrorMessage.collectAsStateWithLifecycle()
    val vpnQueriesResolved by CloudflareDnsVpnService.dnsQueriesResolved.collectAsStateWithLifecycle()
    val isEphemeralSession by ephemeralSessionManager.isEphemeralMode.collectAsStateWithLifecycle()
    val latestPermanentCookieLock by rememberUpdatedState(isPermanentCookieLock)
    val latestOnAutoSyncCookies by rememberUpdatedState(onAutoSyncCookies)

    if (!hasAcceptedOnboarding) {
        BrowserOnboardingScreen(
            isVaultPrivateBrowser = isVaultPrivateBrowser,
            onContinue = { browserPrefs.acceptOnboarding() },
            onExitBrowser = onExitBrowser,
            modifier = modifier,
        )
        return
    }

    val tabs = remember(isVaultPrivateBrowser) {
        mutableStateListOf(BrowserTabState(isIncognito = isVaultPrivateBrowser))
    }
    val tabUrlsById = remember { ConcurrentHashMap<String, String>() }
    var activeTabIndex by remember { mutableIntStateOf(0) }
    val activeTab = tabs.getOrElse(activeTabIndex) { tabs.first() }
    val palette = rememberBrowserPalette(isIncognito = activeTab.isIncognito || isVaultPrivateBrowser)

    val webViews = remember { mutableStateMapOf<String, WebView>() }
    val loadedInitialUrlTabIds = remember { mutableStateMapOf<String, Boolean>() }
    var isCookieSessionReady by remember(browserProfile) { mutableStateOf(false) }
    val tabThumbnails = remember { mutableStateMapOf<String, Bitmap>() }
    val tabFavicons = remember { mutableStateMapOf<String, Bitmap>() }
    val sniffedVideoUrlsByTab = remember { mutableStateMapOf<String, List<String>>() }
    val sniffedAudioUrlsByTab = remember { mutableStateMapOf<String, List<String>>() }

    var addressText by remember { mutableStateOf("") }
    var isUrlFocused by remember { mutableStateOf(false) }
    var omniboxFocusRequestId by remember { mutableIntStateOf(0) }
    var clipboardPreview by remember { mutableStateOf<String?>(null) }

    var showMenuSheet by remember { mutableStateOf(false) }
    var showSiteInfoSheet by remember { mutableStateOf(false) }
    var showTabsBarTray by remember { mutableStateOf(false) }
    var activeSubTray by remember { mutableStateOf<BrowserSubTray?>(null) }
    var contextMenuTarget by remember { mutableStateOf<BrowserContextMenuTarget?>(null) }
    var readerArticle by remember { mutableStateOf<ReaderModeArticle?>(null) }

    val featureWindowStack = remember { mutableStateListOf<BrowserFeatureWindow>() }
    val activeFeatureWindow = featureWindowStack.lastOrNull()
    val activeDetectedVideo by webViewMonitor.activeVideoTelemetry.collectAsStateWithLifecycle()
    var isDesktopMode by remember { mutableStateOf(false) }
    var localStatusBanner by remember { mutableStateOf<String?>(null) }

    // Pull-to-refresh states (top and bottom bars remain permanently visible)
    var pullDragOffsetPx by remember { mutableFloatStateOf(0f) }
    var isPullRefreshing by remember { mutableStateOf(false) }
    val pullTriggerPx = with(density) { 88.dp.toPx() }
    val maxPullPx = with(density) { 128.dp.toPx() }

    val barsVisible = true

    val blockedAdsCounter = remember { AtomicInteger(0) }
    var blockedAdsCount by remember { mutableIntStateOf(0) }

    var findQuery by remember { mutableStateOf("") }
    var findMatchIndex by remember { mutableIntStateOf(0) }
    var findTotalMatches by remember { mutableIntStateOf(0) }

    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    var zoomPercent by remember { mutableIntStateOf(100) }
    var cssFallbackZoom by remember { mutableIntStateOf(100) }
    var baseScale by remember { mutableStateOf<Float?>(null) }

    fun openFeatureWindow(window: BrowserFeatureWindow) {
        showMenuSheet = false
        showSiteInfoSheet = false
        showTabsBarTray = false
        if (featureWindowStack.lastOrNull() != window) {
            featureWindowStack.add(window)
        }
    }

    fun popFeatureWindow() {
        if (featureWindowStack.isNotEmpty()) {
            featureWindowStack.removeAt(featureWindowStack.lastIndex)
        }
    }

    fun closeAllFeatureWindows() {
        featureWindowStack.clear()
    }

    val activeWebView = webViews[activeTab.id]
    val isCurrentBookmarked = !activeTab.isHome && browserPrefs.isBookmarked(activeTab.url)
    val isCurrentPinnedToHome = !activeTab.isHome &&
        enableEditableSpeedDials &&
        browserPrefs.isPinnedSite(activeWebView?.url ?: activeTab.url)

    val omniboxSuggestions = remember(addressText, bookmarks, historyEntries, searchEngine, activeTab.isIncognito, isVaultPrivateBrowser) {
        browserPrefs.getOmniboxSuggestions(
            query = addressText,
            engine = searchEngine,
            includeHistory = !isVaultPrivateBrowser && !activeTab.isIncognito,
            limit = 6,
        )
    }

    fun refreshDetectedClipboardLink() {
        clipboardPreview = extractClipboardDetectedLink(context)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    BrowserPanelEffects(
        context = context, lifecycleOwner = lifecycleOwner, browserProfile = browserProfile,
        browserPrefs = browserPrefs, webViewMonitor = webViewMonitor, ephemeralSessionManager = ephemeralSessionManager,
        activeTab = activeTab, activeWebView = activeWebView, webViews = webViews, tabUrlsById = tabUrlsById,
        tabs = tabs, pinnedSites = pinnedSites, enableEditableSpeedDials = enableEditableSpeedDials,
        isUrlFocused = isUrlFocused, isForceDarkWeb = isForceDarkWeb, isPullRefreshing = isPullRefreshing,
        localStatusBanner = localStatusBanner, isPermanentCookieLock = isPermanentCookieLock,
        isCookieSessionReady = isCookieSessionReady, isVaultPrivateBrowser = isVaultPrivateBrowser,
        onRestoreCookiesToBrowser = onRestoreCookiesToBrowser, onBindWebViewRef = onBindWebViewRef,
        onRefreshClipboard = ::refreshDetectedClipboardLink, onLocalStatusBannerChange = { localStatusBanner = it },
        onPullRefreshingChange = { isPullRefreshing = it },
        loadedInitialUrlTabIds = loadedInitialUrlTabIds, tabThumbnails = tabThumbnails, tabFavicons = tabFavicons,
        activeSubTray = activeSubTray, latestPermanentCookieLock = latestPermanentCookieLock,
        latestOnAutoSyncCookies = latestOnAutoSyncCookies, onAddressTextChange = { addressText = it },
        onActiveSubTrayChange = { activeSubTray = it },
        onExitFullscreenVideo = {
            runCatching { customViewCallback?.onCustomViewHidden() }
            customFullscreenView = null
            customViewCallback = null
        },
        onCookieSessionReadyChange = { isCookieSessionReady = it },
    )
    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            CloudflareDnsVpnService.start(context.applicationContext)
            localStatusBanner = "Starting 1.1.1.1 Cloudflare DNS VPN..."
        } else {
            localStatusBanner = "VPN permission denied"
        }
    }

    LaunchedEffect(vpnErrorMessage) {
        val err = vpnErrorMessage
        if (!err.isNullOrBlank()) {
            localStatusBanner = err
            CloudflareDnsVpnService.clearVpnError()
        }
    }

    LaunchedEffect(isVpnActive) {
        if (isVpnActive && localStatusBanner?.startsWith("Starting 1.1.1.1") == true) {
            localStatusBanner = "Connected to 1.1.1.1 Cloudflare DNS"
        }
    }

    fun toggleCloudflareVpn() {
        val appCtx = context.applicationContext
        if (isVpnActive) {
            CloudflareDnsVpnService.stop(appCtx)
            localStatusBanner = "1.1.1.1 VPN tunnel disconnected"
            return
        }
        val prepareIntent = runCatching { VpnService.prepare(appCtx) }.getOrNull()
        if (prepareIntent != null) {
            onBeforeExternalFlow()
            runCatching {
                vpnPermissionLauncher.launch(prepareIntent)
            }.onFailure { err ->
                localStatusBanner = err.message ?: "Unable to request VPN permission"
            }
        } else {
            CloudflareDnsVpnService.start(appCtx)
            localStatusBanner = "Starting 1.1.1.1 Cloudflare DNS VPN..."
        }
    }

    fun captureTabThumbnail(tabId: String, wv: WebView?) = captureBrowserTabThumbnail(tabId, wv, tabThumbnails, tabs.getOrNull(activeTabIndex)?.id)
    fun exitFullscreenVideo() {
        runCatching { customViewCallback?.onCustomViewHidden() }
        customFullscreenView = null
        customViewCallback = null
    }

    BackHandler(
        enabled = customFullscreenView != null ||
            readerArticle != null ||
            contextMenuTarget != null ||
            showSiteInfoSheet ||
            activeFeatureWindow != null ||
            showTabsBarTray ||
            showMenuSheet ||
            activeSubTray != null ||
            isUrlFocused ||
            (!activeTab.isHome && activeTab.canGoBack),
    ) {
        when {
            customFullscreenView != null -> exitFullscreenVideo()
            readerArticle != null -> readerArticle = null
            contextMenuTarget != null -> contextMenuTarget = null
            showSiteInfoSheet -> showSiteInfoSheet = false
            activeFeatureWindow != null -> popFeatureWindow()
            showTabsBarTray -> showTabsBarTray = false
            showMenuSheet -> showMenuSheet = false
            activeSubTray != null -> {
                if (activeSubTray == BrowserSubTray.FIND) {
                    webViews[activeTab.id]?.clearMatches()
                    findQuery = ""
                    findMatchIndex = 0
                    findTotalMatches = 0
                }
                activeSubTray = null
            }
            isUrlFocused -> {
                focusManager.clearFocus()
                isUrlFocused = false
                addressText = if (activeTab.isHome) "" else activeTab.url
            }
            !activeTab.isHome && activeTab.canGoBack -> webViews[activeTab.id]?.goBack()
        }
    }

    fun updateTabById(tabId: String, transform: (BrowserTabState) -> BrowserTabState) {
        val idx = tabs.indexOfFirst { it.id == tabId }
        if (idx >= 0) {
            val updated = transform(tabs[idx])
            tabs[idx] = updated
            tabUrlsById[tabId] = updated.url
        }
    }

    fun focusOmniboxForEditing() {
        if (activeTab.isHome && addressText == HOME_TAB_URL) {
            addressText = ""
        }
        showMenuSheet = false
        showSiteInfoSheet = false
        showTabsBarTray = false
        isUrlFocused = true
        omniboxFocusRequestId += 1
    }

    fun dismissOmniboxFocus() {
        focusManager.clearFocus()
        isUrlFocused = false
        addressText = if (activeTab.isHome) "" else activeTab.url
    }

    fun normalizeInputToUrl(raw: String, engine: BrowserSearchEngine = searchEngine): String {
        val resolved = BrowserOmniboxUrlResolver.resolveInputToUrl(raw, engine)
        return if (resolved == BrowserOmniboxUrlResolver.HOME_URL) HOME_TAB_URL else resolved
    }

    fun applyDesktopSettings(wv: WebView, desktop: Boolean) = applyWebViewDesktopSettings(wv, desktop)
    fun resolveUrlForDesktopMode(url: String, desktop: Boolean): String = resolveDesktopModeUrl(url, desktop)
    fun toggleDesktopMode() = toggleBrowserDesktopMode(isDesktopMode, activeTab, webViews, { isDesktopMode = it }, { addressText = it }, { localStatusBanner = it })
    fun openUrlInActiveTab(raw: String) = openBrowserUrlInActiveTab(raw, searchEngine, activeTab, isDesktopMode, browserPrefs, webViews, loadedInitialUrlTabIds, tabUrlsById, sniffedVideoUrlsByTab, sniffedAudioUrlsByTab, webViewMonitor, ::updateTabById, { addressText = it }, ::dismissOmniboxFocus)
    fun openNewTab(initialUrl: String = HOME_TAB_URL, incognito: Boolean = isVaultPrivateBrowser) {
        val effectiveIncognito = isVaultPrivateBrowser || incognito
        val currentActive = tabs.getOrNull(activeTabIndex)
        if (currentActive != null && !currentActive.isHome) {
            captureTabThumbnail(currentActive.id, webViews[currentActive.id])
        }
        val tab = BrowserTabState(
            title = if (initialUrl == HOME_TAB_URL) {
                if (effectiveIncognito) "Private Tab" else "New Tab"
            } else {
                deriveHostLabel(initialUrl)
            },
            url = initialUrl,
            isIncognito = effectiveIncognito,
        )
        tabs.add(tab)
        activeTabIndex = tabs.lastIndex
        baseScale = null
        zoomPercent = 100
        cssFallbackZoom = 100
        showTabsBarTray = false
        if (effectiveIncognito && !isVaultPrivateBrowser && initialUrl == HOME_TAB_URL) {
            localStatusBanner = "Private tab opened — history will not be saved"
        }
    }

    fun enqueueSystemDownload(dlUrl: String, userAgent: String? = null, contentDisposition: String? = null, mimetype: String? = null) { localStatusBanner = enqueueBrowserSystemDownload(context, browserPrefs, isVaultPrivateBrowser, dlUrl, userAgent, contentDisposition, mimetype) }
    fun clearSiteCookiesForUrl(targetUrl: String) { clearSiteCookiesForOrigin(targetUrl)?.let { localStatusBanner = "Cleared cookies for $it" } }
    fun extractReaderMode() = extractReaderModeFromWebView(activeWebView, { readerArticle = it }, { localStatusBanner = it })
    fun extractDirectUrlFromAddressBar(raw: String): String? = extractDirectUrlFromInput(raw)
    fun urlsMatchSamePage(first: String?, second: String?): Boolean = urlsMatchCanonicalPage(first, second)
    fun resolveTopBarDownloadUrl(): String? = resolveTopBarPullUrl(isUrlFocused, addressText, activeTab.isHome, activeTab.url, activeWebView?.url)
    fun triggerPullFromTopUrl(explicitUrl: String? = null) = triggerBrowserPullFromUrl(explicitUrl, isUrlFocused, addressText, activeTab, activeWebView, webViews, browserPrefs, webViewMonitor, coroutineScope, isVaultPrivateBrowser, sniffedVideoUrlsByTab, sniffedAudioUrlsByTab, onPullCurrentPage, onPullCurrentPageWithMedia, ::dismissOmniboxFocus, { addressText = it }, { localStatusBanner = it })
    fun closeTab(index: Int) = closeBrowserTabAtIndex(index, tabs, activeTabIndex, isVaultPrivateBrowser, webViews, loadedInitialUrlTabIds, tabUrlsById, tabThumbnails, tabFavicons, sniffedVideoUrlsByTab, sniffedAudioUrlsByTab, webViewMonitor, { activeTabIndex = it }, { addressText = it }, onBindWebViewRef)
    fun closeAllTabs(incognitoOnly: Boolean) = closeAllBrowserTabs(incognitoOnly, tabs, activeTabIndex, isVaultPrivateBrowser, webViews, loadedInitialUrlTabIds, tabUrlsById, tabThumbnails, tabFavicons, sniffedVideoUrlsByTab, sniffedAudioUrlsByTab, webViewMonitor, { activeTabIndex = it }, { addressText = it }, onBindWebViewRef, { localStatusBanner = it })
    fun applyZoomPercent(targetPercent: Int) { val clamped = applyWebViewZoom(webViews[activeTab.id], targetPercent); zoomPercent = clamped; cssFallbackZoom = clamped }
    fun resetZoom() { resetWebViewZoom(webViews[activeTab.id]); cssFallbackZoom = 100; zoomPercent = 100 }
    fun runFindInPage(query: String) {
        findQuery = query
        val wv = webViews[activeTab.id] ?: return
        if (query.isBlank()) {
            wv.clearMatches()
            findMatchIndex = 0
            findTotalMatches = 0
        } else {
            wv.findAllAsync(query)
        }
    }

    fun shareUrl(urlToShare: String, title: String = activeTab.title) = shareBrowserLink(context, urlToShare, title, onBeforeExternalFlow)
    fun copyUrl(urlToCopy: String) { if (copyBrowserLink(context, urlToCopy)) localStatusBanner = "Link copied to clipboard" }
    val omniboxComposable: @Composable () -> Unit = {
        BrowserSmartOmniboxBar(
            palette = palette,
            isHomeTab = activeTab.isHome,
            isTabIncognito = activeTab.isIncognito || isVaultPrivateBrowser,
            pageUrl = activeTab.url,
            addressText = addressText,
            onAddressTextChange = { addressText = it },
            isUrlFocused = isUrlFocused,
            onUrlFocusChange = { focused ->
                isUrlFocused = focused
                if (focused && activeTab.isHome && addressText == HOME_TAB_URL) {
                    addressText = ""
                }
            },
            focusRequester = omniboxFocusRequester,
            focusRequestTrigger = omniboxFocusRequestId,
            onDismissOmnibox = { dismissOmniboxFocus() },
            progress = activeTab.progress,
            isVpnActive = isVpnActive,
            isDesktopMode = isDesktopMode,
            adBlockEnabled = adBlockEnabled,
            clipboardPreview = clipboardPreview,
            suggestions = omniboxSuggestions,
            isBottomPlacement = isBottomAddressBar,
            exitButtonLabel = exitButtonLabel,
            isVaultPrivateBrowser = isVaultPrivateBrowser,
            onSubmitInput = { openUrlInActiveTab(it) },
            onPasteAndGo = { pasted ->
                addressText = pasted
                openUrlInActiveTab(pasted)
            },
            onOpenSiteInfo = { showSiteInfoSheet = true },
            onReloadOrStop = {
                val wv = webViews[activeTab.id]
                if (activeTab.progress in 1..99) wv?.stopLoading() else wv?.reload()
            },
            onShareUrl = { shareUrl(webViews[activeTab.id]?.url ?: activeTab.url) },
            onCopyUrl = { copyUrl(webViews[activeTab.id]?.url ?: activeTab.url) },
            onToggleVpn = { toggleCloudflareVpn() },
            onExitBrowser = onExitBrowser,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .testTag("downloaded_videos_browser_panel"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            // Top Smart Omnibox (stays visible on loaded pages; on Vault Start Page URL edits inline in place)
            if (!isBottomAddressBar) {
                AnimatedVisibility(
                    visible = barsVisible && (!activeTab.isHome || (!isVaultPrivateBrowser && isUrlFocused)),
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    omniboxComposable()
                }
            }

            // Main Browser Viewport (Start Page OR Live WebView)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (activeTab.isHome) {
                    BrowserStartPageHome(
                        palette = palette,
                        searchEngine = searchEngine,
                        pinnedSites = pinnedSites,
                        enableEditableSpeedDials = enableEditableSpeedDials,
                        isVaultPrivateBrowser = isVaultPrivateBrowser,
                        exitButtonLabel = exitButtonLabel,
                        heroBannerDismissed = heroBannerDismissed,
                        isSearchActive = !isBottomAddressBar && !isVaultPrivateBrowser && isUrlFocused,
                        isInlineUrlEditable = isVaultPrivateBrowser,
                        inlineAddressText = addressText,
                        onInlineAddressTextChange = { addressText = it },
                        isInlineUrlFocused = isUrlFocused,
                        onInlineUrlFocusChange = { focused ->
                            isUrlFocused = focused
                            if (focused && addressText == HOME_TAB_URL) {
                                addressText = ""
                            }
                        },
                        inlineFocusRequester = omniboxFocusRequester,
                        inlineFocusRequestTrigger = omniboxFocusRequestId,
                        detectedClipboardUrl = clipboardPreview,
                        onSubmitInlineUrl = { openUrlInActiveTab(it) },
                        onPasteClipboardUrl = { pasted ->
                            addressText = pasted
                            isUrlFocused = true
                            omniboxFocusRequestId += 1
                        },
                        onDismissInlineUrl = { dismissOmniboxFocus() },
                        onDismissHeroBanner = { browserPrefs.setHeroBannerDismissed(true) },
                        onHeroPrimaryAction = {
                            if (isVaultPrivateBrowser) {
                                showSiteInfoSheet = true
                            } else {
                                openFeatureWindow(BrowserFeatureWindow.DOWNLOADS)
                            }
                        },
                        onExitBrowser = onExitBrowser,
                        onFocusSearchBar = { focusOmniboxForEditing() },
                        onOpenShortcut = { shortcutUrl -> openUrlInActiveTab(shortcutUrl) },
                        onOpenSettings = { openFeatureWindow(BrowserFeatureWindow.SETTINGS) },
                        onAddPinnedSite = { label, url, previewLogoPath ->
                            val added = browserPrefs.addPinnedSite(label, url, logoPath = previewLogoPath)
                            if (added != null) {
                                localStatusBanner = "Site added & icon fetched"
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
                                true
                            } else {
                                false
                            }
                        },
                        onUpdatePinnedSite = { id, label, url, previewLogoPath ->
                            val updated = browserPrefs.updatePinnedSite(id, label, url, logoPath = previewLogoPath)
                            if (updated) {
                                localStatusBanner = "Pinned site updated"
                                val refreshed = browserPrefs.pinnedSites.value.firstOrNull { it.id == id }
                                if (refreshed != null && refreshed.logoPath.isNullOrBlank()) {
                                    coroutineScope.launch {
                                        val fetched = SiteLogoFetcher.fetchAndCacheLogo(
                                            context = context,
                                            siteUrl = refreshed.url,
                                            forceRefresh = true,
                                        )
                                        if (!fetched.isNullOrBlank()) {
                                            browserPrefs.updatePinnedSiteLogo(refreshed.id, fetched)
                                        }
                                    }
                                }
                            }
                            updated
                        },
                        onDeletePinnedSite = { id ->
                            val deleted = browserPrefs.deletePinnedSite(id)
                            if (deleted) localStatusBanner = "Removed from pinned sites"
                            deleted
                        },
                    )
                } else {
                    key(activeTab.id) {
                        val tabId = activeTab.id
                        BrowserPanelWebView(
                            tabId = tabId, activeTab = activeTab, tabs = tabs, activeTabIndex = activeTabIndex,
                            webViews = webViews, loadedInitialUrlTabIds = loadedInitialUrlTabIds, tabUrlsById = tabUrlsById,
                            tabFavicons = tabFavicons, sniffedVideoUrlsByTab = sniffedVideoUrlsByTab,
                            sniffedAudioUrlsByTab = sniffedAudioUrlsByTab, browserPrefs = browserPrefs,
                            webViewMonitor = webViewMonitor, blockedAdsCounter = blockedAdsCounter, haptic = haptic,
                            isVaultPrivateBrowser = isVaultPrivateBrowser, isEphemeralSession = isEphemeralSession,
                            isDesktopMode = isDesktopMode, isCookieSessionReady = isCookieSessionReady,
                            isUrlFocused = isUrlFocused, adBlockEnabled = adBlockEnabled,
                            latestForceDarkWeb = latestForceDarkWeb, latestPermanentCookieLock = latestPermanentCookieLock,
                            latestOnAutoSyncCookies = latestOnAutoSyncCookies, isPullRefreshing = isPullRefreshing,
                            pullDragOffsetPx = pullDragOffsetPx, pullTriggerPx = pullTriggerPx, maxPullPx = maxPullPx,
                            baseScale = baseScale, zoomPercent = zoomPercent, onBindWebViewRef = onBindWebViewRef,
                            onDirectDownloadIntercepted = onDirectDownloadIntercepted,
                            onAddressTextChange = { addressText = it }, onContextMenuTargetChange = { contextMenuTarget = it },
                            onCustomFullscreenViewChange = { customFullscreenView = it },
                            onCustomViewCallbackChange = { customViewCallback = it },
                            onFindMatchIndexChange = { findMatchIndex = it }, onFindTotalMatchesChange = { findTotalMatches = it },
                            onBlockedAdsCountChange = { blockedAdsCount = it }, onPullRefreshingChange = { isPullRefreshing = it },
                            onPullDragOffsetChange = { pullDragOffsetPx = it }, onBaseScaleChange = { baseScale = it },
                            onZoomPercentChange = { zoomPercent = it },
                            onOpenNewTab = { url, incognito -> openNewTab(url, incognito) },
                            onEnqueueDownload = { u, ua, cd, mt -> enqueueSystemDownload(u, ua, cd, mt) },
                            onUpdateTabById = ::updateTabById, onCaptureTabThumbnail = ::captureTabThumbnail,
                            onExitFullscreenVideo = { exitFullscreenVideo() }, modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Dismiss search/URL overlay cleanly when tapping anywhere outside the omnibox
                // (For Vault Start Page, inline editing stays in place without dimming or overlay blocking)
                if (isUrlFocused && !(isVaultPrivateBrowser && activeTab.isHome)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (isVaultPrivateBrowser) Color.Transparent else Color.Black.copy(alpha = 0.56f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                dismissOmniboxFocus()
                            }
                            .testTag("browser_omnibox_dismiss_scrim"),
                    )
                }

                BrowserPullRefreshPill(palette, pullDragOffsetPx, isPullRefreshing, pullTriggerPx)
                customFullscreenView?.let { BrowserFullscreenVideoOverlay(it) }
                // Host Viewport Overlay (e.g., Vault FloatingBlackholeDownloadOverlay)
                val resolvedOverlayUrl = resolveTopBarDownloadUrl()
                val loadedOverlayUrl = activeWebView?.url?.takeIf { it.startsWith("http", ignoreCase = true) }
                    ?: activeTab.url.takeIf { it.startsWith("http", ignoreCase = true) }
                val overlayMatchesWebView = !activeTab.isHome &&
                    activeWebView != null &&
                    resolvedOverlayUrl != null &&
                    urlsMatchSamePage(resolvedOverlayUrl, loadedOverlayUrl)

                viewportOverlayContent(
                    resolvedOverlayUrl.orEmpty(),
                    resolvedOverlayUrl == null,
                    if (overlayMatchesWebView) activeWebView else null,
                    if (overlayMatchesWebView) sniffedVideoUrlsByTab[activeTab.id].orEmpty() else emptyList(),
                    if (overlayMatchesWebView) sniffedAudioUrlsByTab[activeTab.id].orEmpty() else emptyList(),
                    {
                        if (overlayMatchesWebView) {
                            webViewMonitor.getInterceptedRequests(activeTab.id)
                        } else {
                            emptyList()
                        }
                    },
                )
            }

            BrowserStatusAndFindBanners(
                palette = palette, statusMessage = statusMessage, localStatusBanner = localStatusBanner,
                activeSubTray = activeSubTray, isHomeTab = activeTab.isHome, findQuery = findQuery,
                findMatchIndex = findMatchIndex, findTotalMatches = findTotalMatches,
                onDismissStatus = onDismissStatus, onDismissBanner = { localStatusBanner = null },
                onFindQueryChange = { runFindInPage(it) }, onFindPrev = { activeWebView?.findNext(false) },
                onFindNext = { activeWebView?.findNext(true) },
                onCloseFind = { activeSubTray = null; findQuery = ""; findMatchIndex = 0; findTotalMatches = 0; activeWebView?.clearMatches() },
            )
            // Bottom Address Bar + Clean 5-Button Bottom Navigation Bar (Auto-Hiding)
            AnimatedVisibility(
                visible = barsVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isBottomAddressBar) {
                        omniboxComposable()
                    }
                    val hasVideoBadge = !activeTab.isHome && (
                        sniffedVideoUrlsByTab[activeTab.id].orEmpty().isNotEmpty() ||
                            (activeDetectedVideo != null && !activeDetectedVideo!!.isLikelyAd)
                        )
                    BrowserBottomNavBar(
                        palette = palette,
                        canGoBack = !activeTab.isHome && activeTab.canGoBack,
                        canGoForward = !activeTab.isHome && activeTab.canGoForward,
                        isHomeTab = activeTab.isHome,
                        tabsCount = tabs.size,
                        hasActiveVideoBadge = hasVideoBadge,
                        isMenuOpen = showMenuSheet,
                        onBack = { webViews[activeTab.id]?.goBack() },
                        onForward = { webViews[activeTab.id]?.goForward() },
                        onHomeOrSearch = {
                            if (activeTab.isHome) {
                                focusOmniboxForEditing()
                            } else {
                                openUrlInActiveTab("")
                            }
                        },
                        onPullOrCaptureMedia = { triggerPullFromTopUrl() },
                        onOpenBookmarks = { openFeatureWindow(BrowserFeatureWindow.BOOKMARKS) },
                        onOpenTabs = {
                            if (!activeTab.isHome) {
                                captureTabThumbnail(activeTab.id, webViews[activeTab.id])
                            }
                            showMenuSheet = false
                            showSiteInfoSheet = false
                            showTabsBarTray = !showTabsBarTray
                        },
                        onToggleMenu = { showMenuSheet = !showMenuSheet },
                    )
                }
            }
        }

        BrowserPanelOverlays(
            palette = palette, context = context, coroutineScope = coroutineScope, browserPrefs = browserPrefs,
            ephemeralSessionManager = ephemeralSessionManager, activeTab = activeTab, tabs = tabs,
            activeTabIndex = activeTabIndex, activeWebView = activeWebView, webViews = webViews,
            tabThumbnails = tabThumbnails, tabFavicons = tabFavicons, sniffedVideoUrlsByTab = sniffedVideoUrlsByTab,
            activeDetectedVideo = activeDetectedVideo, isVaultPrivateBrowser = isVaultPrivateBrowser,
            enableEditableSpeedDials = enableEditableSpeedDials, isCurrentBookmarked = isCurrentBookmarked,
            isCurrentPinnedToHome = isCurrentPinnedToHome, isDesktopMode = isDesktopMode, isForceDarkWeb = isForceDarkWeb,
            isBottomAddressBar = isBottomAddressBar, isVpnActive = isVpnActive, vpnQueriesResolved = vpnQueriesResolved,
            adBlockEnabled = adBlockEnabled, blockedAdsCount = blockedAdsCount, isPermanentCookieLock = isPermanentCookieLock,
            syncedDomains = syncedDomains, storedCookieCount = storedCookieCount, searchEngine = searchEngine,
            zoomPercent = zoomPercent, historyEntries = historyEntries, bookmarks = bookmarks,
            browserDownloads = browserDownloads, pinnedSites = pinnedSites, statusMessage = statusMessage,
            localStatusBanner = localStatusBanner, showMenuSheet = showMenuSheet, showSiteInfoSheet = showSiteInfoSheet,
            showTabsBarTray = showTabsBarTray, activeSubTray = activeSubTray, contextMenuTarget = contextMenuTarget, readerArticle = readerArticle,
            featureWindowStack = featureWindowStack, activeFeatureWindow = activeFeatureWindow,
            onShowMenuSheetChange = { showMenuSheet = it }, onShowSiteInfoSheetChange = { showSiteInfoSheet = it },
            onShowTabsBarTrayChange = { showTabsBarTray = it }, onActiveSubTrayChange = { activeSubTray = it },
            onContextMenuTargetChange = { contextMenuTarget = it }, onReaderArticleChange = { readerArticle = it },
            onLocalStatusBannerChange = { localStatusBanner = it }, onSelectTab = { activeTabIndex = it },
            onCloseTab = ::closeTab, onCloseAllTabs = ::closeAllTabs,
            onOpenNewTab = { url, incognito -> openNewTab(url, incognito) },
            onOpenFeatureWindow = ::openFeatureWindow, onPopFeatureWindow = ::popFeatureWindow,
            onCloseAllFeatureWindows = ::closeAllFeatureWindows, onToggleDesktopMode = ::toggleDesktopMode,
            onToggleVpn = ::toggleCloudflareVpn, onExtractReaderMode = ::extractReaderMode,
            onTriggerPull = { triggerPullFromTopUrl(it) }, onCaptureTabThumbnail = ::captureTabThumbnail,
            onOpenUrl = ::openUrlInActiveTab, onClearSiteCookies = ::clearSiteCookiesForUrl, onCopyUrl = ::copyUrl,
            onShareUrl = { url, title -> shareUrl(url, title) },
            onEnqueueDownload = { u, ua, cd, mt -> enqueueSystemDownload(u, ua, cd, mt) },
            onTogglePermanentCookieLock = onTogglePermanentCookieLock, onManualSyncCookies = onManualSyncCookies,
            onClearCookies = onClearCookies, onPullCurrentPage = onPullCurrentPage,
            onApplyZoomPercent = ::applyZoomPercent, onResetZoom = ::resetZoom,
        )
    }
}
