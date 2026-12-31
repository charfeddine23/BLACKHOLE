package com.example.engine.extractor

import com.example.engine.model.ExtractedStream
import com.example.engine.model.PlatformBadge
import com.example.engine.network.ClientSpoofer
import com.example.util.formatQualityLabel
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.math.BigInteger
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

internal fun MetaVideoPowerExtractor.extractFacebook(rawUrl: String): MetaExtractionOutcome {
    val canonicalUrl = resolveRedirects(rawUrl, "https://www.facebook.com/")
    val targetVideoId = extractFacebookVideoId(canonicalUrl) ?: extractFacebookVideoId(rawUrl)
    val found = mutableListOf<ExtractedStream>()
    var authChallenge = false

    val encodedCanonical = runCatching { URLEncoder.encode(canonicalUrl, "UTF-8") }.getOrDefault("")
    val mbasicTarget = buildMbasicFacebookUrl(canonicalUrl, targetVideoId)
    val mobileWatchTarget = canonicalUrl
        .replace("://www.facebook.com", "://m.facebook.com", ignoreCase = true)
        .replace("://facebook.com", "://m.facebook.com", ignoreCase = true)

    // Step 1: Strictly single-video endpoints first so suggested/related feed videos never pollute results!
    val isolatedEndpoints = buildList {
        if (encodedCanonical.isNotBlank()) {
            add(
                "https://www.facebook.com/plugins/video.php?href=$encodedCanonical&show_text=false" to
                    ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
            )
        }
        if (!mbasicTarget.isNullOrBlank()) {
            add(mbasicTarget to ClientSpoofer.ANDROID_CHROME_USER_AGENT)
        }
        if (!targetVideoId.isNullOrBlank()) {
            add("https://www.facebook.com/watch/?v=$targetVideoId" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
        }
        add(canonicalUrl to ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
        add(mobileWatchTarget to ClientSpoofer.ANDROID_CHROME_USER_AGENT)
    }.distinctBy { it.first }

    for ((target, ua) in isolatedEndpoints) {
        val isPluginOrSinglePost = target.contains("plugins/video.php", ignoreCase = true) ||
            target.contains("mbasic.facebook.com", ignoreCase = true)

        val req = Request.Builder()
            .url(target)
            .header("User-Agent", ua)
            .header("Referer", "https://www.facebook.com/")
            .header("Origin", "https://www.facebook.com")
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Sec-Fetch-Dest", "document")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Sec-Fetch-Site", "none")
            .build()

        val streamHeaders = mapOf(
            "User-Agent" to ua,
            "Referer" to "https://www.facebook.com/",
            "Origin" to "https://www.facebook.com",
        )

        runCatching {
            client.newCall(req).execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                if (resp.code == 401 || resp.code == 403 ||
                    finalUrl.contains("/login", ignoreCase = true) ||
                    finalUrl.contains("/checkpoint", ignoreCase = true)
                ) {
                    authChallenge = true
                    return@use
                }
                if (!resp.isSuccessful) return@use
                val rawHtml = resp.body?.string().orEmpty()
                if (rawHtml.isBlank()) return@use

                val title = extractHtmlTitle(rawHtml) ?: targetVideoId?.let { "Facebook_$it" } ?: "Facebook_Video"
                val unescaped = unescapeMetaMarkup(rawHtml)

                if (unescaped.contains("login_form") ||
                    unescaped.contains("You must log in to continue", ignoreCase = true)
                ) {
                    authChallenge = true
                }

                // A. mbasic direct /video_redirect/?src=... (always 100% the single target video!)
                val redirectRegex = Regex("""/video_redirect/\?src=([^"'&\s<>]+)""", RegexOption.IGNORE_CASE)
                redirectRegex.findAll(unescaped).forEach { match ->
                    val decodedSrc = sanitizeCdnUrl(
                        runCatching { URLDecoder.decode(match.groupValues[1], "UTF-8") }
                            .getOrDefault(match.groupValues[1]),
                    )
                    if (decodedSrc.startsWith("http")) {
                        found.add(
                            ExtractedStream(
                                streamUrl = decodedSrc,
                                title = title,
                                platform = PlatformBadge.FACEBOOK,
                                qualityLabel = "BEST HD",
                                resolutionHeight = 720,
                                mimeType = "video/mp4",
                                estimatedBytes = -1L,
                                headers = streamHeaders,
                                bitrateBps = 2_000_000L,
                            ),
                        )
                    }
                }

                // B. If targetVideoId is known & this isn't an isolated plugin page, scope extraction to targetVideoId first
                val scopedHtml = if (!isPluginOrSinglePost && !targetVideoId.isNullOrBlank()) {
                    extractScopedFacebookBlock(unescaped, targetVideoId) ?: ""
                } else {
                    unescaped
                }

                val parseTarget = if (scopedHtml.isNotBlank()) scopedHtml else if (isPluginOrSinglePost) unescaped else ""
                if (parseTarget.isNotBlank()) {
                    extractFacebookFieldsFromMarkup(parseTarget, finalUrl, title, streamHeaders, found)
                }

                // Only fall back to unscoped page if scoped matched nothing AND it's a direct single-video URL
                if (found.isEmpty() && isPluginOrSinglePost) {
                    extractOgAndVideoTags(unescaped, finalUrl, title, PlatformBadge.FACEBOOK, streamHeaders, found)
                }
            }
        }

        if (found.any { it.resolutionHeight >= 1080 && hasConfirmedAudio(it) }) {
            break
        }
        if (isPluginOrSinglePost && found.any { hasConfirmedAudio(it) && it.resolutionHeight >= 720 }) {
            // Single-video endpoints already found A+V HD streams for the exact requested video
            break
        }
    }

    val globalAudio = found.firstNotNullOfOrNull { it.audioStreamUrl }
    val audioEnriched = if (globalAudio != null) {
        found.map { stream ->
            if (stream.audioStreamUrl == null && !MetaVideoPowerExtractor.isMetaProgressiveUrl(stream.streamUrl)) {
                stream.copy(audioStreamUrl = globalAudio)
            } else {
                stream
            }
        }
    } else {
        found
    }

    val cleanVerified = verifyAndDedupe(audioEnriched)
    return MetaExtractionOutcome(
        streams = cleanVerified,
        authChallenge = authChallenge && cleanVerified.isEmpty(),
        canonicalUrl = canonicalUrl,
        targetVideoId = targetVideoId,
    )
}

