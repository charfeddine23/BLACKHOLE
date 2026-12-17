package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BrowserBookmark(
    val url: String,
    val title: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class BrowserHistoryEntry(
    val url: String,
    val title: String,
    val visitedAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class BrowserPinnedSite(
    val id: String,
    val label: String,
    val url: String,
    val glyph: String,
    val colorStartHex: Long,
    val colorEndHex: Long,
    val isPlayIcon: Boolean = false,
    val logoPath: String? = null,
)

@Serializable
data class BrowserDownloadRecord(
    val id: String,
    val fileName: String,
    val url: String,
    val host: String,
    val mimeType: String = "",
    val statusLabel: String = "Completed",
    val sizeBytes: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val isVaultProtected: Boolean = false,
)

enum class OmniboxSuggestionSource {
    BOOKMARK,
    HISTORY,
    SEARCH,
}

data class OmniboxSuggestion(
    val title: String,
    val url: String,
    val source: OmniboxSuggestionSource,
)

enum class BrowserSearchEngine(
    val label: String,
    val searchTemplate: String,
) {
    GOOGLE("Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
    BRAVE("Brave", "https://search.brave.com/search?q="),
    BING("Bing", "https://www.bing.com/search?q="),
}

object BrowserOmniboxUrlResolver {
    const val HOME_URL = "about:home"
    private val BARE_HOST_PATTERN = Regex(
        pattern = """^(localhost|[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)+)(:\d{1,5})?([/?#].*)?$""",
        option = RegexOption.IGNORE_CASE,
    )

    fun resolveInputToUrl(
        raw: String,
        engine: BrowserSearchEngine,
    ): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.equals(HOME_URL, ignoreCase = true)) {
            return HOME_URL
        }
        if (trimmed.startsWith("http://", ignoreCase = true)) {
            val rest = trimmed.substring(7).trimStart('/')
            return if (rest.isNotEmpty()) "http://$rest" else HOME_URL
        }
        if (trimmed.startsWith("https://", ignoreCase = true)) {
            val rest = trimmed.substring(8).trimStart('/')
            return if (rest.isNotEmpty()) "https://$rest" else HOME_URL
        }
        if (!trimmed.contains(' ') && BARE_HOST_PATTERN.matches(trimmed)) {
            val scheme = if (trimmed.startsWith("localhost", ignoreCase = true)) "http://" else "https://"
            return "$scheme$trimmed"
        }
        val encoded = java.net.URLEncoder.encode(trimmed, Charsets.UTF_8.name())
            .replace("+", "%20")
        return "${engine.searchTemplate}$encoded"
    }
}

enum class BrowserProfile(
    val prefsName: String,
    val secureVaultName: String,
    val backupVaultFileName: String,
    val legacyCookiesFileName: String,
) {
    STANDARD(
        prefsName = "blackhole_browser_prefs",
        secureVaultName = "blackhole_secure_vault",
        backupVaultFileName = "blackhole_eternal_vault.enc",
        legacyCookiesFileName = "blackhole_cookies_vault.json",
    ),
    VAULT(
        prefsName = "vault_private_browser_prefs",
        secureVaultName = "vault_browser_secure_vault",
        backupVaultFileName = "vault_browser_eternal_vault.enc",
        legacyCookiesFileName = "vault_browser_cookies_vault.json",
    ),
}

class BrowserPreferencesStore private constructor(
    context: Context,
    val profile: BrowserProfile = BrowserProfile.STANDARD,
) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(profile.prefsName, Context.MODE_PRIVATE)
    private val stateLock = Any()

    private val json = Json { ignoreUnknownKeys = true }

    private val _bookmarks = MutableStateFlow(loadBookmarks())
    val bookmarks: StateFlow<List<BrowserBookmark>> = _bookmarks.asStateFlow()

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<BrowserHistoryEntry>> = _history.asStateFlow()

    private val _adBlockEnabled = MutableStateFlow(prefs.getBoolean(KEY_AD_BLOCK_ENABLED, true))
    val adBlockEnabled: StateFlow<Boolean> = _adBlockEnabled.asStateFlow()

    private val _searchEngine = MutableStateFlow(loadSearchEngine())
    val searchEngine: StateFlow<BrowserSearchEngine> = _searchEngine.asStateFlow()

    private val _pinnedSites = MutableStateFlow(loadPinnedSites())
    val pinnedSites: StateFlow<List<BrowserPinnedSite>> = _pinnedSites.asStateFlow()

    private val _bottomAddressBar = MutableStateFlow(prefs.getBoolean(KEY_BOTTOM_ADDRESS_BAR, false))
    val bottomAddressBar: StateFlow<Boolean> = _bottomAddressBar.asStateFlow()

    private val _forceDarkWeb = MutableStateFlow(prefs.getBoolean(KEY_FORCE_DARK_WEB, false))
    val forceDarkWeb: StateFlow<Boolean> = _forceDarkWeb.asStateFlow()

    private val _browserDownloads = MutableStateFlow(loadDownloads())
    val browserDownloads: StateFlow<List<BrowserDownloadRecord>> = _browserDownloads.asStateFlow()

    private val _hasAcceptedOnboarding = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDING_ACCEPTED, false))
    val hasAcceptedOnboarding: StateFlow<Boolean> = _hasAcceptedOnboarding.asStateFlow()

    private val _heroBannerDismissed = MutableStateFlow(prefs.getBoolean(KEY_HERO_BANNER_DISMISSED, false))
    val heroBannerDismissed: StateFlow<Boolean> = _heroBannerDismissed.asStateFlow()

    fun acceptOnboarding() = synchronized(stateLock) {
        _hasAcceptedOnboarding.value = true
        prefs.edit().putBoolean(KEY_ONBOARDING_ACCEPTED, true).apply()
    }

    fun setHeroBannerDismissed(dismissed: Boolean) = synchronized(stateLock) {
        _heroBannerDismissed.value = dismissed
        prefs.edit().putBoolean(KEY_HERO_BANNER_DISMISSED, dismissed).apply()
    }

    fun isBookmarked(url: String): Boolean {
        val normalized = url.trimEnd('/')
        return _bookmarks.value.any { it.url.trimEnd('/').equals(normalized, ignoreCase = true) }
    }

    fun toggleBookmark(url: String, title: String): Boolean = synchronized(stateLock) {
        if (!url.startsWith("http", ignoreCase = true)) return@synchronized false
        val normalized = url.trimEnd('/')
        val current = _bookmarks.value
        val existingIdx = current.indexOfFirst { it.url.trimEnd('/').equals(normalized, ignoreCase = true) }
        val added: Boolean
        val updated = if (existingIdx >= 0) {
            added = false
            current.toMutableList().apply { removeAt(existingIdx) }
        } else {
            added = true
            listOf(BrowserBookmark(url = url, title = title.ifBlank { url })) + current
        }
        _bookmarks.value = updated
        prefs.edit().putString(KEY_BOOKMARKS_JSON, json.encodeToString(updated)).apply()
        added
    }

    fun removeBookmark(url: String) = synchronized(stateLock) {
        val updated = _bookmarks.value.filterNot { it.url.equals(url, ignoreCase = true) }
        _bookmarks.value = updated
        prefs.edit().putString(KEY_BOOKMARKS_JSON, json.encodeToString(updated)).apply()
    }

    fun recordHistory(url: String, title: String) = synchronized(stateLock) {
        if (!url.startsWith("http", ignoreCase = true)) return@synchronized
        val filtered = _history.value.filterNot { it.url.equals(url, ignoreCase = true) }
        val updated = (listOf(BrowserHistoryEntry(url = url, title = title.ifBlank { url })) + filtered)
            .take(MAX_HISTORY_ITEMS)
        _history.value = updated
        prefs.edit().putString(KEY_HISTORY_JSON, json.encodeToString(updated)).apply()
    }

    fun removeHistoryEntry(url: String) = synchronized(stateLock) {
        val updated = _history.value.filterNot { it.url.equals(url, ignoreCase = true) }
        _history.value = updated
        prefs.edit().putString(KEY_HISTORY_JSON, json.encodeToString(updated)).apply()
    }

    fun clearHistory() = synchronized(stateLock) {
        _history.value = emptyList()
        prefs.edit().remove(KEY_HISTORY_JSON).apply()
    }

    fun setAdBlockEnabled(enabled: Boolean) = synchronized(stateLock) {
        _adBlockEnabled.value = enabled
        prefs.edit().putBoolean(KEY_AD_BLOCK_ENABLED, enabled).apply()
    }

    fun setSearchEngine(engine: BrowserSearchEngine) = synchronized(stateLock) {
        _searchEngine.value = engine
        prefs.edit().putString(KEY_SEARCH_ENGINE, engine.name).apply()
    }

    fun cycleSearchEngine(): BrowserSearchEngine = synchronized(stateLock) {
        val entries = BrowserSearchEngine.entries
        val next = entries[(entries.indexOf(_searchEngine.value) + 1) % entries.size]
        setSearchEngine(next)
        next
    }

    fun setBottomAddressBar(enabled: Boolean) = synchronized(stateLock) {
        _bottomAddressBar.value = enabled
        prefs.edit().putBoolean(KEY_BOTTOM_ADDRESS_BAR, enabled).apply()
    }

    fun setForceDarkWeb(enabled: Boolean) = synchronized(stateLock) {
        _forceDarkWeb.value = enabled
        prefs.edit().putBoolean(KEY_FORCE_DARK_WEB, enabled).apply()
    }

    fun recordBrowserDownload(
        fileName: String,
        url: String,
        mimeType: String = "",
        statusLabel: String = "Download started",
        sizeBytes: Long = 0L,
        isVaultProtected: Boolean = false,
    ): BrowserDownloadRecord = synchronized(stateLock) {
        val host = url.substringAfter("://", "")
            .substringBefore("/")
            .removePrefix("www.")
            .ifBlank { "web" }
        val entry = BrowserDownloadRecord(
            id = "dl_${System.nanoTime()}",
            fileName = fileName.ifBlank { "download" },
            url = url,
            host = host,
            mimeType = mimeType,
            statusLabel = statusLabel,
            sizeBytes = sizeBytes,
            isVaultProtected = isVaultProtected,
        )
        val updated = (listOf(entry) + _browserDownloads.value).take(MAX_DOWNLOAD_ITEMS)
        _browserDownloads.value = updated
        prefs.edit().putString(KEY_DOWNLOADS_JSON, json.encodeToString(updated)).apply()
        entry
    }

    fun removeBrowserDownload(id: String) = synchronized(stateLock) {
        val updated = _browserDownloads.value.filterNot { it.id == id }
        _browserDownloads.value = updated
        prefs.edit().putString(KEY_DOWNLOADS_JSON, json.encodeToString(updated)).apply()
    }

    fun clearBrowserDownloads() = synchronized(stateLock) {
        _browserDownloads.value = emptyList()
        prefs.edit().remove(KEY_DOWNLOADS_JSON).apply()
    }

    fun getOmniboxSuggestions(
        query: String,
        engine: BrowserSearchEngine = _searchEngine.value,
        includeHistory: Boolean = true,
        limit: Int = 6,
    ): List<OmniboxSuggestion> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val seenUrls = HashSet<String>()
        val results = ArrayList<OmniboxSuggestion>(limit)

        fun push(title: String, url: String, source: OmniboxSuggestionSource) {
            if (results.size >= limit) return
            val key = url.trim().trimEnd('/').lowercase()
            if (seenUrls.add(key)) {
                results.add(OmniboxSuggestion(title = title.ifBlank { url }, url = url, source = source))
            }
        }

        _bookmarks.value.forEach { bm ->
            if (bm.title.contains(trimmed, ignoreCase = true) ||
                bm.url.contains(trimmed, ignoreCase = true)
            ) {
                push(bm.title, bm.url, OmniboxSuggestionSource.BOOKMARK)
            }
        }

        if (includeHistory) {
            _history.value.forEach { hist ->
                if (hist.title.contains(trimmed, ignoreCase = true) ||
                    hist.url.contains(trimmed, ignoreCase = true)
                ) {
                    push(hist.title, hist.url, OmniboxSuggestionSource.HISTORY)
                }
            }
        }

        if (results.size < limit) {
            val encoded = android.net.Uri.encode(trimmed)
            results.add(
                OmniboxSuggestion(
                    title = "Search ${engine.label} for \"$trimmed\"",
                    url = "${engine.searchTemplate}$encoded",
                    source = OmniboxSuggestionSource.SEARCH,
                ),
            )
        }
        return results.take(limit)
    }

    fun isPinnedSite(url: String): Boolean {
        val normalized = url.trim().trimEnd('/')
        return _pinnedSites.value.any { it.url.trim().trimEnd('/').equals(normalized, ignoreCase = true) }
    }

    fun addPinnedSite(
        label: String,
        rawUrl: String,
        logoPath: String? = null,
    ): BrowserPinnedSite? = synchronized(stateLock) {
        val normalizedUrl = normalizePinnedUrl(rawUrl) ?: return@synchronized null
        val cleanLabel = label.trim().ifBlank { deriveShortLabelFromUrl(normalizedUrl) }
        val palette = PINNED_ACCENT_PALETTES[
            kotlin.math.abs((cleanLabel + normalizedUrl).hashCode()) % PINNED_ACCENT_PALETTES.size
        ]
        val resolvedLogoPath = logoPath?.takeIf { it.isNotBlank() }
            ?: SiteLogoFetcher.getCachedLogoFile(appContext, normalizedUrl)?.absolutePath
        val entry = BrowserPinnedSite(
            id = "site_${System.nanoTime()}",
            label = cleanLabel.take(24),
            url = normalizedUrl,
            glyph = deriveGlyph(cleanLabel),
            colorStartHex = palette.first,
            colorEndHex = palette.second,
            isPlayIcon = false,
            logoPath = resolvedLogoPath,
        )
        val updated = _pinnedSites.value + entry
        savePinnedSites(updated)
        entry
    }

    fun updatePinnedSite(
        id: String,
        label: String,
        rawUrl: String,
        logoPath: String? = null,
    ): Boolean = synchronized(stateLock) {
        val normalizedUrl = normalizePinnedUrl(rawUrl) ?: return@synchronized false
        val cleanLabel = label.trim().ifBlank { deriveShortLabelFromUrl(normalizedUrl) }
        val current = _pinnedSites.value
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return@synchronized false
        val existing = current[index]
        val urlChanged = !existing.url.trimEnd('/').equals(normalizedUrl.trimEnd('/'), ignoreCase = true)
        val resolvedLogoPath = when {
            !logoPath.isNullOrBlank() -> logoPath
            urlChanged -> SiteLogoFetcher.getCachedLogoFile(appContext, normalizedUrl)?.absolutePath
            else -> existing.logoPath ?: SiteLogoFetcher.getCachedLogoFile(appContext, normalizedUrl)?.absolutePath
        }
        val updated = current.toMutableList().apply {
            set(
                index,
                existing.copy(
                    label = cleanLabel.take(24),
                    url = normalizedUrl,
                    glyph = if (existing.isPlayIcon && cleanLabel.equals(existing.label, ignoreCase = true)) {
                        existing.glyph
                    } else {
                        deriveGlyph(cleanLabel)
                    },
                    isPlayIcon = existing.isPlayIcon && cleanLabel.equals(existing.label, ignoreCase = true),
                    logoPath = resolvedLogoPath,
                ),
            )
        }
        savePinnedSites(updated)
        true
    }

    fun updatePinnedSiteLogo(id: String, logoPath: String): Boolean = synchronized(stateLock) {
        val current = _pinnedSites.value
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return@synchronized false
        val existing = current[index]
        if (existing.logoPath == logoPath) return@synchronized true
        val updated = current.toMutableList().apply {
            set(index, existing.copy(logoPath = logoPath))
        }
        savePinnedSites(updated)
        true
    }

    fun deletePinnedSite(id: String): Boolean = synchronized(stateLock) {
        val current = _pinnedSites.value
        val updated = current.filterNot { it.id == id }
        if (updated.size == current.size) return@synchronized false
        savePinnedSites(updated)
        true
    }

    private fun defaultPinnedSitesForProfile(): List<BrowserPinnedSite> {
        return if (profile == BrowserProfile.VAULT) {
            DEFAULT_VAULT_PINNED_SITES
        } else {
            DEFAULT_PINNED_SITES
        }
    }

    fun resetPinnedSitesToDefault() = synchronized(stateLock) {
        savePinnedSites(defaultPinnedSitesForProfile())
    }

    private fun savePinnedSites(list: List<BrowserPinnedSite>) {
        _pinnedSites.value = list
        prefs.edit().putString(KEY_PINNED_SITES_JSON, json.encodeToString(list)).apply()
    }

    private fun loadPinnedSites(): List<BrowserPinnedSite> {
        val defaults = defaultPinnedSitesForProfile()
        if (!prefs.contains(KEY_PINNED_SITES_JSON)) {
            return defaults
        }
        val raw = prefs.getString(KEY_PINNED_SITES_JSON, null) ?: return defaults
        return runCatching { json.decodeFromString<List<BrowserPinnedSite>>(raw) }
            .getOrDefault(defaults)
    }

    private fun loadBookmarks(): List<BrowserBookmark> {
        val raw = prefs.getString(KEY_BOOKMARKS_JSON, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<BrowserBookmark>>(raw) }.getOrDefault(emptyList())
    }

    private fun loadHistory(): List<BrowserHistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY_JSON, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<BrowserHistoryEntry>>(raw) }.getOrDefault(emptyList())
    }

    private fun loadDownloads(): List<BrowserDownloadRecord> {
        val raw = prefs.getString(KEY_DOWNLOADS_JSON, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<BrowserDownloadRecord>>(raw) }.getOrDefault(emptyList())
    }

    private fun loadSearchEngine(): BrowserSearchEngine {
        val raw = prefs.getString(KEY_SEARCH_ENGINE, null)
        return entriesOrDefault(raw)
    }

    private fun entriesOrDefault(raw: String?): BrowserSearchEngine {
        val fallback = if (profile == BrowserProfile.VAULT) {
            BrowserSearchEngine.DUCKDUCKGO
        } else {
            BrowserSearchEngine.GOOGLE
        }
        return BrowserSearchEngine.entries.firstOrNull { it.name == raw } ?: fallback
    }

    private fun normalizePinnedUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return withScheme.takeIf { it.contains(".") }
    }

    private fun deriveShortLabelFromUrl(url: String): String {
        return url.substringAfter("://")
            .substringBefore("/")
            .removePrefix("www.")
            .removePrefix("m.")
            .substringBefore(".")
            .replaceFirstChar { it.uppercaseChar() }
            .ifBlank { "Site" }
    }

    private fun deriveGlyph(label: String): String {
        val clean = label.trim()
        if (clean.isEmpty()) return "W"
        val words = clean.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        return if (words.size >= 2) {
            "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
        } else {
            clean.take(2).replaceFirstChar { it.uppercaseChar() }
        }
    }

    companion object {
        private const val KEY_BOOKMARKS_JSON = "KEY_BOOKMARKS_JSON"
        private const val KEY_HISTORY_JSON = "KEY_HISTORY_JSON"
        private const val KEY_AD_BLOCK_ENABLED = "KEY_AD_BLOCK_ENABLED"
        private const val KEY_SEARCH_ENGINE = "KEY_SEARCH_ENGINE"
        private const val KEY_PINNED_SITES_JSON = "KEY_PINNED_SITES_JSON"
        private const val KEY_BOTTOM_ADDRESS_BAR = "KEY_BOTTOM_ADDRESS_BAR"
        private const val KEY_FORCE_DARK_WEB = "KEY_FORCE_DARK_WEB"
        private const val KEY_DOWNLOADS_JSON = "KEY_DOWNLOADS_JSON"
        private const val KEY_ONBOARDING_ACCEPTED = "KEY_ONBOARDING_ACCEPTED"
        private const val KEY_HERO_BANNER_DISMISSED = "KEY_HERO_BANNER_DISMISSED"
        private const val MAX_HISTORY_ITEMS = 150
        private const val MAX_DOWNLOAD_ITEMS = 100

        private val PINNED_ACCENT_PALETTES = listOf(
            0xFF0EA5E9L to 0xFF0369A1L,
            0xFF8B5CF6L to 0xFF6D28D9L,
            0xFF10B981L to 0xFF047857L,
            0xFFF43F5EL to 0xFFBE123CL,
            0xFFF59E0BL to 0xFFD97706L,
            0xFF3B82F6L to 0xFF1D4ED8L,
        )

        val DEFAULT_PINNED_SITES: List<BrowserPinnedSite> = listOf(
            BrowserPinnedSite("default_google", "Google", "https://www.google.com/", "G", 0xFF4285F4L, 0xFF1A73E8L),
            BrowserPinnedSite("default_wiki", "Wikipedia", "https://en.wikipedia.org/", "W", 0xFF2B2D33L, 0xFF14161AL),
            BrowserPinnedSite("default_amazon", "Amazon", "https://www.amazon.com/", "a", 0xFF232F3EL, 0xFF131921L),
            BrowserPinnedSite("default_fb", "Facebook", "https://m.facebook.com/", "f", 0xFF1877F2L, 0xFF0E5AD6L),
            BrowserPinnedSite("default_x", "X", "https://x.com/", "X", 0xFF0C0D10L, 0xFF040507L),
            BrowserPinnedSite("default_yt", "YouTube", "https://m.youtube.com/", "YT", 0xFFFF0033L, 0xFFD50026L, isPlayIcon = true),
            BrowserPinnedSite("default_weather", "Weather", "https://www.accuweather.com/", "W", 0xFFF05514L, 0xFFD94300L),
            BrowserPinnedSite("default_ig", "Instagram", "https://www.instagram.com/", "IG", 0xFFF58529L, 0xFF8134AFL),
            BrowserPinnedSite("default_tt", "TikTok", "https://www.tiktok.com/", "TT", 0xFF14161AL, 0xFF08090BL),
            BrowserPinnedSite("default_reddit", "Reddit", "https://www.reddit.com/", "R", 0xFFFF4500L, 0xFFD93800L),
            BrowserPinnedSite("default_vimeo", "Vimeo", "https://vimeo.com/", "v", 0xFF1AB7EAL, 0xFF0F94C2L),
            BrowserPinnedSite("default_twitch", "Twitch", "https://m.twitch.tv/", "Tw", 0xFF9146FFL, 0xFF6B28D9L),
        )

        val DEFAULT_VAULT_PINNED_SITES: List<BrowserPinnedSite> = listOf(
            BrowserPinnedSite("vault_ddg", "DuckDuckGo", "https://duckduckgo.com/", "D", 0xFFDE5833L, 0xFFB83E1BL),
            BrowserPinnedSite("vault_wiki", "Wikipedia", "https://en.wikipedia.org/", "W", 0xFF2B2D33L, 0xFF14161AL),
            BrowserPinnedSite("vault_yt", "YouTube", "https://m.youtube.com/", "YT", 0xFFFF0033L, 0xFFD50026L, isPlayIcon = true),
            BrowserPinnedSite("vault_ig", "Instagram", "https://www.instagram.com/", "IG", 0xFFF58529L, 0xFF8134AFL),
            BrowserPinnedSite("vault_tt", "TikTok", "https://www.tiktok.com/", "TT", 0xFF14161AL, 0xFF08090BL),
            BrowserPinnedSite("vault_x", "X", "https://x.com/", "X", 0xFF0C0D10L, 0xFF040507L),
            BrowserPinnedSite("vault_fb", "Facebook", "https://m.facebook.com/", "f", 0xFF1877F2L, 0xFF0E5AD6L),
            BrowserPinnedSite("vault_reddit", "Reddit", "https://www.reddit.com/", "R", 0xFFFF4500L, 0xFFD93800L),
            BrowserPinnedSite("vault_vimeo", "Vimeo", "https://vimeo.com/", "v", 0xFF1AB7EAL, 0xFF0F94C2L),
            BrowserPinnedSite("vault_twitch", "Twitch", "https://m.twitch.tv/", "Tw", 0xFF9146FFL, 0xFF6B28D9L),
        )

        private val INSTANCES = java.util.EnumMap<BrowserProfile, BrowserPreferencesStore>(BrowserProfile::class.java)

        fun getInstance(
            context: Context,
            profile: BrowserProfile = BrowserProfile.STANDARD,
        ): BrowserPreferencesStore {
            return INSTANCES[profile] ?: synchronized(this) {
                INSTANCES[profile] ?: BrowserPreferencesStore(
                    context = context.applicationContext,
                    profile = profile,
                ).also { INSTANCES[profile] = it }
            }
        }
    }
}
