package com.example.vault.instagram

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.example.engine.cookies.CookieVaultManager
import com.example.engine.extractor.InstagramUrlHelper
import com.example.engine.extractor.MetaVideoPowerExtractor
import com.example.engine.extractor.VideoStreamExtractor
import com.example.engine.extractor.WebViewStreamSniffer
import com.example.engine.media.HlsSegmentDownloader
import com.example.engine.media.LocalMediaMuxer
import com.example.engine.media.TurboHttpDownloader
import com.example.engine.model.ExtractedStream
import com.example.engine.model.ExtractionResult
import com.example.engine.network.ClientSpoofer
import com.example.vault.browser.SafeWebViewConfig
import com.example.vault.data.SafVaultRepository
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultFileEntry
import com.example.vault.data.VaultTransferStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

internal fun InstagramVaultDownloader.fetchCookieFreePublicPreview(cleanUrl: String): PublicInstagramPreview {
    val encoded = runCatching { URLEncoder.encode(cleanUrl, "UTF-8") }.getOrNull()
    if (!encoded.isNullOrBlank()) {
        val oembedReq = Request.Builder()
            .url("https://www.instagram.com/oembed/?url=$encoded")
            .header("User-Agent", SafeWebViewConfig.STANDARD_ANDROID_CHROME_USER_AGENT)
            .header("Accept", "application/json")
            .build()
        val oembedResult = runCatching {
            cookieFreeClient.newCall(oembedReq).execute().use { resp ->
                if (resp.code == 429 || resp.code == 403) {
                    return@use PublicInstagramPreview(httpStatusCode = resp.code)
                }
                val body = if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
                val obj = if (body.isNotBlank()) runCatching { JSONObject(body) }.getOrNull() else null
                val thumb = obj?.optString("thumbnail_url")?.trim()?.takeIf { it.startsWith("http", true) }
                val title = obj?.optString("title")?.trim().orEmpty()
                if (thumb != null || title.isNotBlank()) {
                    PublicInstagramPreview(title = title, thumbnailUrl = thumb, httpStatusCode = resp.code)
                } else {
                    null
                }
            }
        }.getOrNull()
        if (oembedResult != null) return oembedResult
    }

    val htmlReq = Request.Builder()
        .url(cleanUrl)
        .header("User-Agent", SafeWebViewConfig.STANDARD_ANDROID_CHROME_USER_AGENT)
        .header("Accept", "text/html,application/xhtml+xml")
        .build()
    return runCatching {
        cookieFreeClient.newCall(htmlReq).execute().use { resp ->
            if (resp.code == 429 || resp.code == 403) {
                return@use PublicInstagramPreview(
                    httpStatusCode = resp.code,
                    errorMessage = "Instagram returned HTTP ${resp.code}. Wait before retrying.",
                )
            }
            val html = if (resp.isSuccessful) resp.body?.string()?.take(131_072).orEmpty() else ""
            val title = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1).orEmpty()
            val thumb = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)
                ?.replace("&amp;", "&")
                ?.takeIf { it.startsWith("http", true) }
            PublicInstagramPreview(title = title, thumbnailUrl = thumb, httpStatusCode = resp.code)
        }
    }.getOrDefault(PublicInstagramPreview())
}

internal suspend fun InstagramVaultDownloader.resolveShareOrShortInstagramUrl(url: String): String = withContext(Dispatchers.IO) {
    val lower = url.lowercase(Locale.US)
    if (!lower.contains("/share/") && !lower.contains("instagr.am")) {
        return@withContext InstagramUrlHelper.canonicalizeMediaUrl(url) ?: url
    }

    val noRedirectClient = cookieFreeClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    val crawlerUas = listOf(
        SafeWebViewConfig.STANDARD_ANDROID_CHROME_USER_AGENT,
        "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)",
        "WhatsApp/2.23.20.0 A",
    )

    var current = url
    for (ua in crawlerUas) {
        var hopUrl = current
        for (hop in 0 until 5) {
            val req = Request.Builder()
                .url(hopUrl)
                .get()
                .header("User-Agent", ua)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()

            val nextOrResolved = runCatching {
                noRedirectClient.newCall(req).execute().use { resp ->
                    val location = resp.header("Location")?.trim()
                    if (resp.code in 300..399 && !location.isNullOrBlank()) {
                        val abs = runCatching { URI(hopUrl).resolve(location).toString() }.getOrDefault(location)
                        if (abs.contains("/accounts/login", true) || abs.contains("/login", true)) {
                            val nextParam = runCatching { Uri.parse(abs).getQueryParameter("next") }.getOrNull()
                            val decoded = nextParam?.let {
                                runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it)
                            }.orEmpty()
                            if (decoded.startsWith("/")) {
                                return@use "https://www.instagram.com$decoded"
                            } else if (decoded.startsWith("http", true)) {
                                return@use decoded
                            }
                            return@use null
                        }
                        return@use abs
                    }
                    if (resp.isSuccessful) {
                        val html = resp.body?.source()?.let { source ->
                            source.request(524_288L)
                            val snapshot = source.buffer.clone()
                            snapshot.readUtf8(minOf(snapshot.size, 524_288L))
                        }.orEmpty()
                        val fromHtml = InstagramUrlHelper.extractCanonicalMediaUrlFromHtml(html)
                        if (!fromHtml.isNullOrBlank()) {
                            return@use fromHtml
                        }
                    }
                    null
                }
            }.getOrNull()

            if (nextOrResolved.isNullOrBlank() || nextOrResolved == hopUrl) break
            hopUrl = nextOrResolved
            val canonical = InstagramUrlHelper.canonicalizeMediaUrl(hopUrl)
            if (canonical != null && !canonical.contains("/share/", true) && !canonical.contains("instagr.am", true)) {
                return@withContext canonical
            }
        }
        current = hopUrl
    }
    InstagramUrlHelper.canonicalizeMediaUrl(current) ?: current
}

