package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Message
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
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
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.BrowserPreferencesStore
import com.example.engine.extractor.MetaVideoPowerExtractor
import com.example.vault.browser.SafeWebViewConfig
import com.example.vault.browser.VaultWebViewMonitor
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

import androidx.compose.ui.hapticfeedback.HapticFeedback

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
internal fun BrowserPanelWebView(
    tabId: String,
    activeTab: BrowserTabState,
    tabs: List<BrowserTabState>,
    activeTabIndex: Int,
    webViews: MutableMap<String, WebView>,
    loadedInitialUrlTabIds: MutableMap<String, Boolean>,
    tabUrlsById: ConcurrentHashMap<String, String>,
    tabFavicons: MutableMap<String, Bitmap>,
    sniffedVideoUrlsByTab: MutableMap<String, List<String>>,
    sniffedAudioUrlsByTab: MutableMap<String, List<String>>,
    browserPrefs: BrowserPreferencesStore,
    webViewMonitor: VaultWebViewMonitor,
    blockedAdsCounter: AtomicInteger,
    haptic: HapticFeedback,
    isVaultPrivateBrowser: Boolean,
    isEphemeralSession: Boolean,
    isDesktopMode: Boolean,
    isCookieSessionReady: Boolean,
    isUrlFocused: Boolean,
    adBlockEnabled: Boolean,
    latestForceDarkWeb: Boolean,
    latestPermanentCookieLock: Boolean,
    latestOnAutoSyncCookies: (String) -> Unit,
    isPullRefreshing: Boolean,
    pullDragOffsetPx: Float,
    pullTriggerPx: Float,
    maxPullPx: Float,
    baseScale: Float?,
    zoomPercent: Int,
    onBindWebViewRef: (WebView?) -> Unit,
    onDirectDownloadIntercepted: ((String, String?) -> Boolean)?,
    onAddressTextChange: (String) -> Unit,
    onContextMenuTargetChange: (BrowserContextMenuTarget?) -> Unit,
    onCustomFullscreenViewChange: (View?) -> Unit,
    onCustomViewCallbackChange: (WebChromeClient.CustomViewCallback?) -> Unit,
    onFindMatchIndexChange: (Int) -> Unit,
    onFindTotalMatchesChange: (Int) -> Unit,
    onBlockedAdsCountChange: (Int) -> Unit,
    onPullRefreshingChange: (Boolean) -> Unit,
    onPullDragOffsetChange: (Float) -> Unit,
    onBaseScaleChange: (Float?) -> Unit,
    onZoomPercentChange: (Int) -> Unit,
    onOpenNewTab: (String, Boolean) -> Unit,
    onEnqueueDownload: (String, String?, String?, String?) -> Unit,
    onUpdateTabById: (String, (BrowserTabState) -> BrowserTabState) -> Unit,
    onCaptureTabThumbnail: (String, WebView?) -> Unit,
    onExitFullscreenVideo: () -> Unit,
    modifier: Modifier = Modifier,
) {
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

                                    // Lightweight Pull-to-Refresh gesture when at scrollY == 0
                                    val touchSlop = ViewConfiguration.get(ctx).scaledTouchSlop
                                    var pullStartY = -1f
                                    var pullEngaged = false
                                    setOnTouchListener { v, event ->
                                        if (event.pointerCount > 1) {
                                            pullStartY = -1f
                                            pullEngaged = false
                                            onPullDragOffsetChange(0f)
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
                                                        onPullDragOffsetChange((delta * 0.45f).coerceIn(0f, maxPullPx))
                                                    } else if (delta < 0f) {
                                                        pullStartY = -1f
                                                        pullEngaged = false
                                                        onPullDragOffsetChange(0f)
                                                    }
                                                }
                                            }
                                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                                if (pullEngaged && pullDragOffsetPx >= pullTriggerPx) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onPullRefreshingChange(true)
                                                    (v as? WebView)?.reload()
                                                }
                                                pullStartY = -1f
                                                pullEngaged = false
                                                onPullDragOffsetChange(0f)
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
                                                onContextMenuTargetChange(BrowserContextMenuTarget(
                                                    type = BrowserContextTargetType.IMAGE,
                                                    url = extra,
                                                ))
                                                true
                                            }
                                            WebView.HitTestResult.SRC_ANCHOR_TYPE,
                                            WebView.HitTestResult.ANCHOR_TYPE,
                                            -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onContextMenuTargetChange(BrowserContextMenuTarget(
                                                    type = BrowserContextTargetType.LINK,
                                                    url = extra,
                                                    linkUrl = extra,
                                                ))
                                                true
                                            }
                                            else -> false
                                        }
                                    }

                                    setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
                                        if (tabId == tabs.getOrNull(activeTabIndex)?.id) {
                                            onFindMatchIndexChange(if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0)
                                            onFindTotalMatchesChange(numberOfMatches)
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
                                        onEnqueueDownload(dlUrl, userAgent, contentDisposition, mimetype)
                                    }

                                    webViewClient = object : WebViewClient() {
                                        override fun shouldInterceptRequest(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                        ): WebResourceResponse? {
                                            if (adBlockEnabled && isAdOrTrackerRequest(request)) {
                                                val updated = blockedAdsCounter.incrementAndGet()
                                                view?.post { onBlockedAdsCountChange(updated )}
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
                                                if (baseScale == null) onBaseScaleChange(ref)
                                                if (ref > 0f) {
                                                    onZoomPercentChange(((newScale / ref) * 100f).toInt().coerceIn(50, 300))
                                                }
                                            }
                                        }

                                        override fun onPageStarted(
                                            view: WebView?,
                                            url: String?,
                                            favicon: Bitmap?,
                                        ) {
                                            super.onPageStarted(view, url, favicon)
                                            sniffedVideoUrlsByTab.remove(tabId)
                                            sniffedAudioUrlsByTab.remove(tabId)
                                            webViewMonitor.resetForNavigation(tabId)
                                            if (!url.isNullOrBlank()) {
                                                onUpdateTabById(tabId) {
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
                                                onUpdateTabById(tabId) {
                                                    it.copy(
                                                        url = url,
                                                        canGoBack = view?.canGoBack() == true,
                                                        canGoForward = view?.canGoForward() == true,
                                                    )
                                                }
                                                if (tabId == tabs.getOrNull(activeTabIndex)?.id && !isUrlFocused) {
                                                    onAddressTextChange(url)
                                                }
                                            }
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            super.onPageFinished(view, url)
                                            onPullRefreshingChange(false)
                                            val tabObj = tabs.firstOrNull { it.id == tabId }
                                            val shouldSaveHistory = !isVaultPrivateBrowser &&
                                                tabObj?.isIncognito != true
                                            val loaded = url.orEmpty()
                                            if (loaded.isNotBlank()) {
                                                val pageTitle = view?.title?.takeIf { it.isNotBlank() }
                                                    ?: deriveHostLabel(loaded)
                                                onUpdateTabById(tabId) {
                                                    it.copy(
                                                        url = loaded,
                                                        title = pageTitle,
                                                        canGoBack = view?.canGoBack() == true,
                                                        canGoForward = view?.canGoForward() == true,
                                                    )
                                                }
                                                if (tabId == tabs.getOrNull(activeTabIndex)?.id && !isUrlFocused) {
                                                    onAddressTextChange(loaded)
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
                                                onCaptureTabThumbnail(tabId, view)
                                            }, 250L)
                                        }
                                    }

                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            onUpdateTabById(tabId) {
                                                it.copy(
                                                    progress = newProgress,
                                                    canGoBack = view?.canGoBack() == true,
                                                    canGoForward = view?.canGoForward() == true,
                                                )
                                            }
                                        }

                                        override fun onReceivedTitle(view: WebView?, title: String?) {
                                            if (!title.isNullOrBlank()) {
                                                onUpdateTabById(tabId) { it.copy(title = title) }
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
                                                        onOpenNewTab(target, isPrivate)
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
                                            onExitFullscreenVideo()
                                            onCustomFullscreenViewChange(view)
                                            onCustomViewCallbackChange(callback)
                                        }

                                        override fun onHideCustomView() {
                                            onExitFullscreenVideo()
                                        }
                                    }

                                    webViews[tabId] = this
                                    tabUrlsById[tabId] = activeTab.url
                                    applyWebViewDesktopSettings(this, isDesktopMode)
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
                            modifier = modifier
                                .fillMaxSize()
                                .testTag("browser_webview"),
                        )

}
