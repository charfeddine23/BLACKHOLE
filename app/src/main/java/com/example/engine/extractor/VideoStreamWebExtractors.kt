package com.example.engine.extractor

import com.example.engine.model.ExtractedStream
import com.example.engine.model.PlatformBadge
import com.example.engine.network.ClientSpoofer
import com.example.util.formatQualityLabel
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.ProtocolException
import java.net.URI

internal fun VideoStreamExtractor.probeContentLength(url: String, headers: Map<String, String>): Long {
    return probeVerifiedContentLength(url, headers) ?: -1L
}

/**
 * Verifies a candidate media URL responds cleanly via HEAD or a 1-byte Range GET,
 * returning the Content-Length (or -1L if reachable without a length header),
 * or null when the server rejects or fails the request.
 */
internal fun VideoStreamExtractor.probeVerifiedContentLength(url: String, headers: Map<String, String>): Long? {
    val headBuilder = Request.Builder().url(url).head()
    headers.forEach { (k, v) -> headBuilder.header(k, v) }
    val headSize = runCatching {
        client.newCall(headBuilder.build()).execute().use { resp ->
            if (resp.isSuccessful) {
                resp.header("Content-Length")?.toLongOrNull() ?: -1L
            } else {
                null
            }
        }
    }.getOrNull()
    if (headSize != null) return headSize

    val rangeBuilder = Request.Builder().url(url).header("Range", "bytes=0-0")
    headers.forEach { (k, v) -> rangeBuilder.header(k, v) }
    return runCatching {
        client.newCall(rangeBuilder.build()).execute().use { resp ->
            if (resp.isSuccessful || resp.code == 206) {
                resp.header("Content-Range")
                    ?.substringAfterLast("/")
                    ?.toLongOrNull()
                    ?: resp.header("Content-Length")?.toLongOrNull()
                    ?: -1L
            } else {
                null
            }
        }
    }.getOrNull()
}

internal fun VideoStreamExtractor.extractVimeoStreams(url: String): List<ExtractedStream> {
    val idMatch = Regex("""vimeo\.com/(?:video/)?(\d+)""").find(url) ?: return emptyList()
    val videoId = idMatch.groupValues[1]
    val configUrl = "https://player.vimeo.com/video/$videoId/config"
    val headers = ClientSpoofer.buildHeadersForUrl(
        configUrl,
        ClientSpoofer.profiles.first(),
        refererOverride = "https://vimeo.com/",
    )
    val reqBuilder = Request.Builder().url(configUrl)
    headers.forEach { (k, v) -> reqBuilder.header(k, v) }

    return runCatching {
        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val json = JSONObject(response.body?.string().orEmpty())
            val title = json.optJSONObject("video")?.optString("title").orEmpty()
                .ifBlank { "Vimeo_$videoId" }
            val files = json.optJSONObject("request")?.optJSONObject("files") ?: return emptyList()
            val progressive = files.optJSONArray("progressive") ?: JSONArray()

            buildList {
                for (i in 0 until progressive.length()) {
                    val item = progressive.optJSONObject(i) ?: continue
                    val streamUrl = item.optString("url")
                    if (streamUrl.isBlank()) continue
                    val height = item.optInt("height", 720)
                    val mime = item.optString("mime", "video/mp4")
                    add(
                        ExtractedStream(
                            streamUrl = streamUrl,
                            title = title,
                            platform = PlatformBadge.VIMEO,
                            qualityLabel = formatQualityLabel(height),
                            resolutionHeight = height,
                            mimeType = mime,
                            estimatedBytes = -1L,
                            headers = mapOf("Referer" to "https://vimeo.com/"),
                        ),
                    )
                }
            }
        }
    }.getOrDefault(emptyList())
}

