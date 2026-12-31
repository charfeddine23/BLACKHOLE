package com.example.engine.extractor

import com.example.engine.cookies.CookieVaultManager
import com.example.engine.model.ExtractedStream
import com.example.engine.model.PlatformBadge
import com.example.engine.network.ClientSpoofer
import com.example.util.formatQualityLabel
import okhttp3.CookieJar
import okhttp3.Headers.Companion.toHeaders
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NewPipeRequest
import org.schabi.newpipe.extractor.downloader.Response as NewPipeResponse
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.VideoStream
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Custom OkHttp-backed NewPipeExtractor Downloader so YouTube extraction shares
 * connection pooling, redirects, and EU SOCS consent cookies cleanly.
 */
internal class OkHttpNewPipeDownloader(
    baseOkHttpClient: OkHttpClient,
) : Downloader() {

    internal val okHttpClient: OkHttpClient = baseOkHttpClient.newBuilder()
        .cookieJar(CookieJar.NO_COOKIES)
        .build()

    @Throws(IOException::class)
    override fun execute(request: NewPipeRequest): NewPipeResponse {
        val bodyBytes = request.dataToSend()
        val requestBody = bodyBytes?.toRequestBody("application/json; charset=utf-8".toMediaType())

        val headerMap = mutableMapOf<String, String>()
        for ((key, values) in request.headers()) {
            if (values.isNotEmpty()) {
                headerMap[key] = values.joinToString(", ")
            }
        }
        if (!headerMap.containsKey("User-Agent")) {
            headerMap["User-Agent"] = ClientSpoofer.CHROME_DESKTOP_USER_AGENT
        }
        if (!headerMap.containsKey("Accept-Language")) {
            headerMap["Accept-Language"] = "en-US,en;q=0.9"
        }
        val reqUrlLower = request.url().lowercase()
        if (request.httpMethod().equals("GET", ignoreCase = true) &&
            (reqUrlLower.contains("youtube.com/") || reqUrlLower.contains("youtu.be/")) &&
            !reqUrlLower.contains("/youtubei/") &&
            !headerMap.containsKey("Cookie")
        ) {
            headerMap["Cookie"] = "SOCS=CAESEwgDEgk0ODE3Nzk3MjQaAmVuIAEaBgiA_LyaBg; PREF=f6=40000000&hl=en&gl=US"
        }

        val okRequest = Request.Builder()
            .url(request.url())
            .headers(headerMap.toHeaders())
            .method(request.httpMethod(), requestBody)
            .build()

        okHttpClient.newCall(okRequest).execute().use { response ->
            val bodyString = response.body?.string().orEmpty()
            return NewPipeResponse(
                response.code,
                response.message,
                response.headers.toMultimap(),
                bodyString,
                response.request.url.toString(),
            )
        }
    }

    companion object {
        @Volatile
        internal var initialized = false
        internal val lock = Any()

        fun ensureNewPipeInitialized(okHttpClient: OkHttpClient) {
            if (initialized) return
            synchronized(lock) {
                if (!initialized) {
                    NewPipe.init(
                        OkHttpNewPipeDownloader(okHttpClient),
                        Localization("en", "US"),
                        ContentCountry("US"),
                    )
                    initialized = true
                }
            }
        }
    }
}

internal data class YoutubeExtractionOutcome(
    val streams: List<ExtractedStream>,
    val authChallenge: Boolean,
)

/**
 * Multi-tier YouTube extraction engine combining:
 * 1. NewPipeExtractor v0.26.0 (full Rhino JS signature & n-param deobfuscation, cookieless + EU SOCS bypass)
 * 2. Live watch & embed page context with EU consent (SOCS) bypass for Innertube API key + Visitor ID
 * 3. Strictly isolated native (cookieless, zero Web Origin/Referer) & web/TV (SAPISIDHASH) Innertube cascade
 * 4. Watch-HTML ytInitialPlayerResponse parsing with balanced-brace JSON extraction
 * 5. Resilient Piped / Invidious public mirror fallback
 * 6. Balanced per-tier reachability gate (progressive + adaptive + HLS) so high-res 403s never hide working streams
 */
