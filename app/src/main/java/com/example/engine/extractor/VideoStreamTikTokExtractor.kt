package com.example.engine.extractor

import com.example.engine.model.ExtractedStream
import com.example.engine.model.PlatformBadge
import com.example.engine.network.ClientSpoofer
import com.example.util.formatQualityLabel
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder

internal fun VideoStreamExtractor.extractTikTokStreams(url: String): HtmlProbeOutcome {
    val found = mutableListOf<ExtractedStream>()
    var authChallenge = false
    var resolvedTitle: String? = null

    val tiktokHeaders = mapOf(
        "User-Agent" to ClientSpoofer.TIKTOK_IOS_USER_AGENT,
        "Referer" to "https://www.tiktok.com/",
        "Origin" to "https://www.tiktok.com",
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language" to "en-US,en;q=0.9",
    )

    val desktopUa = ClientSpoofer.profiles.first().userAgent
    val probeHeaderSets = listOf(
        // Desktop Chrome UA typically unlocks full 1080p bitrateInfo in SSR hydration JSON
        mapOf(
            "User-Agent" to desktopUa,
            "Referer" to "https://www.tiktok.com/",
            "Origin" to "https://www.tiktok.com",
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Accept-Language" to "en-US,en;q=0.9",
        ),
        tiktokHeaders,
    )

    var canonicalUrl = url
    for (headers in probeHeaderSets) {
        val reqBuilder = Request.Builder().url(url)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }

        runCatching {
            client.newCall(reqBuilder.build()).execute().use { response ->
                if (response.code == 401 || response.code == 403) {
                    authChallenge = true
                    return@use
                }
                if (!response.isSuccessful) return@use

                val finalUrl = response.request.url.toString()
                canonicalUrl = finalUrl
                val html = response.body?.string().orEmpty()
                if (html.isBlank()) return@use

                val pageTitle = extractPageTitle(html) ?: "TikTok_Video"
                if (resolvedTitle == null) resolvedTitle = pageTitle

                // 1. Parse __UNIVERSAL_DATA_FOR_REHYDRATION__ JSON script payload
                val universalMatch = Regex(
                    """<script[^>]+id=["']__UNIVERSAL_DATA_FOR_REHYDRATION__["'][^>]*>([\s\S]*?)</script>""",
                    RegexOption.IGNORE_CASE,
                ).find(html)?.groupValues?.getOrNull(1)

                if (!universalMatch.isNullOrBlank()) {
                    val root = runCatching { JSONObject(universalMatch) }.getOrNull()
                    val defaultScope = root?.optJSONObject("__DEFAULT_SCOPE__")
                    val videoDetail = defaultScope?.optJSONObject("webapp.video-detail")
                        ?.optJSONObject("itemInfo")
                        ?.optJSONObject("itemStruct")
                    if (videoDetail != null) {
                        val desc = videoDetail.optString("desc")
                            .takeIf { it.isNotBlank() }
                            ?.let(::sanitizeTitle)
                            ?: pageTitle
                        resolvedTitle = desc
                        val videoObj = videoDetail.optJSONObject("video")
                        if (videoObj != null) {
                            extractTikTokVideoObjectStreams(videoObj, desc, tiktokHeaders, found)
                        }
                    }
                }

                // 2. Fallback: parse legacy SIGI_STATE JSON payload
                val sigiMatch = Regex(
                    """<script[^>]+id=["']SIGI_STATE["'][^>]*>([\s\S]*?)</script>""",
                    RegexOption.IGNORE_CASE,
                ).find(html)?.groupValues?.getOrNull(1)

                if (!sigiMatch.isNullOrBlank()) {
                    val sigiRoot = runCatching { JSONObject(sigiMatch) }.getOrNull()
                    val itemModule = sigiRoot?.optJSONObject("ItemModule")
                    val keys = itemModule?.keys()
                    if (keys != null) {
                        while (keys.hasNext()) {
                            val itemObj = itemModule.optJSONObject(keys.next()) ?: continue
                            val desc = itemObj.optString("desc")
                                .takeIf { it.isNotBlank() }
                                ?.let(::sanitizeTitle)
                                ?: pageTitle
                            resolvedTitle = desc
                            val videoObj = itemObj.optJSONObject("video") ?: continue
                            extractTikTokVideoObjectStreams(videoObj, desc, tiktokHeaders, found)
                        }
                    }
                }

                if (finalUrl.contains("/login", ignoreCase = true) ||
                    html.contains("verify-bar-close", ignoreCase = true)
                ) {
                    authChallenge = true
                }
            }
        }
        if (found.any { it.resolutionHeight >= 1080 }) break
    }

    // 3. Query TikWM HD endpoint (hd=1) to guarantee true watermark-free Full HD / original quality
    val hdStreams = fetchTikTokHdStreamsFromApi(canonicalUrl, resolvedTitle ?: "TikTok_Video")
    found.addAll(hdStreams)

    return HtmlProbeOutcome(
        streams = found.distinctBy { it.streamUrl },
        authChallenge = authChallenge && found.isEmpty(),
    )
}

