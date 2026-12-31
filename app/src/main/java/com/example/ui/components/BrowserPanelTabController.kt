package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebView
import com.example.data.local.BrowserPreferencesStore
import com.example.data.local.BrowserSearchEngine
import com.example.data.local.BrowserOmniboxUrlResolver
import com.example.vault.browser.UrlSanitizer
import com.example.vault.browser.InterceptedMediaRequest
import com.example.vault.browser.VaultWebSnapshot
import com.example.vault.browser.VaultWebViewMonitor
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.json.JSONTokener

internal fun extractReaderModeFromWebView(
    wv: WebView?,
    onResult: (ReaderModeArticle) -> Unit,
    onFallbackStatus: (String) -> Unit,
) {
    if (wv == null) return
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
            onResult(parsed)
        } else {
            onFallbackStatus("This page doesn't have enough article text for Reader Mode")
        }
    }
}

internal fun extractDirectUrlFromInput(raw: String): String? {
    val candidate = raw.trim()
    if (candidate.isEmpty() || candidate == HOME_TAB_URL || candidate.contains(' ')) return null
    val withScheme = when {
        candidate.startsWith("http://", ignoreCase = true) ||
            candidate.startsWith("https://", ignoreCase = true) -> candidate
        candidate.contains('.') && !candidate.startsWith(".") -> "https://$candidate"
        else -> return null
    }
    return withScheme.takeIf { Uri.parse(it).host?.contains('.') == true }
}

internal fun urlsMatchCanonicalPage(first: String?, second: String?): Boolean {
    if (first.isNullOrBlank() || second.isNullOrBlank()) return false
    return canonicalRouteIdentity(first) == canonicalRouteIdentity(second)
}

internal fun resolveTopBarPullUrl(
    isUrlFocused: Boolean,
    addressText: String,
    activeTabIsHome: Boolean,
    activeTabUrl: String,
    activeWebViewUrl: String?,
): String? {
    if (isUrlFocused) {
        extractDirectUrlFromInput(addressText)?.let { return it }
    }
    if (!activeTabIsHome) {
        activeWebViewUrl?.takeIf { it.startsWith("http", ignoreCase = true) }?.let { return it }
        activeTabUrl.takeIf { it.startsWith("http", ignoreCase = true) }?.let { return it }
    }
    return extractDirectUrlFromInput(addressText)
}

internal fun triggerBrowserPullFromUrl(
    explicitUrl: String?,
    isUrlFocused: Boolean,
    addressText: String,
    activeTab: BrowserTabState,
    activeWebView: WebView?,
    webViews: Map<String, WebView>,
    browserPrefs: BrowserPreferencesStore,
    webViewMonitor: VaultWebViewMonitor,
    coroutineScope: CoroutineScope,
    isVaultPrivateBrowser: Boolean,
    sniffedVideoUrlsByTab: Map<String, List<String>>,
    sniffedAudioUrlsByTab: Map<String, List<String>>,
    onPullCurrentPage: (String) -> Unit,
    onPullCurrentPageWithMedia: ((String, WebView?, List<String>, List<String>, VaultWebSnapshot?, List<InterceptedMediaRequest>) -> Unit)?,
    onDismissOmnibox: () -> Unit,
    onSetAddressText: (String) -> Unit,
    onStatus: (String) -> Unit,
) {
    val rawCandidate = explicitUrl?.let {
        extractDirectUrlFromInput(it) ?: it.trim().takeIf { s -> s.startsWith("http", ignoreCase = true) }
    } ?: resolveTopBarPullUrl(isUrlFocused, addressText, activeTab.isHome, activeTab.url, activeWebView?.url)
    if (rawCandidate.isNullOrBlank()) {
        if (onPullCurrentPageWithMedia != null) {
            onPullCurrentPageWithMedia("", null, emptyList(), emptyList(), null, emptyList())
        } else {
            onStatus("Enter a video URL in the bar or open a page first")
        }
        return
    }
    val sanitized = UrlSanitizer.sanitizePublicUrl(rawCandidate)
    val targetUrl = sanitized.sanitizedUrl.ifBlank { rawCandidate }
    onDismissOmnibox()
    if (explicitUrl == null) {
        onSetAddressText(targetUrl)
    }
    val tabId = activeTab.id
    val loadedUrl = webViews[tabId]?.url?.takeIf { it.startsWith("http", ignoreCase = true) }
        ?: activeTab.url.takeIf { it.startsWith("http", ignoreCase = true) }
    val matchesLiveWebView = !activeTab.isHome && activeWebView != null && urlsMatchCanonicalPage(rawCandidate, loadedUrl)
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
            onPullCurrentPageWithMedia(targetUrl, matchedWebView, sniffedVideos, sniffedAudios, snapshot, intercepted)
        }
    } else {
        onPullCurrentPage(targetUrl)
    }
}

