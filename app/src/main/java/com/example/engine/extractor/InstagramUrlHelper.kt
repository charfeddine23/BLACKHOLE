package com.example.engine.extractor

import android.net.Uri
import android.util.Patterns

object InstagramUrlHelper {

    private val POST_PATH_REGEX = Regex(
        """^/(?!share/)(?:[^/]+/)?(reel|reels|p|tv)/([A-Za-z0-9_-]+)/?$""",
        RegexOption.IGNORE_CASE,
    )

    private val SHARE_PATH_REGEX = Regex(
        """^/share/(?:(reel|reels|p|tv)/)?([A-Za-z0-9_-]+)/?$""",
        RegexOption.IGNORE_CASE,
    )

    fun normalizeInstagramUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null

        val withScheme = ensureHttpsSchemeIfInstagramHost(trimmed) ?: trimmed
        val uri = try {
            Uri.parse(withScheme)
        } catch (_: Exception) {
            return null
        }

        val host = uri.host?.lowercase() ?: return null
        if (!host.contains("instagram.com") && !host.contains("instagr.am")) {
            return null
        }

        val cleanPath = uri.path?.trimEnd('/') ?: return null
        // Example: /reel/ABC123XYZ or /p/ABC123XYZ
        if (cleanPath.isEmpty()) return null

        return "https://www.instagram.com$cleanPath/"
    }

    /**
     * Canonicalizes Instagram Reels, Posts, and IGTV URLs (including `/reels/`,
     * `/username/reel/{id}`, and tracking-polluted query strings) into a clean
     * canonical URL such as `https://www.instagram.com/reel/{id}/`.
     */
    fun canonicalizeMediaUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null

        val withScheme = ensureHttpsSchemeIfInstagramHost(trimmed) ?: trimmed
        val uri = try {
            Uri.parse(withScheme)
        } catch (_: Exception) {
            return null
        }

        val host = uri.host?.lowercase() ?: return null
        if (!host.contains("instagram.com") && !host.contains("instagr.am")) {
            return null
        }

        val path = uri.path?.trimEnd('/') ?: return null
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
        val uri = runCatching { Uri.parse(canonical) }.getOrNull() ?: return null
        val path = uri.path?.trimEnd('/') ?: return null
        return POST_PATH_REGEX.matchEntire(path)?.groupValues?.getOrNull(2)
    }

    fun isInstagramUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val withScheme = ensureHttpsSchemeIfInstagramHost(trimmed) ?: trimmed
        val host = runCatching { Uri.parse(withScheme).host?.lowercase() }.getOrNull() ?: return false
        return host.contains("instagram.com") || host.contains("instagr.am")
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
