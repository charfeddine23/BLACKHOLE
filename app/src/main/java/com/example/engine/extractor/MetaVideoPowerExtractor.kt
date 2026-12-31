package com.example.engine.extractor

import android.util.Base64
import com.example.engine.cookies.CookieVaultManager
import com.example.engine.model.ExtractedStream
import com.example.engine.model.PlatformBadge
import com.example.engine.network.ClientSpoofer
import com.example.util.formatQualityLabel
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

internal data class MetaExtractionOutcome(
    val streams: List<ExtractedStream>,
    val authChallenge: Boolean,
    val canonicalUrl: String,
    val targetVideoId: String?,
)

/**
 * Multi-layer Instagram & Facebook extractor:
 * - Instagram: Mobile/Web /api/v1/media/info with X-CSRFToken, Public Polaris GraphQL doc_id,
 *   __a=1&__d=dis, embed captioned pages, data-sjs balanced JSON, video_versions, and DASH MPD muxing.
 * - Facebook: Share redirect canonicalization, single-video plugins/video.php isolation,
 *   mbasic video_redirect/?src extraction, strict target-video-ID anchored JSON scoping,
 *   per-MPD DASH muxing, and partial byte-range URL scrubbing so feed/suggested/partial clips never replace the real video.
 */
internal class MetaVideoPowerExtractor(
    internal val client: OkHttpClient,
    internal val cookieVault: CookieVaultManager?,
) {

    fun extractInstagram(rawUrl: String): MetaExtractionOutcome {
        val rawResolved = resolveRedirects(rawUrl, "https://www.instagram.com/")
        val found = mutableListOf<ExtractedStream>()
        val photoFound = mutableListOf<ExtractedStream>()
        var authChallenge = false
        val shortcodePattern = Regex(
            """(?:instagram\.com|instagr\.am)/(?!share/)(?:[^/]+/)?(?:p|reel|reels|tv)/([A-Za-z0-9_-]+)""",
            RegexOption.IGNORE_CASE,
        )
        val shortcode = shortcodePattern.find(rawResolved)?.groupValues?.getOrNull(1)
            ?: shortcodePattern.find(rawUrl)?.groupValues?.getOrNull(1)
        val canonicalUrl = if (!shortcode.isNullOrBlank()) {
            val isReel = rawResolved.contains("/reel", ignoreCase = true) ||
                rawUrl.contains("/reel", ignoreCase = true)
            if (isReel) "https://www.instagram.com/reel/$shortcode/" else "https://www.instagram.com/p/$shortcode/"
        } else {
            InstagramUrlHelper.canonicalizeMediaUrl(rawResolved)
                ?: InstagramUrlHelper.normalizeInstagramUrl(rawResolved)
                ?: stripInstagramTrackingParams(rawResolved)
        }

        var csrfToken = cookieVault?.getCookieValue("https://www.instagram.com/", "csrftoken")
            .orEmpty()
        var lsdToken = ""

        val mediaId = shortcode?.let(::shortcodeToInstagramMediaId)
        val hasSessionCookie = !cookieVault?.getCookieValue("https://www.instagram.com/", "sessionid").isNullOrBlank()
        val noCookiesClient = client.newBuilder()
            .cookieJar(CookieJar.NO_COOKIES)
            .build()

        fun buildIgApiHeaders(csrf: String, lsd: String, sameOrigin: Boolean = true): Map<String, String> =
            linkedMapOf<String, String>().apply {
                put("Referer", "https://www.instagram.com/")
                put("X-IG-App-ID", "936619743392459")
                put("X-ASBD-ID", "129477")
                put("X-IG-WWW-Claim", "0")
                put("X-CSRFToken", csrf.ifBlank { "missing" })
                put("Accept-Language", "en-US,en;q=0.9")
                if (sameOrigin) {
                    put("Origin", "https://www.instagram.com")
                    put("Sec-Fetch-Site", "same-origin")
                    put("Sec-Fetch-Mode", "cors")
                    put("Sec-Fetch-Dest", "empty")
                }
                if (lsd.isNotBlank()) put("X-FB-LSD", lsd)
            }

        fun extractTokensFromBody(body: String) {
            if (csrfToken.isBlank()) {
                csrfToken = cookieVault?.getCookieValue("https://www.instagram.com/", "csrftoken")
                    ?: Regex(""""csrf_token"\s*:\s*"([^"]+)"""").find(body)?.groupValues?.getOrNull(1)
                    ?: ""
            }
            if (lsdToken.isBlank()) {
                lsdToken = Regex("""\["LSD",\s*\[\],\s*\{"token"\s*:\s*"([^"]+)"""")
                    .find(body)?.groupValues?.getOrNull(1)
                    ?: Regex(""""lsd"\s*:\s*"([^"]+)"""").find(body)?.groupValues?.getOrNull(1)
                    ?: ""
            }
        }

        // Layer 1: Authenticated /api/v1/media/{id}/info/ (run first when session cookie exists)
        if (!mediaId.isNullOrBlank() && hasSessionCookie) {
            val apiEndpoints = listOf(
                "https://i.instagram.com/api/v1/media/$mediaId/info/" to ClientSpoofer.INSTAGRAM_ANDROID_USER_AGENT,
                "https://www.instagram.com/api/v1/media/$mediaId/info/" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
            )
            for ((endpoint, ua) in apiEndpoints) {
                val isMobileApi = endpoint.contains("i.instagram.com", ignoreCase = true)
                val apiHeaders = buildIgApiHeaders(csrfToken, lsdToken, sameOrigin = !isMobileApi)
                val req = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", ua)
                    .header("Accept", "application/json")
                    .apply {
                        if (!isMobileApi) header("X-Requested-With", "XMLHttpRequest")
                        apiHeaders.forEach { (k, v) -> header(k, v) }
                    }
                    .build()

                runCatching {
                    client.newCall(req).execute().use { resp ->
                        val stoppedTarget = resp.header(VideoStreamExtractor.HEADER_REDIRECT_STOPPED).orEmpty()
                        if (resp.code == 401 || resp.code == 403 ||
                            stoppedTarget.contains("/accounts/login", ignoreCase = true)
                        ) {
                            authChallenge = true
                            return@use
                        }
                        if (!resp.isSuccessful) return@use
                        val body = readBoundedBody(resp, 1_500_000L)
                        parseInstagramPayload(
                            rawBody = body,
                            baseUrl = endpoint,
                            fallbackTitle = "Instagram_$shortcode",
                            ua = ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
                            out = found,
                            photosOut = photoFound,
                        )
                    }
                }
                if (found.any { it.resolutionHeight >= 1080 && hasConfirmedAudio(it) }) break
            }
        }

        // Layer 2: Public Embed & Captioned Embed pages (yields direct video_url / images AND seeds csrftoken/lsd)
        if (found.none { hasConfirmedAudio(it) } && !shortcode.isNullOrBlank()) {
            val embedTargets = listOf(
                "https://www.instagram.com/reel/$shortcode/embed/captioned/" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
                "https://www.instagram.com/reel/$shortcode/embed/" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
                "https://www.instagram.com/p/$shortcode/embed/captioned/" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
                "https://www.instagram.com/p/$shortcode/embed/" to ClientSpoofer.ANDROID_CHROME_USER_AGENT,
            )
            for ((target, ua) in embedTargets) {
                val req = Request.Builder()
                    .url(target)
                    .header("User-Agent", ua)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Referer", "https://www.instagram.com/")
                    .header("Sec-Fetch-Dest", "iframe")
                    .header("Sec-Fetch-Mode", "navigate")
                    .build()

                runCatching {
                    client.newCall(req).execute().use { resp ->
                        val finalUrl = resp.request.url.toString()
                        val stoppedTarget = resp.header(VideoStreamExtractor.HEADER_REDIRECT_STOPPED).orEmpty()
                        if (resp.code == 401 || resp.code == 403 ||
                            finalUrl.contains("/accounts/login", ignoreCase = true) ||
                            stoppedTarget.contains("/accounts/login", ignoreCase = true)
                        ) {
                            authChallenge = true
                            return@use
                        }
                        if (!resp.isSuccessful) return@use
                        val body = readBoundedBody(resp, 2_000_000L)
                        if (body.isBlank()) return@use

                        extractTokensFromBody(body)
                        parseInstagramPayload(
                            rawBody = body,
                            baseUrl = finalUrl,
                            fallbackTitle = "Instagram_$shortcode",
                            ua = ua,
                            out = found,
                            photosOut = photoFound,
                        )
                    }
                }
                if (found.any { it.resolutionHeight >= 1080 && hasConfirmedAudio(it) }) break
            }
        }

        // Layer 3: Direct SSR Page + Public GraphQL Endpoints (PolarisPostActionLoadPostQueryQuery & query_hash)
        if (found.none { hasConfirmedAudio(it) } && !shortcode.isNullOrBlank()) {
            // 3a. Read full SSR HTML of canonical post/reel (up to 2 MB so data-sjs scripts are never truncated)
            runCatching {
                val warmReq = Request.Builder()
                    .url(canonicalUrl)
                    .header("User-Agent", ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .build()
                client.newCall(warmReq).execute().use { resp ->
                    val finalUrl = resp.request.url.toString()
                    val stoppedTarget = resp.header(VideoStreamExtractor.HEADER_REDIRECT_STOPPED).orEmpty()
                    if (!finalUrl.contains("/accounts/login", ignoreCase = true) &&
                        !stoppedTarget.contains("/accounts/login", ignoreCase = true) &&
                        resp.isSuccessful
                    ) {
                        val warmHtml = readBoundedBody(resp, 2_000_000L)
                        extractTokensFromBody(warmHtml)
                        if (warmHtml.isNotBlank()) {
                            parseInstagramPayload(
                                rawBody = warmHtml,
                                baseUrl = finalUrl,
                                fallbackTitle = "Instagram_$shortcode",
                                ua = ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
                                out = found,
                                photosOut = photoFound,
                            )
                        }
                    }
                }
            }

            // 3b. Warm anonymous csrftoken/lsd from Instagram root if still missing
            if (found.none { hasConfirmedAudio(it) } && (csrfToken.isBlank() || lsdToken.isBlank())) {
                runCatching {
                    val rootReq = Request.Builder()
                        .url("https://www.instagram.com/")
                        .header("User-Agent", ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .header("Accept-Language", "en-US,en;q=0.9")
                        .build()
                    client.newCall(rootReq).execute().use { resp ->
                        val setCookies = resp.headers("Set-Cookie")
                        if (csrfToken.isBlank()) {
                            for (cookieHeader in setCookies) {
                                val match = Regex("""csrftoken=([^;\s]+)""").find(cookieHeader)
                                if (match != null) {
                                    csrfToken = match.groupValues[1]
                                    break
                                }
                            }
                        }
                        if (resp.isSuccessful) {
                            val rootHtml = readBoundedBody(resp, 400_000L)
                            extractTokensFromBody(rootHtml)
                        }
                    }
                }
            }

            // 3c. Public GraphQL POST queries (fix JSONObject.NULL for nullable GraphQL args)
            if (found.none { hasConfirmedAudio(it) }) {
                val docIds = listOf(
                    "8845758582119845",
                    "10015901848480474",
                    "9496392173716084",
                    "24368985919402291",
                    "27451289061152180",
                )
                val graphqlEndpoints = listOf(
                    "https://www.instagram.com/graphql/query",
                    "https://www.instagram.com/api/graphql",
                )
                val gqlHeaders = buildIgApiHeaders(csrfToken, lsdToken)

                outerGql@ for (docId in docIds) {
                    val variablesJson = JSONObject().apply {
                        put("shortcode", shortcode)
                        put("fetch_comment_count", 0)
                        put("fetch_related_profile_media_count", 0)
                        put("parent_comment_count", 0)
                        put("child_comment_count", 0)
                        put("fetch_like_count", 0)
                        put("fetch_tagged_user_count", JSONObject.NULL)
                        put("fetch_preview_comment_count", 0)
                        put("has_threaded_comments", false)
                        put("hoisted_comment_id", JSONObject.NULL)
                        put("hoisted_reply_id", JSONObject.NULL)
                    }.toString()

                    for (gqlEndpoint in graphqlEndpoints) {
                        val formBuilder = FormBody.Builder()
                            .add("av", "0")
                            .add("__d", "www")
                            .add("__user", "0")
                            .add("__a", "1")
                            .add("__req", "1")
                            .add("fb_api_caller_class", "RelayModern")
                            .add("fb_api_req_friendly_name", "PolarisPostActionLoadPostQueryQuery")
                            .add("variables", variablesJson)
                            .add("server_timestamps", "true")
                            .add("doc_id", docId)
                        if (lsdToken.isNotBlank()) {
                            formBuilder.add("lsd", lsdToken)
                        }

                        val req = Request.Builder()
                            .url(gqlEndpoint)
                            .post(formBuilder.build())
                            .header("User-Agent", ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
                            .header("Accept", "*/*")
                            .header("X-FB-Friendly-Name", "PolarisPostActionLoadPostQueryQuery")
                            .apply {
                                gqlHeaders.forEach { (k, v) -> header(k, v) }
                                if (csrfToken.isNotBlank()) {
                                    header("Cookie", "csrftoken=$csrfToken")
                                }
                            }
                            .build()

                        runCatching {
                            client.newCall(req).execute().use { resp ->
                                if (resp.code == 401 || resp.code == 403) {
                                    authChallenge = true
                                    return@use
                                }
                                if (!resp.isSuccessful) return@use
                                val body = readBoundedBody(resp, 1_500_000L)
                                if (body.contains("login_required") || body.contains("require_login")) {
                                    authChallenge = true
                                }
                                parseInstagramPayload(
                                    rawBody = body,
                                    baseUrl = canonicalUrl,
                                    fallbackTitle = "Instagram_$shortcode",
                                    ua = ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
                                    out = found,
                                    photosOut = photoFound,
                                )
                            }
                        }
                        if (found.any { it.resolutionHeight >= 1080 && hasConfirmedAudio(it) }) break@outerGql
                        if (found.isNotEmpty() || photoFound.isNotEmpty()) break@outerGql
                    }
                }
            }

            // 3d. Public query_hash GraphQL GET fallback for shortcode_media
            if (found.isEmpty() && photoFound.isEmpty()) {
                val queryHashVars = URLEncoder.encode(
                    JSONObject().apply {
                        put("shortcode", shortcode)
                        put("child_comment_count", 0)
                        put("fetch_comment_count", 0)
                        put("parent_comment_count", 0)
                        put("has_threaded_comments", false)
                    }.toString(),
                    "UTF-8",
                )
                val queryHashUrl =
                    "https://www.instagram.com/graphql/query/?query_hash=b3055c01b4b222b8a47dc12b090e4e64&variables=$queryHashVars"
                val gqlHeaders = buildIgApiHeaders(csrfToken, lsdToken)
                val req = Request.Builder()
                    .url(queryHashUrl)
                    .get()
                    .header("User-Agent", ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
                    .header("Accept", "application/json")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .apply { gqlHeaders.forEach { (k, v) -> header(k, v) } }
                    .build()
                runCatching {
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = readBoundedBody(resp, 1_500_000L)
                            parseInstagramPayload(
                                rawBody = body,
                                baseUrl = canonicalUrl,
                                fallbackTitle = "Instagram_$shortcode",
                                ua = ClientSpoofer.CHROME_DESKTOP_USER_AGENT,
                                out = found,
                                photosOut = photoFound,
                            )
                        }
                    }
                }
            }
        }

        // Layer 4 & 5: ?__a=1&__d=dis, public /api/v1/media/{id}/info/, and Direct Crawler/Mobile HTML Pages
        if (found.none { hasConfirmedAudio(it) }) {
            val apiHeaders = buildIgApiHeaders(csrfToken, lsdToken)
            val fallbackTargets = buildList {
                if (!shortcode.isNullOrBlank()) {
                    add("https://www.instagram.com/reel/$shortcode/?__a=1&__d=dis" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
                    add("https://www.instagram.com/p/$shortcode/?__a=1&__d=dis" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
                }
                if (!mediaId.isNullOrBlank() && !hasSessionCookie) {
                    add("https://www.instagram.com/api/v1/media/$mediaId/info/" to ClientSpoofer.CHROME_DESKTOP_USER_AGENT)
                    add("https://i.instagram.com/api/v1/media/$mediaId/info/" to ClientSpoofer.INSTAGRAM_ANDROID_USER_AGENT)
                }
                add(canonicalUrl to ClientSpoofer.ANDROID_CHROME_USER_AGENT)
                add(canonicalUrl to "facebookexternalhit/1.1")
                add(canonicalUrl to "WhatsApp/2.23.20.0 A")
            }.distinctBy { it.first to it.second }

            for ((target, ua) in fallbackTargets) {
                val isJson = target.contains("__a=1") || target.contains("/api/v1/")
                val req = Request.Builder()
                    .url(target)
                    .header("User-Agent", ua)
                    .header(
                        "Accept",
                        if (isJson) "application/json" else "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                    )
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Referer", "https://www.instagram.com/")
                    .apply {
                        if (isJson) {
                            header("X-Requested-With", "XMLHttpRequest")
                            apiHeaders.forEach { (k, v) -> header(k, v) }
                        }
                    }
                    .build()

                val isCrawlerUa = ua.contains("facebookexternalhit", ignoreCase = true) ||
                    ua.contains("WhatsApp", ignoreCase = true)
                val targetClient = if (isCrawlerUa) noCookiesClient else client
                runCatching {
                    targetClient.newCall(req).execute().use { resp ->
                        val finalUrl = resp.request.url.toString()
                        val stoppedTarget = resp.header(VideoStreamExtractor.HEADER_REDIRECT_STOPPED).orEmpty()
                        if (resp.code == 401 || resp.code == 403 ||
                            finalUrl.contains("/accounts/login", ignoreCase = true) ||
                            stoppedTarget.contains("/accounts/login", ignoreCase = true)
                        ) {
                            authChallenge = true
                            return@use
                        }
                        if (!resp.isSuccessful) return@use
                        val body = readBoundedBody(resp, 2_000_000L)
                        if (body.isBlank()) return@use
                        if (body.contains("\"require_login\":true") ||
                            body.contains("\"login_required\"")
                        ) {
                            authChallenge = true
                        }
                        parseInstagramPayload(
                            rawBody = body,
                            baseUrl = finalUrl,
                            fallbackTitle = shortcode?.let { "Instagram_$it" } ?: "Instagram_Media",
                            ua = ua,
                            out = found,
                            photosOut = photoFound,
                        )
                    }
                }
                if (found.any { it.resolutionHeight >= 1080 && hasConfirmedAudio(it) }) break
            }
        }

        // Share any discovered audio track across layers if an earlier layer had video-only candidates
        val globalAudio = found.firstNotNullOfOrNull { it.audioStreamUrl }
        val audioEnriched = if (globalAudio != null) {
            found.map { stream ->
                if (stream.audioStreamUrl == null && !isMetaProgressiveUrl(stream.streamUrl)) {
                    stream.copy(audioStreamUrl = globalAudio)
                } else {
                    stream
                }
            }
        } else {
            found
        }

        val combinedCandidates = when {
            audioEnriched.isNotEmpty() && photoFound.isNotEmpty() -> {
                // Keep video streams primary; append distinct carousel photos when carousel has both media types
                val distinctPhotos = photoFound.filterNot { photo ->
                    audioEnriched.any { v -> v.streamUrl.substringBefore("?") == photo.streamUrl.substringBefore("?") }
                }
                audioEnriched + distinctPhotos
            }
            audioEnriched.isNotEmpty() -> audioEnriched
            else -> photoFound
        }

        val cleanVerified = verifyAndDedupe(combinedCandidates)
        return MetaExtractionOutcome(
            streams = cleanVerified,
            authChallenge = authChallenge && cleanVerified.isEmpty(),
            canonicalUrl = canonicalUrl,
            targetVideoId = shortcode,
        )
    }

    internal fun readBoundedBody(resp: okhttp3.Response, maxBytes: Long): String {
        val body = resp.body ?: return ""
        return runCatching {
            val source = body.source()
            source.request(maxBytes)
            val snap = source.buffer.clone()
            snap.readUtf8(minOf(snap.size, maxBytes))
        }.getOrDefault("")
    }

    companion object {
        fun decodeMetaEfgTag(url: String): String? {
            val httpUrl = url.toHttpUrlOrNull() ?: return null
            val efg = httpUrl.queryParameter("efg")?.takeIf { it.isNotBlank() } ?: return null
            val flagsList = listOf(
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
                Base64.URL_SAFE or Base64.NO_WRAP,
                Base64.DEFAULT,
            )
            for (flags in flagsList) {
                val decoded = runCatching {
                    String(Base64.decode(efg, flags), StandardCharsets.UTF_8)
                }.getOrNull()
                if (!decoded.isNullOrBlank() && (decoded.contains("{") || decoded.contains("vencode"))) {
                    return decoded.lowercase()
                }
            }
            return null
        }

        fun isMetaAudioOnlyUrl(url: String): Boolean {
            val lower = url.lowercase()
            val pathOnly = lower.substringBefore("?")
            if (pathOnly.endsWith(".m4a") ||
                pathOnly.endsWith(".aac") ||
                lower.contains("mime=audio") ||
                lower.contains("mime_type=audio") ||
                lower.contains("audio_mp4")
            ) {
                return true
            }
            val efg = decodeMetaEfgTag(url) ?: return false
            val hasAudioMarker = efg.contains("audio") ||
                efg.contains("heaac") ||
                efg.contains("mp4a") ||
                efg.contains("aac_") ||
                efg.contains("opus")
            val hasVideoMarker = efg.contains("h264") ||
                efg.contains("avc") ||
                efg.contains("vp9") ||
                efg.contains("vp09") ||
                efg.contains("hevc") ||
                efg.contains("av01") ||
                efg.contains("720p") ||
                efg.contains("1080p") ||
                efg.contains("480p") ||
                efg.contains("360p")
            return hasAudioMarker && !hasVideoMarker
        }

        fun isMetaProgressiveUrl(url: String): Boolean {
            val efg = decodeMetaEfgTag(url) ?: return false
            return efg.contains("progressive") && !isMetaAudioOnlyUrl(url)
        }

        fun isMetaVideoOnlyDashUrl(url: String): Boolean {
            if (isMetaAudioOnlyUrl(url)) return false
            val lower = url.lowercase()
            if (lower.contains("mime=video")) return true
            val efg = decodeMetaEfgTag(url) ?: return false
            if (efg.contains("progressive")) return false
            return efg.contains("dash") ||
                efg.contains("xpv_") ||
                efg.contains("sve_") ||
                efg.contains("vp9") ||
                efg.contains("vp09") ||
                efg.contains("av01") ||
                efg.contains("hevc") ||
                efg.contains("vencode")
        }

        fun isAvcH264MetaUrl(url: String): Boolean {
            val efg = decodeMetaEfgTag(url) ?: return true
            return !efg.contains("vp9") &&
                !efg.contains("vp09") &&
                !efg.contains("av01") &&
                !efg.contains("hev1") &&
                !efg.contains("hvc1")
        }
    }
}
