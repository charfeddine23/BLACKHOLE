package com.example.engine.extractor

import com.example.engine.model.ExtractedStream
import com.example.engine.model.PlatformBadge
import com.example.util.formatQualityLabel
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject

internal fun MetaVideoPowerExtractor.parseInstagramPayload(
    rawBody: String,
    baseUrl: String,
    fallbackTitle: String,
    ua: String,
    out: MutableList<ExtractedStream>,
    photosOut: MutableList<ExtractedStream>? = null,
) {
    val streamHeaders = mapOf(
        "User-Agent" to ua,
        "Referer" to "https://www.instagram.com/",
        "Origin" to "https://www.instagram.com",
    )
    val unescaped = unescapeMetaMarkup(rawBody)
    val title = extractRichInstagramTitle(unescaped, fallbackTitle)
    val localCandidates = mutableListOf<ExtractedStream>()
    val localPhotoCandidates = mutableListOf<ExtractedStream>()
    val audioPool = mutableListOf<String>()

    // 1. Parse JSON directly if payload is structured API/GraphQL response
    if (rawBody.trimStart().startsWith("{")) {
        runCatching {
            val root = JSONObject(rawBody)
            extractInstagramFromJsonTree(
                node = root,
                title = title,
                headers = streamHeaders,
                out = localCandidates,
                audioPool = audioPool,
                photosOut = localPhotoCandidates,
            )
        }
    }

    // 2. Extract embedded <script type="application/json" data-sjs> JSON blobs cleanly
    val sjsRegex = Regex("""<script[^>]+type=["']application/json["'][^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
    sjsRegex.findAll(rawBody).forEach { match ->
        val blob = match.groupValues[1].trim()
        if (blob.contains("video_versions") ||
            blob.contains("video_url") ||
            blob.contains("dash_manifest") ||
            blob.contains("playable_url") ||
            blob.contains("audio_url") ||
            blob.contains("contextJSON") ||
            blob.contains("xdt_shortcode_media") ||
            blob.contains("shortcode_media") ||
            blob.contains("carousel_media") ||
            blob.contains("edge_sidecar_to_children") ||
            blob.contains("image_versions2") ||
            blob.contains("display_url")
        ) {
            runCatching {
                val obj = JSONObject(blob)
                extractInstagramFromJsonTree(
                    node = obj,
                    title = title,
                    headers = streamHeaders,
                    out = localCandidates,
                    audioPool = audioPool,
                    photosOut = localPhotoCandidates,
                )
            }
        }
    }

    // 2b. Extract Instagram /embed/ "contextJSON" escaped string OR raw object payload
    listOf(rawBody, unescaped).forEach { sourceText ->
        val contextJsonStringRegex = Regex(""""contextJSON"\s*:\s*"((?:[^"\\]|\\.)+)"""")
        contextJsonStringRegex.findAll(sourceText).forEach { match ->
            val escapedInner = "\"${match.groupValues[1]}\""
            runCatching {
                val decodedJson = org.json.JSONTokener(escapedInner).nextValue()?.toString().orEmpty()
                if (decodedJson.trimStart().startsWith("{")) {
                    extractInstagramFromJsonTree(
                        node = JSONObject(decodedJson),
                        title = title,
                        headers = streamHeaders,
                        out = localCandidates,
                        audioPool = audioPool,
                        photosOut = localPhotoCandidates,
                    )
                }
            }
        }
        var ctxPos = 0
        while (true) {
            val idx = sourceText.indexOf("\"contextJSON\"", ctxPos)
            if (idx < 0) break
            val colonIdx = sourceText.indexOf(':', idx + 13)
            if (colonIdx > 0) {
                val braceIdx = sourceText.indexOf('{', colonIdx)
                val quoteIdx = sourceText.indexOf('"', colonIdx)
                if (braceIdx in (colonIdx + 1)..(colonIdx + 12) && (quoteIdx < 0 || braceIdx < quoteIdx)) {
                    val objText = extractBalancedBracket(sourceText, braceIdx, '{', '}')
                    if (!objText.isNullOrBlank()) {
                        runCatching {
                            extractInstagramFromJsonTree(
                                node = JSONObject(objText),
                                title = title,
                                headers = streamHeaders,
                                out = localCandidates,
                                audioPool = audioPool,
                                photosOut = localPhotoCandidates,
                            )
                        }
                    }
                }
            }
            ctxPos = idx + 13
        }
    }

    // 3. Balanced JSON array capture for "video_versions": [...]
    var searchFrom = 0
    while (true) {
        val idx = unescaped.indexOf("\"video_versions\"", searchFrom)
        if (idx < 0) break
        val arrStart = unescaped.indexOf('[', idx)
        if (arrStart < 0) break
        val arrText = extractBalancedBracket(unescaped, arrStart, '[', ']')
        if (!arrText.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(arrText)
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val vUrl = sanitizeCdnUrl(item.optString("url"))
                    if (vUrl.startsWith("http")) {
                        if (MetaVideoPowerExtractor.isMetaAudioOnlyUrl(vUrl)) {
                            audioPool.add(vUrl)
                            continue
                        }
                        val w = item.optInt("width", 0)
                        val h = item.optInt("height", 0)
                        val tier = computeShortSideTier(w, h, fallback = 1080)
                        localCandidates.add(
                            ExtractedStream(
                                streamUrl = vUrl,
                                title = title,
                                platform = PlatformBadge.INSTAGRAM,
                                qualityLabel = formatQualityLabel(tier),
                                resolutionHeight = tier,
                                mimeType = "video/mp4",
                                estimatedBytes = -1L,
                                headers = streamHeaders,
                                bitrateBps = if (tier >= 1080) 3_500_000L else 1_600_000L,
                            ),
                        )
                    }
                }
            }
        }
        searchFrom = idx + 16
    }

    // 4. Direct fields (video_url, browser_native_hd_url, playable_url, playback_url, contentUrl, audio_url)
    val directRegex = Regex(
        """"(video_url|videoUrl|browser_native_hd_url|browser_native_sd_url|playable_url_quality_hd|playable_url|playback_url|hd_url|sd_url|media_url|contentUrl|audio_url)"\s*:\s*"(https?://[^"]+)"""",
        RegexOption.IGNORE_CASE,
    )
    directRegex.findAll(unescaped).forEach { match ->
        val key = match.groupValues[1].lowercase()
        val mediaUrl = sanitizeCdnUrl(match.groupValues[2])
        if (mediaUrl.startsWith("http") &&
            (mediaUrl.contains(".mp4", ignoreCase = true) ||
                mediaUrl.contains("cdninstagram", ignoreCase = true) ||
                mediaUrl.contains("fbcdn.net", ignoreCase = true))
        ) {
            if (key == "audio_url" || MetaVideoPowerExtractor.isMetaAudioOnlyUrl(mediaUrl)) {
                audioPool.add(mediaUrl)
                return@forEach
            }
            val tier = if (key.contains("hd") || key == "video_url" || key == "videourl") 1080 else 720
            localCandidates.add(
                ExtractedStream(
                    streamUrl = mediaUrl,
                    title = title,
                    platform = PlatformBadge.INSTAGRAM,
                    qualityLabel = formatQualityLabel(tier),
                    resolutionHeight = tier,
                    mimeType = "video/mp4",
                    estimatedBytes = -1L,
                    headers = streamHeaders,
                    bitrateBps = if (tier >= 1080) 3_000_000L else 1_200_000L,
                ),
            )
        }
    }

    // 4b. Broad CDN .mp4 URL fallback inside unescaped embed/GraphQL JSON ("url":"https://scontent...mp4...")
    val cdnMp4Regex = Regex(
        """"url"\s*:\s*"(https?://[^"]*(?:cdninstagram\.com|fbcdn\.net)[^"]*\.mp4[^"]*)"""",
        RegexOption.IGNORE_CASE,
    )
    cdnMp4Regex.findAll(unescaped).forEach { match ->
        val mediaUrl = sanitizeCdnUrl(match.groupValues[1])
        if (mediaUrl.startsWith("http")) {
            if (MetaVideoPowerExtractor.isMetaAudioOnlyUrl(mediaUrl)) {
                audioPool.add(mediaUrl)
            } else if (localCandidates.none { it.streamUrl == mediaUrl }) {
                localCandidates.add(
                    ExtractedStream(
                        streamUrl = mediaUrl,
                        title = title,
                        platform = PlatformBadge.INSTAGRAM,
                        qualityLabel = "1080p",
                        resolutionHeight = 1080,
                        mimeType = "video/mp4",
                        estimatedBytes = -1L,
                        headers = streamHeaders,
                        bitrateBps = 2_600_000L,
                    ),
                )
            }
        }
    }

    // 5. DASH XML MPD inside HTML/JSON
    extractScopedMpdStreams(unescaped, title, PlatformBadge.INSTAGRAM, streamHeaders, localCandidates, audioPool)

    // 6. og:video / <video> tags inside embed HTML
    extractOgAndVideoTags(unescaped, baseUrl, title, PlatformBadge.INSTAGRAM, streamHeaders, localCandidates)

    // 7. Photo fallback: if no video streams exist, inspect display_url / og:image for photo posts
    if (localCandidates.isEmpty() && localPhotoCandidates.isEmpty() && photosOut != null) {
        val ogImgPatterns = listOf(
            Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:image["']""", RegexOption.IGNORE_CASE),
            Regex("""<img[^>]+class=["'][^"']*EmbeddedMediaImage[^"']*["'][^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex(""""display_url"\s*:\s*"(https?://[^"]+)"""", RegexOption.IGNORE_CASE),
        )
        ogImgPatterns.forEach { regex ->
            regex.findAll(unescaped).forEach { m ->
                val imgUrl = sanitizeCdnUrl(m.groupValues[1])
                if (isInstagramPostImageUrl(imgUrl) &&
                    localPhotoCandidates.none { it.streamUrl == imgUrl }
                ) {
                    localPhotoCandidates.add(
                        ExtractedStream(
                            streamUrl = imgUrl,
                            title = title,
                            platform = PlatformBadge.INSTAGRAM,
                            qualityLabel = "PHOTO HD",
                            resolutionHeight = 1080,
                            mimeType = inferImageMime(imgUrl),
                            estimatedBytes = -1L,
                            headers = streamHeaders,
                        ),
                    )
                }
            }
        }
    }

    // Pair pooled audio to any non-progressive Instagram candidate missing audioStreamUrl.
    val pooledAudio = audioPool.firstOrNull { !it.endsWith(".mp3", ignoreCase = true) }
        ?: audioPool.firstOrNull()
    localCandidates.forEach { candidate ->
        if (candidate.audioStreamUrl == null &&
            pooledAudio != null &&
            !MetaVideoPowerExtractor.isMetaProgressiveUrl(candidate.streamUrl)
        ) {
            out.add(candidate.copy(audioStreamUrl = pooledAudio))
        } else {
            out.add(candidate)
        }
    }
    photosOut?.addAll(localPhotoCandidates)
}

internal fun MetaVideoPowerExtractor.extractInstagramFromJsonTree(
    node: Any?,
    title: String,
    headers: Map<String, String>,
    out: MutableList<ExtractedStream>,
    audioPool: MutableList<String>,
    photosOut: MutableList<ExtractedStream>? = null,
    depth: Int = 0,
) {
    if (node == null || depth > 14) return
    when (node) {
        is JSONObject -> {
            val captionText = node.optJSONObject("caption")?.optString("text")
                ?.takeIf { it.isNotBlank() }
                ?: node.optJSONObject("edge_media_to_caption")
                    ?.optJSONArray("edges")
                    ?.optJSONObject(0)
                    ?.optJSONObject("node")
                    ?.optString("text")
                    ?.takeIf { it.isNotBlank() }
            val effectiveTitle = captionText
                ?.replace(Regex("""\s+"""), " ")
                ?.trim()
                ?.take(64)
                ?.takeIf { it.length >= 3 }
                ?: title

            val audioUrlField = sanitizeCdnUrl(node.optString("audio_url"))
            if (audioUrlField.startsWith("http")) {
                audioPool.add(audioUrlField)
            }

            var nodeHasVideo = false
            val videoUrl = node.optString("video_url")
            if (videoUrl.startsWith("http")) {
                val cleanV = sanitizeCdnUrl(videoUrl)
                if (MetaVideoPowerExtractor.isMetaAudioOnlyUrl(cleanV)) {
                    audioPool.add(cleanV)
                } else {
                    nodeHasVideo = true
                    val dims = node.optJSONObject("dimensions")
                    val w = dims?.optInt("width", 0) ?: node.optInt("original_width", 0)
                    val h = dims?.optInt("height", 0) ?: node.optInt("original_height", 0)
                    val tier = computeShortSideTier(w, h, fallback = 1080)
                    out.add(
                        ExtractedStream(
                            streamUrl = cleanV,
                            title = effectiveTitle,
                            platform = PlatformBadge.INSTAGRAM,
                            qualityLabel = formatQualityLabel(tier),
                            resolutionHeight = tier,
                            mimeType = "video/mp4",
                            estimatedBytes = -1L,
                            headers = headers,
                            bitrateBps = 3_200_000L,
                        ),
                    )
                }
            }

            val versions = node.optJSONArray("video_versions")
            if (versions != null && versions.length() > 0) {
                for (i in 0 until versions.length()) {
                    val v = versions.optJSONObject(i) ?: continue
                    val u = sanitizeCdnUrl(v.optString("url"))
                    if (u.startsWith("http")) {
                        if (MetaVideoPowerExtractor.isMetaAudioOnlyUrl(u)) {
                            audioPool.add(u)
                            continue
                        }
                        nodeHasVideo = true
                        val tier = computeShortSideTier(v.optInt("width", 0), v.optInt("height", 0), 1080)
                        out.add(
                            ExtractedStream(
                                streamUrl = u,
                                title = effectiveTitle,
                                platform = PlatformBadge.INSTAGRAM,
                                qualityLabel = formatQualityLabel(tier),
                                resolutionHeight = tier,
                                mimeType = "video/mp4",
                                estimatedBytes = -1L,
                                headers = headers,
                                bitrateBps = if (tier >= 1080) 3_600_000L else 1_600_000L,
                            ),
                        )
                    }
                }
            }

            val rawDashXml = node.optString("video_dash_manifest")
                .ifBlank { node.optString("dash_manifest") }
                .ifBlank { node.optString("all_video_dash_manifest") }
            val unescapedDash = if (rawDashXml.isNotBlank()) unescapeMetaMarkup(rawDashXml) else ""
            if (unescapedDash.contains("<MPD", ignoreCase = true)) {
                nodeHasVideo = true
                extractScopedMpdStreams(
                    markup = unescapedDash,
                    title = effectiveTitle,
                    platform = PlatformBadge.INSTAGRAM,
                    headers = headers,
                    out = out,
                    audioPoolOut = audioPool,
                )
            }

            // Only extract high-res photo from this media node when it represents a PHOTO (never a video's cover thumbnail!)
            val mediaType = node.optInt("media_type", 0) // 1=Photo, 2=Video, 8=Carousel
            val isVideoFlag = node.optBoolean("is_video", false) || mediaType == 2
            val isCarouselParent = mediaType == 8 ||
                node.has("carousel_media") ||
                node.has("edge_sidecar_to_children")
            if (photosOut != null && !nodeHasVideo && !isVideoFlag && !isCarouselParent) {
                val imgCandidates = node.optJSONObject("image_versions2")?.optJSONArray("candidates")
                var bestImgUrl = ""
                var bestImgArea = -1L
                var bestImgTier = 1080
                if (imgCandidates != null) {
                    for (i in 0 until imgCandidates.length()) {
                        val c = imgCandidates.optJSONObject(i) ?: continue
                        val u = sanitizeCdnUrl(c.optString("url"))
                        if (!isInstagramPostImageUrl(u)) continue
                        val w = c.optInt("width", 0)
                        val h = c.optInt("height", 0)
                        val area = w.toLong() * h.toLong()
                        if (bestImgUrl.isBlank() || area > bestImgArea) {
                            bestImgUrl = u
                            bestImgArea = area
                            bestImgTier = computeShortSideTier(w, h, 1080)
                        }
                    }
                }
                if (bestImgUrl.isBlank()) {
                    val disp = sanitizeCdnUrl(node.optString("display_url"))
                    if (isInstagramPostImageUrl(disp)) {
                        bestImgUrl = disp
                    }
                }
                if (bestImgUrl.isNotBlank() && photosOut.none { it.streamUrl == bestImgUrl }) {
                    photosOut.add(
                        ExtractedStream(
                            streamUrl = bestImgUrl,
                            title = effectiveTitle,
                            platform = PlatformBadge.INSTAGRAM,
                            qualityLabel = "PHOTO HD",
                            resolutionHeight = bestImgTier,
                            mimeType = inferImageMime(bestImgUrl),
                            estimatedBytes = -1L,
                            headers = headers,
                        ),
                    )
                }
            }

            // Capture Instagram Reel sound progressive download URL as backup audio source
            val soundFallback = sanitizeCdnUrl(
                node.optString("progressive_download_url")
                    .ifBlank { node.optString("fast_start_progressive_download_url") },
            )
            if (soundFallback.startsWith("http") &&
                (soundFallback.contains("cdninstagram", true) || soundFallback.contains("fbcdn.net", true))
            ) {
                audioPool.add(soundFallback)
            }

            val keys = node.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                // Skip thumbnail/user avatar subtrees that aren't media items
                if (key == "user" || key == "owner" || key == "coauthor_producers" || key == "clips_music_attribution_info") {
                    continue
                }
                extractInstagramFromJsonTree(node.opt(key), effectiveTitle, headers, out, audioPool, photosOut, depth + 1)
            }
        }

        is JSONArray -> {
            for (i in 0 until node.length()) {
                extractInstagramFromJsonTree(node.opt(i), title, headers, out, audioPool, photosOut, depth + 1)
            }
        }
    }
}

internal fun MetaVideoPowerExtractor.isInstagramPostImageUrl(url: String): Boolean {
    val lower = url.lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
    if (!lower.contains("cdninstagram.com") && !lower.contains("fbcdn.net")) return false
    // Exclude tiny profile pictures / static brand sprites
    if (lower.contains("s150x150") || lower.contains("s100x100") || lower.contains("rsrc.php")) return false
    val path = lower.substringBefore("?")
    return path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".webp") || path.endsWith(".png") ||
        lower.contains("t51.2885") || lower.contains("t51.29350") || lower.contains("ig_cache_key")
}

internal fun MetaVideoPowerExtractor.inferImageMime(url: String): String {
    val path = url.lowercase().substringBefore("?")
    return when {
        path.endsWith(".png") -> "image/png"
        path.endsWith(".webp") -> "image/webp"
        else -> "image/jpeg"
    }
}

internal fun MetaVideoPowerExtractor.extractRichInstagramTitle(unescaped: String, fallback: String): String {
    val og = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        .find(unescaped)?.groupValues?.getOrNull(1)
        ?.replace(Regex("""\s+"""), " ")
        ?.trim()
        ?.takeIf { it.isNotBlank() && !it.equals("Instagram", ignoreCase = true) }
    if (!og.isNullOrBlank()) return og.take(72)
    return extractHtmlTitle(unescaped)
        ?.takeIf { !it.equals("Instagram", ignoreCase = true) }
        ?: fallback
}
