package com.example.ui.components

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Environment
import android.os.Message
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BrowserOmniboxUrlResolver
import com.example.data.local.BrowserPreferencesStore
import com.example.data.local.BrowserProfile
import com.example.data.local.BrowserSearchEngine
import com.example.data.local.SiteLogoFetcher
import com.example.engine.cookies.CookieVaultManager
import com.example.engine.extractor.MetaVideoPowerExtractor
import com.example.engine.network.ClientSpoofer
import com.example.engine.network.CloudflareDnsVpnService
import com.example.ui.theme.ObsidianVoid
import com.example.vault.browser.EphemeralSessionManager
import com.example.vault.browser.InterceptedMediaRequest
import com.example.vault.browser.RateLimiterUiStatus
import com.example.vault.browser.SafeWebViewConfig
import com.example.vault.browser.UrlSanitizer
import com.example.vault.browser.VaultWebSnapshot
import com.example.vault.browser.VaultWebViewMonitor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

private const val HOME_TAB_URL = "about:blackhole-home"

private enum class BrowserSubTray {
    FIND,
}

private data class BrowserTabState(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Tab",
    val url: String = HOME_TAB_URL,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isIncognito: Boolean = false,
) {
    val isHome: Boolean get() = url == HOME_TAB_URL
}

private const val UNLOCK_VIEWPORT_JS = """
(function(){
  try {
    var m = document.querySelector('meta[name="viewport"]');
    if (m) {
      var c = m.getAttribute('content') || 'width=device-width';
      c = c.replace(/user-scalable\s*=\s*(no|0)/gi, 'user-scalable=yes')
           .replace(/maximum-scale\s*=\s*[0-9.]+/gi, 'maximum-scale=5.0');
      if (!/user-scalable/i.test(c)) c += ', user-scalable=yes';
      if (!/maximum-scale/i.test(c)) c += ', maximum-scale=5.0';
      m.setAttribute('content', c);
    }
  } catch (e) {}
})();
"""

private const val DESKTOP_VIEWPORT_JS = """
(function(){
  try {
    var m = document.querySelector('meta[name="viewport"]');
    if (!m) {
      m = document.createElement('meta');
      m.setAttribute('name', 'viewport');
      document.head && document.head.appendChild(m);
    }
    if (m) {
      m.setAttribute('content', 'width=1280, initial-scale=0.35, user-scalable=yes, maximum-scale=5.0');
    }
  } catch (e) {}
})();
"""

private fun buildForceDarkJs(enabled: Boolean): String = if (enabled) {
    """
    (function(){
      try {
        var existing = document.getElementById('__bh_force_dark__');
        if (!existing) {
          var s = document.createElement('style');
          s.id = '__bh_force_dark__';
          s.textContent = 'html { filter: invert(0.92) hue-rotate(180deg) !important; background: #0B0D13 !important; } ' +
            'img, video, picture, canvas, svg, [style*="background-image"] { filter: invert(1) hue-rotate(180deg) !important; }';
          (document.head || document.documentElement).appendChild(s);
        }
      } catch(e) {}
    })();
    """.trimIndent()
} else {
    """
    (function(){
      try {
        var existing = document.getElementById('__bh_force_dark__');
        if (existing && existing.parentNode) existing.parentNode.removeChild(existing);
      } catch(e) {}
    })();
    """.trimIndent()
}

private const val READER_MODE_EXTRACT_JS = """
(function(){
  try {
    var root = document.querySelector('article') || document.querySelector('main') || document.body;
    var items = [];
    if (root) {
      root.querySelectorAll('h1, h2, h3, p, blockquote, li').forEach(function(el) {
        var text = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
        if (text.length >= 28 && items.indexOf(text) === -1) {
          items.push(text);
        }
      });
    }
    return JSON.stringify({
      title: document.title || '',
      host: location.hostname || '',
      paragraphs: items.slice(0, 80)
    });
  } catch(e) {
    return JSON.stringify({ title: '', host: '', paragraphs: [] });
  }
})();
"""

private const val DOM_MEDIA_PROBE_JS = """
(function() {
  try {
    var urls = [];
    var pushUrl = function(u) {
      if (u && typeof u === 'string' && /^https?:\/\//i.test(u) && urls.indexOf(u) === -1) {
        urls.push(u);
      }
    };
    document.querySelectorAll('video').forEach(function(v) {
      pushUrl(v.currentSrc);
      pushUrl(v.src);
      v.querySelectorAll('source').forEach(function(s) {
        pushUrl(s.src);
        pushUrl(s.getAttribute('data-src'));
      });
    });
    document.querySelectorAll('meta[property*="og:video"], meta[name*="twitter:player:stream"]').forEach(function(m) {
      pushUrl(m.getAttribute('content'));
    });
    if (window.performance && window.performance.getEntriesByType) {
      window.performance.getEntriesByType('resource').forEach(function(r) {
        var name = r && r.name ? r.name : '';
        if (/\.(mp4|m3u8|webm|mov|m4v)(\?|$|#)/i.test(name) || /videoplayback|mime=video/i.test(name)) {
          pushUrl(name);
        }
      });
    }
    return JSON.stringify({ title: document.title || '', urls: urls.slice(0, 16) });
  } catch (e) {
    return JSON.stringify({ title: '', urls: [] });
  }
})();
"""

