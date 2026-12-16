package com.example.engine.extractor

import android.util.Patterns

object InstagramUrlHelper {

    private val POST_PATH_REGEX = Regex(
        """^/(?!share/)(?:[^/]+/)?(reel|reels|p|tv)/([A-Za-z0-9_-]+)(?:/(?:embed(?:/captioned)?)?)?/?$""",
        RegexOption.IGNORE_CASE,
    )

    private val SHARE_PATH_REGEX = Regex(
        """^/share/(?:(reel|reels|p|tv)/)?([A-Za-z0-9_-]+)/?$""",
        RegexOption.IGNORE_CASE,
    )

    private val STORY_PATH_REGEX = Regex(
        """^/stories/([^/]+)/(\d+)/?$""",
        RegexOption.IGNORE_CASE,
    )

    private val SCHEME_HOST_PATH_REGEX = Regex(
        """^https?://([^/?#]+)(/[^?#]*)?""",
        RegexOption.IGNORE_CASE,
    )

    private fun parseHostAndPath(url: String): Pair<String, String>? {
        val match = SCHEME_HOST_PATH_REGEX.find(url.trim()) ?: return null
        val host = match.groupValues[1].substringAfter('@').substringBefore(':').lowercase()
        val path = match.groupValues[2].ifEmpty { "/" }
        return if (host.isNotBlank()) host to path else null
    }

    fun normalizeInstagramUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null

        val withScheme = ensureHttpsSchemeIfInstagramHost(trimmed) ?: trimmed
        val (host, rawPath) = parseHostAndPath(withScheme) ?: return null
        if (!host.contains("instagram.com") && !host.contains("instagr.am")) {
            return null
        }

        val cleanPath = rawPath.trimEnd('/')
        if (cleanPath.isEmpty()) return null

