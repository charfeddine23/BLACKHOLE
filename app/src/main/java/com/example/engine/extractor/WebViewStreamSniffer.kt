package com.example.engine.extractor

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.engine.cookies.CookieVaultManager
import com.example.engine.network.ClientSpoofer
import com.example.vault.browser.SafeWebViewConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

data class SniffedMediaResult(
    val capturedUrls: List<String>,
    val audioCandidateUrls: List<String> = emptyList(),
    val imageCandidateUrls: List<String> = emptyList(),
    val pageTitle: String?,
    val loginRequiredDetected: Boolean,
)

class WebViewStreamSniffer(
    private val context: Context,
    private val cookieVault: CookieVaultManager,
) {

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun sniffPageMedia(
        targetUrl: String,
        timeoutMs: Long = 15_000L,
    ): SniffedMediaResult = withContext(Dispatchers.Main) {
        val result = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<SniffedMediaResult> { continuation ->
                val capturedVideos = CopyOnWriteArrayList<String>()
                val capturedAudios = CopyOnWriteArrayList<String>()
                val capturedImages = CopyOnWriteArrayList<String>()
                var resolvedTitle: String? = null
                var discoveredCanonicalUrl: String? = null
                val resumed = AtomicBoolean(false)

                val webView = WebView(context.applicationContext)
                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(webView, true)

                // Only seed CookieManager from vault if live WebView lacks cookies for this URL
                // (prevents corrupting Google/YouTube SameSite/HttpOnly/__Host- cookies)
                val existingLive = cookieManager.getCookie(targetUrl)
                val isGoogleFamily = targetUrl.contains("google.", ignoreCase = true) ||
                    targetUrl.contains("youtube.com", ignoreCase = true) ||
                    targetUrl.contains("youtu.be", ignoreCase = true)
                if ((targetUrl.contains("youtube.com", ignoreCase = true) || targetUrl.contains("youtu.be", ignoreCase = true)) &&
                    (existingLive.isNullOrBlank() || !existingLive.contains("SOCS=", ignoreCase = true))
                ) {
                    cookieManager.setCookie(
                        "https://www.youtube.com/",
                        "SOCS=CAESEwgDEgk0ODE3Nzk3MjQaAmVuIAEaBgiA_LyaBg; Domain=.youtube.com; Path=/; Secure; SameSite=None",
                    )
                    cookieManager.flush()
                }
                if (cookieVault.keepForeverEnabled.value && existingLive.isNullOrBlank() && !isGoogleFamily) {
                    val storedHeader = cookieVault.getCookieHeaderForUrl(targetUrl)
                    if (storedHeader.isNotBlank()) {
                        storedHeader.split(";").forEach { cookiePair ->
                            cookieManager.setCookie(targetUrl, "${cookiePair.trim()}; Path=/; Secure")
                        }
                        cookieManager.flush()
                    }
                }

                fun finish(loginGate: Boolean) {
                    if (!resumed.compareAndSet(false, true)) return
                    runCatching {
                        webView.stopLoading()
                        webView.destroy()
                    }
                    if (continuation.isActive) {
                        continuation.resume(
                            SniffedMediaResult(
                                capturedUrls = capturedVideos.distinct(),
                                audioCandidateUrls = capturedAudios.distinct(),
                                imageCandidateUrls = capturedImages.distinct(),
                                pageTitle = resolvedTitle,
                                loginRequiredDetected = loginGate && capturedVideos.isEmpty() && capturedImages.isEmpty(),
                            ),
                        )
                    }
                }

                val isTikTok = targetUrl.contains("tiktok.com", ignoreCase = true)
                webView.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    userAgentString = if (isTikTok) {
                        ClientSpoofer.TIKTOK_IOS_USER_AGENT
                    } else {
                        SafeWebViewConfig.resolveConsistentUserAgent(context)
                    }
                }

                var triedIgEmbedFallback = false

                fun resolveIgParts(vararg urls: String?): Pair<String, String>? {
                    val pattern = Regex(
                        """(?:instagram\.com|instagr\.am)/(?!share/)(?:[^/]+/)?(p|reel|reels|tv)/([A-Za-z0-9_-]+)""",
                        RegexOption.IGNORE_CASE,
                    )
                    for (candidate in urls) {
                        if (candidate.isNullOrBlank()) continue
                        val m = pattern.find(candidate) ?: continue
                        val kind = m.groupValues[1].lowercase().let { if (it == "reels") "reel" else it }
                        val code = m.groupValues[2]
                        if (code.isNotBlank()) return kind to code
                    }
                    return null
                }

                fun probeDomMedia(view: WebView?, attempt: Int, looksLikeLogin: Boolean) {
                    if (resumed.get() || view == null) return
                    view.evaluateJavascript(
                        """
                        (function() {
                          var out = { videos: [], audios: [], images: [], title: document.title || '', canonical: '', loginGate: false };
                          try {
                            var ogUrl = document.querySelector('meta[property="og:url"], link[rel="canonical"]');
                            if (ogUrl) {
                              var cHref = ogUrl.getAttribute('content') || ogUrl.getAttribute('href') || '';
                              if (cHref.indexOf('http') === 0) out.canonical = cHref;
                            }
                            var ogTitle = document.querySelector('meta[property="og:title"]');
                            if (ogTitle && ogTitle.getAttribute('content')) {
                              out.title = ogTitle.getAttribute('content') || out.title;
                            }
                            var ogImg = document.querySelector('meta[property="og:image"]');
                            if (ogImg) {
                              var ogImgSrc = ogImg.getAttribute('content') || '';
                              if (ogImgSrc.indexOf('http') === 0) out.images.push(ogImgSrc);
                            }
                            document.querySelectorAll('.videoSpritePlayButton, [aria-label="Play"], [aria-label="Play video"], button[aria-label*="Play"]').forEach(function(btn) {
                              try { btn.click(); } catch (eBtn) {}
                            });
                            document.querySelectorAll('video, source').forEach(function(el) {
                              try { if (el.tagName === 'VIDEO' && el.paused) { el.muted = true; el.play().catch(function(){}); } } catch (e0) {}
                              if (el.currentSrc && el.currentSrc.startsWith('http')) out.videos.push(el.currentSrc);
                              if (el.src && el.src.startsWith('http')) out.videos.push(el.src);
                            });
                            document.querySelectorAll('img.EmbeddedMediaImage, article img, main img').forEach(function(img) {
                              var s = img.currentSrc || img.src || '';
                              var alt = (img.alt || '').toLowerCase();
                              if (s.indexOf('http') === 0 &&
                                  s.indexOf('profile_pic') === -1 &&
                                  s.indexOf('s150x150') === -1 &&
                                  s.indexOf('150x150') === -1 &&
                                  s.indexOf('rsrc.php') === -1 &&
                                  s.indexOf('static.cdninstagram.com') === -1 &&
                                  alt.indexOf('profile picture') === -1) {
                                var w = img.naturalWidth || img.width || 0;
                                if (w === 0 || w >= 240) out.images.push(s);
                              }
                            });
                            var bodyText = (document.body && document.body.innerText) ? document.body.innerText.toLowerCase() : '';
                            var hasVideoEl = document.querySelectorAll('video').length > 0;
                            if (!hasVideoEl && (
                                bodyText.indexOf('log in to instagram') !== -1 ||
                                bodyText.indexOf('log in to watch') !== -1 ||
                                bodyText.indexOf('see more on instagram') !== -1 ||
                                document.querySelectorAll('form[id*="login"], input[name="username"]').length > 0
                            )) {
                              out.loginGate = true;
                            }
                            try {
                              var consentBtn = document.querySelector('form[action*="consent"] button, button[aria-label*="Accept"], button[aria-label*="Accepter"]');
                              if (consentBtn && !window.ytInitialPlayerResponse) { consentBtn.click(); }
                            } catch (e2) {}
                            if (window.ytInitialPlayerResponse && window.ytInitialPlayerResponse.streamingData) {
                              var sd = window.ytInitialPlayerResponse.streamingData;
                              if (sd.hlsManifestUrl) out.videos.push(sd.hlsManifestUrl);
                              (sd.formats || []).forEach(function(f) { if (f.url) out.videos.push(f.url); });
                              (sd.adaptiveFormats || []).forEach(function(f) {
                                if (!f.url) return;
                                var m = (f.mimeType || '').toLowerCase();
                                if (m.indexOf('audio/mp4') === 0) out.audios.push(f.url);
                                else if (m.indexOf('video/mp4') === 0) out.videos.push(f.url);
                              });
                            }
                            var scripts = document.querySelectorAll('script[type="application/json"], script:not([src])');
                            var urlRegex = /"((?:browser_native_hd_url|browser_native_sd_url|playable_url_quality_hd|hd_src|video_url|videoUrl|playable_url|playback_url|contentUrl|audio_url))"\s*:\s*"(https?:[^"]+)"/g;
                            var imgRegex = /"(?:display_url|display_src|thumbnail_src)"\s*:\s*"(https?:[^"]+)"/g;
                            var cdnMp4Regex = /"(?:url|src)"\s*:\s*"(https?:[^"]*(?:cdninstagram\.com|fbcdn\.net)[^"]*\.mp4[^"]*)"/gi;
                            var baseUrlRegex = /<BaseURL[^>]*>\s*(https?:\/\/[^<\s]+)\s*<\/BaseURL>/gi;
                            for (var i = 0; i < Math.min(scripts.length, 80); i++) {
                              var rawTxt = scripts[i].textContent || '';
                              if (rawTxt.length > 0 && rawTxt.length < 600000) {
                                var txt = rawTxt
                                  .replace(/\\\\\\//g, '/')
                                  .replace(/\\\\\//g, '/')
                                  .replace(/\\\//g, '/')
                                  .replace(/\\\\u0026/gi, '&')
                                  .replace(/\\u0026/gi, '&')
                                  .replace(/\\\\u0025/gi, '%')
                                  .replace(/\\u0025/gi, '%')
                                  .replace(/\\\\u002f/gi, '/')
                                  .replace(/\\u002f/gi, '/')
                                  .replace(/\\\\u003c/gi, '<')
                                  .replace(/\\u003c/gi, '<')
                                  .replace(/\\\\u003e/gi, '>')
                                  .replace(/\\u003e/gi, '>')
                                  .replace(/\\\\u003d/gi, '=')
                                  .replace(/\\u003d/gi, '=')
                                  .replace(/\\\\u003f/gi, '?')
                                  .replace(/\\u003f/gi, '?')
                                  .replace(/\\\\u003a/gi, ':')
                                  .replace(/\\u003a/gi, ':')
                                  .replace(/\\\\u002d/gi, '-')
                                  .replace(/\\u002d/gi, '-')
                                  .replace(/\\\\"/g, '"')
                                  .replace(/\\"/g, '"')
                                  .replace(/&amp;/g, '&');
                                urlRegex.lastIndex = 0;
                                var match;
                                while ((match = urlRegex.exec(txt)) !== null) {
                                  var key = (match[1] || '').toLowerCase();
                                  var clean = match[2];
                                  if (clean.indexOf('http') === 0) {
                                    if (key === 'audio_url') out.audios.push(clean);
                                    else out.videos.push(clean);
                                  }
                                }
                                imgRegex.lastIndex = 0;
                                var iMatch;
                                while ((iMatch = imgRegex.exec(txt)) !== null) {
                                  var iu = iMatch[1];
                                  if (iu && iu.indexOf('http') === 0 && iu.indexOf('150x150') === -1) out.images.push(iu);
                                }
                                cdnMp4Regex.lastIndex = 0;
                                var cMatch;
                                while ((cMatch = cdnMp4Regex.exec(txt)) !== null) {
                                  var cu = cMatch[1];
                                  if (cu && cu.indexOf('http') === 0) out.videos.push(cu);
                                }
                                baseUrlRegex.lastIndex = 0;
                                var bMatch;
                                while ((bMatch = baseUrlRegex.exec(txt)) !== null) {
                                  var bu = bMatch[1];
                                  if (bu && bu.indexOf('http') === 0) out.videos.push(bu);
                                }
                              }
                            }
                          } catch (e) {}
                          return JSON.stringify(out);
                        })();
                        """.trimIndent(),
                    ) { jsonRaw ->
                        var domLoginGate = false
                        runCatching {
                            val cleaned = decodeEvaluateJsString(jsonRaw)
                            if (cleaned.startsWith("{")) {
                                val obj = JSONObject(cleaned)
                                val domTitle = obj.optString("title").takeIf { it.isNotBlank() }
                                if (domTitle != null) resolvedTitle = domTitle
                                val domCanon = obj.optString("canonical").takeIf { it.startsWith("http", true) }
                                if (domCanon != null) discoveredCanonicalUrl = domCanon
                                domLoginGate = obj.optBoolean("loginGate", false)
                                val vArr = obj.optJSONArray("videos") ?: JSONArray()
                                for (i in 0 until vArr.length()) {
                                    val candidate = vArr.optString(i)
                                    if (candidate.startsWith("http") && !candidate.startsWith("blob:")) {
                                        val stripped = stripRangeQueryParams(candidate)
                                        if (MetaVideoPowerExtractor.isMetaAudioOnlyUrl(stripped)) {
                                            capturedAudios.add(stripped)
                                        } else {
                                            capturedVideos.add(stripped)
                                        }
                                    }
                                }
                                val aArr = obj.optJSONArray("audios") ?: JSONArray()
                                for (i in 0 until aArr.length()) {
                                    val candidate = aArr.optString(i)
                                    if (candidate.startsWith("http") && !candidate.startsWith("blob:")) {
                                        capturedAudios.add(stripRangeQueryParams(candidate))
                                    }
                                }
                                val imgArr = obj.optJSONArray("images") ?: JSONArray()
                                for (i in 0 until imgArr.length()) {
                                    val candidate = imgArr.optString(i)
                                    if (candidate.startsWith("http") && !candidate.startsWith("blob:")) {
                                        capturedImages.add(candidate)
                                    }
                                }
                            }
                        }

                        val igParts = resolveIgParts(discoveredCanonicalUrl, view.url, targetUrl)
                        val effectiveLoginGate = looksLikeLogin || domLoginGate

                        if (capturedVideos.isNotEmpty()) {
                            view.postDelayed({ finish(loginGate = false) }, 1_100L)
                        } else if (!triedIgEmbedFallback && igParts != null &&
                            (effectiveLoginGate || attempt >= 1)
                        ) {
                            triedIgEmbedFallback = true
                            view.loadUrl("https://www.instagram.com/${igParts.first}/${igParts.second}/embed/captioned/")
                        } else if (attempt < 2) {
                            view.postDelayed({ probeDomMedia(view, attempt + 1, effectiveLoginGate) }, 1_700L)
                        } else {
                            finish(loginGate = effectiveLoginGate)
                        }
                    }
                }

                webView.webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString().orEmpty()
                        if (isCandidateMediaNetworkUrl(reqUrl)) {
                            val lower = reqUrl.lowercase()
                            val cleaned = stripRangeQueryParams(reqUrl)
                            if (lower.contains("mime=audio") ||
                                lower.contains("mime_type=audio") ||
                                lower.contains("audio_mp4") ||
                                lower.substringBefore("?").endsWith(".m4a") ||
                                lower.substringBefore("?").endsWith(".aac") ||
                                MetaVideoPowerExtractor.isMetaAudioOnlyUrl(cleaned)
                            ) {
                                capturedAudios.add(cleaned)
                            } else {
                                capturedVideos.add(cleaned)
                            }
                            if (cleaned.contains(".m3u8", ignoreCase = true) ||
                                (!lower.contains("fbcdn.net") &&
                                    !lower.contains("cdninstagram.com") &&
                                    cleaned.contains(".mp4", ignoreCase = true))
                            ) {
                                view?.postDelayed({ finish(loginGate = false) }, 1_500L)
                            }
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        resolvedTitle = view?.title?.takeIf { it.isNotBlank() } ?: resolvedTitle
                        val currentUrl = url.orEmpty().lowercase()
                        val looksLikeLogin = currentUrl.contains("/login") ||
                            currentUrl.contains("/signin") ||
                            currentUrl.contains("accounts/login")

                        val igParts = resolveIgParts(discoveredCanonicalUrl, url, targetUrl)
                        if (looksLikeLogin && !triedIgEmbedFallback && igParts != null) {
                            triedIgEmbedFallback = true
                            view?.loadUrl("https://www.instagram.com/${igParts.first}/${igParts.second}/embed/captioned/")
                            return
                        }

                        probeDomMedia(view, attempt = 0, looksLikeLogin = looksLikeLogin)
                    }
                }

                continuation.invokeOnCancellation {
                    if (resumed.compareAndSet(false, true)) {
                        CoroutineScope(Dispatchers.Main.immediate).launch {
                            runCatching {
                                webView.stopLoading()
                                webView.destroy()
                            }
                        }
                    }
                }

                if (isTikTok) {
                    webView.loadUrl(targetUrl, mapOf("Referer" to "https://www.tiktok.com/"))
                } else {
                    webView.loadUrl(targetUrl)
                }
            }
        }

        // Persist cookies acquired during sniffing only when Permanent Cookie Lock is active
        if (cookieVault.keepForeverEnabled.value) {
            cookieVault.syncFromWebView(targetUrl)
        }

        result ?: SniffedMediaResult(
            capturedUrls = emptyList(),
            pageTitle = null,
            loginRequiredDetected = false,
        )
    }

    private fun stripRangeQueryParams(rawUrl: String): String {
        val httpUrl = rawUrl.toHttpUrlOrNull() ?: return rawUrl
        val builder = httpUrl.newBuilder()
        listOf("bytestart", "byteend", "range", "rbuf", "rn").forEach { param ->
            builder.removeAllQueryParameters(param)
        }
        return builder.build().toString()
    }

    private fun decodeEvaluateJsString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            // JSONArray("[<raw>]") cleanly unescapes Chrome WebView's evaluateJavascript JSON string
            JSONArray("[$raw]").optString(0)
        }.getOrDefault(raw.removeSurrounding("\"").replace("\\\"", "\""))
    }

    private fun isCandidateMediaNetworkUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (lower.endsWith(".js") || lower.endsWith(".css") ||
            lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".svg")
        ) {
            return false
        }
        // Ignore tiny Meta/YouTube DASH MSE segment pings that include explicit partial byte slices unless audio/video
        val pathOnly = lower.substringBefore("?")
        return pathOnly.endsWith(".mp4") ||
            pathOnly.endsWith(".m4a") ||
            pathOnly.endsWith(".aac") ||
            pathOnly.endsWith(".m3u8") ||
            pathOnly.endsWith(".webm") ||
            pathOnly.endsWith(".mov") ||
            lower.contains("mime=video") ||
            lower.contains("mime=audio") ||
            lower.contains("mime_type=video") ||
            lower.contains("mime_type=audio") ||
            lower.contains("video_mp4") ||
            lower.contains("audio_mp4") ||
            lower.contains("/master.m3u8") ||
            lower.contains("/playlist.m3u8")
    }
}