internal fun VideoStreamExtractor.extractRedditStreams(url: String): List<ExtractedStream> {
    val cleanBase = url.substringBefore("?").trimEnd('/')
    val jsonUrl = if (cleanBase.endsWith(".json")) cleanBase else "$cleanBase.json"
    val request = Request.Builder()
        .url(jsonUrl)
        .header("User-Agent", "BlackholePulse/2.0 (Android)")
        .build()

    return runCatching {
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val rootArray = JSONArray(response.body?.string().orEmpty())
            val postData = rootArray.optJSONObject(0)
                ?.optJSONObject("data")
                ?.optJSONArray("children")
                ?.optJSONObject(0)
                ?.optJSONObject("data")
                ?: return emptyList()

            val title = postData.optString("title").ifBlank { "Reddit_Video" }
            val redditVideo = postData.optJSONObject("secure_media")
                ?.optJSONObject("reddit_video")
                ?: postData.optJSONObject("media")
                    ?.optJSONObject("reddit_video")
                ?: return emptyList()

            val fallbackUrl = redditVideo.optString("fallback_url")
            if (fallbackUrl.isBlank()) return emptyList()
            val height = redditVideo.optInt("height", inferResolutionHeight(fallbackUrl))

            // Probe matching Reddit companion audio track for local muxing
            val baseMediaPath = fallbackUrl.substringBefore("?").substringBeforeLast("/")
            val audioCandidates = listOf(
                "$baseMediaPath/DASH_AUDIO_128.mp4",
                "$baseMediaPath/DASH_AUDIO_64.mp4",
                "$baseMediaPath/DASH_audio.mp4",
                "$baseMediaPath/audio",
            )
            val validAudio = audioCandidates.firstOrNull { candidate ->
                runCatching {
                    client.newCall(Request.Builder().url(candidate).head().build())
                        .execute()
                        .use { it.isSuccessful }
                }.getOrDefault(false)
            }

            listOf(
                ExtractedStream(
                    streamUrl = fallbackUrl,
                    title = title,
                    platform = PlatformBadge.REDDIT,
                    qualityLabel = formatQualityLabel(height),
                    resolutionHeight = height,
                    mimeType = "video/mp4",
                    estimatedBytes = -1L,
                    audioStreamUrl = validAudio,
                ),
            )
        }
    }.getOrDefault(emptyList())
}