internal fun InstagramVaultDownloader.isImageMimeOrUrl(extOrMime: String, url: String): Boolean {
    val hint = extOrMime.lowercase(Locale.US)
    if (hint.startsWith("image/") || hint in listOf("jpg", "jpeg", "png", "webp", "heic")) {
        return true
    }
    val clean = url.substringBefore("?").lowercase(Locale.US)
    return clean.endsWith(".jpg") || clean.endsWith(".jpeg") ||
        clean.endsWith(".png") || clean.endsWith(".webp") || clean.endsWith(".heic")
}

internal fun InstagramVaultDownloader.resolveMimeFromHint(extOrMime: String, url: String): String {
    val lower = extOrMime.lowercase(Locale.US)
    if (lower.contains("/")) return lower.substringBefore(";").trim()
    val clean = url.substringBefore("?").lowercase(Locale.US)
    return when {
        lower == "webp" || clean.endsWith(".webp") -> "image/webp"
        lower == "png" || clean.endsWith(".png") -> "image/png"
        lower == "jpg" || lower == "jpeg" || clean.endsWith(".jpg") || clean.endsWith(".jpeg") -> "image/jpeg"
        lower == "webm" || clean.endsWith(".webm") -> "video/webm"
        lower == "mov" || clean.endsWith(".mov") -> "video/quicktime"
        else -> "video/mp4"
    }
}

internal fun InstagramVaultDownloader.resolveExtension(isPhoto: Boolean, mimeType: String, url: String): String {
    if (!isPhoto) return "mp4"
    val lower = mimeType.lowercase(Locale.US)
    val clean = url.substringBefore("?").lowercase(Locale.US)
    return when {
        lower.contains("webp") || clean.endsWith(".webp") -> "webp"
        lower.contains("png") || clean.endsWith(".png") -> "png"
        else -> "jpg"
    }
}

internal fun InstagramVaultDownloader.armCooldown(durationMs: Long) {
    val target = SystemClock.elapsedRealtime() + durationMs
    if (target > nextAllowedResolveElapsedMs) {
        nextAllowedResolveElapsedMs = target
    }
    val remaining = ((nextAllowedResolveElapsedMs - SystemClock.elapsedRealtime() + 999L) / 1000L)
        .coerceAtLeast(0L).toInt()
    _cooldownRemainingSec.value = remaining
    startCooldownTicker()
}

internal fun InstagramVaultDownloader.applyRateLimitBackoff(): Int {
    consecutiveRateLimits = (consecutiveRateLimits + 1).coerceAtMost(4)
    val backoffMs = (InstagramVaultDownloader.CLIENT_COOLDOWN_MS * (1 shl consecutiveRateLimits)).coerceAtMost(60_000L)
    armCooldown(backoffMs)
    return _cooldownRemainingSec.value
}

internal fun InstagramVaultDownloader.startCooldownTicker() {
    if (cooldownTickerJob?.isActive == true) return
    cooldownTickerJob = scope.launch {
        while (true) {
            val remMs = (nextAllowedResolveElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            val sec = ((remMs + 999L) / 1000L).toInt()
            _cooldownRemainingSec.value = sec
            if (sec <= 0) break
            delay(500L)
        }
    }
}

internal fun InstagramVaultDownloader.parseBackendError(ex: HttpException): String? {
    val raw = runCatching { ex.response()?.errorBody()?.string() }.getOrNull() ?: return null
    return runCatching {
        val parsed = jsonFormat.decodeFromString<InstagramBackendErrorBody>(raw)
        parsed.detail?.takeIf { it.isNotBlank() } ?: parsed.error?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

internal fun InstagramVaultDownloader.getOrCreateApi(rawBaseUrl: String): InstagramResolverApi? {
    val trimmed = rawBaseUrl.trim()
    if (!trimmed.startsWith("http://", ignoreCase = true) &&
        !trimmed.startsWith("https://", ignoreCase = true)
    ) {
        return null
    }
    val normalized = if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    val existing = cachedApi
    if (existing != null && cachedBaseUrl == normalized) return existing
    return runCatching {
        Retrofit.Builder()
            .baseUrl(normalized)
            .client(cookieFreeClient)
            .addConverterFactory(jsonFormat.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(InstagramResolverApi::class.java)
            .also {
                cachedBaseUrl = normalized
                cachedApi = it
            }
    }.getOrNull()
}

internal fun InstagramVaultDownloader.sanitizeFileTitle(raw: String): String {
    val cleaned = raw.trim()
        .replace(Regex("""[\\/:*?"<>|\r\n]+"""), "_")
        .replace(Regex("""\s+"""), "_")
        .trim('_')
        .take(56)
    return if (cleaned.isBlank()) "Instagram_Reel" else cleaned
}