internal fun VideoStreamExtractor.fetchTikTokHdStreamsFromApi(
    targetUrl: String,
    fallbackTitle: String,
): List<ExtractedStream> {
    val encoded = runCatching { URLEncoder.encode(targetUrl, "UTF-8") }.getOrNull()
        ?: return emptyList()
    val apiUrl = "https://www.tikwm.com/api/?url=$encoded&hd=1"
    val req = Request.Builder()
        .url(apiUrl)
        .header("User-Agent", ClientSpoofer.TIKTOK_IOS_USER_AGENT)
        .header("Accept", "application/json")
        .build()

    return runCatching {
        client.newCall(req).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val raw = response.body?.string().orEmpty()
            if (raw.isBlank()) return emptyList()
            val root = JSONObject(raw)
            if (root.optInt("code", -1) != 0) return emptyList()
            val data = root.optJSONObject("data") ?: return emptyList()

            val title = data.optString("title")
                .takeIf { it.isNotBlank() }
                ?.let(::sanitizeTitle)
                ?: fallbackTitle
            val out = mutableListOf<ExtractedStream>()
            val baseUri = URI("https://www.tikwm.com")
            val cdnHeaders = mapOf(
                "User-Agent" to ClientSpoofer.TIKTOK_IOS_USER_AGENT,
                "Referer" to "https://www.tikwm.com/",
            )

            val hdRaw = data.optString("hdplay")
            if (hdRaw.isNotBlank()) {
                val hdUrl = if (hdRaw.startsWith("http")) hdRaw else baseUri.resolve(hdRaw).toString()
                val verifiedBytes = probeVerifiedContentLength(hdUrl, cdnHeaders)
                if (verifiedBytes != null) {
                    val reportedSize = data.optLong("hd_size", -1L).takeIf { it > 0L } ?: verifiedBytes
                    out.add(
                        ExtractedStream(
                            streamUrl = hdUrl,
                            title = title,
                            platform = PlatformBadge.TIKTOK,
                            qualityLabel = "1080P HD",
                            resolutionHeight = 1080,
                            mimeType = "video/mp4",
                            estimatedBytes = reportedSize,
                            headers = cdnHeaders,
                            bitrateBps = 4_000_000L,
                        ),
                    )
                }
            }

            val sdRaw = data.optString("play")
            if (sdRaw.isNotBlank()) {
                val sdUrl = if (sdRaw.startsWith("http")) sdRaw else baseUri.resolve(sdRaw).toString()
                val verifiedBytes = probeVerifiedContentLength(sdUrl, cdnHeaders)
                if (verifiedBytes != null) {
                    val reportedSize = data.optLong("size", -1L).takeIf { it > 0L } ?: verifiedBytes
                    out.add(
                        ExtractedStream(
                            streamUrl = sdUrl,
                            title = title,
                            platform = PlatformBadge.TIKTOK,
                            qualityLabel = "720P HD",
                            resolutionHeight = 720,
                            mimeType = "video/mp4",
                            estimatedBytes = reportedSize,
                            headers = cdnHeaders,
                            bitrateBps = 1_500_000L,
                        ),
                    )
                }
            }

            out
        }
    }.getOrDefault(emptyList())
}