internal class YoutubePowerExtractor(
    internal val client: OkHttpClient,
    internal val cookieVault: CookieVaultManager?,
) {

    internal val cookielessClient: OkHttpClient by lazy {
        client.newBuilder()
            .cookieJar(CookieJar.NO_COOKIES)
            .build()
    }

    internal sealed interface CipherOp {
        data object Reverse : CipherOp
        data class Splice(val count: Int) : CipherOp
        data class Swap(val index: Int) : CipherOp
    }

    internal val cipherCache = ConcurrentHashMap<String, List<CipherOp>>()

    fun extract(url: String): YoutubeExtractionOutcome {
        val videoId = extractVideoId(url) ?: return YoutubeExtractionOutcome(emptyList(), false)
        var loginRequired = false

        // Tier 1: NewPipeExtractor (cookieless + EU SOCS consent cookie)
        val newPipeStreams = extractViaNewPipe(videoId)
        val reachableNewPipe = filterReachableStreams(newPipeStreams)
        if (reachableNewPipe.isNotEmpty()) {
            return YoutubeExtractionOutcome(reachableNewPipe, false)
        }

        // Tier 2: Watch & Embed context (bypasses EU consent.youtube.com wall with SOCS cookie)
        val watchContext = fetchWatchPageContext(videoId)
        val cookieAuthHeader = buildSapisidAuthorizationHeader()

        // Tier 3: Watch page embedded ytInitialPlayerResponse (deciphered)
        if (watchContext.playerResponse != null) {
            val status = watchContext.playerResponse.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
            if (status.equals("LOGIN_REQUIRED", ignoreCase = true)) {
                loginRequired = true
            } else {
                val decoded = parsePlayerJson(
                    json = watchContext.playerResponse,
                    videoId = videoId,
                    userAgent = ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
                    jsUrl = watchContext.jsUrl,
                    isWebOrigin = true,
                )
                val reachable = filterReachableStreams(decoded)
                if (reachable.isNotEmpty()) {
                    return YoutubeExtractionOutcome(reachable, loginRequired)
                }
            }
        }

        // Tier 4: Multi-client Innertube cascade with strict cookie & Origin/Referer isolation
        data class YtClientSpec(
            val clientName: String,
            val clientVersion: String,
            val clientId: String,
            val userAgent: String,
            val isEmbedded: Boolean = false,
            val isWebOrigin: Boolean = false,
            val sendCookiesAndAuth: Boolean = false,
            val extraClientFields: Map<String, Any> = emptyMap(),
        )

        val clients = listOf(
            YtClientSpec(
                clientName = "ANDROID_VR",
                clientVersion = "1.61.48",
                clientId = "28",
                userAgent = "com.google.android.apps.youtube.vr.oculus/1.61.48 (Linux; U; Android 14; Quest 3 Build/UP1A.231005.007) gzip",
                extraClientFields = mapOf(
                    "deviceMake" to "Oculus",
                    "deviceModel" to "Quest 3",
                    "osName" to "Android",
                    "osVersion" to "14",
                    "androidSdkVersion" to 34,
                ),
            ),
            YtClientSpec(
                clientName = "IOS",
                clientVersion = "20.10.4",
                clientId = "5",
                userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
                extraClientFields = mapOf(
                    "deviceMake" to "Apple",
                    "deviceModel" to "iPhone16,2",
                    "osName" to "iPhone",
                    "osVersion" to "18.3.2.22D82",
                ),
            ),
            YtClientSpec(
                clientName = "WEB_EMBEDDED_PLAYER",
                clientVersion = "1.20250319.01.00",
                clientId = "56",
                userAgent = ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
                isEmbedded = true,
                isWebOrigin = true,
                sendCookiesAndAuth = true,
            ),
            YtClientSpec(
                clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                clientVersion = "2.0",
                clientId = "85",
                userAgent = "Mozilla/5.0 (PlayStation; PlayStation 5/6.50) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/15.4 Safari/605.1.15",
                isEmbedded = true,
                isWebOrigin = true,
                sendCookiesAndAuth = true,
            ),
            YtClientSpec(
                clientName = "TVHTML5",
                clientVersion = "7.20250319.10.00",
                clientId = "7",
                userAgent = "Mozilla/5.0 (SMART-TV; LINUX; Tizen 7.0) AppleWebKit/537.36 (KHTML, like Gecko) 94.0.4606.31/7.0 TV Safari/537.36",
                isWebOrigin = true,
                sendCookiesAndAuth = true,
            ),
            YtClientSpec(
                clientName = "ANDROID_TESTSUITE",
                clientVersion = "1.9",
                clientId = "30",
                userAgent = "com.google.android.youtube/1.9 (Linux; U; Android 14; Pixel 8) gzip",
                extraClientFields = mapOf(
                    "androidSdkVersion" to 34,
                    "osName" to "Android",
                    "osVersion" to "14",
                ),
            ),
            YtClientSpec(
                clientName = "ANDROID",
                clientVersion = "20.10.38",
                clientId = "3",
                userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 15; Pixel 9 Pro) gzip",
                extraClientFields = mapOf(
                    "androidSdkVersion" to 35,
                    "osName" to "Android",
                    "osVersion" to "15",
                ),
            ),
            YtClientSpec(
                clientName = "MWEB",
                clientVersion = "2.20250319.01.00",
                clientId = "2",
                userAgent = ClientSpoofer.TIKTOK_IOS_USER_AGENT,
                isWebOrigin = true,
                sendCookiesAndAuth = true,
            ),
        )

        val apiKeyQuery = watchContext.apiKey?.let { "?key=$it&prettyPrint=false" } ?: "?prettyPrint=false"
        for (spec in clients) {
            val useAuthSession = spec.sendCookiesAndAuth && !cookieAuthHeader.isNullOrBlank()
            val callClient = if (useAuthSession) client else cookielessClient

            val payload = JSONObject().apply {
                put("videoId", videoId)
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", spec.clientName)
                                put("clientVersion", spec.clientVersion)
                                put("hl", "en")
                                put("gl", "US")
                                if (!watchContext.visitorData.isNullOrBlank()) {
                                    put("visitorData", watchContext.visitorData)
                                }
                                spec.extraClientFields.forEach { (k, v) -> put(k, v) }
                            },
                        )
                        if (spec.isEmbedded) {
                            put(
                                "thirdParty",
                                JSONObject().apply {
                                    put("embedUrl", "https://www.youtube.com/watch?v=$videoId")
                                },
                            )
                        }
                    },
                )
                if (watchContext.sts != null) {
                    put(
                        "playbackContext",
                        JSONObject().apply {
                            put(
                                "contentPlaybackContext",
                                JSONObject().apply {
                                    put("signatureTimestamp", watchContext.sts)
                                },
                            )
                        },
                    )
                }
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }

            val reqBuilder = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player$apiKeyQuery")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", spec.userAgent)
                .header("Content-Type", "application/json")
                .header("X-YouTube-Client-Name", spec.clientId)
                .header("X-YouTube-Client-Version", spec.clientVersion)

            if (spec.isWebOrigin) {
                reqBuilder.header("Origin", "https://www.youtube.com")
                reqBuilder.header("Referer", "https://www.youtube.com/watch?v=$videoId")
            }

            if (!watchContext.visitorData.isNullOrBlank()) {
                reqBuilder.header("X-Goog-Visitor-Id", watchContext.visitorData)
            }
            if (useAuthSession && !cookieAuthHeader.isNullOrBlank()) {
                reqBuilder.header("Authorization", cookieAuthHeader)
                reqBuilder.header("X-Origin", "https://www.youtube.com")
            }

            val parsedStreams = runCatching {
                callClient.newCall(reqBuilder.build()).execute().use { response ->
                    if (response.code == 401 || response.code == 403) {
                        loginRequired = true
                        return@use emptyList()
                    }
                    if (!response.isSuccessful) return@use emptyList()
                    val json = JSONObject(response.body?.string().orEmpty())
                    val status = json.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
                    if (status.equals("LOGIN_REQUIRED", ignoreCase = true)) {
                        loginRequired = true
                        return@use emptyList()
                    }
                    parsePlayerJson(
                        json = json,
                        videoId = videoId,
                        userAgent = spec.userAgent,
                        jsUrl = watchContext.jsUrl,
                        isWebOrigin = spec.isWebOrigin,
                    )
                }
            }.getOrDefault(emptyList())

            val reachable = filterReachableStreams(parsedStreams)
            if (reachable.isNotEmpty()) {
                return YoutubeExtractionOutcome(reachable, loginRequired)
            }
        }

        // Tier 5: Public Invidious / Piped API mirrors when device IP hits bot/poToken gates
        val mirrorStreams = filterReachableStreams(fetchFromPublicMirrors(videoId))
        if (mirrorStreams.isNotEmpty()) {
            return YoutubeExtractionOutcome(mirrorStreams, loginRequired)
        }

        return YoutubeExtractionOutcome(emptyList(), loginRequired)
    }

    internal fun extractViaNewPipe(videoId: String): List<ExtractedStream> {
        return runCatching {
            OkHttpNewPipeDownloader.ensureNewPipeInitialized(cookielessClient)
            val canonicalUrl = "https://www.youtube.com/watch?v=$videoId"
            val info = StreamInfo.getInfo(ServiceList.YouTube, canonicalUrl)
            val title = info.name.orEmpty()
                .replace(Regex("""\s+"""), " ")
                .trim()
                .take(72)
                .ifBlank { "YouTube_$videoId" }
            val durationSec = info.duration.coerceAtLeast(0L)
            val headers = mapOf("User-Agent" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
            val out = mutableListOf<ExtractedStream>()

            info.videoStreams
                .filter { it.isUrl && it.content.isNotBlank() }
                .forEach { stream ->
                    val height = parseNewPipeResolution(stream)
                    val mime = stream.format?.mimeType ?: "video/mp4"
                    val estBytes = estimateStreamSize(
                        contentLength = stream.itagItem?.contentLength ?: -1L,
                        bitrate = stream.bitrate.toLong(),
                        durationSec = durationSec,
                    )
                    out.add(
                        ExtractedStream(
                            streamUrl = stream.content,
                            title = title,
                            platform = PlatformBadge.YOUTUBE,
                            qualityLabel = formatQualityLabel(height),
                            resolutionHeight = height,
                            mimeType = mime,
                            estimatedBytes = estBytes,
                            headers = headers,
                            bitrateBps = stream.bitrate.toLong(),
                        ),
                    )
                }

            val bestAudio = selectBestNewPipeAudio(info.audioStreams)
            val audioUrl = bestAudio?.takeIf { it.isUrl && it.content.isNotBlank() }?.content
            val audioBytes = bestAudio?.let {
                estimateStreamSize(
                    contentLength = it.itagItem?.contentLength ?: -1L,
                    bitrate = it.averageBitrate.toLong() * 1000L,
                    durationSec = durationSec,
                )
            } ?: 0L

            if (!audioUrl.isNullOrBlank()) {
                info.videoOnlyStreams
                    .filter { it.isUrl && it.content.isNotBlank() && isMp4CompatibleNewPipeVideo(it) }
                    .forEach { vStream ->
                        val height = parseNewPipeResolution(vStream)
                        if (height >= 360) {
                            val vBytes = estimateStreamSize(
                                contentLength = vStream.itagItem?.contentLength ?: -1L,
                                bitrate = vStream.bitrate.toLong(),
                                durationSec = durationSec,
                            )
                            val totalBytes = when {
                                vBytes > 0L && audioBytes > 0L -> vBytes + audioBytes
                                vBytes > 0L -> vBytes
                                else -> -1L
                            }
                            out.add(
                                ExtractedStream(
                                    streamUrl = vStream.content,
                                    title = title,
                                    platform = PlatformBadge.YOUTUBE,
                                    qualityLabel = formatQualityLabel(height),
                                    resolutionHeight = height,
                                    mimeType = "video/mp4",
                                    estimatedBytes = totalBytes,
                                    headers = headers,
                                    audioStreamUrl = audioUrl,
                                    bitrateBps = vStream.bitrate.toLong(),
                                ),
                            )
                        }
                    }
            }

            val hlsUrl = runCatching { info.hlsUrl }.getOrNull()
            if (!hlsUrl.isNullOrBlank() && hlsUrl.startsWith("http")) {
                out.add(
                    ExtractedStream(
                        streamUrl = hlsUrl,
                        title = title,
                        platform = PlatformBadge.YOUTUBE,
                        qualityLabel = "BEST HD",
                        resolutionHeight = 1080,
                        mimeType = "application/vnd.apple.mpegurl",
                        estimatedBytes = -1L,
                        headers = headers,
                        isHls = true,
                    ),
                )
            }

            out
        }.getOrDefault(emptyList())
    }

    internal fun selectBestNewPipeAudio(streams: List<AudioStream>): AudioStream? {
        return streams
            .filter { it.isUrl && it.content.isNotBlank() }
            .sortedWith(
                compareByDescending<AudioStream> {
                    it.format == MediaFormat.M4A || it.format?.mimeType?.contains("mp4", true) == true
                }.thenByDescending { it.averageBitrate },
            )
            .firstOrNull()
    }

    internal fun isMp4CompatibleNewPipeVideo(stream: VideoStream): Boolean {
        val format = stream.format
        val codec = stream.codec.orEmpty().lowercase()
        val isMp4 = format == MediaFormat.MPEG_4 || format?.mimeType?.contains("mp4", true) == true
        val isAvcOrHevc = codec.isBlank() || codec.contains("avc") || codec.contains("h264") || codec.contains("hev")
        return isMp4 && isAvcOrHevc
    }

    internal fun parseNewPipeResolution(stream: VideoStream): Int {
        if (stream.height > 0) return stream.height
        return Regex("""(\d{3,4})p""").find(stream.resolution.orEmpty())
            ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 720
    }

    internal fun estimateStreamSize(contentLength: Long, bitrate: Long, durationSec: Long): Long {
        if (contentLength > 0L) return contentLength
        if (bitrate > 0L && durationSec > 0L) return (bitrate * durationSec) / 8L
        return -1L
    }

    fun extractVideoId(url: String): String? {
        val patterns = listOf(
            Regex("""[?&]v=([A-Za-z0-9_-]{11})"""),
            Regex("""youtu\.be/([A-Za-z0-9_-]{11})"""),
            Regex("""youtube\.com/(?:shorts|live|embed|reel|reels|v)/([A-Za-z0-9_-]{11})"""),
        )
        for (pattern in patterns) {
            val id = pattern.find(url)?.groupValues?.getOrNull(1)
            if (!id.isNullOrBlank()) return id
        }
        return null
    }

    internal data class WatchPageContext(
        val apiKey: String?,
        val visitorData: String?,
        val sts: Int?,
        val jsUrl: String?,
        val playerResponse: JSONObject?,
    )

    internal fun fetchWatchPageContext(videoId: String): WatchPageContext {
        val candidatePages = listOf(
            "https://www.youtube.com/watch?v=$videoId&bpctr=9999999999&has_verified=1" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
            "https://www.youtube.com/embed/$videoId" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
            "https://m.youtube.com/watch?v=$videoId" to ClientSpoofer.ANDROID_CHROME_USER_AGENT,
        )

        var resolvedApiKey: String? = null
        var resolvedVisitorData: String? = null
        var resolvedSts: Int? = null
        var resolvedJsUrl: String? = null
        var resolvedPlayer: JSONObject? = null

        val useAuthenticatedFirst = !buildSapisidAuthorizationHeader().isNullOrBlank()
        val fetchClient = if (useAuthenticatedFirst) client else cookielessClient

        for ((pageUrl, ua) in candidatePages) {
            val req = Request.Builder()
                .url(pageUrl)
                .header("User-Agent", ua)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Cookie", EU_SOCS_CONSENT_COOKIE)
                .build()

            runCatching {
                fetchClient.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val html = response.body?.string().orEmpty()
                    if (html.isBlank()) return@use

                    if (resolvedApiKey.isNullOrBlank()) {
                        resolvedApiKey = Regex(""""INNERTUBE_API_KEY"\s*:\s*"([^"]+)"""")
                            .find(html)?.groupValues?.getOrNull(1)
                    }
                    if (resolvedVisitorData.isNullOrBlank()) {
                        resolvedVisitorData = Regex(""""VISITOR_DATA"\s*:\s*"([^"]+)"""")
                            .find(html)?.groupValues?.getOrNull(1)
                    }
                    if (resolvedSts == null) {
                        resolvedSts = Regex(""""STS"\s*:\s*(\d+)""")
                            .find(html)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    }
                    if (resolvedJsUrl.isNullOrBlank()) {
                        resolvedJsUrl = Regex(""""jsUrl"\s*:\s*"([^"]+)"""")
                            .find(html)?.groupValues?.getOrNull(1)
                    }
                    if (resolvedPlayer == null) {
                        val playerJsonStr = extractJsonObjectAfterMarker(html, "ytInitialPlayerResponse")
                        resolvedPlayer = playerJsonStr?.let { runCatching { JSONObject(it) }.getOrNull() }
                    }
                }
            }

            if (!resolvedApiKey.isNullOrBlank() &&
                !resolvedVisitorData.isNullOrBlank() &&
                resolvedPlayer != null
            ) {
                break
            }
        }

        // If visitorData is still missing despite obtaining apiKey, fetch a fresh visitorData via visitor_id endpoint
        if (resolvedVisitorData.isNullOrBlank() && !resolvedApiKey.isNullOrBlank()) {
            resolvedVisitorData = fetchVisitorData(resolvedApiKey!!)
        }

        return WatchPageContext(
            apiKey = resolvedApiKey,
            visitorData = resolvedVisitorData,
            sts = resolvedSts,
            jsUrl = resolvedJsUrl,
            playerResponse = resolvedPlayer,
        )
    }

    internal fun fetchVisitorData(apiKey: String): String? {
        return runCatching {
            val payload = JSONObject().apply {
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", "WEB")
                                put("clientVersion", "2.20250319.01.00")
                                put("hl", "en")
                                put("gl", "US")
                            },
                        )
                    },
                )
            }
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/visitor_id?key=$apiKey&prettyPrint=false")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
                .header("Content-Type", "application/json")
                .build()
            cookielessClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                json.optJSONObject("responseContext")?.optString("visitorData")
                    ?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }


    companion object {
        internal const val EU_SOCS_CONSENT_COOKIE = "SOCS=CAESEwgDEgk0ODE3Nzk3MjQaAmVuIAEaBgiA_LyaBg; PREF=f6=40000000&hl=en&gl=US"
    }
}
