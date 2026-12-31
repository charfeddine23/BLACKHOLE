package com.example.engine.extractor

import com.example.engine.model.ExtractedStream
import com.example.engine.model.PlatformBadge
import com.example.engine.network.ClientSpoofer
import com.example.util.formatQualityLabel
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest

internal fun YoutubePowerExtractor.parsePlayerJson(
    json: JSONObject,
    videoId: String,
    userAgent: String,
    jsUrl: String?,
    isWebOrigin: Boolean,
): List<ExtractedStream> {
    val details = json.optJSONObject("videoDetails")
    val title = details?.optString("title")
        ?.takeIf { it.isNotBlank() }
        ?.replace(Regex("""\s+"""), " ")
        ?.trim()
        ?.take(72)
        ?: "YouTube_$videoId"

    val streamingData = json.optJSONObject("streamingData") ?: return emptyList()
    val streamHeaders = if (isWebOrigin) {
        mapOf(
            "User-Agent" to userAgent,
            "Referer" to "https://www.youtube.com/",
            "Origin" to "https://www.youtube.com",
        )
    } else {
        mapOf("User-Agent" to userAgent)
    }
    val found = mutableListOf<ExtractedStream>()

    fun resolveFormatUrl(fmt: JSONObject): String? {
        val direct = fmt.optString("url")
        if (direct.startsWith("http")) return direct

        val cipherQuery = fmt.optString("signatureCipher")
            .ifBlank { fmt.optString("cipher") }
        if (cipherQuery.isBlank()) return null

        val params = parseQueryString(cipherQuery)
        val baseUrl = params["url"] ?: return null
        val rawSig = params["s"] ?: return baseUrl
        val sp = params["sp"] ?: "signature"

        val ops = if (!jsUrl.isNullOrBlank()) getCipherOps(jsUrl) else emptyList()
        val decipheredSig = if (ops.isNotEmpty()) applyCipherOps(rawSig, ops) else rawSig
        val separator = if (baseUrl.contains("?")) "&" else "?"
        return "$baseUrl$separator${URLEncoder.encode(sp, "UTF-8")}=${URLEncoder.encode(decipheredSig, "UTF-8")}"
    }

    val adaptive = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()
    var bestAudioUrl: String? = null
    var bestAudioBitrate = -1L
    val videoAdaptiveAll = mutableListOf<Pair<JSONObject, String>>()

    for (i in 0 until adaptive.length()) {
        val fmt = adaptive.optJSONObject(i) ?: continue
        val fmtUrl = resolveFormatUrl(fmt) ?: continue
        val mime = fmt.optString("mimeType").lowercase()
        if (mime.startsWith("audio/mp4")) {
            val bitrate = fmt.optLong("bitrate", 0L)
            if (bitrate > bestAudioBitrate) {
                bestAudioBitrate = bitrate
                bestAudioUrl = fmtUrl
            }
        } else if (mime.startsWith("video/mp4")) {
            videoAdaptiveAll.add(fmt to fmtUrl)
        }
    }

    // Prefer H.264 (avc1) over AV1/VP9 so Android's MPEG_4 MediaMuxer always muxes A+V reliably
    val h264Adaptive = videoAdaptiveAll.filter { (fmt, _) ->
        val m = fmt.optString("mimeType").lowercase()
        m.contains("avc1") || (!m.contains("av01") && !m.contains("vp9") && !m.contains("vp09"))
    }
    val videoAdaptive = h264Adaptive.ifEmpty { videoAdaptiveAll }

    videoAdaptive.forEach { (vFmt, vUrl) ->
        val height = computeQualityTier(vFmt.optInt("width", 0), vFmt.optInt("height", 1080))
        val bytes = vFmt.optString("contentLength").toLongOrNull() ?: -1L
        val bitrate = vFmt.optLong("bitrate", 0L)
        if (bestAudioUrl != null) {
            found.add(
                ExtractedStream(
                    streamUrl = vUrl,
                    title = title,
                    platform = PlatformBadge.YOUTUBE,
                    qualityLabel = formatQualityLabel(height),
                    resolutionHeight = height,
                    mimeType = "video/mp4",
                    estimatedBytes = bytes,
                    headers = streamHeaders,
                    audioStreamUrl = bestAudioUrl,
                    bitrateBps = bitrate,
                ),
            )
        }
    }

    val formats = streamingData.optJSONArray("formats") ?: JSONArray()
    for (i in 0 until formats.length()) {
        val fmt = formats.optJSONObject(i) ?: continue
        val fUrl = resolveFormatUrl(fmt) ?: continue
        val height = computeQualityTier(fmt.optInt("width", 0), fmt.optInt("height", 720))
        val bytes = fmt.optString("contentLength").toLongOrNull() ?: -1L
        val bitrate = fmt.optLong("bitrate", 0L)
        found.add(
            ExtractedStream(
                streamUrl = fUrl,
                title = title,
                platform = PlatformBadge.YOUTUBE,
                qualityLabel = formatQualityLabel(height),
                resolutionHeight = height,
                mimeType = "video/mp4",
                estimatedBytes = bytes,
                headers = streamHeaders,
                bitrateBps = bitrate,
            ),
        )
    }

    val hlsUrl = streamingData.optString("hlsManifestUrl")
    if (hlsUrl.startsWith("http")) {
        found.add(
            ExtractedStream(
                streamUrl = hlsUrl,
                title = title,
                platform = PlatformBadge.YOUTUBE,
                qualityLabel = "BEST HD",
                resolutionHeight = 1080,
                mimeType = "application/vnd.apple.mpegurl",
                estimatedBytes = -1L,
                headers = streamHeaders,
                isHls = true,
            ),
        )
    }

    return found
}

