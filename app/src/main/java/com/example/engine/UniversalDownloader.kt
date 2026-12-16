package com.example.engine

import android.content.Context
import com.example.engine.cookies.CookieVaultManager
import com.example.engine.extractor.InstagramUrlHelper
import com.example.engine.extractor.VideoStreamExtractor
import com.example.engine.extractor.WebViewStreamSniffer
import com.example.engine.model.ExtractionResult
import com.example.engine.model.PlatformBadge
import com.example.engine.network.ClientSpoofer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class UniversalExtractionOutcome(
    val canonicalUrl: String,
    val platform: PlatformBadge,
    val result: ExtractionResult,
)

/**
 * Universal Smart Router & Multi-Platform Extraction Engine for Blackhole.
 *
 * Resolves shortened links and delegates extraction across YouTube, TikTok, Instagram,
 * Facebook, X/Twitter, Vimeo, Reddit, and direct progressive/HLS media endpoints while
 * sharing Encrypted Cookie Vault sessions.
 */
class UniversalDownloader(
    private val context: Context,
    private val cookieVault: CookieVaultManager = CookieVaultManager.getInstance(context),
    private val httpClient: OkHttpClient = VideoStreamExtractor.createWithVault(cookieVault),
    private val webViewSniffer: WebViewStreamSniffer = WebViewStreamSniffer(context, cookieVault),
    private val streamExtractor: VideoStreamExtractor = VideoStreamExtractor(httpClient, webViewSniffer, cookieVault),
) {

    /**
     * Resolves shortened URLs (vt.tiktok.com, vm.tiktok.com, fb.watch, instagr.am, t.co, etc.)
     * and executes multi-strategy extraction with CookieVault session injection.
     */
    suspend fun routeAndExtract(rawUrl: String): UniversalExtractionOutcome = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        val preNormalized = normalizeDirectInstagramIfSafe(trimmed)
        val resolvedUrl = resolveShortUrlIfNeeded(preNormalized)
        val canonicalUrl = normalizeDirectInstagramIfSafe(resolvedUrl)
        val platform = PlatformBadge.fromUrl(canonicalUrl)
        val result = streamExtractor.extractHighestQuality(canonicalUrl)
        UniversalExtractionOutcome(
            canonicalUrl = canonicalUrl,
            platform = platform,
            result = result,
        )
    }

    private fun normalizeDirectInstagramIfSafe(url: String): String {
        val lower = url.lowercase()
        if (lower.contains("instagr.am") ||
            lower.contains("l.instagram.com") ||
            lower.contains("/share/")
        ) {
            return url
        }
        return InstagramUrlHelper.normalizeInstagramUrl(url) ?: url
    }

    private fun resolveShortUrlIfNeeded(url: String): String {
        val lower = url.lowercase()
        val needsResolve = lower.contains("vt.tiktok.com") ||
            lower.contains("vm.tiktok.com") ||
            lower.contains("tiktok.com/t/") ||
            lower.contains("fb.watch") ||
            lower.contains("facebook.com/share") ||
            lower.contains("fb.com/share") ||
            lower.contains("l.facebook.com") ||
            lower.contains("instagram.com/share") ||
            lower.contains("instagr.am") ||
            lower.contains("t.co/") ||
            lower.contains("bit.ly/") ||
            lower.contains("tinyurl.com/")

        if (!needsResolve) return url

        val uas = listOf(
            ClientSpoofer.ANDROID_CHROME_USER_AGENT,
            "facebookexternalhit/1.1",
            "WhatsApp/2.23.20.0 A",
        )
        val noRedirectClient = httpClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        for (ua in uas) {
            val profile = ClientSpoofer.profiles.first()
            val headers = ClientSpoofer.buildHeadersForUrl(url, profile).toMutableMap().apply {
                put("User-Agent", ua)
            }
            var current = url
            val visited = hashSetOf(current)
            for (hop in 0 until 6) {
                val reqBuilder = Request.Builder().url(current).get()
                headers.forEach { (k, v) -> reqBuilder.header(k, v) }

                val nextUrl: String? = runCatching {
                    noRedirectClient.newCall(reqBuilder.build()).execute().use { response ->
                        val location = response.header("Location")?.trim()
                        if (response.code in 300..399 && !location.isNullOrBlank()) {
                            val absolute = runCatching {
                                java.net.URI(current).resolve(location).toString()
                            }.getOrDefault(location)
                            if (absolute.contains("/accounts/login", ignoreCase = true) ||
                                absolute.contains("/accounts/onetap", ignoreCase = true) ||
                                absolute.contains("/login", ignoreCase = true)
                            ) {
                                val nextParam = runCatching {
                                    android.net.Uri.parse(absolute).getQueryParameter("next")
                                }.getOrNull()
                                val decoded = nextParam?.let {
                                    runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it)
                                }.orEmpty()
                                val normalizedNext = when {
                                    decoded.startsWith("http", ignoreCase = true) -> decoded
                                    decoded.startsWith("/") -> {
                                        val uri = java.net.URI(current)
                                        "${uri.scheme}://${uri.authority}$decoded"
                                    }
                                    else -> ""
                                }
                                if (normalizedNext.startsWith("http", ignoreCase = true) &&
                                    !normalizedNext.contains("/login", ignoreCase = true) &&
                                    !normalizedNext.contains("/accounts/onetap", ignoreCase = true)
                                ) {
                                    return@use normalizedNext
                                }
                                return@use null
                            }
                            return@use absolute
                        }

                        if (response.isSuccessful &&
                            (current.contains("/share/", ignoreCase = true) || current.contains("instagr.am", ignoreCase = true))
                        ) {
                            val html = response.body?.string()?.take(200_000).orEmpty()
                            val canonical = InstagramUrlHelper.extractCanonicalMediaUrlFromHtml(html)
                            if (!canonical.isNullOrBlank()) {
                                return@use canonical
                            }
                        }
                        null
                    }
                }.getOrNull()

                if (nextUrl.isNullOrBlank() || !visited.add(nextUrl)) break
                current = nextUrl
                if (Regex("""instagram\.com/(?!share/)(?:[^/]+/)?(?:p|reel|reels|tv)/[A-Za-z0-9_-]+""", RegexOption.IGNORE_CASE)
                        .containsMatchIn(current)
                ) {
                    return current
                }
            }
            if (!current.contains("/share/", ignoreCase = true) &&
                !current.contains("instagr.am", ignoreCase = true) &&
                current != url
            ) {
                return current
            }
        }
        return url
    }
}
