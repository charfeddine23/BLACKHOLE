package com.example.ui.components

import android.content.Context
import android.os.Build
import android.webkit.WebSettings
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BrowserPreferencesStore
import com.example.data.local.BrowserProfile
import com.example.data.local.SiteLogoFetcher
import com.example.engine.cookies.CookieVaultManager
import com.example.vault.browser.EphemeralSessionManager
import com.example.vault.browser.VaultWebViewMonitor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.ConcurrentHashMap

import com.example.data.local.BrowserPinnedSite

@Composable
internal fun BrowserPanelEffects(
    context: Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    browserProfile: BrowserProfile,
    browserPrefs: BrowserPreferencesStore,
    webViewMonitor: VaultWebViewMonitor,
    ephemeralSessionManager: EphemeralSessionManager,
    activeTab: BrowserTabState,
    activeWebView: WebView?,
    webViews: MutableMap<String, WebView>,
    tabUrlsById: ConcurrentHashMap<String, String>,
    tabs: MutableList<BrowserTabState>,
    pinnedSites: List<BrowserPinnedSite>,
    enableEditableSpeedDials: Boolean,
    isUrlFocused: Boolean,
    isForceDarkWeb: Boolean,
    isPullRefreshing: Boolean,
    localStatusBanner: String?,
    isPermanentCookieLock: Boolean,
    isCookieSessionReady: Boolean,
    isVaultPrivateBrowser: Boolean,
    onRestoreCookiesToBrowser: () -> Unit,
    onBindWebViewRef: (WebView?) -> Unit,
    onRefreshClipboard: () -> Unit,
    onLocalStatusBannerChange: (String?) -> Unit,
    onPullRefreshingChange: (Boolean) -> Unit,
    loadedInitialUrlTabIds: MutableMap<String, Boolean>,
    tabThumbnails: MutableMap<String, android.graphics.Bitmap>,
    tabFavicons: MutableMap<String, android.graphics.Bitmap>,
    activeSubTray: BrowserSubTray?,
    latestPermanentCookieLock: Boolean,
    latestOnAutoSyncCookies: (String) -> Unit,
    onAddressTextChange: (String) -> Unit,
    onActiveSubTrayChange: (BrowserSubTray?) -> Unit,
    onExitFullscreenVideo: () -> Unit,
    onCookieSessionReadyChange: (Boolean) -> Unit,
) {
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshClipboard()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Read detected clipboard URL when browser opens, switches tabs, or URL bar gains focus
    LaunchedEffect(isUrlFocused, activeTab.id, activeTab.isHome) {
        onRefreshClipboard()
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
            onPullRefreshingChange(false)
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

    LaunchedEffect(localStatusBanner) {
        if (!localStatusBanner.isNullOrBlank()) {
            delay(3200L)
            onLocalStatusBannerChange(null)
        }
    }

    LaunchedEffect(browserProfile) {
        onCookieSessionReadyChange(false)
        runCatching {
            CookieVaultManager.getInstance(context, browserProfile).activateProfileSessionInWebView()
        }
        onRestoreCookiesToBrowser()
        onCookieSessionReadyChange(true)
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
        onBindWebViewRef(if (activeTab.isHome) null else activeWebView)
        if (!isUrlFocused) {
            onAddressTextChange(if (activeTab.isHome) "" else activeTab.url)
        }
        if (activeTab.isHome) {
            webViewMonitor.clearActiveTelemetry()
            if (activeSubTray == BrowserSubTray.FIND) {
                onActiveSubTrayChange(null)
            }
        }
    }

    DisposableEffect(webViewMonitor, ephemeralSessionManager, browserProfile) {
        onDispose {
            onExitFullscreenVideo()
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

}
