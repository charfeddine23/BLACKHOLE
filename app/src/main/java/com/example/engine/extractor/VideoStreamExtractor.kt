package com.example.engine.extractor

import com.example.engine.cookies.CookieVaultManager
import com.example.engine.model.ExtractedStream
import com.example.engine.model.ExtractionResult
import com.example.engine.model.PlatformBadge
import com.example.engine.network.ClientSpoofer
import com.example.util.formatQualityLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.CookieJar
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.ProtocolException
import java.net.URI
import java.net.URLEncoder
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class VideoStreamExtractor(
    internal val client: OkHttpClient = defaultOkHttpClient(),
    internal val webViewSniffer: WebViewStreamSniffer? = null,
    internal val cookieVault: CookieVaultManager? = null,
) {

    internal val youtubePower by lazy { YoutubePowerExtractor(client, cookieVault) }
    internal val metaPower by lazy { MetaVideoPowerExtractor(client, cookieVault) }

    suspend fun extractHighestQuality(rawUrl: String): ExtractionResult = withContext(Dispatchers.IO) {
        val cleanUrl = rawUrl.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext ExtractionResult.Error("Invalid URL scheme. Expected http:// or https://")
        }

        val platform = PlatformBadge.fromUrl(cleanUrl)
        var sawAuthChallenge = false

        try {
            // Strategy 1: Direct Progressive or HLS (.m3u8) Probe (skip for platform HTML page URLs)
            val isKnownWebPagePlatform = platform == PlatformBadge.YOUTUBE ||
                platform == PlatformBadge.INSTAGRAM ||
                platform == PlatformBadge.TIKTOK ||
                platform == PlatformBadge.FACEBOOK ||
                platform == PlatformBadge.X_TWITTER ||
                platform == PlatformBadge.VIMEO ||
                platform == PlatformBadge.REDDIT
            if (!isKnownWebPagePlatform || looksLikeHlsUrl(cleanUrl) || looksLikeDownloadableVideoUrl(cleanUrl)) {
                for (profile in ClientSpoofer.profiles) {
                    val headers = ClientSpoofer.buildHeadersForUrl(cleanUrl, profile)
                    val direct = probeDirectMediaOrHls(cleanUrl, platform, headers)
                    if (direct != null) {
                        return@withContext ExtractionResult.Success(
                            bestStream = direct,
                            candidates = listOf(direct),
                        )
                    }
                }
            }

            // Strategy 2: Specialized Multi-Tier Platform Engines
            val platformStreams = when (platform) {
                PlatformBadge.YOUTUBE -> {
                    val ytResult = youtubePower.extract(cleanUrl)
                    if (ytResult.authChallenge) sawAuthChallenge = true
                    ytResult.streams
                }
                PlatformBadge.TIKTOK -> {
                    val ttResult = extractTikTokStreams(cleanUrl)
                    if (ttResult.authChallenge) sawAuthChallenge = true
                    ttResult.streams
                }
                PlatformBadge.INSTAGRAM -> {
                    val igResult = metaPower.extractInstagram(cleanUrl)
                    if (igResult.authChallenge) sawAuthChallenge = true
                    igResult.streams
                }
                PlatformBadge.FACEBOOK -> {
                    val fbResult = metaPower.extractFacebook(cleanUrl)
                    if (fbResult.authChallenge) sawAuthChallenge = true
                    fbResult.streams
                }
                PlatformBadge.X_TWITTER -> extractXTwitterStreams(cleanUrl)
                PlatformBadge.VIMEO -> extractVimeoStreams(cleanUrl)
                PlatformBadge.REDDIT -> extractRedditStreams(cleanUrl)
                else -> emptyList()
            }
            if (platformStreams.isNotEmpty()) {
                val expanded = expandHlsCandidates(platformStreams)
                val sorted = rankBestStreams(expanded)
                return@withContext ExtractionResult.Success(
                    bestStream = sorted.first(),
                    candidates = sorted,
                )
            }

            // Strategy 3: Webpage HTML5 / OpenGraph / JSON-LD / Player Config (skipped for Facebook to prevent grabbing unrelated feed clips)
            val allHtmlCandidates = mutableListOf<ExtractedStream>()
            if (platform != PlatformBadge.FACEBOOK) {
                for (profile in ClientSpoofer.profiles) {
                    val headers = ClientSpoofer.buildHeadersForUrl(cleanUrl, profile)
                    val probe = extractFromWebPage(cleanUrl, platform, headers)
                    if (probe.authChallenge) {
                        sawAuthChallenge = true
                    }
                    if (probe.streams.isNotEmpty()) {
                        allHtmlCandidates.addAll(probe.streams)
                        break
                    }
                }
            }

            if (allHtmlCandidates.isNotEmpty()) {
                val expanded = expandHlsCandidates(allHtmlCandidates)
                val sorted = rankBestStreams(expanded)
                return@withContext ExtractionResult.Success(
                    bestStream = sorted.first(),
                    candidates = sorted,
                )
            }

            // Strategy 4: Offscreen WebView DOM, ytInitialPlayerResponse, Meta JSON & Network Sniffer
            if (webViewSniffer != null) {
                val sniffed = webViewSniffer.sniffPageMedia(cleanUrl)
                if (sniffed.capturedUrls.isNotEmpty()) {
                    val sniffedStreams = mutableListOf<ExtractedStream>()
                    val fallbackAudio = sniffed.audioCandidateUrls.firstOrNull()
                    val snifferProfile = if (platform == PlatformBadge.YOUTUBE) {
                        ClientSpoofer.profiles.getOrNull(1) ?: ClientSpoofer.profiles.first()
                    } else {
                        ClientSpoofer.profiles.first()
                    }
                    val defaultHeaders = ClientSpoofer.buildHeadersForUrl(
                        cleanUrl,
                        snifferProfile,
                        refererOverride = cleanUrl,
                    )
                    for (capturedUrl in sniffed.capturedUrls) {
                        val direct = probeDirectMediaOrHls(capturedUrl, platform, defaultHeaders)
                        if (direct != null) {
                            if (direct.estimatedBytes in 1L..16_383L) continue
                            if (MetaVideoPowerExtractor.isMetaAudioOnlyUrl(capturedUrl)) continue
                            val needsAudio = fallbackAudio != null && !direct.isHls && (
                                capturedUrl.contains("mime=video") ||
                                    platform == PlatformBadge.YOUTUBE ||
                                    MetaVideoPowerExtractor.isMetaVideoOnlyDashUrl(capturedUrl) ||
                                    ((platform == PlatformBadge.INSTAGRAM || platform == PlatformBadge.FACEBOOK) &&
                                        !MetaVideoPowerExtractor.isMetaProgressiveUrl(capturedUrl))
                                )
                            sniffedStreams.add(
                                direct.copy(
                                    title = sniffed.pageTitle?.takeIf { it.isNotBlank() } ?: direct.title,
                                    audioStreamUrl = if (needsAudio) fallbackAudio else direct.audioStreamUrl,
                                ),
                            )
                        } else if (looksLikeHlsUrl(capturedUrl) || looksLikeDownloadableVideoUrl(capturedUrl)) {
                            if (MetaVideoPowerExtractor.isMetaAudioOnlyUrl(capturedUrl)) continue
                            val isHls = looksLikeHlsUrl(capturedUrl)
                            val height = inferResolutionHeight(capturedUrl)
                            val needsAudio = !isHls && fallbackAudio != null && (
                                capturedUrl.contains("mime=video") ||
                                    platform == PlatformBadge.YOUTUBE ||
                                    MetaVideoPowerExtractor.isMetaVideoOnlyDashUrl(capturedUrl) ||
                                    ((platform == PlatformBadge.INSTAGRAM || platform == PlatformBadge.FACEBOOK) &&
                                        !MetaVideoPowerExtractor.isMetaProgressiveUrl(capturedUrl))
                                )
                            sniffedStreams.add(
                                ExtractedStream(
                                    streamUrl = capturedUrl,
                                    title = sniffed.pageTitle ?: deriveTitleFromUrl(cleanUrl),
                                    platform = platform,
                                    qualityLabel = formatQualityLabel(height),
                                    resolutionHeight = height,
                                    mimeType = if (isHls) "application/vnd.apple.mpegurl" else resolveMimeType("", capturedUrl),
                                    estimatedBytes = -1L,
                                    headers = defaultHeaders,
                                    audioStreamUrl = if (needsAudio) fallbackAudio else null,
                                    isHls = isHls,
                                ),
                            )
                        }
                    }
                    if (sniffedStreams.isNotEmpty()) {
                        val sorted = rankBestStreams(sniffedStreams)
                        return@withContext ExtractionResult.Success(
                            bestStream = sorted.first(),
                            candidates = sorted,
                        )
                    }
                }
                if (platform == PlatformBadge.INSTAGRAM && sniffed.imageCandidateUrls.isNotEmpty()) {
                    val photoStreams = sniffed.imageCandidateUrls
                        .filter { it.startsWith("http", ignoreCase = true) }
                        .distinct()
                        .map { photoUrl ->
                            val cleanTitle = sniffed.pageTitle?.takeIf { it.isNotBlank() }
                                ?: deriveTitleFromUrl(cleanUrl)
                            val mime = when {
                                photoUrl.substringBefore("?").endsWith(".webp", ignoreCase = true) -> "image/webp"
                                photoUrl.substringBefore("?").endsWith(".png", ignoreCase = true) -> "image/png"
                                else -> "image/jpeg"
                            }
                            ExtractedStream(
                                streamUrl = photoUrl,
                                title = cleanTitle,
                                platform = platform,
                                qualityLabel = "PHOTO",
                                resolutionHeight = 1080,
                                mimeType = mime,
                                estimatedBytes = -1L,
                                headers = mapOf("Referer" to "https://www.instagram.com/"),
                            )
                        }
                    if (photoStreams.isNotEmpty()) {
                        return@withContext ExtractionResult.Success(
                            bestStream = photoStreams.first(),
                            candidates = photoStreams,
                        )
                    }
                }
                if (sniffed.loginRequiredDetected) {
                    sawAuthChallenge = true
                }
            }

            if (sawAuthChallenge) {
                val authTargetUrl = when (platform) {
                    PlatformBadge.YOUTUBE -> "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F"
                    PlatformBadge.INSTAGRAM -> "https://www.instagram.com/accounts/login/"
                    PlatformBadge.FACEBOOK -> "https://m.facebook.com/login/"
                    else -> cleanUrl
                }
                return@withContext ExtractionResult.NeedsAuth(
                    url = authTargetUrl,
                    reason = "Session authentication required for ${platform.label}. Sign in via DOWNLOADED VIDEOS → Browser or Vault.",
                )
            }

            ExtractionResult.Error(
                "Unable to isolate a downloadable stream. Swipe up to DOWNLOADED VIDEOS → Browser and sign in, or verify the link.",
            )
        } catch (e: Exception) {
            val friendlyMessage = if (e is ProtocolException ||
                e.message?.contains("follow-up", ignoreCase = true) == true
            ) {
                "Unable to bypass redirect loop in URL. Open the link inside Browser or verify sign-in and try again."
            } else {
                e.message ?: "Stream extraction failed"
            }
            ExtractionResult.Error(friendlyMessage)
        }
    }

    internal fun rankBestStreams(streams: List<ExtractedStream>): List<ExtractedStream> {
        return streams
            .filterNot { MetaVideoPowerExtractor.isMetaAudioOnlyUrl(it.streamUrl) }
            .distinctBy { it.streamUrl }
            .sortedWith(
                compareByDescending<ExtractedStream> { !it.mimeType.startsWith("image/", ignoreCase = true) }
                    .thenByDescending {
                        when {
                            !it.audioStreamUrl.isNullOrBlank() || MetaVideoPowerExtractor.isMetaProgressiveUrl(it.streamUrl) -> 2
                            !MetaVideoPowerExtractor.isMetaVideoOnlyDashUrl(it.streamUrl) -> 1
                            else -> 0
                        }
                    }
                    .thenByDescending { !it.isHls }
                    .thenByDescending { it.resolutionHeight }
                    .thenByDescending { it.bitrateBps }
                    .thenByDescending { it.estimatedBytes },
            )
    }

    internal fun probeDirectMediaOrHls(
        url: String,
        platform: PlatformBadge,
        headers: Map<String, String>,
    ): ExtractedStream? {
        if (looksLikeHlsUrl(url)) {
            return parseBestHlsVariant(url, platform, deriveTitleFromUrl(url), headers)
        }

        val headBuilder = Request.Builder().url(url).head()
        headers.forEach { (k, v) -> headBuilder.header(k, v) }

        runCatching {
            client.newCall(headBuilder.build()).execute().use { response ->
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
                val finalUrl = response.request.url.toString()
                if (response.isSuccessful) {
                    if (isHlsMime(contentType, finalUrl)) {
                        return parseBestHlsVariant(finalUrl, platform, deriveTitleFromUrl(finalUrl), headers)
                    }
                    if (isDirectVideoMimeOrExtension(contentType, finalUrl)) {
                        val mime = resolveMimeType(contentType, finalUrl)
                        val height = inferResolutionHeight(finalUrl)
                        return ExtractedStream(
                            streamUrl = finalUrl,
                            title = deriveTitleFromUrl(finalUrl),
                            platform = platform,
                            qualityLabel = formatQualityLabel(height),
                            resolutionHeight = height,
                            mimeType = mime,
                            estimatedBytes = contentLength,
                            headers = headers,
                        )
                    }
                }
            }
        }

        // Range GET fallback for CDNs blocking HEAD
        val rangeBuilder = Request.Builder().url(url).get().header("Range", "bytes=0-1023")
        headers.forEach { (k, v) -> rangeBuilder.header(k, v) }

        runCatching {
            client.newCall(rangeBuilder.build()).execute().use { response ->
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                val finalUrl = response.request.url.toString()
                if (response.isSuccessful || response.code == 206) {
                    if (isHlsMime(contentType, finalUrl)) {
                        return parseBestHlsVariant(finalUrl, platform, deriveTitleFromUrl(finalUrl), headers)
                    }
                    if (isDirectVideoMimeOrExtension(contentType, finalUrl)) {
                        val totalFromRange = response.header("Content-Range")
                            ?.substringAfterLast("/")
                            ?.toLongOrNull()
                            ?: response.header("Content-Length")?.toLongOrNull()
                            ?: -1L
                        val mime = resolveMimeType(contentType, finalUrl)
                        val height = inferResolutionHeight(finalUrl)
                        return ExtractedStream(
                            streamUrl = finalUrl,
                            title = deriveTitleFromUrl(finalUrl),
                            platform = platform,
                            qualityLabel = formatQualityLabel(height),
                            resolutionHeight = height,
                            mimeType = mime,
                            estimatedBytes = totalFromRange,
                            headers = headers,
                        )
                    }
                }
            }
        }
        return null
    }

    internal fun expandHlsCandidates(candidates: List<ExtractedStream>): List<ExtractedStream> {
        return candidates.map { candidate ->
            if (candidate.isHls) {
                parseBestHlsVariant(
                    playlistUrl = candidate.streamUrl,
                    platform = candidate.platform,
                    title = candidate.title,
                    headers = candidate.headers,
                ) ?: candidate
            } else {
                candidate
            }
        }
    }

    internal fun parseBestHlsVariant(
        playlistUrl: String,
        platform: PlatformBadge,
        title: String,
        headers: Map<String, String>,
    ): ExtractedStream? {
        val reqBuilder = Request.Builder().url(playlistUrl)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        val body = runCatching {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull() ?: return null

        if (!body.contains("#EXTM3U")) return null

        // Master playlist with variants?
        if (body.contains("#EXT-X-STREAM-INF")) {
            val baseUri = runCatching { URI(playlistUrl) }.getOrNull() ?: return null
            val lines = body.lines()

            // Parse demuxed #EXT-X-MEDIA:TYPE=AUDIO tracks so split HLS streams keep audio
            val audioGroupMap = linkedMapOf<String, String>()
            var defaultAudioUri: String? = null
            for (rawLine in lines) {
                val line = rawLine.trim()
                if (line.startsWith("#EXT-X-MEDIA:", ignoreCase = true) &&
                    Regex("""TYPE=AUDIO""", RegexOption.IGNORE_CASE).containsMatchIn(line)
                ) {
                    val uriAttr = Regex("""URI=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1)
                    if (!uriAttr.isNullOrBlank()) {
                        val resolvedAudio = runCatching { baseUri.resolve(uriAttr).toString() }.getOrNull()
                        if (!resolvedAudio.isNullOrBlank()) {
                            val groupId = Regex("""GROUP-ID=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                                .find(line)?.groupValues?.getOrNull(1)
                            if (!groupId.isNullOrBlank() && !audioGroupMap.containsKey(groupId)) {
                                audioGroupMap[groupId] = resolvedAudio
                            }
                            if (defaultAudioUri == null ||
                                line.contains("DEFAULT=YES", ignoreCase = true) ||
                                line.contains("AUTOSELECT=YES", ignoreCase = true)
                            ) {
                                defaultAudioUri = resolvedAudio
                            }
                        }
                    }
                }
            }

            var bestHeight = 0
            var bestBandwidth = 0L
            var bestVariantUrl: String? = null
            var bestVariantAudioUrl: String? = null

            for (i in lines.indices) {
                val line = lines[i].trim()
                if (line.startsWith("#EXT-X-STREAM-INF:")) {
                    val resMatch = Regex("""RESOLUTION=\d+x(\d+)""").find(line)
                    val bwMatch = Regex("""BANDWIDTH=(\d+)""").find(line)
                    val audioGroup = Regex("""AUDIO=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1)
                    val height = resMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 720
                    val bandwidth = bwMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                    val nextUrl = lines.drop(i + 1)
                        .firstOrNull { it.isNotBlank() && !it.trim().startsWith("#") }
                        ?.trim()
                    if (!nextUrl.isNullOrBlank()) {
                        if (height > bestHeight || (height == bestHeight && bandwidth > bestBandwidth)) {
                            bestHeight = height
                            bestBandwidth = bandwidth
                            bestVariantUrl = baseUri.resolve(nextUrl).toString()
                            bestVariantAudioUrl = audioGroup?.let { audioGroupMap[it] } ?: defaultAudioUri
                        }
                    }
                }
            }

            if (!bestVariantUrl.isNullOrBlank()) {
                return ExtractedStream(
                    streamUrl = bestVariantUrl,
                    title = title,
                    platform = platform,
                    qualityLabel = formatQualityLabel(bestHeight),
                    resolutionHeight = bestHeight,
                    mimeType = "video/mp4",
                    estimatedBytes = -1L,
                    headers = headers,
                    audioStreamUrl = bestVariantAudioUrl,
                    isHls = true,
                )
            }
        }

        // Media playlist directly
        val inferred = inferResolutionHeight(playlistUrl)
        return ExtractedStream(
            streamUrl = playlistUrl,
            title = title,
            platform = platform,
            qualityLabel = formatQualityLabel(inferred),
            resolutionHeight = inferred,
            mimeType = "video/mp4",
            estimatedBytes = -1L,
            headers = headers,
            isHls = true,
        )
    }

    internal class RedirectLoopTracker(initialUrl: String) {
        val visited = Collections.synchronizedSet(hashSetOf(normalizeHopUrl(initialUrl)))
        @Volatile var hops: Int = 0
    }

    companion object {
        internal const val MAX_HTML_BYTES = 1_048_576L
        internal const val MAX_SAFE_REDIRECT_HOPS = 10
        internal const val HEADER_REDIRECT_STOPPED = "X-Blackhole-Redirect-Stopped"

        internal val redirectTrackers = ConcurrentHashMap<Call, RedirectLoopTracker>()

        internal fun normalizeHopUrl(url: String): String = url.substringBefore('#')

        internal val sharedBaseClient: OkHttpClient by lazy {
            val dispatcher = Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 24
            }
            OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .connectionPool(ConnectionPool(24, 5, TimeUnit.MINUTES))
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(true)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val call = chain.call()
                    redirectTrackers[call] = RedirectLoopTracker(chain.request().url.toString())
                    try {
                        chain.proceed(chain.request())
                    } finally {
                        redirectTrackers.remove(call)
                    }
                }
                .addNetworkInterceptor { chain ->
                    val request = chain.request()
                    val response = chain.proceed(request)
                    if (response.code in 300..399) {
                        val location = response.header("Location")?.trim()
                        if (!location.isNullOrBlank()) {
                            val resolvedNext = runCatching {
                                request.url.resolve(location)?.toString() ?: location
                            }.getOrDefault(location)
                            val tracker = redirectTrackers[chain.call()]
                            if (tracker != null) {
                                tracker.hops += 1
                                val isRepeat = !tracker.visited.add(normalizeHopUrl(resolvedNext))
                                val isTooDeep = tracker.hops > MAX_SAFE_REDIRECT_HOPS
                                val lowerNext = resolvedNext.lowercase()
                                val isAuthBounce = tracker.hops >= 2 && (
                                    lowerNext.contains("/accounts/login") ||
                                        lowerNext.contains("/accounts/onetap") ||
                                        lowerNext.contains("/challenge")
                                    )
                                if (isRepeat || isTooDeep || isAuthBounce) {
                                    return@addNetworkInterceptor response.newBuilder()
                                        .removeHeader("Location")
                                        .header(HEADER_REDIRECT_STOPPED, resolvedNext)
                                        .build()
                                }
                            }
                        }
                    }
                    response
                }
                .build()
        }

        fun defaultOkHttpClient(cookieJar: CookieJar = CookieJar.NO_COOKIES): OkHttpClient {
            return if (cookieJar === CookieJar.NO_COOKIES) {
                sharedBaseClient
            } else {
                sharedBaseClient.newBuilder()
                    .cookieJar(cookieJar)
                    .build()
            }
        }

        fun createWithVault(cookieVault: CookieVaultManager): OkHttpClient {
            return defaultOkHttpClient(cookieVault.okHttpCookieJar)
        }
    }
}