fun collectLiveWebViewMediaCandidates(
    webView: WebView?,
    onResult: (pageTitle: String?, domVideoUrls: List<String>) -> Unit,
) {
    if (webView == null) {
        onResult(null, emptyList())
        return
    }
    runCatching {
        webView.evaluateJavascript(DOM_MEDIA_PROBE_JS) { raw ->
            val parsedTitleAndUrls = runCatching {
                val cleaned = raw?.trim().orEmpty()
                if (cleaned.isBlank() || cleaned == "null") {
                    null to emptyList()
                } else {
                    val unquoted = if (cleaned.startsWith("\"") && cleaned.endsWith("\"")) {
                        JSONTokener(cleaned).nextValue()?.toString() ?: cleaned
                    } else {
                        cleaned
                    }
                    val obj = JSONObject(unquoted)
                    val title = obj.optString("title").takeIf { it.isNotBlank() }
                    val arr = obj.optJSONArray("urls")
                    val list = buildList {
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val u = arr.optString(i)
                                if (u.startsWith("http", ignoreCase = true)) add(u)
                            }
                        }
                    }
                    title to list
                }
            }.getOrElse { webView.title to emptyList() }
            onResult(parsedTitleAndUrls.first ?: webView.title, parsedTitleAndUrls.second)
        }
    }.onFailure {
        onResult(webView.title, emptyList())
    }
}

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

    // Immersive scroll-hiding & pull-to-refresh states
    var barsScrollHidden by remember { mutableStateOf(false) }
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
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshDetectedClipboardLink()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Read detected clipboard URL when browser opens, switches tabs, or URL bar gains focus
    LaunchedEffect(isUrlFocused, activeTab.id, activeTab.isHome) {
        refreshDetectedClipboardLink()
    }

    // Apply Force Dark immediately when toggled on open WebViews
    LaunchedEffect(isForceDarkWeb, activeTab.id, activeWebView) {
        val wv = activeWebView ?: return@LaunchedEffect
        if (!activeTab.isHome) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                runCatching {
                    wv.settings.forceDark = if (isForceDarkWeb) WebSettings.FORCE_DARK_ON else WebSettings.FORCE_DARK_OFF
                }
            }
            wv.evaluateJavascript(buildForceDarkJs(isForceDarkWeb), null)
        }
    }

    // Auto-clear pull-to-refresh indicator timeout safeguard
    LaunchedEffect(isPullRefreshing) {
        if (isPullRefreshing) {
            delay(2500L)
            isPullRefreshing = false
        }
    }

    // Automatically fetch & cache website logos for pinned speed dials
    LaunchedEffect(pinnedSites, enableEditableSpeedDials) {
        if (!enableEditableSpeedDials) return@LaunchedEffect
        val semaphore = Semaphore(4)
        pinnedSites.forEach { site ->
            val hasValidFile = !site.logoPath.isNullOrBlank() && File(site.logoPath).exists()
            if (!hasValidFile) {
                launch {
                    semaphore.withPermit {
                        val cached = SiteLogoFetcher.fetchAndCacheLogoDeduplicated(context, site.url)
                        if (!cached.isNullOrBlank()) {
                            browserPrefs.updatePinnedSiteLogo(site.id, cached)
                        }
                    }
                }
            }
        }
    }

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

    LaunchedEffect(localStatusBanner) {
        if (!localStatusBanner.isNullOrBlank()) {
            delay(3200L)
            localStatusBanner = null
        }
    }

    LaunchedEffect(browserProfile) {
        isCookieSessionReady = false
        runCatching {
            CookieVaultManager.getInstance(context, browserProfile).activateProfileSessionInWebView()
        }
        onRestoreCookiesToBrowser()
        isCookieSessionReady = true
    }

    LaunchedEffect(isPermanentCookieLock) {
        ephemeralSessionManager.setEphemeralMode(!isPermanentCookieLock, activeWebView)
        if (isPermanentCookieLock) {
            runCatching {
                CookieVaultManager.getInstance(context, browserProfile).activateProfileSessionInWebView()
            }
            onRestoreCookiesToBrowser()
        }
    }

    LaunchedEffect(isCookieSessionReady, activeTab.id, activeWebView) {
        val wv = activeWebView
        if (isCookieSessionReady && !activeTab.isHome && wv != null &&
            !loadedInitialUrlTabIds.containsKey(activeTab.id)
        ) {
            loadedInitialUrlTabIds[activeTab.id] = true
            wv.loadUrl(activeTab.url)
        }
    }

    LaunchedEffect(activeTab.id, activeTab.url, activeWebView) {
        webViewMonitor.setActiveTab(activeTab.id)
        tabUrlsById[activeTab.id] = activeTab.url
        barsScrollHidden = false
        onBindWebViewRef(if (activeTab.isHome) null else activeWebView)
        if (!isUrlFocused) {
            addressText = if (activeTab.isHome) "" else activeTab.url
        }
        if (activeTab.isHome) {
            webViewMonitor.clearActiveTelemetry()
            if (activeSubTray == BrowserSubTray.FIND) {
                activeSubTray = null
            }
        }
    }

    DisposableEffect(webViewMonitor, ephemeralSessionManager, browserProfile) {
        onDispose {
            runCatching { customViewCallback?.onCustomViewHidden() }
            customFullscreenView = null
            customViewCallback = null
            onBindWebViewRef(null)
            if (latestPermanentCookieLock) {
                tabUrlsById.values.lastOrNull { it.startsWith("http", ignoreCase = true) }?.let { url ->
                    latestOnAutoSyncCookies(url)
                }
            }
            webViews.forEach { (id, wv) ->
                runCatching {
                    webViewMonitor.clearTab(id)
                    ephemeralSessionManager.disposeWebView(wv)
                }
            }
            if (!latestPermanentCookieLock || isVaultPrivateBrowser) {
                ephemeralSessionManager.clearSessionData(null)
            }
            webViews.clear()
            loadedInitialUrlTabIds.clear()
            tabUrlsById.clear()
            tabThumbnails.clear()
            tabFavicons.clear()
        }
    }

    fun captureTabThumbnail(tabId: String, wv: WebView?) {
        if (wv == null) return
        val w = wv.width
        val h = wv.height
        if (w <= 0 || h <= 0) return
        runCatching {
            val targetWidth = 420
            val scale = (targetWidth.toFloat() / w.toFloat()).coerceAtMost(1f)
            val targetHeight = (h * scale).toInt().coerceIn(120, 960)
            val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.RGB_565)
            val canvas = AndroidCanvas(bmp)
            canvas.scale(scale, scale)
            canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
            wv.draw(canvas)
            tabThumbnails[tabId] = bmp
        }
    }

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
        barsScrollHidden = false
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

    fun applyDesktopSettings(wv: WebView, desktop: Boolean) {
        wv.settings.apply {
            userAgentString = if (desktop) {
                ClientSpoofer.CHROME_DESKTOP_USER_AGENT
            } else {
                SafeWebViewConfig.resolveConsistentUserAgent(wv.context)
            }
            useWideViewPort = true
            loadWithOverviewMode = true
        }
    }

    fun resolveUrlForDesktopMode(url: String, desktop: Boolean): String {
        if (!desktop) return url
        return when {
            url.startsWith("https://m.youtube.com", ignoreCase = true) ->
                url.replaceFirst("https://m.youtube.com", "https://www.youtube.com", ignoreCase = true)
            url.startsWith("https://m.facebook.com", ignoreCase = true) ->
                url.replaceFirst("https://m.facebook.com", "https://www.facebook.com", ignoreCase = true)
            url.startsWith("https://m.twitch.tv", ignoreCase = true) ->
                url.replaceFirst("https://m.twitch.tv", "https://www.twitch.tv", ignoreCase = true)
            else -> url
        }
    }

    fun toggleDesktopMode() {
        val next = !isDesktopMode
        isDesktopMode = next
        webViews.values.forEach { wv -> applyDesktopSettings(wv, next) }
        val currentWv = webViews[activeTab.id]
        if (!activeTab.isHome && currentWv != null) {
            val currentUrl = currentWv.url ?: activeTab.url
            val mappedUrl = resolveUrlForDesktopMode(currentUrl, next)
            if (mappedUrl != currentUrl) {
                currentWv.loadUrl(mappedUrl)
            } else {
                currentWv.reload()
            }
        }
    }

    fun openUrlInActiveTab(raw: String) {
        focusManager.clearFocus()
        isUrlFocused = false
        barsScrollHidden = false
        val rawNormalized = normalizeInputToUrl(raw, searchEngine)
        if (rawNormalized == HOME_TAB_URL) {
            webViews[activeTab.id]?.stopLoading()
            updateTabById(activeTab.id) {
                it.copy(title = "New Tab", url = HOME_TAB_URL, progress = 0, canGoBack = false, canGoForward = false)
            }
            addressText = ""
            onBindWebViewRef(null)
            return
        }
        val normalized = resolveUrlForDesktopMode(rawNormalized, isDesktopMode)
        val tabId = activeTab.id
        baseScale = null
        zoomPercent = 100
        cssFallbackZoom = 100
        addressText = normalized
        updateTabById(tabId) {
            it.copy(url = normalized, title = deriveHostLabel(normalized), progress = 12)
        }
        webViews[tabId]?.let { wv ->
            applyDesktopSettings(wv, isDesktopMode)
            if (isCookieSessionReady) {
                loadedInitialUrlTabIds[tabId] = true
                wv.loadUrl(normalized)
            } else {
                loadedInitialUrlTabIds.remove(tabId)
            }
        }
    }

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
        barsScrollHidden = false
        showTabsBarTray = false
        if (effectiveIncognito && !isVaultPrivateBrowser && initialUrl == HOME_TAB_URL) {
            localStatusBanner = "Private tab opened — history will not be saved"
        }
    }

    fun enqueueSystemDownload(
        dlUrl: String,
        userAgent: String? = null,
        contentDisposition: String? = null,
        mimetype: String? = null,
    ) {
        val fileName = URLUtil.guessFileName(dlUrl, contentDisposition, mimetype)
            .ifBlank { "download.bin" }
        val queued = runCatching {
            val req = DownloadManager.Request(Uri.parse(dlUrl)).apply {
                setTitle(fileName)
                if (!mimetype.isNullOrBlank()) setMimeType(mimetype)
                if (!userAgent.isNullOrBlank()) {
                    addRequestHeader("User-Agent", userAgent)
                }
                val cookies = CookieManager.getInstance().getCookie(dlUrl)
                if (!cookies.isNullOrBlank()) {
                    addRequestHeader("Cookie", cookies)
                }
                setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED,
                )
                setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    fileName,
                )
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(req)
            true
        }.getOrDefault(false)

        if (queued) {
            browserPrefs.recordBrowserDownload(
                fileName = fileName,
                url = dlUrl,
                mimeType = mimetype.orEmpty(),
                statusLabel = "Downloading",
                isVaultProtected = isVaultPrivateBrowser,
            )
            localStatusBanner = "Downloading: $fileName"
        } else {
            localStatusBanner = "Failed to start download"
        }
    }

    fun clearSiteCookiesForUrl(targetUrl: String) {
        runCatching {
            val cm = CookieManager.getInstance()
            val parsed = Uri.parse(targetUrl)
            val scheme = parsed.scheme ?: "https"
            val host = parsed.host?.removePrefix("www.") ?: return
            val origins = listOf("$scheme://$host", "$scheme://www.$host", "$scheme://.$host")
            origins.forEach { origin ->
                val raw = cm.getCookie(origin)
                if (!raw.isNullOrBlank()) {
                    raw.split(";").forEach { cookiePair ->
                        val name = cookiePair.substringBefore("=").trim()
                        if (name.isNotEmpty()) {
                            cm.setCookie(origin, "$name=; Max-Age=0; Path=/")
                        }
                    }
                }
            }
            cm.flush()
            localStatusBanner = "Cleared cookies for $host"
        }
    }

    fun extractReaderMode() {
        val wv = activeWebView ?: return
        wv.evaluateJavascript(READER_MODE_EXTRACT_JS) { raw ->
            val parsed = runCatching {
                val cleaned = raw?.trim().orEmpty()
                val unquoted = if (cleaned.startsWith("\"") && cleaned.endsWith("\"")) {
                    JSONTokener(cleaned).nextValue()?.toString() ?: cleaned
                } else {
                    cleaned
                }
                val obj = JSONObject(unquoted)
                val title = obj.optString("title")
                val host = obj.optString("host")
                val arr = obj.optJSONArray("paragraphs")
                val list = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val p = arr.optString(i).trim()
                            if (p.isNotEmpty()) add(p)
                        }
                    }
                }
                ReaderModeArticle(title = title, host = host, paragraphs = list)
            }.getOrNull()

            if (parsed != null && parsed.paragraphs.isNotEmpty()) {
                readerArticle = parsed
            } else {
                localStatusBanner = "This page doesn't have enough article text for Reader Mode"
            }
        }
    }

    fun extractDirectUrlFromAddressBar(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed == HOME_TAB_URL) return null
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> null
        }
    }

    fun urlsMatchSamePage(first: String?, second: String?): Boolean {
        if (first.isNullOrBlank() || second.isNullOrBlank()) return false
        return first.trim().trimEnd('/').equals(second.trim().trimEnd('/'), ignoreCase = true)
    }

    fun resolveTopBarDownloadUrl(): String? {
        val barUrl = extractDirectUrlFromAddressBar(addressText)
        val loadedUrl = webViews[activeTab.id]?.url?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: activeTab.url.takeIf { it.startsWith("http", ignoreCase = true) }
        return when {
            barUrl != null && (loadedUrl == null || isUrlFocused || !urlsMatchSamePage(barUrl, loadedUrl)) -> barUrl
            loadedUrl != null -> loadedUrl
            else -> barUrl
        }
    }

    fun triggerPullFromTopUrl(explicitUrl: String? = null) {
        val rawCandidate = explicitUrl?.let { extractDirectUrlFromAddressBar(it) ?: it.trim().takeIf { s -> s.startsWith("http", ignoreCase = true) } }
            ?: resolveTopBarDownloadUrl()
        if (rawCandidate.isNullOrBlank()) {
            if (onPullCurrentPageWithMedia != null) {
                onPullCurrentPageWithMedia("", null, emptyList(), emptyList(), null, emptyList())
            } else {
                localStatusBanner = "Enter a video URL in the bar or open a page first"
            }
            return
        }
        val sanitized = UrlSanitizer.sanitizePublicUrl(rawCandidate)
        val targetUrl = sanitized.sanitizedUrl.ifBlank { rawCandidate }

        focusManager.clearFocus()
        isUrlFocused = false
        if (explicitUrl == null) {
            addressText = targetUrl
        }

        val tabId = activeTab.id
        val loadedUrl = webViews[tabId]?.url?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: activeTab.url.takeIf { it.startsWith("http", ignoreCase = true) }
        val matchesLiveWebView = !activeTab.isHome &&
            activeWebView != null &&
            urlsMatchSamePage(rawCandidate, loadedUrl)

        val matchedWebView = if (matchesLiveWebView) activeWebView else null
        val sniffedVideos = if (matchesLiveWebView) sniffedVideoUrlsByTab[tabId].orEmpty() else emptyList()
        val sniffedAudios = if (matchesLiveWebView) sniffedAudioUrlsByTab[tabId].orEmpty() else emptyList()
        val intercepted = if (matchesLiveWebView) webViewMonitor.getInterceptedRequests(tabId) else emptyList()

        browserPrefs.recordBrowserDownload(
            fileName = deriveHostLabel(targetUrl),
            url = targetUrl,
            mimeType = "video/mp4",
            statusLabel = "Extracting",
            isVaultProtected = isVaultPrivateBrowser,
        )

        if (onPullCurrentPageWithMedia != null) {
            coroutineScope.launch {
                val snapshot = if (matchedWebView != null) {
                    webViewMonitor.captureFreshSnapshot(matchedWebView, targetUrl)
                } else {
                    null
                }
                onPullCurrentPageWithMedia(
                    targetUrl,
                    matchedWebView,
                    sniffedVideos,
                    sniffedAudios,
                    snapshot,
                    intercepted,
                )
            }
        } else {
            onPullCurrentPage(targetUrl)
        }
    }

    fun closeTab(index: Int) {
        if (index !in tabs.indices) return
        val removed = tabs[index]
        tabUrlsById.remove(removed.id)
        loadedInitialUrlTabIds.remove(removed.id)
        sniffedVideoUrlsByTab.remove(removed.id)
        sniffedAudioUrlsByTab.remove(removed.id)
        tabThumbnails.remove(removed.id)
        tabFavicons.remove(removed.id)
        webViewMonitor.clearTab(removed.id)
        webViews.remove(removed.id)?.let { wv ->
            runCatching {
                if (removed.isIncognito && latestPermanentCookieLock && !isVaultPrivateBrowser) {
                    wv.clearCache(true)
                    wv.clearHistory()
                    wv.clearFormData()
                    wv.clearSslPreferences()
                }
                ephemeralSessionManager.disposeWebView(wv)
            }
        }
        if (tabs.size == 1) {
            tabs[0] = BrowserTabState(isIncognito = isVaultPrivateBrowser)
            tabUrlsById[tabs[0].id] = tabs[0].url
            activeTabIndex = 0
            addressText = ""
            zoomPercent = 100
            cssFallbackZoom = 100
            return
        }
        tabs.removeAt(index)
        if (activeTabIndex >= tabs.size) {
            activeTabIndex = tabs.lastIndex
        } else if (activeTabIndex > index) {
            activeTabIndex -= 1
        }
    }

    fun closeAllTabs(incognitoOnly: Boolean) {
        val toRemove = if (incognitoOnly) {
            tabs.filter { it.isIncognito }
        } else {
            tabs.toList()
        }
        toRemove.forEach { removed ->
            tabUrlsById.remove(removed.id)
            loadedInitialUrlTabIds.remove(removed.id)
            sniffedVideoUrlsByTab.remove(removed.id)
            sniffedAudioUrlsByTab.remove(removed.id)
            tabThumbnails.remove(removed.id)
            tabFavicons.remove(removed.id)
            webViewMonitor.clearTab(removed.id)
            webViews.remove(removed.id)?.let { wv ->
                runCatching {
                    ephemeralSessionManager.disposeWebView(wv)
                }
            }
        }
        if (incognitoOnly) {
            tabs.removeAll { it.isIncognito }
            if (tabs.isEmpty()) {
                val fresh = BrowserTabState(isIncognito = isVaultPrivateBrowser)
                tabs.add(fresh)
                tabUrlsById[fresh.id] = fresh.url
                activeTabIndex = 0
                addressText = ""
            } else if (activeTabIndex >= tabs.size) {
                activeTabIndex = tabs.lastIndex
            }
        } else {
            tabs.clear()
            val fresh = BrowserTabState(isIncognito = isVaultPrivateBrowser)
            tabs.add(fresh)
            tabUrlsById[fresh.id] = fresh.url
            activeTabIndex = 0
            addressText = ""
            zoomPercent = 100
            cssFallbackZoom = 100
            showTabsBarTray = false
        }
    }

    fun applyZoomPercent(targetPercent: Int) {
        val clamped = targetPercent.coerceIn(50, 250)
        zoomPercent = clamped
        cssFallbackZoom = clamped
        val wv = webViews[activeTab.id] ?: return
        wv.evaluateJavascript(UNLOCK_VIEWPORT_JS, null)
        wv.evaluateJavascript(
            "document.documentElement.style.zoom = '${clamped}%';",
            null,
        )
    }

    fun resetZoom() {
        val wv = webViews[activeTab.id] ?: return
        cssFallbackZoom = 100
        zoomPercent = 100
        wv.evaluateJavascript(
            "document.documentElement.style.zoom = '100%';",
            null,
        )
        var guard = 0
        while (wv.zoomOut() && guard < 16) {
            guard++
        }
    }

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

    fun shareUrl(urlToShare: String, title: String = activeTab.title) {
        if (urlToShare == HOME_TAB_URL || urlToShare.isBlank()) return
        runCatching {
            onBeforeExternalFlow()
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, urlToShare)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Link"))
        }
    }

    fun copyUrl(urlToCopy: String) {
        if (urlToCopy == HOME_TAB_URL || urlToCopy.isBlank()) return
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("URL", urlToCopy))
            localStatusBanner = "Link copied to clipboard"
        }
    }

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
        Column(modifier = Modifier.fillMaxSize()) {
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
                        AndroidView(
                            factory = { ctx ->
                                webViews[tabId]?.let { existing ->
                                    (existing.parent as? ViewGroup)?.removeView(existing)
                                    return@AndroidView existing
                                }
                                WebView(ctx).apply {
                                    setBackgroundColor(android.graphics.Color.parseColor("#0B0D13"))
                                    layoutParams = FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                    val strictEphemeral = if (isVaultPrivateBrowser) {
                                        isEphemeralSession
                                    } else {
                                        activeTab.isIncognito
                                    }
                                    SafeWebViewConfig.configure(
                                        webView = this,
                                        isEphemeralSession = strictEphemeral,
                                    )
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                        @Suppress("DEPRECATION")
                                        runCatching {
                                            settings.forceDark = if (latestForceDarkWeb) WebSettings.FORCE_DARK_ON else WebSettings.FORCE_DARK_OFF
                                        }
                                    }

                                    // Keep top and bottom bars permanently visible while browsing
                                    setOnScrollChangeListener { _, _, _, _, _ ->
                                        if (barsScrollHidden) {
                                            barsScrollHidden = false
                                        }
                                    }

                                    // Lightweight Pull-to-Refresh gesture when at scrollY == 0
                                    val touchSlop = ViewConfiguration.get(ctx).scaledTouchSlop
                                    var pullStartY = -1f
                                    var pullEngaged = false
                                    setOnTouchListener { v, event ->
                                        if (event.pointerCount > 1) {
                                            pullStartY = -1f
                                            pullEngaged = false
                                            pullDragOffsetPx = 0f
                                            return@setOnTouchListener false
                                        }
                                        when (event.actionMasked) {
                                            MotionEvent.ACTION_DOWN -> {
                                                pullStartY = if (v.scrollY == 0) event.rawY else -1f
                                                pullEngaged = false
                                            }
                                            MotionEvent.ACTION_MOVE -> {
                                                if (pullStartY >= 0f && v.scrollY == 0 && !isPullRefreshing) {
                                                    val delta = event.rawY - pullStartY
                                                    if (delta > touchSlop * 1.5f) {
                                                        pullEngaged = true
                                                        pullDragOffsetPx = (delta * 0.45f).coerceIn(0f, maxPullPx)
                                                    } else if (delta < 0f) {
                                                        pullStartY = -1f
                                                        pullEngaged = false
                                                        pullDragOffsetPx = 0f
                                                    }
                                                }
                                            }
                                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                                if (pullEngaged && pullDragOffsetPx >= pullTriggerPx) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    isPullRefreshing = true
                                                    barsScrollHidden = false
                                                    (v as? WebView)?.reload()
                                                }
                                                pullStartY = -1f
                                                pullEngaged = false
                                                pullDragOffsetPx = 0f
                                            }
                                        }
                                        false
                                    }

                                    // World-class Long-Press Context Menu for Links & Images
                                    setOnLongClickListener { v ->
                                        val wv = v as? WebView ?: return@setOnLongClickListener false
                                        val hit = wv.hitTestResult
                                        val extra = hit.extra?.takeIf { it.startsWith("http", ignoreCase = true) }
                                            ?: return@setOnLongClickListener false
                                        when (hit.type) {
                                            WebView.HitTestResult.IMAGE_TYPE,
                                            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
                                            -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                contextMenuTarget = BrowserContextMenuTarget(
                                                    type = BrowserContextTargetType.IMAGE,
                                                    url = extra,
                                                )
                                                true
                                            }
                                            WebView.HitTestResult.SRC_ANCHOR_TYPE,
                                            WebView.HitTestResult.ANCHOR_TYPE,
                                            -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                contextMenuTarget = BrowserContextMenuTarget(
                                                    type = BrowserContextTargetType.LINK,
                                                    url = extra,
                                                    linkUrl = extra,
                                                )
                                                true
                                            }
                                            else -> false
                                        }
                                    }

                                    setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
                                        if (tabId == tabs.getOrNull(activeTabIndex)?.id) {
                                            findMatchIndex = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0
                                            findTotalMatches = numberOfMatches
                                        }
                                    }

                                    setDownloadListener { dlUrl, userAgent, contentDisposition, mimetype, _ ->
                                        if (dlUrl.isNullOrBlank()) return@setDownloadListener
                                        if (onDirectDownloadIntercepted?.invoke(dlUrl, mimetype) == true) {
                                            browserPrefs.recordBrowserDownload(
                                                fileName = URLUtil.guessFileName(dlUrl, contentDisposition, mimetype),
                                                url = dlUrl,
                                                mimeType = mimetype.orEmpty(),
                                                statusLabel = "Queued for extraction",
                                                isVaultProtected = isVaultPrivateBrowser,
                                            )
                                            return@setDownloadListener
                                        }
                                        enqueueSystemDownload(dlUrl, userAgent, contentDisposition, mimetype)
                                    }

                                    webViewClient = object : WebViewClient() {
                                        override fun shouldInterceptRequest(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                        ): WebResourceResponse? {
                                            if (adBlockEnabled && isAdOrTrackerRequest(request)) {
                                                val updated = blockedAdsCounter.incrementAndGet()
                                                view?.post { blockedAdsCount = updated }
                                                return WebResourceResponse(
                                                    "text/plain",
                                                    "utf-8",
                                                    ByteArrayInputStream(ByteArray(0)),
                                                )
                                            }
                                            val reqUrl = request?.url?.toString().orEmpty()
                                            if (reqUrl.isNotBlank()) {
                                                val cleanMediaUrl = stripPartialRangeQueryParams(reqUrl)
                                                val activePage = tabUrlsById[tabId].orEmpty()
                                                webViewMonitor.recordInterceptedRequest(tabId, request, activePage)
                                                when {
                                                    isInterceptableAudioStream(cleanMediaUrl) ||
                                                        MetaVideoPowerExtractor.isMetaAudioOnlyUrl(cleanMediaUrl) -> {
                                                        view?.post {
                                                            val prev = sniffedAudioUrlsByTab[tabId].orEmpty()
                                                            if (cleanMediaUrl !in prev) {
                                                                sniffedAudioUrlsByTab[tabId] = (listOf(cleanMediaUrl) + prev).take(10)
                                                            }
                                                        }
                                                    }
                                                    isInterceptableVideoStream(cleanMediaUrl) -> {
                                                        view?.post {
                                                            val prev = sniffedVideoUrlsByTab[tabId].orEmpty()
                                                            if (cleanMediaUrl !in prev) {
                                                                sniffedVideoUrlsByTab[tabId] = (listOf(cleanMediaUrl) + prev).take(16)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            return super.shouldInterceptRequest(view, request)
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                        ): Boolean {
                                            val nextUrl = request?.url?.toString().orEmpty()
                                            if (nextUrl.isBlank()) return false
                                            if (nextUrl.startsWith("http://", ignoreCase = true) ||
                                                nextUrl.startsWith("https://", ignoreCase = true)
                                            ) {
                                                return false
                                            }
                                            if (nextUrl.startsWith("mailto:", ignoreCase = true) ||
                                                nextUrl.startsWith("tel:", ignoreCase = true)
                                            ) {
                                                runCatching {
                                                    ctx.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(nextUrl)).apply {
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        },
                                                    )
                                                }
                                                return true
                                            }
                                            if (nextUrl.startsWith("intent://", ignoreCase = true)) {
                                                runCatching {
                                                    val parsed = Intent.parseUri(nextUrl, Intent.URI_INTENT_SCHEME).apply {
                                                        addCategory(Intent.CATEGORY_BROWSABLE)
                                                        component = null
                                                        selector = null
                                                    }
                                                    ctx.startActivity(parsed)
                                                }
                                                return true
                                            }
                                            return true
                                        }

                                        override fun onScaleChanged(
                                            view: WebView?,
                                            oldScale: Float,
                                            newScale: Float,
                                        ) {
                                            super.onScaleChanged(view, oldScale, newScale)
                                            if (newScale > 0f && tabId == tabs.getOrNull(activeTabIndex)?.id) {
                                                val ref = baseScale ?: oldScale.takeIf { it > 0f } ?: newScale
                                                if (baseScale == null) baseScale = ref
                                                if (ref > 0f) {
                                                    zoomPercent = ((newScale / ref) * 100f).toInt().coerceIn(50, 300)
                                                }
                                            }
                                        }

                                        override fun onPageStarted(
                                            view: WebView?,
                                            url: String?,
                                            favicon: Bitmap?,
                                        ) {
                                            super.onPageStarted(view, url, favicon)
                                            barsScrollHidden = false
                                            sniffedVideoUrlsByTab.remove(tabId)
                                            sniffedAudioUrlsByTab.remove(tabId)
                                            webViewMonitor.resetForNavigation(tabId)
                                            if (!url.isNullOrBlank()) {
                                                updateTabById(tabId) {
                                                    it.copy(
                                                        url = url,
                                                        canGoBack = view?.canGoBack() == true,
                                                        canGoForward = view?.canGoForward() == true,
                                                    )
                                                }
                                            }
                                        }

                                        override fun doUpdateVisitedHistory(
                                            view: WebView?,
                                            url: String?,
                                            isReload: Boolean,
                                        ) {
                                            super.doUpdateVisitedHistory(view, url, isReload)
                                            if (!url.isNullOrBlank() && url.startsWith("http", ignoreCase = true)) {
                                                val previousUrl = tabs.firstOrNull { it.id == tabId }?.url.orEmpty()
                                                val prevIdentity = canonicalRouteIdentity(previousUrl)
                                                val nextIdentity = canonicalRouteIdentity(url)
                                                if (prevIdentity.isNotBlank() && prevIdentity != nextIdentity) {
                                                    sniffedVideoUrlsByTab.remove(tabId)
                                                    sniffedAudioUrlsByTab.remove(tabId)
                                                    webViewMonitor.resetForNavigation(tabId)
                                                }
                                                updateTabById(tabId) {
                                                    it.copy(
                                                        url = url,
                                                        canGoBack = view?.canGoBack() == true,
                                                        canGoForward = view?.canGoForward() == true,
                                                    )
                                                }
                                                if (tabId == tabs.getOrNull(activeTabIndex)?.id && !isUrlFocused) {
                                                    addressText = url
                                                }
                                            }
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            super.onPageFinished(view, url)
                                            isPullRefreshing = false
                                            val tabObj = tabs.firstOrNull { it.id == tabId }
                                            val shouldSaveHistory = !isVaultPrivateBrowser &&
                                                tabObj?.isIncognito != true
                                            val loaded = url.orEmpty()
                                            if (loaded.isNotBlank()) {
                                                val pageTitle = view?.title?.takeIf { it.isNotBlank() }
                                                    ?: deriveHostLabel(loaded)
                                                updateTabById(tabId) {
                                                    it.copy(
                                                        url = loaded,
                                                        title = pageTitle,
                                                        canGoBack = view?.canGoBack() == true,
                                                        canGoForward = view?.canGoForward() == true,
                                                    )
                                                }
                                                if (tabId == tabs.getOrNull(activeTabIndex)?.id && !isUrlFocused) {
                                                    addressText = loaded
                                                }
                                                if (shouldSaveHistory) {
                                                    browserPrefs.recordHistory(loaded, pageTitle)
                                                }
                                                if (latestPermanentCookieLock) {
                                                    latestOnAutoSyncCookies(loaded)
                                                }
                                            }
                                            view?.evaluateJavascript(
                                                if (isDesktopMode) DESKTOP_VIEWPORT_JS else UNLOCK_VIEWPORT_JS,
                                                null,
                                            )
                                            if (latestForceDarkWeb) {
                                                view?.evaluateJavascript(buildForceDarkJs(true), null)
                                            }
                                            view?.postDelayed({
                                                captureTabThumbnail(tabId, view)
                                            }, 250L)
                                        }
                                    }

                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            updateTabById(tabId) {
                                                it.copy(
                                                    progress = newProgress,
                                                    canGoBack = view?.canGoBack() == true,
                                                    canGoForward = view?.canGoForward() == true,
                                                )
                                            }
                                        }

                                        override fun onReceivedTitle(view: WebView?, title: String?) {
                                            if (!title.isNullOrBlank()) {
                                                updateTabById(tabId) { it.copy(title = title) }
                                            }
                                        }

                                        override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
                                            if (icon != null) {
                                                tabFavicons[tabId] = icon
                                            }
                                        }

                                        override fun onCreateWindow(
                                            view: WebView?,
                                            isDialog: Boolean,
                                            isUserGesture: Boolean,
                                            resultMsg: Message?,
                                        ): Boolean {
                                            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                            val isPrivate = tabs.firstOrNull { it.id == tabId }?.isIncognito == true || isVaultPrivateBrowser
                                            val popupCatcher = WebView(ctx).apply {
                                                SafeWebViewConfig.configure(
                                                    webView = this,
                                                    isEphemeralSession = if (isVaultPrivateBrowser) isEphemeralSession else isPrivate,
                                                )
                                            }
                                            popupCatcher.webViewClient = object : WebViewClient() {
                                                override fun shouldOverrideUrlLoading(
                                                    v: WebView?,
                                                    request: WebResourceRequest?,
                                                ): Boolean {
                                                    val target = request?.url?.toString().orEmpty()
                                                    if (target.startsWith("http", ignoreCase = true)) {
                                                        openNewTab(initialUrl = target, incognito = isPrivate)
                                                    }
                                                    runCatching { popupCatcher.destroy() }
                                                    return true
                                                }
                                            }
                                            popupCatcher.postDelayed({
                                                runCatching { popupCatcher.destroy() }
                                            }, 10_000L)
                                            transport.webView = popupCatcher
                                            resultMsg.sendToTarget()
                                            return true
                                        }

                                        override fun getDefaultVideoPoster(): Bitmap {
                                            return SafeWebViewConfig.createDarkVideoPosterBitmap()
                                        }

                                        override fun onPermissionRequest(request: PermissionRequest?) {
                                            val req = request ?: return
                                            val allowedResources = req.resources.filter { res ->
                                                res == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                                            }.toTypedArray()
                                            if (allowedResources.isNotEmpty()) {
                                                runCatching { req.grant(allowedResources) }
                                            } else {
                                                runCatching { req.deny() }
                                            }
                                        }

                                        override fun onShowCustomView(
                                            view: View?,
                                            callback: CustomViewCallback?,
                                        ) {
                                            if (view == null) return
                                            customViewCallback?.onCustomViewHidden()
                                            customFullscreenView = view
                                            customViewCallback = callback
                                        }

                                        override fun onHideCustomView() {
                                            exitFullscreenVideo()
                                        }
                                    }

                                    webViews[tabId] = this
                                    tabUrlsById[tabId] = activeTab.url
                                    applyDesktopSettings(this, isDesktopMode)
                                    onBindWebViewRef(this)
                                    onResume()
                                    resumeTimers()
                                    if (isCookieSessionReady && !loadedInitialUrlTabIds.containsKey(tabId)) {
                                        loadedInitialUrlTabIds[tabId] = true
                                        loadUrl(activeTab.url)
                                    }
                                }
                            },
                            update = { wv ->
                                wv.onResume()
                                wv.resumeTimers()
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("browser_webview"),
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

                // Pull-to-Refresh Floating Pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = pullDragOffsetPx > 14f || isPullRefreshing,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp),
                ) {
                    Surface(
                        color = palette.surfaceElevated,
                        shape = CircleShape,
                        border = BorderStroke(0.8.dp, palette.accent.copy(alpha = 0.55f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isPullRefreshing) {
                                CircularProgressIndicator(
                                    color = palette.accent,
                                    strokeWidth = 2.4.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                val ready = pullDragOffsetPx >= pullTriggerPx
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Pull to refresh",
                                    tint = if (ready) palette.accent else palette.textSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // Fullscreen HTML5 Video Overlay
                val fsView = customFullscreenView
                if (fsView != null) {
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                setBackgroundColor(android.graphics.Color.BLACK)
                                (fsView.parent as? ViewGroup)?.removeView(fsView)
                                addView(
                                    fsView,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    ),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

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

            // Ephemeral Inline Status Toast Banner
            val combinedStatus = statusMessage ?: localStatusBanner
            AnimatedVisibility(
                visible = !combinedStatus.isNullOrBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                combinedStatus?.let { msg ->
                    Surface(
                        color = palette.surfaceElevated,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        localStatusBanner = null
                                        onDismissStatus()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss banner",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Inline Find-in-Page Tray
            AnimatedVisibility(
                visible = activeSubTray == BrowserSubTray.FIND,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Surface(
                    color = palette.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = palette.outline.copy(alpha = 0.3f), thickness = 0.6.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                color = palette.surfaceElevated,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(0.75.dp, palette.accent.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    BasicTextField(
                                        value = findQuery,
                                        onValueChange = { runFindInPage(it) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 13.sp,
                                            color = palette.textPrimary,
                                        ),
                                        cursorBrush = SolidColor(palette.accent),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("browser_find_input"),
                                    ) { inner ->
                                        if (findQuery.isEmpty()) {
                                            Text(
                                                text = "Find in page...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary,
                                            )
                                        }
                                        inner()
                                    }
                                    if (findQuery.isNotEmpty()) {
                                        Text(
                                            text = "$findMatchIndex/$findTotalMatches",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (findTotalMatches > 0) palette.accent else palette.textSecondary,
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { webViews[activeTab.id]?.findNext(false) },
                                enabled = findTotalMatches > 0,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Previous match",
                                    tint = if (findTotalMatches > 0) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f),
                                )
                            }
                            IconButton(
                                onClick = { webViews[activeTab.id]?.findNext(true) },
                                enabled = findTotalMatches > 0,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Next match",
                                    tint = if (findTotalMatches > 0) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f),
                                )
                            }
                            IconButton(
                                onClick = {
                                    webViews[activeTab.id]?.clearMatches()
                                    findQuery = ""
                                    findMatchIndex = 0
                                    findTotalMatches = 0
                                    activeSubTray = null
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close find in page",
                                    tint = palette.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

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
            onDismiss = { showMenuSheet = false },
            onReload = { webViews[activeTab.id]?.reload() },
            onToggleBookmark = {
                val url = webViews[activeTab.id]?.url ?: activeTab.url
                val title = webViews[activeTab.id]?.title ?: activeTab.title
                val added = browserPrefs.toggleBookmark(url, title)
                localStatusBanner = if (added) "Saved to Bookmarks" else "Removed from Bookmarks"
            },
            onCaptureOrDownload = { triggerPullFromTopUrl() },
            onShareUrl = { shareUrl(webViews[activeTab.id]?.url ?: activeTab.url) },
            onOpenSiteInfo = { showSiteInfoSheet = true },
            onOpenAdBlockers = { openFeatureWindow(BrowserFeatureWindow.AD_BLOCKERS) },
            onOpenPrivacy = { openFeatureWindow(BrowserFeatureWindow.PRIVACY) },
            onOpenAddPageTo = { openFeatureWindow(BrowserFeatureWindow.ADD_PAGE_TO) },
            onOpenTextSize = { openFeatureWindow(BrowserFeatureWindow.TEXT_SIZE) },
            onNewTab = { openNewTab(incognito = isVaultPrivateBrowser) },
            onNewPrivateTab = { openNewTab(incognito = true) },
            onOpenHistory = { openFeatureWindow(BrowserFeatureWindow.HISTORY) },
            onOpenDownloads = { openFeatureWindow(BrowserFeatureWindow.DOWNLOADS) },
            onOpenBookmarks = { openFeatureWindow(BrowserFeatureWindow.BOOKMARKS) },
            onOpenReaderMode = { extractReaderMode() },
            onOpenFindInPage = {
                activeSubTray = if (activeSubTray == BrowserSubTray.FIND) null else BrowserSubTray.FIND
            },
            onToggleDesktopMode = { toggleDesktopMode() },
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
                        localStatusBanner = "Removed from Start Page"
                    }
                } else {
                    val added = browserPrefs.addPinnedSite(title, url)
                    if (added != null) {
                        localStatusBanner = "Pinned to Start Page"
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
            onOpenSettings = { openFeatureWindow(BrowserFeatureWindow.SETTINGS) },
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
            onDismiss = { showSiteInfoSheet = false },
            onSetAdBlockEnabled = { browserPrefs.setAdBlockEnabled(it) },
            onToggleVpn = { toggleCloudflareVpn() },
            onClearSiteCookies = { url -> clearSiteCookiesForUrl(url) },
            onSyncSiteCookies = { url -> onManualSyncCookies(url) },
            onClearAllSession = {
                ephemeralSessionManager.clearSessionData(activeWebView)
                localStatusBanner = "Session data & cookies cleared"
            },
        )

        // 3. Long-Press WebView Link/Image Context Menu Sheet
        BrowserContextMenuSheet(
            target = contextMenuTarget,
            palette = palette,
            isVaultPrivateBrowser = isVaultPrivateBrowser,
            onDismiss = { contextMenuTarget = null },
            onOpenInNewTab = { url, incognito -> openNewTab(initialUrl = url, incognito = incognito) },
            onCopyLink = { url -> copyUrl(url) },
            onShareLink = { url -> shareUrl(url) },
            onSaveImage = { imageUrl ->
                enqueueSystemDownload(
                    dlUrl = imageUrl,
                    mimetype = "image/*",
                )
            },
        )

        // 4. Distraction-Free Reader Mode Overlay
        BrowserReaderModeSheet(
            article = readerArticle,
            palette = palette,
            onDismiss = { readerArticle = null },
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
                    captureTabThumbnail(activeTab.id, webViews[activeTab.id])
                }
                activeTabIndex = selectedIdx.coerceIn(0, tabs.lastIndex)
                showTabsBarTray = false
            },
            onCloseTab = { idx -> closeTab(idx) },
            onAddTab = { incognito -> openNewTab(incognito = incognito) },
            onCloseAllTabs = { incognitoOnly -> closeAllTabs(incognitoOnly) },
            onDismiss = { showTabsBarTray = false },
            isVaultPrivateBrowser = isVaultPrivateBrowser,
        )

        // 6. Browser Feature Windows (History, Downloads, Bookmarks, Settings, AdBlock, Privacy, SearchEngine, TextSize, VPN)
        BrowserFeatureWindowHost(
            palette = palette,
            currentWindow = activeFeatureWindow,
            canNavigateBackInWindow = featureWindowStack.size > 1,
            onNavigateToWindow = { openFeatureWindow(it) },
            onBackWindow = { popFeatureWindow() },
            onCloseAllWindows = { closeAllFeatureWindows() },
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
            onOpenUrl = { openUrlInActiveTab(it) },
            onRemoveHistoryEntry = { browserPrefs.removeHistoryEntry(it) },
            onClearHistory = { browserPrefs.clearHistory() },
            onRemoveBookmark = { browserPrefs.removeBookmark(it) },
            onToggleBookmark = {
                val url = webViews[activeTab.id]?.url ?: activeTab.url
                val title = webViews[activeTab.id]?.title ?: activeTab.title
                val added = browserPrefs.toggleBookmark(url, title)
                localStatusBanner = if (added) "Saved to Bookmarks" else "Removed from Bookmarks"
            },
            onTogglePinToHome = {
                val url = webViews[activeTab.id]?.url ?: activeTab.url
                val title = webViews[activeTab.id]?.title ?: activeTab.title
                if (isCurrentPinnedToHome) {
                    val existing = browserPrefs.pinnedSites.value.firstOrNull {
                        it.url.trim().trimEnd('/').equals(url.trim().trimEnd('/'), ignoreCase = true)
                    }
                    if (existing != null && browserPrefs.deletePinnedSite(existing.id)) {
                        localStatusBanner = "Removed from Start Page"
                    }
                } else {
                    val added = browserPrefs.addPinnedSite(title, url)
                    if (added != null) {
                        localStatusBanner = "Pinned to Start Page"
                    }
                }
            },
            onResetPinnedSites = {
                browserPrefs.resetPinnedSitesToDefault()
                localStatusBanner = "Default pinned sites restored"
            },
            onPullCurrentPage = { triggerPullFromTopUrl() },
            onPullCustomUrl = { custom -> triggerPullFromTopUrl(explicitUrl = custom) },
            onRemoveDownload = { browserPrefs.removeBrowserDownload(it) },
            onClearDownloads = { browserPrefs.clearBrowserDownloads() },
            onCopyUrl = { copyUrl(webViews[activeTab.id]?.url ?: activeTab.url) },
            onShareUrl = { shareUrl(webViews[activeTab.id]?.url ?: activeTab.url) },
            onToggleDesktopMode = { toggleDesktopMode() },
            onSetForceDarkWeb = { browserPrefs.setForceDarkWeb(it) },
            onSetBottomAddressBar = { browserPrefs.setBottomAddressBar(it) },
            onOpenPrivateTab = { openNewTab(incognito = true) },
            onSetAdBlockEnabled = { browserPrefs.setAdBlockEnabled(it) },
            onReloadCurrentPage = { webViews[activeTab.id]?.reload() },
            onToggleVpn = { toggleCloudflareVpn() },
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
                localStatusBanner = "Cache and browsing history cleared"
            },
            onSelectSearchEngine = { browserPrefs.setSearchEngine(it) },
            onSetZoomPercent = { applyZoomPercent(it) },
            onResetZoom = { resetZoom() },
        )
    }
}

private val AD_TRACKER_HOSTS = setOf(
    "doubleclick.net",
    "googlesyndication.com",
    "googleadservices.com",
    "adservice.google.com",
    "pagead2.googlesyndication.com",
    "google-analytics.com",
    "googletagmanager.com",
    "scorecardresearch.com",
    "taboola.com",
    "outbrain.com",
    "ads.twitter.com",
    "analytics.tiktok.com",
    "adnxs.com",
    "pubmatic.com",
    "criteo.com",
    "quantserve.com",
    "moatads.com",
    "rubiconproject.com",
    "openx.net",
    "adsrvr.org",
    "amazon-adsystem.com",
    "advertising.com",
)

private fun isAdOrTrackerRequest(request: WebResourceRequest?): Boolean {
    if (request == null || request.isForMainFrame) return false
    val uri = request.url ?: return false
    val host = uri.host?.lowercase() ?: return false
    if (host == "connect.facebook.net" && uri.path.orEmpty().contains("signals")) return true
    return AD_TRACKER_HOSTS.any { blocked ->
        host == blocked || host.endsWith(".$blocked")
    }
}

private fun stripPartialRangeQueryParams(rawUrl: String): String {
    val parsed = rawUrl.toHttpUrlOrNull() ?: return rawUrl
    val builder = parsed.newBuilder()
    var modified = false
    listOf("bytestart", "byteend", "range", "rbuf", "rn").forEach { param ->
        if (parsed.queryParameterValues(param).isNotEmpty()) {
            builder.removeAllQueryParameters(param)
            modified = true
        }
    }
    return if (modified) builder.build().toString() else rawUrl
}

private fun isInterceptableVideoStream(url: String): Boolean {
    val lower = url.lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
    val pathOnly = lower.substringBefore("?").substringBefore("#")
    if (pathOnly.endsWith(".ts") || pathOnly.endsWith(".m4s") || pathOnly.endsWith(".vtt") ||
        pathOnly.endsWith(".jpg") || pathOnly.endsWith(".jpeg") || pathOnly.endsWith(".png") ||
        pathOnly.endsWith(".webp") || pathOnly.endsWith(".css") || pathOnly.endsWith(".js")
    ) {
        return false
    }
    return pathOnly.endsWith(".m3u8") ||
        pathOnly.endsWith(".mpd") ||
        pathOnly.endsWith(".mp4") ||
        pathOnly.endsWith(".m4v") ||
        pathOnly.endsWith(".webm") ||
        pathOnly.endsWith(".mov") ||
        pathOnly.endsWith(".mkv") ||
        pathOnly.endsWith(".ogv") ||
        pathOnly.endsWith(".3gp") ||
        pathOnly.endsWith(".flv") ||
        lower.contains(".m3u8?") ||
        lower.contains(".mpd?") ||
        lower.contains(".mp4?") ||
        lower.contains("mime=video") ||
        lower.contains("mime_type=video") ||
        lower.contains("video/mp4") ||
        lower.contains("video/webm") ||
        lower.contains("application/dash+xml") ||
        lower.contains("application/vnd.apple.mpegurl")
}

private fun isInterceptableAudioStream(url: String): Boolean {
    val lower = url.lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
    val pathOnly = lower.substringBefore("?").substringBefore("#")
    return pathOnly.endsWith(".m4a") ||
        pathOnly.endsWith(".aac") ||
        lower.contains("mime=audio") ||
        lower.contains("mime_type=audio")
}

private fun deriveHostLabel(url: String): String {
    return url.substringAfter("://")
        .substringBefore("/")
        .removePrefix("www.")
        .removePrefix("m.")
        .ifBlank { "Web Page" }
}

private fun canonicalRouteIdentity(url: String): String {
    val clean = url.trim().substringBefore("#")
    if (!clean.startsWith("http://", ignoreCase = true) &&
        !clean.startsWith("https://", ignoreCase = true)
    ) {
        return ""
    }
    val uri = runCatching { Uri.parse(clean) }.getOrNull() ?: return clean.substringBefore("?")
    val host = uri.host?.lowercase().orEmpty().removePrefix("www.")
    val path = uri.encodedPath.orEmpty().trimEnd('/')
    val keyParams = listOf("v", "id", "vid", "video_id", "story_fbid", "p", "q", "list")
        .mapNotNull { key ->
            uri.getQueryParameter(key)?.takeIf { it.isNotBlank() }?.let { "$key=$it" }
        }
        .joinToString("&")
    return if (keyParams.isNotBlank()) "$host$path?$keyParams" else "$host$path"
}

private fun extractClipboardDetectedLink(context: Context): String? {
    return runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip
        if (clip == null || clip.itemCount <= 0) return@runCatching null
        val text = clip.getItemAt(0).coerceToText(context)?.toString()?.trim().orEmpty()
        if (text.isBlank() || text.contains('\n') || text.contains('\r')) return@runCatching null
        val hasHttpScheme = text.startsWith("http://", ignoreCase = true) ||
            text.startsWith("https://", ignoreCase = true)
        val isSingleTokenUrl = !text.contains(" ") &&
            (hasHttpScheme || android.util.Patterns.WEB_URL.matcher(text).matches())
        if (isSingleTokenUrl) text else null
    }.getOrNull()
}