internal fun YoutubePowerExtractor.fetchFromPublicMirrors(videoId: String): List<ExtractedStream> {
    val titleFallback = "YouTube_$videoId"
    val pipedInstances = listOf(
        "https://pipedapi.kavin.rocks",
        "https://api.piped.private.coffee",
        "https://pipedapi.adminforge.de",
        "https://pipedapi.leptons.xyz",
    )
    for (base in pipedInstances) {
        val req = Request.Builder()
            .url("$base/streams/$videoId")
            .header("User-Agent", ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
            .header("Accept", "application/json")
            .build()

        val pipedStreams = runCatching {
            cookielessClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList<ExtractedStream>()
                val root = JSONObject(resp.body?.string().orEmpty())
                val title = root.optString("title").ifBlank { titleFallback }.take(72)
                val out = mutableListOf<ExtractedStream>()
                val audioStreams = root.optJSONArray("audioStreams") ?: JSONArray()
                var bestAudioUrl: String? = null
                var bestAudioBitrate = -1L
                for (i in 0 until audioStreams.length()) {
                    val a = audioStreams.optJSONObject(i) ?: continue
                    val mime = a.optString("mimeType").lowercase()
                    val aUrl = a.optString("url")
                    val br = a.optLong("bitrate", 0L)
                    if (aUrl.startsWith("http") && mime.contains("mp4") && br > bestAudioBitrate) {
                        bestAudioBitrate = br
                        bestAudioUrl = aUrl
                    }
                }

                val videoStreams = root.optJSONArray("videoStreams") ?: JSONArray()
                val pipedMp4 = mutableListOf<JSONObject>()
                for (i in 0 until videoStreams.length()) {
                    val v = videoStreams.optJSONObject(i) ?: continue
                    val vUrl = v.optString("url")
                    val mime = v.optString("mimeType").lowercase()
                    val videoOnly = v.optBoolean("videoOnly", false)
                    if (!vUrl.startsWith("http") || !mime.contains("mp4")) continue
                    if (videoOnly && bestAudioUrl == null) continue
                    pipedMp4.add(v)
                }
                val pipedH264 = pipedMp4.filter {
                    val c = (it.optString("codec") + " " + it.optString("mimeType")).lowercase()
                    !c.contains("av01") && !c.contains("vp9")
                }
                (pipedH264.ifEmpty { pipedMp4 }).forEach { v ->
                    val vUrl = v.optString("url")
                    val videoOnly = v.optBoolean("videoOnly", false)
                    val h = computeQualityTier(v.optInt("width", 0), v.optInt("height", 720))
                    out.add(
                        ExtractedStream(
                            streamUrl = vUrl,
                            title = title,
                            platform = PlatformBadge.YOUTUBE,
                            qualityLabel = formatQualityLabel(h),
                            resolutionHeight = h,
                            mimeType = "video/mp4",
                            estimatedBytes = v.optLong("contentLength", -1L),
                            headers = mapOf("User-Agent" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT),
                            audioStreamUrl = if (videoOnly) bestAudioUrl else null,
                            bitrateBps = v.optLong("bitrate", 0L),
                        ),
                    )
                }

                val hls = root.optString("hls")
                if (hls.startsWith("http")) {
                    out.add(
                        ExtractedStream(
                            streamUrl = hls,
                            title = title,
                            platform = PlatformBadge.YOUTUBE,
                            qualityLabel = "BEST HD",
                            resolutionHeight = 1080,
                            mimeType = "application/vnd.apple.mpegurl",
                            estimatedBytes = -1L,
                            headers = mapOf("User-Agent" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT),
                            isHls = true,
                        ),
                    )
                }
                out
            }
        }.getOrDefault(emptyList())

        if (pipedStreams.isNotEmpty()) return pipedStreams
    }

    val invidiousInstances = listOf(
        "https://inv.nadeko.net",
        "https://invidious.nerdvpn.de",
        "https://yewtu.be",
        "https://inv.tux.pizza",
    )
    for (base in invidiousInstances) {
        val req = Request.Builder()
            .url("$base/api/v1/videos/$videoId")
            .header("User-Agent", ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
            .header("Accept", "application/json")
            .build()

        val invStreams = runCatching {
            cookielessClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList<ExtractedStream>()
                val root = JSONObject(resp.body?.string().orEmpty())
                val title = root.optString("title").ifBlank { titleFallback }.take(72)
                val out = mutableListOf<ExtractedStream>()
                val adaptive = root.optJSONArray("adaptiveFormats") ?: JSONArray()
                var bestAudioUrl: String? = null
                var bestAudioBr = -1L
                for (i in 0 until adaptive.length()) {
                    val a = adaptive.optJSONObject(i) ?: continue
                    val type = a.optString("type").lowercase()
                    val aUrl = a.optString("url")
                    val br = a.optString("bitrate").toLongOrNull() ?: 0L
                    if (aUrl.startsWith("http") && type.startsWith("audio/mp4") && br > bestAudioBr) {
                        bestAudioBr = br
                        bestAudioUrl = aUrl
                    }
                }
                val invAdaptive = mutableListOf<JSONObject>()
                for (i in 0 until adaptive.length()) {
                    val v = adaptive.optJSONObject(i) ?: continue
                    val type = v.optString("type").lowercase()
                    val vUrl = v.optString("url")
                    if (!vUrl.startsWith("http") || !type.startsWith("video/mp4") || bestAudioUrl == null) continue
                    invAdaptive.add(v)
                }
                val invH264 = invAdaptive.filter {
                    val t = it.optString("type").lowercase()
                    !t.contains("av01") && !t.contains("vp9")
                }
                (invH264.ifEmpty { invAdaptive }).forEach { v ->
                    val vUrl = v.optString("url")
                    val h = Regex("""(\d+)p""").find(v.optString("qualityLabel"))?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 720
                    out.add(
                        ExtractedStream(
                            streamUrl = vUrl,
                            title = title,
                            platform = PlatformBadge.YOUTUBE,
                            qualityLabel = formatQualityLabel(h),
                            resolutionHeight = h,
                            mimeType = "video/mp4",
                            estimatedBytes = v.optString("clen").toLongOrNull() ?: -1L,
                            headers = mapOf("User-Agent" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT),
                            audioStreamUrl = bestAudioUrl,
                            bitrateBps = v.optString("bitrate").toLongOrNull() ?: 0L,
                        ),
                    )
                }
                val formatStreams = root.optJSONArray("formatStreams") ?: JSONArray()
                for (i in 0 until formatStreams.length()) {
                    val f = formatStreams.optJSONObject(i) ?: continue
                    val fUrl = f.optString("url")
                    if (!fUrl.startsWith("http")) continue
                    val h = Regex("""(\d+)p""").find(f.optString("qualityLabel"))?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 720
                    out.add(
                        ExtractedStream(
                            streamUrl = fUrl,
                            title = title,
                            platform = PlatformBadge.YOUTUBE,
                            qualityLabel = formatQualityLabel(h),
                            resolutionHeight = h,
                            mimeType = "video/mp4",
                            estimatedBytes = -1L,
                            headers = mapOf("User-Agent" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT),
                        ),
                    )
                }
                out
            }
        }.getOrDefault(emptyList())

        if (invStreams.isNotEmpty()) return invStreams
    }

    return emptyList()
}

