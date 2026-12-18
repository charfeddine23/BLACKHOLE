package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import org.json.JSONTokener

internal const val UNLOCK_VIEWPORT_JS = """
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

internal const val DESKTOP_VIEWPORT_JS = """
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

internal fun buildForceDarkJs(enabled: Boolean): String = if (enabled) {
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

internal const val READER_MODE_EXTRACT_JS = """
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

internal const val DOM_MEDIA_PROBE_JS = """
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

internal fun isAdOrTrackerRequest(request: WebResourceRequest?): Boolean {
    if (request == null || request.isForMainFrame) return false
    val uri = request.url ?: return false
    val host = uri.host?.lowercase() ?: return false
    if (host == "connect.facebook.net" && uri.path.orEmpty().contains("signals")) return true
    return AD_TRACKER_HOSTS.any { blocked ->
        host == blocked || host.endsWith(".$blocked")
    }
}

internal fun stripPartialRangeQueryParams(rawUrl: String): String {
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

internal fun isInterceptableVideoStream(url: String): Boolean {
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

internal fun isInterceptableAudioStream(url: String): Boolean {
    val lower = url.lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
    val pathOnly = lower.substringBefore("?").substringBefore("#")
    return pathOnly.endsWith(".m4a") ||
        pathOnly.endsWith(".aac") ||
        lower.contains("mime=audio") ||
        lower.contains("mime_type=audio")
}

internal fun deriveHostLabel(url: String): String {
    return url.substringAfter("://")
        .substringBefore("/")
        .removePrefix("www.")
        .removePrefix("m.")
        .ifBlank { "Web Page" }
}

internal fun canonicalRouteIdentity(url: String): String {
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

internal fun extractClipboardDetectedLink(context: Context): String? {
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