internal fun VideoStreamExtractor.extractXTwitterStreams(url: String): List<ExtractedStream> {
    val match = Regex("""(?:twitter\.com|x\.com)/([^/]+)/status/(\d+)""").find(url)
        ?: return emptyList()
    val user = match.groupValues[1]
    val tweetId = match.groupValues[2]

    val endpoints = listOf(
        "https://api.vxtwitter.com/$user/status/$tweetId",
        "https://api.fxtwitter.com/$user/status/$tweetId",
    )
    for (apiUrl in endpoints) {
        val req = Request.Builder()
            .url(apiUrl)
            .header("User-Agent", ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
            .header("Accept", "application/json")
            .build()
        val streams = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList<ExtractedStream>()
                val root = JSONObject(resp.body?.string().orEmpty())
                val out = mutableListOf<ExtractedStream>()
                val title = sanitizeTitle(
                    root.optString("text").ifBlank {
                        root.optJSONObject("tweet")?.optString("text").orEmpty()
                    }.ifBlank { "X_$tweetId" },
                )

                // vxtwitter format
                val mediaExtended = root.optJSONArray("media_extended")
                if (mediaExtended != null) {
                    for (i in 0 until mediaExtended.length()) {
                        val m = mediaExtended.optJSONObject(i) ?: continue
                        val mUrl = m.optString("url")
                        if (mUrl.startsWith("http") && (m.optString("type") == "video" || mUrl.contains(".mp4"))) {
                            val size = m.optJSONObject("size")
                            val tier = computeShortSideResolution(
                                size?.optInt("width", 0) ?: 0,
                                size?.optInt("height", 0) ?: 0,
                                fallback = inferResolutionHeight(mUrl).takeIf { it > 0 } ?: 1080,
                            )
                            out.add(
                                ExtractedStream(
                                    streamUrl = mUrl,
                                    title = title,
                                    platform = PlatformBadge.X_TWITTER,
                                    qualityLabel = formatQualityLabel(tier),
                                    resolutionHeight = tier,
                                    mimeType = "video/mp4",
                                    estimatedBytes = -1L,
                                ),
                            )
                        }
                    }
                }

                // fxtwitter format
                val videos = root.optJSONObject("tweet")?.optJSONObject("media")?.optJSONArray("videos")
                if (videos != null) {
                    for (i in 0 until videos.length()) {
                        val v = videos.optJSONObject(i) ?: continue
                        val variants = v.optJSONArray("variants")
                        if (variants != null) {
                            for (j in 0 until variants.length()) {
                                val vr = variants.optJSONObject(j) ?: continue
                                val vrUrl = vr.optString("url")
                                if (vrUrl.startsWith("http") && vr.optString("content_type").contains("mp4")) {
                                    val tier = inferResolutionHeight(vrUrl).takeIf { it > 0 } ?: 720
                                    out.add(
                                        ExtractedStream(
                                            streamUrl = vrUrl,
                                            title = title,
                                            platform = PlatformBadge.X_TWITTER,
                                            qualityLabel = formatQualityLabel(tier),
                                            resolutionHeight = tier,
                                            mimeType = "video/mp4",
                                            estimatedBytes = -1L,
                                            bitrateBps = vr.optLong("bitrate", 0L),
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
                out
            }
        }.getOrDefault(emptyList())
        if (streams.isNotEmpty()) return streams
    }
    return emptyList()
}

internal fun VideoStreamExtractor.extractOgAndVideoTagStreams(
    unescapedHtml: String,
    baseUrl: String,
    title: String,
    platform: PlatformBadge,
    headers: Map<String, String>,
    out: MutableList<ExtractedStream>,
) {
    val metaPatterns = listOf(
        Regex("""<meta[^>]+(?:property|name)=["']og:video:secure_url["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta[^>]+(?:property|name)=["']og:video:url["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta[^>]+(?:property|name)=["']og:video["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']og:video(?::secure_url|:url)?["']""", RegexOption.IGNORE_CASE),
    )
    metaPatterns.forEach { regex ->
        regex.findAll(unescapedHtml).forEach { match ->
            val found = resolveRelativeUrl(baseUrl, match.groupValues[1])
            addCandidateIfMedia(found, title, platform, headers, out)
        }
    }
    val videoTagPatterns = listOf(
        Regex("""<(?:video|source)[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<source[^>]+data-src=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
    )
    videoTagPatterns.forEach { regex ->
        regex.findAll(unescapedHtml).forEach { match ->
            val found = resolveRelativeUrl(baseUrl, match.groupValues[1])
            addCandidateIfMedia(found, title, platform, headers, out)
        }
    }
}

internal data class HtmlProbeOutcome(
    val streams: List<ExtractedStream>,
    val authChallenge: Boolean,
)

internal fun VideoStreamExtractor.extractFromWebPage(
    url: String,
    platform: PlatformBadge,
    headers: Map<String, String>,
): HtmlProbeOutcome {
    val reqBuilder = Request.Builder().url(url)
    headers.forEach { (k, v) -> reqBuilder.header(k, v) }

    val html: String
    val finalPageUrl: String
    var authChallenge = false

    val fetchOutcome = runCatching {
        client.newCall(reqBuilder.build()).execute().use { response ->
            val stoppedTarget = response.header(VideoStreamExtractor.HEADER_REDIRECT_STOPPED).orEmpty()
            if (response.code == 401 || response.code == 403 ||
                response.code in 300..399 ||
                stoppedTarget.contains("login", ignoreCase = true) ||
                stoppedTarget.contains("onetap", ignoreCase = true) ||
                stoppedTarget.contains("challenge", ignoreCase = true)
            ) {
                authChallenge = true
            }
            if (!response.isSuccessful) {
                return@use null
            }
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            val resolvedUrl = response.request.url.toString()
            if (isHlsMime(contentType, resolvedUrl)) {
                val hls = parseBestHlsVariant(resolvedUrl, platform, deriveTitleFromUrl(resolvedUrl), headers)
                return@use Triple(resolvedUrl, "", listOfNotNull(hls))
            }
            if (isDirectVideoMimeOrExtension(contentType, resolvedUrl)) {
                val height = inferResolutionHeight(resolvedUrl)
                val direct = ExtractedStream(
                    streamUrl = resolvedUrl,
                    title = deriveTitleFromUrl(resolvedUrl),
                    platform = platform,
                    qualityLabel = formatQualityLabel(height),
                    resolutionHeight = height,
                    mimeType = resolveMimeType(contentType, resolvedUrl),
                    estimatedBytes = response.header("Content-Length")?.toLongOrNull() ?: -1L,
                    headers = headers,
                )
                return@use Triple(resolvedUrl, "", listOf(direct))
            }
            val bodyText = response.body?.source()?.let { source ->
                source.request(VideoStreamExtractor.MAX_HTML_BYTES)
                val snapshot = source.buffer.clone()
                snapshot.readUtf8(minOf(snapshot.size, VideoStreamExtractor.MAX_HTML_BYTES))
            }.orEmpty()
            Triple(resolvedUrl, bodyText, emptyList<ExtractedStream>())
        }
    }

    if (fetchOutcome.isFailure) {
        val err = fetchOutcome.exceptionOrNull()
        val redirectLoop = err is ProtocolException ||
            err?.message?.contains("follow-up", ignoreCase = true) == true
        return HtmlProbeOutcome(emptyList(), authChallenge || redirectLoop)
    }
    val triple = fetchOutcome.getOrNull() ?: return HtmlProbeOutcome(emptyList(), authChallenge)
    finalPageUrl = triple.first
    html = triple.second
    if (triple.third.isNotEmpty()) {
        return HtmlProbeOutcome(triple.third, false)
    }

    if (html.isBlank()) return HtmlProbeOutcome(emptyList(), authChallenge)
    val pageTitle = extractPageTitle(html) ?: deriveTitleFromUrl(finalPageUrl)
    val unescapedHtml = unescapeMarkup(html)
    val candidates = mutableListOf<ExtractedStream>()
    val audioPool = mutableListOf<String>()
    val streamHeaders = headers + ("Referer" to finalPageUrl)

    val metaPatterns = listOf(
        Regex("""<meta[^>]+(?:property|name)=["']og:video:secure_url["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta[^>]+(?:property|name)=["']og:video:url["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta[^>]+(?:property|name)=["']og:video["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta[^>]+(?:property|name)=["']twitter:player:stream["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']og:video(?::secure_url|:url)?["']""", RegexOption.IGNORE_CASE),
    )
    metaPatterns.forEach { regex ->
        regex.findAll(unescapedHtml).forEach { match ->
            val found = resolveRelativeUrl(finalPageUrl, match.groupValues[1])
            addCandidateIfMedia(found, pageTitle, platform, streamHeaders, candidates, audioPool)
        }
    }

    val videoTagPatterns = listOf(
        Regex("""<(?:video|source)[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<source[^>]+data-src=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
    )
    videoTagPatterns.forEach { regex ->
        regex.findAll(unescapedHtml).forEach { match ->
            val found = resolveRelativeUrl(finalPageUrl, match.groupValues[1])
            addCandidateIfMedia(found, pageTitle, platform, streamHeaders, candidates, audioPool)
        }
    }

    Regex(""""audio_url"\s*:\s*"(https?://[^"]+)"""", RegexOption.IGNORE_CASE)
        .findAll(unescapedHtml)
        .forEach { m -> audioPool.add(m.groupValues[1]) }

    Regex("""<BaseURL[^>]*>\s*([^<\s]+)\s*</BaseURL>""", RegexOption.IGNORE_CASE)
        .findAll(unescapedHtml)
        .forEach { m ->
            val resolved = resolveRelativeUrl(finalPageUrl, m.groupValues[1])
            addCandidateIfMedia(resolved, pageTitle, platform, streamHeaders, candidates, audioPool)
        }

    val jsonStreamPatterns = listOf(
        Regex(""""(?:contentUrl|browser_native_hd_url|playable_url_quality_hd|hd_src_no_ratelimit|hd_src|browser_native_sd_url|playable_url|playback_url|sd_src|playAddr|downloadAddr|video_url|videoUrl|playbackUrl|hlsUrl|mp4Url|url)"\s*:\s*"(https?://[^"]+\.(?:mp4|m4a|aac|m3u8|webm|mov|m4v)[^"]*)"""", RegexOption.IGNORE_CASE),
        Regex("""(https?://[^\s"'<>\\]+\.(?:mp4|m4a|aac|m3u8|webm|mov|m4v)(?:\?[^\s"'<>\\]*)?)""", RegexOption.IGNORE_CASE),
    )
    jsonStreamPatterns.forEach { regex ->
        regex.findAll(unescapedHtml).forEach { match ->
            addCandidateIfMedia(match.groupValues[1], pageTitle, platform, streamHeaders, candidates, audioPool)
        }
    }

    val fallbackAudio = audioPool.firstOrNull()
    val enriched = if (fallbackAudio != null) {
        candidates.map { cand ->
            if (!cand.isHls && cand.audioStreamUrl == null && !MetaVideoPowerExtractor.isMetaProgressiveUrl(cand.streamUrl)) {
                cand.copy(audioStreamUrl = fallbackAudio)
            } else {
                cand
            }
        }
    } else {
        candidates
    }

    val looksGated = finalPageUrl.lowercase().contains("/login") ||
        html.contains("login_required", ignoreCase = true)
    return HtmlProbeOutcome(
        streams = enriched.distinctBy { it.streamUrl },
        authChallenge = authChallenge || (looksGated && enriched.isEmpty()),
    )
}

internal fun VideoStreamExtractor.addCandidateIfMedia(
    url: String,
    title: String,
    platform: PlatformBadge,
    headers: Map<String, String>,
    out: MutableList<ExtractedStream>,
    audioPool: MutableList<String>? = null,
) {
    val lower = url.lowercase()
    val pathOnly = lower.substringBefore("?")
    if (MetaVideoPowerExtractor.isMetaAudioOnlyUrl(url) ||
        pathOnly.endsWith(".m4a") ||
        pathOnly.endsWith(".aac")
    ) {
        audioPool?.add(url)
        return
    }
    val isHls = looksLikeHlsUrl(url)
    if (!isHls && !looksLikeDownloadableVideoUrl(url)) return
    val height = inferResolutionHeight(url)
    out.add(
        ExtractedStream(
            streamUrl = url,
            title = title,
            platform = platform,
            qualityLabel = formatQualityLabel(height),
            resolutionHeight = height,
            mimeType = if (isHls) "application/vnd.apple.mpegurl" else resolveMimeType("", url),
            estimatedBytes = -1L,
            headers = headers,
            isHls = isHls,
        ),
    )
}

internal fun VideoStreamExtractor.extractPageTitle(html: String): String? {
    val ogTitle = Regex(
        """<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    ).find(html)?.groupValues?.getOrNull(1)
    if (!ogTitle.isNullOrBlank()) return sanitizeTitle(unescapeMarkup(ogTitle))

    val titleTag = Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE)
        .find(html)?.groupValues?.getOrNull(1)
    return titleTag?.takeIf { it.isNotBlank() }?.let { sanitizeTitle(unescapeMarkup(it)) }
}

internal fun VideoStreamExtractor.sanitizeTitle(raw: String): String {
    return raw.replace(Regex("""\s+"""), " ")
        .trim()
        .take(72)
        .ifBlank { "Blackhole_Capture" }
}

internal fun VideoStreamExtractor.deriveTitleFromUrl(url: String): String {
    return runCatching {
        val path = URI(url).path.orEmpty().trimEnd('/')
        val last = path.substringAfterLast('/').substringBeforeLast('.')
        last.replace(Regex("""[^A-Za-z0-9_\- ]"""), " ")
            .trim()
            .take(64)
            .ifBlank { "Blackhole_Stream" }
    }.getOrDefault("Blackhole_Stream")
}

internal fun VideoStreamExtractor.unescapeMarkup(input: String): String {
    return input
        .replace("\\\\/", "/")
        .replace("\\/", "/")
        .replace("\\\\u0026", "&", ignoreCase = true)
        .replace("\\u0026", "&", ignoreCase = true)
        .replace("\\\\u0025", "%", ignoreCase = true)
        .replace("\\u0025", "%", ignoreCase = true)
        .replace("\\\\u002f", "/", ignoreCase = true)
        .replace("\\u002f", "/", ignoreCase = true)
        .replace("\\\\u003c", "<", ignoreCase = true)
        .replace("\\u003c", "<", ignoreCase = true)
        .replace("\\\\u003e", ">", ignoreCase = true)
        .replace("\\u003e", ">", ignoreCase = true)
        .replace("\\\\u003d", "=", ignoreCase = true)
        .replace("\\u003d", "=", ignoreCase = true)
        .replace("\\\\u003f", "?", ignoreCase = true)
        .replace("\\u003f", "?", ignoreCase = true)
        .replace("\\\\u003a", ":", ignoreCase = true)
        .replace("\\u003a", ":", ignoreCase = true)
        .replace("\\\\u002d", "-", ignoreCase = true)
        .replace("\\u002d", "-", ignoreCase = true)
        .replace("\\\\\"", "\"")
        .replace("\\\"", "\"")
        .replace("&lt;", "<", ignoreCase = true)
        .replace("&gt;", ">", ignoreCase = true)
        .replace("&amp;", "&", ignoreCase = true)
        .replace("&quot;", "\"", ignoreCase = true)
}

internal fun VideoStreamExtractor.resolveRelativeUrl(baseUrl: String, candidate: String): String {
    return runCatching {
        URI(baseUrl).resolve(candidate).toString()
    }.getOrDefault(candidate)
}

internal fun VideoStreamExtractor.looksLikeHlsUrl(url: String): Boolean {
    val clean = url.substringBefore("?").lowercase()
    return clean.endsWith(".m3u8") || url.lowercase().contains(".m3u8?")
}

internal fun VideoStreamExtractor.isHlsMime(contentType: String, url: String): Boolean {
    return contentType.contains("mpegurl") || looksLikeHlsUrl(url)
}

internal fun VideoStreamExtractor.isDirectVideoMimeOrExtension(contentType: String, url: String): Boolean {
    if (contentType.startsWith("video/")) return true
    val clean = url.substringBefore("?").lowercase()
    return clean.endsWith(".mp4") || clean.endsWith(".webm") ||
        clean.endsWith(".mov") || clean.endsWith(".mkv") || clean.endsWith(".m4v")
}

internal fun VideoStreamExtractor.looksLikeDownloadableVideoUrl(url: String): Boolean {
    val lower = url.lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
    val pathOnly = lower.substringBefore("?")
    return pathOnly.endsWith(".mp4") || pathOnly.endsWith(".webm") ||
        pathOnly.endsWith(".mov") || pathOnly.endsWith(".m4v") ||
        lower.contains("mime=video") || lower.contains("mime_type=video") ||
        lower.contains("video_mp4") || lower.contains(".mp4?")
}

internal fun VideoStreamExtractor.resolveMimeType(contentType: String, url: String): String {
    if (contentType.startsWith("video/")) return contentType.substringBefore(";").trim()
    val lower = url.substringBefore("?").lowercase()
    return when {
        lower.endsWith(".webm") -> "video/webm"
        lower.endsWith(".mov") -> "video/quicktime"
        lower.endsWith(".mkv") -> "video/x-matroska"
        else -> "video/mp4"
    }
}

internal fun VideoStreamExtractor.inferResolutionHeight(url: String): Int {
    val lower = url.lowercase()
    return when {
        lower.contains("2160") || lower.contains("4k") || lower.contains("uhd") -> 2160
        lower.contains("1440") || lower.contains("2k") -> 1440
        lower.contains("1080") || lower.contains("fhd") || lower.contains("fullhd") -> 1080
        lower.contains("720") || lower.contains("_hd") || lower.contains("hdplay") -> 720
        lower.contains("540") -> 540
        lower.contains("480") -> 480
        lower.contains("360") -> 360
        else -> 0
    }
}