/**
 * Probing budget covers ALL 3 tiers (adaptive video+audio, progressive muxed MP4, AND HLS)
 * so high-res 403s never starve progressive or HLS streams.
 */
internal fun YoutubePowerExtractor.filterReachableStreams(candidates: List<ExtractedStream>): List<ExtractedStream> {
    if (candidates.isEmpty()) return emptyList()

    val adaptive = candidates.filter { !it.isHls && !it.audioStreamUrl.isNullOrBlank() }
        .sortedWith(compareByDescending<ExtractedStream> { it.resolutionHeight }.thenByDescending { it.bitrateBps })
        .distinctBy { it.resolutionHeight }
        .take(4)
    val progressive = candidates.filter { !it.isHls && it.audioStreamUrl.isNullOrBlank() }
        .sortedWith(compareByDescending<ExtractedStream> { it.resolutionHeight }.thenByDescending { it.bitrateBps })
        .distinctBy { it.resolutionHeight }
        .take(2)
    val hls = candidates.filter { it.isHls }.take(2)

    val probePool = (adaptive + progressive + hls).distinctBy { it.streamUrl }
    val verified = mutableListOf<ExtractedStream>()
    for (stream in probePool) {
        if (isStreamUrlReachable(stream)) {
            verified.add(stream)
        }
    }
    return verified.sortedWith(
        compareByDescending<ExtractedStream> { !it.isHls }
            .thenByDescending { it.resolutionHeight }
            .thenByDescending { it.bitrateBps }
            .thenByDescending { it.estimatedBytes },
    )
}