internal fun VideoStreamExtractor.extractTikTokVideoObjectStreams(
    videoObj: JSONObject,
    title: String,
    headers: Map<String, String>,
    out: MutableList<ExtractedStream>,
) {
    val rawObjW = videoObj.optInt("width", 0)
    val rawObjH = videoObj.optInt("height", 0)
    val defaultQualityTier = computeShortSideResolution(rawObjW, rawObjH, fallback = 540)

    val bitrateInfo = videoObj.optJSONArray("bitrateInfo")
    if (bitrateInfo != null) {
        for (i in 0 until bitrateInfo.length()) {
            val entry = bitrateInfo.optJSONObject(i) ?: continue
            val bitrate = entry.optLong("Bitrate", entry.optLong("bitrate", 0L))
            val playAddr = entry.optJSONObject("PlayAddr")
                ?: entry.optJSONObject("playAddr")
                ?: entry.optJSONObject("play_addr")
                ?: continue
            val urlList = playAddr.optJSONArray("UrlList")
                ?: playAddr.optJSONArray("urlList")
                ?: playAddr.optJSONArray("url_list")
                ?: continue

            val w = playAddr.optInt("Width", playAddr.optInt("width", rawObjW))
            val h = playAddr.optInt("Height", playAddr.optInt("height", rawObjH))
            val qualityTier = computeShortSideResolution(w, h, fallback = defaultQualityTier)
            val sizeBytes = playAddr.optLong("DataSize", playAddr.optLong("dataSize", playAddr.optLong("data_size", -1L)))

            for (j in 0 until urlList.length()) {
                val candidateUrl = urlList.optString(j)
                if (candidateUrl.startsWith("http")) {
                    out.add(
                        ExtractedStream(
                            streamUrl = candidateUrl,
                            title = title,
                            platform = PlatformBadge.TIKTOK,
                            qualityLabel = formatQualityLabel(qualityTier),
                            resolutionHeight = qualityTier,
                            mimeType = "video/mp4",
                            estimatedBytes = sizeBytes,
                            headers = headers,
                            bitrateBps = bitrate,
                        ),
                    )
                }
            }
        }
    }

    // Only consider generic playAddr if bitrateInfo gave nothing, or attach accurate low-tier fallback weight
    val playAddr = videoObj.optString("playAddr")
    if (playAddr.startsWith("http")) {
        val bytes = probeContentLength(playAddr, headers)
        out.add(
            ExtractedStream(
                streamUrl = playAddr,
                title = title,
                platform = PlatformBadge.TIKTOK,
                qualityLabel = formatQualityLabel(defaultQualityTier),
                resolutionHeight = defaultQualityTier,
                mimeType = "video/mp4",
                estimatedBytes = bytes,
                headers = headers,
                bitrateBps = 1L,
            ),
        )
    }

    if (out.isEmpty()) {
        val downloadAddr = videoObj.optString("downloadAddr")
        if (downloadAddr.startsWith("http")) {
            out.add(
                ExtractedStream(
                    streamUrl = downloadAddr,
                    title = title,
                    platform = PlatformBadge.TIKTOK,
                    qualityLabel = formatQualityLabel(defaultQualityTier),
                    resolutionHeight = defaultQualityTier,
                    mimeType = "video/mp4",
                    estimatedBytes = -1L,
                    headers = headers,
                ),
            )
        }
    }
}

internal fun VideoStreamExtractor.computeShortSideResolution(width: Int, height: Int, fallback: Int): Int {
    val raw = when {
        width > 0 && height > 0 -> minOf(width, height)
        height > 0 -> height
        width > 0 -> width
        else -> fallback
    }
    // Normalize minor encoding quirks like 576x1024 -> 576p, 1088x1920 -> 1080p
    return when {
        raw >= 2100 -> 2160
        raw >= 1400 -> 1440
        raw >= 1050 -> 1080
        raw >= 700 -> 720
        else -> raw
    }
}