internal fun closeBrowserTabAtIndex(
    index: Int,
    tabs: MutableList<BrowserTabState>,
    activeTabIndex: Int,
    isVaultPrivateBrowser: Boolean,
    webViews: MutableMap<String, WebView>,
    loadedInitialUrlTabIds: MutableMap<String, Boolean>,
    tabUrlsById: ConcurrentHashMap<String, String>,
    tabThumbnails: MutableMap<String, Bitmap>,
    tabFavicons: MutableMap<String, Bitmap>,
    sniffedVideoUrlsByTab: MutableMap<String, List<String>>,
    sniffedAudioUrlsByTab: MutableMap<String, List<String>>,
    webViewMonitor: VaultWebViewMonitor,
    onSetActiveTabIndex: (Int) -> Unit,
    onSetAddressText: (String) -> Unit,
    onBindWebViewRef: (WebView?) -> Unit,
) {
    if (index !in tabs.indices) return
    val removed = tabs.removeAt(index)
    webViews.remove(removed.id)?.destroy()
    loadedInitialUrlTabIds.remove(removed.id)
    tabUrlsById.remove(removed.id)
    tabThumbnails.remove(removed.id)
    tabFavicons.remove(removed.id)
    sniffedVideoUrlsByTab.remove(removed.id)
    sniffedAudioUrlsByTab.remove(removed.id)
    webViewMonitor.clearTab(removed.id)
    if (tabs.isEmpty()) {
        tabs.add(BrowserTabState(isIncognito = isVaultPrivateBrowser))
        onSetActiveTabIndex(0)
        onSetAddressText("")
        onBindWebViewRef(null)
    } else {
        val nextIdx = activeTabIndex.coerceAtMost(tabs.lastIndex)
        onSetActiveTabIndex(nextIdx)
        val nextTab = tabs[nextIdx]
        onSetAddressText(if (nextTab.isHome) "" else nextTab.url)
        onBindWebViewRef(webViews[nextTab.id])
    }
}

internal fun closeAllBrowserTabs(
    incognitoOnly: Boolean,
    tabs: MutableList<BrowserTabState>,
    activeTabIndex: Int,
    isVaultPrivateBrowser: Boolean,
    webViews: MutableMap<String, WebView>,
    loadedInitialUrlTabIds: MutableMap<String, Boolean>,
    tabUrlsById: ConcurrentHashMap<String, String>,
    tabThumbnails: MutableMap<String, Bitmap>,
    tabFavicons: MutableMap<String, Bitmap>,
    sniffedVideoUrlsByTab: MutableMap<String, List<String>>,
    sniffedAudioUrlsByTab: MutableMap<String, List<String>>,
    webViewMonitor: VaultWebViewMonitor,
    onSetActiveTabIndex: (Int) -> Unit,
    onSetAddressText: (String) -> Unit,
    onBindWebViewRef: (WebView?) -> Unit,
    onStatus: (String) -> Unit,
) {
    val toRemove = if (incognitoOnly) tabs.filter { it.isIncognito } else tabs.toList()
    if (toRemove.isEmpty()) return
    toRemove.forEach { t ->
        webViews.remove(t.id)?.destroy()
        loadedInitialUrlTabIds.remove(t.id)
        tabUrlsById.remove(t.id)
        tabThumbnails.remove(t.id)
        tabFavicons.remove(t.id)
        sniffedVideoUrlsByTab.remove(t.id)
        sniffedAudioUrlsByTab.remove(t.id)
        webViewMonitor.clearTab(t.id)
        tabs.remove(t)
    }
    if (tabs.isEmpty()) {
        tabs.add(BrowserTabState(isIncognito = isVaultPrivateBrowser))
        onSetActiveTabIndex(0)
        onSetAddressText("")
        onBindWebViewRef(null)
    } else {
        val nextIdx = activeTabIndex.coerceAtMost(tabs.lastIndex)
        onSetActiveTabIndex(nextIdx)
        val nextTab = tabs[nextIdx]
        onSetAddressText(if (nextTab.isHome) "" else nextTab.url)
        onBindWebViewRef(webViews[nextTab.id])
    }
    onStatus(if (incognitoOnly) "Closed all secret tabs" else "Closed all tabs")
}