        val schemeHost = if (host.contains("instagr.am")) "https://instagr.am" else "https://www.instagram.com"
        return "$schemeHost$cleanPath/"
    }

    /**
     * Canonicalizes Instagram Reels, Posts, Stories, Share links, and IGTV URLs
     * (including `/reels/`, `/username/reel/{id}`, `/embed/`, and tracking-polluted query strings)
     * into a clean canonical URL such as `https://www.instagram.com/reel/{id}/`.
     */
    fun canonicalizeMediaUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null

        val withScheme = ensureHttpsSchemeIfInstagramHost(trimmed) ?: trimmed
        val (host, rawPath) = parseHostAndPath(withScheme) ?: return null
        if (!host.contains("instagram.com") && !host.contains("instagr.am")) {
            return null
        }

        val path = rawPath.trimEnd('/')
        if (path.isEmpty()) return null

        val shareMatch = SHARE_PATH_REGEX.matchEntire(path)
        if (shareMatch != null) {
            val kind = shareMatch.groupValues[1].lowercase().let { if (it == "reels") "reel" else it }
            val token = shareMatch.groupValues[2]
            return if (kind.isNotBlank()) {
                "https://www.instagram.com/share/$kind/$token/"
            } else {
                "https://www.instagram.com/share/$token/"
            }
        }

        val postMatch = POST_PATH_REGEX.matchEntire(path)
        if (postMatch != null) {
            val rawKind = postMatch.groupValues[1].lowercase()
            val canonicalKind = if (rawKind == "reels") "reel" else rawKind
            val shortcode = postMatch.groupValues[2]
            return "https://www.instagram.com/$canonicalKind/$shortcode/"
        }

        val storyMatch = STORY_PATH_REGEX.matchEntire(path)
        if (storyMatch != null) {
            val user = storyMatch.groupValues[1]
            val storyId = storyMatch.groupValues[2]
            return "https://www.instagram.com/stories/$user/$storyId/"
        }

        if (host.contains("instagr.am")) {
            return "https://instagr.am$path/"
        }

        return "https://www.instagram.com$path/"
    }

    /**
     * Extracts the first Instagram URL from shared text (Intent.ACTION_SEND or clipboard)
     * and strips tracking/session query parameters.
     */
    fun extractAndNormalizeFromText(rawText: String): String? {
        val text = rawText.trim()
        if (text.isEmpty()) return null

        normalizeInstagramUrl(text)?.let {
            return canonicalizeMediaUrl(it) ?: it
        }

        val matcher = Patterns.WEB_URL.matcher(text)
        while (matcher.find()) {
            val token = matcher.group()?.trim()?.trimEnd('.', ',', ')', ']') ?: continue
            val candidate = if (token.startsWith("http://", ignoreCase = true) ||
                token.startsWith("https://", ignoreCase = true)
            ) {
                token
            } else {
                "https://$token"
            }
            if (isInstagramUrl(candidate)) {
                return canonicalizeMediaUrl(candidate) ?: normalizeInstagramUrl(candidate)
            }
        }
        return null
    }

    fun extractShortcode(rawUrl: String): String? {
        val canonical = canonicalizeMediaUrl(rawUrl) ?: return null
        val (_, rawPath) = parseHostAndPath(canonical) ?: return null
        val path = rawPath.trimEnd('/')
        return POST_PATH_REGEX.matchEntire(path)?.groupValues?.getOrNull(2)
    }

    fun isInstagramMediaUrl(rawUrl: String): Boolean {
        val canonical = canonicalizeMediaUrl(rawUrl) ?: return false
        val (host, rawPath) = parseHostAndPath(canonical) ?: return false
        val path = rawPath.trimEnd('/')
        if (path.isBlank()) return false
        if (host.contains("instagr.am")) return true
        return POST_PATH_REGEX.matches(path) ||
            SHARE_PATH_REGEX.matches(path) ||
            STORY_PATH_REGEX.matches(path)
    }

    fun isInstagramUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val withScheme = ensureHttpsSchemeIfInstagramHost(trimmed) ?: trimmed
        val (host, _) = parseHostAndPath(withScheme) ?: return false
        return host.contains("instagram.com") || host.contains("instagr.am")
    }

    /**
     * Extracts a resolved canonical post/reel URL from an HTTP 200 HTML response
     * returned by Instagram `/share/...` or `instagr.am/...` redirect wrapper pages.
     */
    fun extractCanonicalMediaUrlFromHtml(html: String): String? {
        if (html.isBlank()) return null
        val unescaped = html
            .replace("\\\\/", "/")
            .replace("\\/", "/")
            .replace("\\u0026", "&", ignoreCase = true)
            .replace("\\u002f", "/", ignoreCase = true)
            .replace("&amp;", "&", ignoreCase = true)

        val metaPatterns = listOf(
            Regex("""(?:property|name)=["'](?:og:url|twitter:url|al:ios:url|al:android:url)["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""content=["']([^"']+)["'][^>]+(?:property|name)=["'](?:og:url|twitter:url|al:ios:url|al:android:url)["']""", RegexOption.IGNORE_CASE),
            Regex("""rel=["']canonical["'][^>]+href=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""href=["']([^"']+)["'][^>]+rel=["']canonical["']""", RegexOption.IGNORE_CASE),
            Regex(""""(?:canonical_url|permalink|share_url|redirect_uri)"\s*:\s*"(https?://[^"]+)"""", RegexOption.IGNORE_CASE),
            Regex("""(https?://(?:www\.|m\.)?instagram\.com/(?!share/)(?:[^/"'\s<>]+/)?(?:reel|reels|p|tv)/[A-Za-z0-9_-]+/?)""", RegexOption.IGNORE_CASE),
        )
        for (regex in metaPatterns) {
            regex.findAll(unescaped).forEach { match ->
                val raw = match.groupValues.getOrNull(1)?.trim().orEmpty()
                if (raw.isBlank() ||
                    raw.contains("/accounts/login", ignoreCase = true) ||
                    raw.contains("/share/", ignoreCase = true)
                ) {
                    return@forEach
                }
                val shortcode = extractShortcode(raw)
                if (!shortcode.isNullOrBlank()) {
                    return canonicalizeMediaUrl(raw) ?: raw
                }
            }
        }
        return null
    }

    private fun ensureHttpsSchemeIfInstagramHost(input: String): String? {
        if (input.startsWith("http://", ignoreCase = true) ||
            input.startsWith("https://", ignoreCase = true)
        ) {
            return input
        }
        val lower = input.lowercase()
        return if (lower.startsWith("instagram.com/") ||
            lower.startsWith("www.instagram.com/") ||
            lower.startsWith("m.instagram.com/") ||
            lower.startsWith("instagr.am/")
        ) {
            "https://$input"
        } else {
            null
        }
    }
}