internal fun YoutubePowerExtractor.isStreamUrlReachable(stream: ExtractedStream): Boolean {
    val probeClient = if (stream.headers.containsKey("Origin")) client else cookielessClient
    val reqBuilder = Request.Builder().url(stream.streamUrl)
    if (!stream.isHls) {
        reqBuilder.header("Range", "bytes=0-1023")
    }
    stream.headers.forEach { (k, v) -> reqBuilder.header(k, v) }
    val mainOk = runCatching {
        probeClient.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 206) return@use false
            if (stream.isHls) {
                val body = resp.body?.string().orEmpty()
                body.contains("#EXTM3U")
            } else {
                true
            }
        }
    }.getOrDefault(false)
    if (!mainOk) return false

    val audioUrl = stream.audioStreamUrl
    if (!audioUrl.isNullOrBlank()) {
        val audioReq = Request.Builder().url(audioUrl).header("Range", "bytes=0-1023")
        stream.headers.forEach { (k, v) -> audioReq.header(k, v) }
        val audioOk = runCatching {
            probeClient.newCall(audioReq.build()).execute().use { resp ->
                resp.isSuccessful || resp.code == 206
            }
        }.getOrDefault(false)
        if (!audioOk) return false
    }
    return true
}

internal fun YoutubePowerExtractor.buildSapisidAuthorizationHeader(): String? {
    val vault = cookieVault ?: return null
    val sapisid = vault.getCookieValue("https://www.youtube.com/", "SAPISID")
        ?: vault.getCookieValue("https://www.youtube.com/", "__Secure-3PAPISID")
        ?: vault.getCookieValue("https://www.youtube.com/", "__Secure-1PAPISID")
        ?: return null
    val ts = System.currentTimeMillis() / 1000L
    val raw = "$ts $sapisid https://www.youtube.com"
    val digest = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray(Charsets.UTF_8))
    val hex = digest.joinToString("") { "%02x".format(it) }
    return "SAPISIDHASH ${ts}_$hex"
}