internal fun toggleBrowserDesktopMode(
    isDesktopMode: Boolean,
    activeTab: BrowserTabState,
    webViews: Map<String, WebView>,
    onSetDesktopMode: (Boolean) -> Unit,
    onSetAddressText: (String) -> Unit,
    onStatus: (String) -> Unit,
) {
    val next = !isDesktopMode
    onSetDesktopMode(next)
    webViews.values.forEach { wv -> applyWebViewDesktopSettings(wv, next) }
    val currentWv = webViews[activeTab.id]
    if (!activeTab.isHome && currentWv != null) {
        val currentUrl = currentWv.url?.takeIf { it.startsWith("http", ignoreCase = true) } ?: activeTab.url
        val rewritten = resolveDesktopModeUrl(currentUrl, next)
        if (rewritten != currentUrl) {
            onSetAddressText(rewritten)
            currentWv.loadUrl(rewritten)
        } else {
            currentWv.reload()
        }
    }
    onStatus(if (next) "Desktop site enabled" else "Mobile site enabled")
}

internal fun openBrowserUrlInActiveTab(
    raw: String,
    searchEngine: BrowserSearchEngine,
    activeTab: BrowserTabState,
    isDesktopMode: Boolean,
    browserPrefs: BrowserPreferencesStore,
    webViews: Map<String, WebView>,
    loadedInitialUrlTabIds: MutableMap<String, Boolean>,
    tabUrlsById: ConcurrentHashMap<String, String>,
    sniffedVideoUrlsByTab: MutableMap<String, List<String>>,
    sniffedAudioUrlsByTab: MutableMap<String, List<String>>,
    webViewMonitor: VaultWebViewMonitor,
    onUpdateTabById: (String, (BrowserTabState) -> BrowserTabState) -> Unit,
    onSetAddressText: (String) -> Unit,
    onDismissOmnibox: () -> Unit,
) {
    val baseNormalized = BrowserOmniboxUrlResolver.resolveInputToUrl(raw, searchEngine).let {
        if (it == BrowserOmniboxUrlResolver.HOME_URL) HOME_TAB_URL else it
    }
    val normalized = if (baseNormalized == HOME_TAB_URL) HOME_TAB_URL else resolveDesktopModeUrl(baseNormalized, isDesktopMode)
    onDismissOmnibox()
    if (normalized == HOME_TAB_URL) {
        onUpdateTabById(activeTab.id) {
            it.copy(url = HOME_TAB_URL, title = "Home", progress = 0, canGoBack = false, canGoForward = false)
        }
        tabUrlsById.remove(activeTab.id)
        onSetAddressText("")
        return
    }
    browserPrefs.recordHistory(activeTab.title, normalized)
    val shouldReuse = !activeTab.isHome && webViews.containsKey(activeTab.id)
    onUpdateTabById(activeTab.id) {
        it.copy(url = normalized, title = deriveHostLabel(normalized), progress = 12)
    }
    tabUrlsById[activeTab.id] = normalized
    sniffedVideoUrlsByTab[activeTab.id] = emptyList()
    sniffedAudioUrlsByTab[activeTab.id] = emptyList()
    webViewMonitor.clearTab(activeTab.id)
    onSetAddressText(normalized)
    if (shouldReuse) {
        loadedInitialUrlTabIds[activeTab.id] = true
        webViews[activeTab.id]?.loadUrl(normalized)
    } else {
        loadedInitialUrlTabIds.remove(activeTab.id)
    }
}