internal fun MetaVideoPowerExtractor.extractScopedFacebookBlock(unescapedHtml: String, videoId: String): String? {
    val candidates = listOf(
        "\"video_id\":\"$videoId\"",
        "\"id\":\"$videoId\"",
        "\"videoId\":\"$videoId\"",
    )
    val collectedSlices = mutableListOf<String>()
    for (marker in candidates) {
        var pos = 0
        while (true) {
            val idx = unescapedHtml.indexOf(marker, pos)
            if (idx < 0) break
            val start = (idx - 3500).coerceAtLeast(0)
            val end = (idx + 12_000).coerceAtMost(unescapedHtml.length)
            collectedSlices.add(unescapedHtml.substring(start, end))
            pos = idx + marker.length
        }
    }
    return if (collectedSlices.isNotEmpty()) collectedSlices.joinToString("\n") else null
}

internal fun MetaVideoPowerExtractor.extractFacebookFieldsFromMarkup(
    markup: String,
    baseUrl: String,
    title: String,
    streamHeaders: Map<String, String>,
    out: MutableList<ExtractedStream>,
) {
    val localCandidates = mutableListOf<ExtractedStream>()
    val audioPool = mutableListOf<String>()

    // Capture standalone audio_url fields if present
    Regex(""""audio_url"\s*:\s*"(https?://[^"]+)"""", RegexOption.IGNORE_CASE)
        .findAll(markup)
        .forEach { m ->
            val aUrl = sanitizeCdnUrl(m.groupValues[1])
            if (aUrl.startsWith("http")) audioPool.add(aUrl)
        }

    // 1. Progressive full-file HD & SD fields (contain BOTH audio and video unless marked DASH video-only)
    val fbJsonKeys = listOf(
        "browser_native_hd_url" to 1080,
        "playable_url_quality_hd" to 1080,
        "hd_src_no_ratelimit" to 1080,
        "hd_src" to 1080,
        "browser_native_sd_url" to 720,
        "playable_url" to 720,
        "sd_src_no_ratelimit" to 720,
        "sd_src" to 720,
    )
    fbJsonKeys.forEach { (key, heightTier) ->
        val regex = Regex(""""$key"\s*:\s*"(https?://[^"]+)"""")
        regex.findAll(markup).forEach { match ->
            val cleanUrl = sanitizeCdnUrl(match.groupValues[1])
            if (cleanUrl.startsWith("http")) {
                if (MetaVideoPowerExtractor.isMetaAudioOnlyUrl(cleanUrl)) {
                    audioPool.add(cleanUrl)
                } else {
                    localCandidates.add(
                        ExtractedStream(
                            streamUrl = cleanUrl,
                            title = title,
                            platform = PlatformBadge.FACEBOOK,
                            qualityLabel = formatQualityLabel(heightTier),
                            resolutionHeight = heightTier,
                            mimeType = "video/mp4",
                            estimatedBytes = -1L,
                            headers = streamHeaders,
                            bitrateBps = if (heightTier >= 1080) 4_000_000L else 1_600_000L,
                        ),
                    )
                }
            }
        }
    }

    // 2. Per-MPD DASH manifest extraction (pairs video & audio strictly within the SAME <MPD> block)
    extractScopedMpdStreams(markup, title, PlatformBadge.FACEBOOK, streamHeaders, localCandidates, audioPool)

    // 3. OpenGraph / <video> tags inside isolated block
    extractOgAndVideoTags(markup, baseUrl, title, PlatformBadge.FACEBOOK, streamHeaders, localCandidates)

    val pooledAudio = audioPool.firstOrNull()
    localCandidates.forEach { cand ->
        if (cand.audioStreamUrl == null && pooledAudio != null && !MetaVideoPowerExtractor.isMetaProgressiveUrl(cand.streamUrl)) {
            out.add(cand.copy(audioStreamUrl = pooledAudio))
        } else {
            out.add(cand)
        }
    }
}

internal fun MetaVideoPowerExtractor.extractScopedMpdStreams(
    markup: String,
    title: String,
    platform: PlatformBadge,
    headers: Map<String, String>,
    out: MutableList<ExtractedStream>,
    audioPoolOut: MutableList<String>? = null,
) {
    val mpdRegex = Regex("""<MPD[\s\S]*?</MPD>""", RegexOption.IGNORE_CASE)
    mpdRegex.findAll(markup).forEach { mpdMatch ->
        val mpdXml = mpdMatch.value
        val adaptationRegex = Regex("""<AdaptationSet([\s\S]*?)</AdaptationSet>""", RegexOption.IGNORE_CASE)
        val repRegex = Regex("""<Representation([^>]*)>([\s\S]*?)</Representation>""", RegexOption.IGNORE_CASE)
        val baseRegex = Regex("""<BaseURL[^>]*>\s*(https?://[^<\s]+)\s*</BaseURL>""", RegexOption.IGNORE_CASE)

        var bestAudioUrl: String? = null
        var bestAudioIsAac = false
        var bestAudioBandwidth = -1L
        // Tuple/data: (url, tier, bandwidth, isH264Compat)
        val videoCandidates = mutableListOf<MpdVideoCandidate>()

        adaptationRegex.findAll(mpdXml).forEach { adaptMatch ->
            val adaptBlock = adaptMatch.value
            val adaptHeader = adaptBlock.substringBefore(">")
            val adaptIsAudio = Regex("""(?:contentType|mimeType)=["']audio""", RegexOption.IGNORE_CASE).containsMatchIn(adaptHeader) ||
                adaptHeader.contains("mp4a.", ignoreCase = true)
            val adaptIsVideo = Regex("""(?:contentType|mimeType)=["']video""", RegexOption.IGNORE_CASE).containsMatchIn(adaptHeader)

            repRegex.findAll(adaptBlock).forEach { repMatch ->
                val attrs = repMatch.groupValues[1]
                val inner = repMatch.groupValues[2]
                val rawBase = baseRegex.find(inner)?.groupValues?.getOrNull(1) ?: return@forEach
                val cleanBase = sanitizeCdnUrl(rawBase)
                if (!cleanBase.startsWith("http")) return@forEach

                val codecs = Regex("""codecs=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(attrs)?.groupValues?.getOrNull(1)
                    ?: Regex("""codecs=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                        .find(adaptHeader)?.groupValues?.getOrNull(1)
                    ?: ""
                val repMime = Regex("""mimeType=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(attrs)?.groupValues?.getOrNull(1).orEmpty()
                val bandwidth = Regex("""bandwidth=["'](\d+)["']""").find(attrs)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L

                val isAudioRep = adaptIsAudio ||
                    repMime.startsWith("audio", ignoreCase = true) ||
                    codecs.contains("mp4a", ignoreCase = true) ||
                    codecs.contains("opus", ignoreCase = true) ||
                    attrs.contains("audioSamplingRate", ignoreCase = true) ||
                    inner.contains("AudioChannelConfiguration", ignoreCase = true) ||
                    MetaVideoPowerExtractor.isMetaAudioOnlyUrl(cleanBase)

                if (isAudioRep) {
                    audioPoolOut?.add(cleanBase)
                    val isAac = codecs.contains("mp4a", ignoreCase = true) || !codecs.contains("opus", ignoreCase = true)
                    if (bestAudioUrl == null || (isAac && !bestAudioIsAac) || (isAac == bestAudioIsAac && bandwidth >= bestAudioBandwidth)) {
                        bestAudioBandwidth = bandwidth
                        bestAudioIsAac = isAac
                        bestAudioUrl = cleanBase
                    }
                } else if (adaptIsVideo || repMime.startsWith("video", ignoreCase = true) || attrs.contains("height=", ignoreCase = true)) {
                    val width = Regex("""width=["'](\d+)["']""").find(attrs)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                    val height = Regex("""height=["'](\d+)["']""").find(attrs)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                    val fbQuality = Regex("""FBQualityLabel=["'](\d+)p["']""", RegexOption.IGNORE_CASE)
                        .find(attrs)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                    val tier = maxOf(
                        computeShortSideTier(width, height, fallback = 720),
                        fbQuality,
                    )
                    val isH264 = codecs.contains("avc", ignoreCase = true) ||
                        (codecs.isBlank() && MetaVideoPowerExtractor.isAvcH264MetaUrl(cleanBase)) ||
                        (!codecs.contains("vp0", true) && !codecs.contains("vp9", true) && !codecs.contains("av01", true) && MetaVideoPowerExtractor.isAvcH264MetaUrl(cleanBase))
                    videoCandidates.add(MpdVideoCandidate(cleanBase, tier, bandwidth, isH264))
                }
            }
        }

        videoCandidates
            .sortedWith(
                compareByDescending<MpdVideoCandidate> { it.isH264Compat }
                    .thenByDescending { it.tier }
                    .thenByDescending { it.bandwidth },
            )
            .forEach { cand ->
                out.add(
                    ExtractedStream(
                        streamUrl = cand.url,
                        title = title,
                        platform = platform,
                        qualityLabel = formatQualityLabel(cand.tier),
                        resolutionHeight = cand.tier,
                        mimeType = "video/mp4",
                        estimatedBytes = -1L,
                        headers = headers,
                        audioStreamUrl = bestAudioUrl,
                        bitrateBps = cand.bandwidth,
                    ),
                )
            }
    }
}

private data class MpdVideoCandidate(
    val url: String,
    val tier: Int,
    val bandwidth: Long,
    val isH264Compat: Boolean,
)

internal fun MetaVideoPowerExtractor.extractOgAndVideoTags(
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
            val resolved = sanitizeCdnUrl(resolveRelativeUrl(baseUrl, match.groupValues[1]))
            if (looksLikeMediaUrl(resolved)) {
                out.add(
                    ExtractedStream(
                        streamUrl = resolved,
                        title = title,
                        platform = platform,
                        qualityLabel = "BEST HD",
                        resolutionHeight = 720,
                        mimeType = "video/mp4",
                        estimatedBytes = -1L,
                        headers = headers,
                    ),
                )
            }
        }
    }
    val tagRegex = Regex("""<(?:video|source)[^>]+(?:src|data-src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    tagRegex.findAll(unescapedHtml).forEach { match ->
        val resolved = sanitizeCdnUrl(resolveRelativeUrl(baseUrl, match.groupValues[1]))
        if (looksLikeMediaUrl(resolved)) {
            out.add(
                ExtractedStream(
                    streamUrl = resolved,
                    title = title,
                    platform = platform,
                    qualityLabel = "BEST HD",
                    resolutionHeight = 720,
                    mimeType = "video/mp4",
                    estimatedBytes = -1L,
                    headers = headers,
                ),
            )
        }
    }
}

internal fun MetaVideoPowerExtractor.hasConfirmedAudio(stream: ExtractedStream): Boolean {
    return !stream.audioStreamUrl.isNullOrBlank() || MetaVideoPowerExtractor.isMetaProgressiveUrl(stream.streamUrl)
}

internal fun MetaVideoPowerExtractor.hasUsableAudio(stream: ExtractedStream): Boolean {
    return !stream.audioStreamUrl.isNullOrBlank() || !MetaVideoPowerExtractor.isMetaVideoOnlyDashUrl(stream.streamUrl)
}

internal fun MetaVideoPowerExtractor.verifyAndDedupe(candidates: List<ExtractedStream>): List<ExtractedStream> {
    if (candidates.isEmpty()) return emptyList()
    val sorted = candidates
        .filterNot { MetaVideoPowerExtractor.isMetaAudioOnlyUrl(it.streamUrl) }
        .distinctBy { it.streamUrl }
        .sortedWith(
            compareByDescending<ExtractedStream> { !it.mimeType.startsWith("image/", ignoreCase = true) }
                .thenByDescending { hasUsableAudio(it) } // NEVER pick silent DASH video-only over A+V!
                .thenByDescending { it.audioStreamUrl == null || MetaVideoPowerExtractor.isAvcH264MetaUrl(it.streamUrl) } // Prefer mux-safe H.264/progressive
                .thenByDescending { it.audioStreamUrl == null && MetaVideoPowerExtractor.isMetaProgressiveUrl(it.streamUrl) }
                .thenByDescending { it.resolutionHeight }
                .thenByDescending { it.bitrateBps }
                .thenByDescending { it.estimatedBytes },
        )

    val verified = mutableListOf<ExtractedStream>()
    for (stream in sorted.take(10)) {
        val isImage = stream.mimeType.startsWith("image/", ignoreCase = true)
        val fullBytes = probeVerifiedContentLength(stream.streamUrl, stream.headers)
        val minBytes = if (isImage) 1_024L else 4_096L
        if (fullBytes != null && (fullBytes == -1L || fullBytes >= minBytes)) {
            val audioOk = isImage || stream.audioStreamUrl.isNullOrBlank() ||
                probeVerifiedContentLength(stream.audioStreamUrl, stream.headers) != null
            if (audioOk) {
                verified.add(stream.copy(estimatedBytes = if (fullBytes > 0L) fullBytes else stream.estimatedBytes))
            } else {
                verified.add(stream.copy(estimatedBytes = if (fullBytes > 0L) fullBytes else stream.estimatedBytes))
            }
        }
    }
    return if (verified.isNotEmpty()) verified else sorted.take(6)
}

internal fun MetaVideoPowerExtractor.probeVerifiedContentLength(url: String, headers: Map<String, String>): Long? {
    val cleanHeaders = ClientSpoofer.buildDownloadHeaders(url, headers)
    val rangeBuilder = Request.Builder().url(url).header("Range", "bytes=0-0")
    cleanHeaders.forEach { (k, v) -> rangeBuilder.header(k, v) }
    val rangeRes = runCatching {
        client.newCall(rangeBuilder.build()).execute().use { resp ->
            val ct = resp.header("Content-Type").orEmpty().lowercase()
            if (ct.startsWith("text/html")) return@use null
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
    if (rangeRes != null) return rangeRes

    val headBuilder = Request.Builder().url(url).head()
    cleanHeaders.forEach { (k, v) -> headBuilder.header(k, v) }
    return runCatching {
        client.newCall(headBuilder.build()).execute().use { resp ->
            val ct = resp.header("Content-Type").orEmpty().lowercase()
            if (ct.startsWith("text/html")) return@use null
            if (resp.isSuccessful) {
                resp.header("Content-Length")?.toLongOrNull() ?: -1L
            } else {
                null
            }
        }
    }.getOrNull()
}

internal fun MetaVideoPowerExtractor.extractFacebookVideoId(url: String): String? {
    val patterns = listOf(
        Regex("""(?:facebook\.com|fb\.com)/[^/]+/videos/(?:[^/]+/)?(\d{6,})"""),
        Regex("""(?:facebook\.com|fb\.com)/(?:reel|reels|videos)/(\d{6,})"""),
        Regex("""[?&]v=(\d{6,})"""),
        Regex("""[?&]story_fbid=(\d{6,})"""),
        Regex("""[?&]fbid=(\d{6,})"""),
    )
    for (p in patterns) {
        val id = p.find(url)?.groupValues?.getOrNull(1)
        if (!id.isNullOrBlank()) return id
    }
    return null
}

internal fun MetaVideoPowerExtractor.buildMbasicFacebookUrl(canonicalUrl: String, videoId: String?): String? {
    if (!videoId.isNullOrBlank()) {
        return "https://mbasic.facebook.com/watch/?v=$videoId"
    }
    return canonicalUrl
        .replace("://www.facebook.com", "://mbasic.facebook.com", ignoreCase = true)
        .replace("://m.facebook.com", "://mbasic.facebook.com", ignoreCase = true)
        .replace("://facebook.com", "://mbasic.facebook.com", ignoreCase = true)
        .takeIf { it.contains("mbasic.facebook.com", ignoreCase = true) }
}

internal fun MetaVideoPowerExtractor.stripInstagramTrackingParams(rawUrl: String): String {
    val parsed = rawUrl.toHttpUrlOrNull() ?: return rawUrl
    val builder = parsed.newBuilder()
    listOf("igsh", "igshid", "utm_source", "utm_medium", "utm_campaign", "fbclid")
        .forEach { builder.removeAllQueryParameters(it) }
    return builder.build().toString()
}

internal fun MetaVideoPowerExtractor.resolveRedirects(url: String, referer: String): String {
    val noRedirectClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
    val uas = listOf(
        ClientSpoofer.ANDROID_CHROME_USER_AGENT,
        "facebookexternalhit/1.1",
        "WhatsApp/2.23.20.0 A",
    )
    for (ua in uas) {
        var current = url
        val visited = hashSetOf(current)
        for (hop in 0 until 6) {
            val req = Request.Builder()
                .url(current)
                .header("User-Agent", ua)
                .header("Referer", referer)
                .build()
            val nextTarget: String? = runCatching {
                noRedirectClient.newCall(req).execute().use { resp ->
                    val location = resp.header("Location")?.trim()
                    if (resp.code in 300..399 && !location.isNullOrBlank()) {
                        val absolute = runCatching { URI(current).resolve(location).toString() }.getOrDefault(location)
                        if (absolute.contains("/accounts/login", ignoreCase = true) ||
                            absolute.contains("/accounts/onetap", ignoreCase = true) ||
                            absolute.contains("/login", ignoreCase = true)
                        ) {
                            val nextParam = absolute.toHttpUrlOrNull()?.queryParameter("next")
                            if (!nextParam.isNullOrBlank()) {
                                val decoded = runCatching { URLDecoder.decode(nextParam, "UTF-8") }.getOrDefault(nextParam)
                                val normalized = when {
                                    decoded.startsWith("http", ignoreCase = true) -> decoded
                                    decoded.startsWith("/") -> "${resp.request.url.scheme}://${resp.request.url.host}$decoded"
                                    else -> ""
                                }
                                if (normalized.startsWith("http", ignoreCase = true) &&
                                    !normalized.contains("/login", ignoreCase = true) &&
                                    !normalized.contains("/accounts/onetap", ignoreCase = true)
                                ) {
                                    return@use normalized
                                }
                            }
                            return@use null
                        }
                        return@use absolute
                    }

                    if ((current.contains("/share/", ignoreCase = true) || current.contains("instagr.am", ignoreCase = true)) &&
                        resp.isSuccessful
                    ) {
                        val snippet = readBoundedBody(resp, 200_000L)
                        val canonicalMatch = InstagramUrlHelper.extractCanonicalMediaUrlFromHtml(snippet)
                        if (!canonicalMatch.isNullOrBlank()) {
                            return@use canonicalMatch
                        }
                    }
                    null
                }
            }.getOrNull()

            if (nextTarget.isNullOrBlank() || !visited.add(nextTarget)) break
            current = nextTarget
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

internal fun MetaVideoPowerExtractor.sanitizeCdnUrl(raw: String): String {
    val trimmed = unescapeMetaMarkup(raw).trim()
    if (!trimmed.startsWith("http")) return trimmed
    val httpUrl = trimmed.toHttpUrlOrNull() ?: return trimmed
    val cleanBuilder = httpUrl.newBuilder()
    // Strip partial chunk range params so downloads always fetch the entire video, not a 2-second segment
    listOf("bytestart", "byteend", "range", "rbuf", "rn").forEach { param ->
        cleanBuilder.removeAllQueryParameters(param)
    }
    return cleanBuilder.build().toString()
}

internal fun MetaVideoPowerExtractor.unescapeMetaMarkup(input: String): String {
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
        .replace("\\n", "\n")
        .replace("\\\\\"", "\"")
        .replace("\\\"", "\"")
        .replace("&lt;", "<", ignoreCase = true)
        .replace("&gt;", ">", ignoreCase = true)
        .replace("&amp;", "&", ignoreCase = true)
        .replace("&quot;", "\"", ignoreCase = true)
}

internal fun MetaVideoPowerExtractor.shortcodeToInstagramMediaId(shortcode: String): String? {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    return runCatching {
        var id = BigInteger.ZERO
        val base = BigInteger.valueOf(64L)
        for (ch in shortcode) {
            val idx = alphabet.indexOf(ch)
            if (idx < 0) return null
            id = id.multiply(base).add(BigInteger.valueOf(idx.toLong()))
        }
        id.toString()
    }.getOrNull()
}

internal fun MetaVideoPowerExtractor.extractBalancedBracket(text: String, startIdx: Int, open: Char, close: Char): String? {
    if (startIdx < 0 || startIdx >= text.length || text[startIdx] != open) return null
    var depth = 0
    var inString = false
    var escape = false
    for (i in startIdx until text.length) {
        val ch = text[i]
        if (escape) {
            escape = false
            continue
        }
        if (ch == '\\' && inString) {
            escape = true
            continue
        }
        if (ch == '"') {
            inString = !inString
            continue
        }
        if (!inString) {
            if (ch == open) depth++
            else if (ch == close) {
                depth--
                if (depth == 0) return text.substring(startIdx, i + 1)
            }
        }
    }
    return null
}

internal fun MetaVideoPowerExtractor.extractHtmlTitle(html: String): String? {
    val og = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        .find(html)?.groupValues?.getOrNull(1)
    if (!og.isNullOrBlank()) return og.replace(Regex("""\s+"""), " ").trim().take(72)
    val t = Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE)
        .find(html)?.groupValues?.getOrNull(1)
    return t?.takeIf { it.isNotBlank() }?.replace(Regex("""\s+"""), " ")?.trim()?.take(72)
}

internal fun MetaVideoPowerExtractor.looksLikeMediaUrl(url: String): Boolean {
    val lower = url.lowercase()
    if (!lower.startsWith("http")) return false
    val path = lower.substringBefore("?")
    return path.endsWith(".mp4") || path.endsWith(".m3u8") ||
        lower.contains("cdninstagram") || lower.contains("fbcdn.net")
}

internal fun MetaVideoPowerExtractor.resolveRelativeUrl(baseUrl: String, candidate: String): String {
    return runCatching { URI(baseUrl).resolve(candidate).toString() }.getOrDefault(candidate)
}

internal fun MetaVideoPowerExtractor.computeShortSideTier(width: Int, height: Int, fallback: Int): Int {
    val raw = when {
        width > 0 && height > 0 -> minOf(width, height)
        height > 0 -> height
        width > 0 -> width
        else -> fallback
    }
    return when {
        raw >= 2100 -> 2160
        raw >= 1400 -> 1440
        raw >= 1050 -> 1080
        raw >= 700 -> 720
        else -> raw
    }
}