internal fun YoutubePowerExtractor.getCipherOps(jsUrl: String): List<YoutubePowerExtractor.CipherOp> {
    cipherCache[jsUrl]?.let { return it }
    val fullUrl = if (jsUrl.startsWith("http")) jsUrl else "https://www.youtube.com$jsUrl"
    val req = Request.Builder()
        .url(fullUrl)
        .header("User-Agent", ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
        .build()
    val jsCode = runCatching {
        cookielessClient.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }.getOrNull() ?: return emptyList()

    val parsed = parseCipherOpsFromPlayerJs(jsCode)
    if (parsed.isNotEmpty()) {
        cipherCache[jsUrl] = parsed
    }
    return parsed
}

internal fun YoutubePowerExtractor.parseCipherOpsFromPlayerJs(js: String): List<YoutubePowerExtractor.CipherOp> {
    val fnPattern = Regex("""(?:function\(([a-zA-Z0-9_$]+)\)|=\s*function\(([a-zA-Z0-9_$]+)\))\{\1?([a-zA-Z0-9_$]+)=[a-zA-Z0-9_$]+\.split\(""\);([\s\S]{10,550}?);return [a-zA-Z0-9_$]+\.join\(""\)\}""")
    val altPattern = Regex("""function\(([a-zA-Z0-9_$]+)\)\{\1=\1\.split\(""\);([\s\S]{10,450}?);return \1\.join\(""\)\}""")
    val altMatch = altPattern.find(js)
    val body = altMatch?.groupValues?.getOrNull(2) ?: fnPattern.find(js)?.groupValues?.getOrNull(4) ?: return emptyList()

    val helperCall = Regex("""([a-zA-Z0-9_$]+)(?:\[['"]([a-zA-Z0-9_$]+)['"]\]|\.([a-zA-Z0-9_$]+))\([a-zA-Z0-9_$]+,(\d+)\)""")
        .findAll(body)
        .toList()
    if (helperCall.isEmpty()) return emptyList()

    val helperName = Regex.escape(helperCall.first().groupValues[1])
    val objPattern = Regex("""(?:var|let|const)\s+$helperName=\{([\s\S]{10,600}?)\};""")
    val objBody = objPattern.find(js)?.groupValues?.getOrNull(1) ?: return emptyList()

    val opMap = mutableMapOf<String, String>()
    Regex("""([a-zA-Z0-9_$]+)\s*:\s*function\([^)]*\)\{([^}]*)\}""").findAll(objBody).forEach { m ->
        val methodName = m.groupValues[1]
        val methodBody = m.groupValues[2]
        when {
            methodBody.contains(".reverse()") -> opMap[methodName] = "reverse"
            methodBody.contains(".splice(") -> opMap[methodName] = "splice"
            methodBody.contains("[0]") -> opMap[methodName] = "swap"
        }
    }

    val ops = mutableListOf<YoutubePowerExtractor.CipherOp>()
    for (call in helperCall) {
        val method = call.groupValues[2].ifBlank { call.groupValues[3] }
        val arg = call.groupValues[4].toIntOrNull() ?: 0
        when (opMap[method]) {
            "reverse" -> ops.add(YoutubePowerExtractor.CipherOp.Reverse)
            "splice" -> ops.add(YoutubePowerExtractor.CipherOp.Splice(arg))
            "swap" -> ops.add(YoutubePowerExtractor.CipherOp.Swap(arg))
        }
    }
    return ops
}

internal fun YoutubePowerExtractor.applyCipherOps(sig: String, ops: List<YoutubePowerExtractor.CipherOp>): String {
    val chars = sig.toMutableList()
    for (op in ops) {
        when (op) {
            YoutubePowerExtractor.CipherOp.Reverse -> chars.reverse()
            is YoutubePowerExtractor.CipherOp.Splice -> {
                val count = op.count.coerceIn(0, chars.size)
                repeat(count) { if (chars.isNotEmpty()) chars.removeAt(0) }
            }
            is YoutubePowerExtractor.CipherOp.Swap -> {
                if (chars.isNotEmpty()) {
                    val idx = op.index % chars.size
                    val tmp = chars[0]
                    chars[0] = chars[idx]
                    chars[idx] = tmp
                }
            }
        }
    }
    return chars.joinToString("")
}

internal fun YoutubePowerExtractor.extractJsonObjectAfterMarker(text: String, marker: String): String? {
    val markerIdx = text.indexOf(marker)
    if (markerIdx < 0) return null
    val startBrace = text.indexOf('{', markerIdx)
    if (startBrace < 0) return null
    var depth = 0
    var inString = false
    var escape = false
    for (i in startBrace until text.length) {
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
            if (ch == '{') depth++
            else if (ch == '}') {
                depth--
                if (depth == 0) {
                    return text.substring(startBrace, i + 1)
                }
            }
        }
    }
    return null
}

internal fun YoutubePowerExtractor.parseQueryString(query: String): Map<String, String> {
    val map = LinkedHashMap<String, String>()
    query.split("&").forEach { pair ->
        val idx = pair.indexOf('=')
        if (idx > 0) {
            val key = runCatching { URLDecoder.decode(pair.substring(0, idx), "UTF-8") }.getOrDefault("")
            val value = runCatching { URLDecoder.decode(pair.substring(idx + 1), "UTF-8") }.getOrDefault("")
            if (key.isNotBlank()) map[key] = value
        }
    }
    return map
}

internal fun YoutubePowerExtractor.computeQualityTier(width: Int, height: Int): Int {
    val raw = when {
        width > 0 && height > 0 -> minOf(width, height)
        height > 0 -> height
        width > 0 -> width
        else -> 720
    }
    return when {
        raw >= 2100 -> 2160
        raw >= 1400 -> 1440
        raw >= 1050 -> 1080
        raw >= 700 -> 720
        else -> raw
    }
}
