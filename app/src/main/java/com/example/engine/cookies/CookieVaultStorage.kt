package com.example.engine.cookies

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.example.data.local.BrowserProfile
import com.pulse.blackhole.data.vault.SessionVaultManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import org.json.JSONArray
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

internal fun CookieVaultManager.parseCookiesText(content: String): List<StoredCookieEntry> {
    val trimmed = content.trim()
    if (trimmed.isBlank()) return emptyList()

    // JSON array export fallback (e.g., EditThisCookie / Cookie-Editor)
    if (trimmed.startsWith("[")) {
        return runCatching {
            val arr = JSONArray(trimmed)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val domain = obj.optString("domain").trim()
                    val name = obj.optString("name").trim()
                    val value = obj.optString("value")
                    if (domain.isBlank() || name.isBlank()) continue
                    val exp = obj.optDouble("expirationDate", 0.0).toLong() * 1000L
                    add(
                        StoredCookieEntry(
                            domain = domain.trimStart('.'),
                            includeSubdomains = domain.startsWith("."),
                            path = obj.optString("path", "/").ifBlank { "/" },
                            secure = obj.optBoolean("secure", false),
                            expiresAtMs = exp,
                            name = name,
                            value = value,
                            httpOnly = obj.optBoolean("httpOnly", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    // Standard Netscape cookies.txt
    val entries = mutableListOf<StoredCookieEntry>()
    trimmed.lineSequence().forEach { rawLine ->
        val line = rawLine.trim()
        if (line.isBlank()) return@forEach
        val isHttpOnly = line.startsWith("#HttpOnly_")
        if (line.startsWith("#") && !isHttpOnly) return@forEach

        val cleanLine = if (isHttpOnly) line.removePrefix("#HttpOnly_") else line
        val parts = cleanLine.split('\t')
        if (parts.size >= 7) {
            val domain = parts[0].trim()
            val includeSubdomains = parts[1].equals("TRUE", ignoreCase = true)
            val path = parts[2].trim().ifBlank { "/" }
            val secure = parts[3].equals("TRUE", ignoreCase = true)
            val expSeconds = parts[4].trim().toLongOrNull() ?: 0L
            val name = parts[5].trim()
            val value = parts.subList(6, parts.size).joinToString("\t")
            if (domain.isNotBlank() && name.isNotBlank()) {
                entries.add(
                    StoredCookieEntry(
                        domain = domain.trimStart('.'),
                        includeSubdomains = includeSubdomains || domain.startsWith("."),
                        path = path,
                        secure = secure,
                        expiresAtMs = if (expSeconds > 0L) expSeconds * 1000L else 0L,
                        name = name,
                        value = value,
                        httpOnly = isHttpOnly,
                    ),
                )
            }
        }
    }
    return entries
}

internal fun CookieVaultManager.mergeEntriesSync(entries: List<StoredCookieEntry>): Boolean {
    val permanentMode = _keepForeverEnabled.value
    val respectExpiry = !permanentMode
    val nowMs = System.currentTimeMillis()
    var mutated = false

    entries.forEach { rawEntry ->
        val entry = if (permanentMode && rawEntry.expiresAtMs <= nowMs) {
            rawEntry.copy(expiresAtMs = nowMs + StoredCookieEntry.TEN_YEARS_MS)
        } else {
            rawEntry
        }
        val key = entry.domain.lowercase().trimStart('.')
        val list = cookieCache.getOrPut(key) { mutableListOf() }
        synchronized(list) {
            val existing = list.firstOrNull {
                it.name == entry.name && it.path == entry.path
            }

            // Never let an empty/"deleted" anonymous response wipe out a protected login cookie
            if (isInvalidClearedValue(entry.value) &&
                existing != null &&
                !isInvalidClearedValue(existing.value) &&
                (permanentMode || isProtectedSessionCookie(entry.name))
            ) {
                return@synchronized
            }

            if (existing != null &&
                existing.value == entry.value &&
                existing.secure == entry.secure &&
                existing.httpOnly == entry.httpOnly &&
                existing.expiresAtMs >= entry.expiresAtMs
            ) {
                return@synchronized
            }

            list.removeAll { it.name == entry.name && it.path == entry.path }
            if (!entry.isExpired(nowMs = nowMs, respectExpiry = respectExpiry) &&
                !isInvalidClearedValue(entry.value)
            ) {
                list.add(entry)
                mutated = true
            }
        }
    }
    refreshFlowCounters()
    return mutated
}

internal fun CookieVaultManager.refreshFlowCounters() {
    val nonEmptyKeys = cookieCache.entries
        .filter { it.value.isNotEmpty() }
        .map { it.key }
        .sorted()
    _syncedDomains.value = nonEmptyKeys
    _storedCookieCount.value = cookieCache.values.sumOf { it.size }
}

internal fun CookieVaultManager.loadFromDiskSync() {
    runCatching {
        val encryptedRaw = sessionVault.getCookies()
        if (!encryptedRaw.isNullOrBlank()) {
            val parsed = parseCookiesText(encryptedRaw)
            if (parsed.isNotEmpty()) {
                mergeEntriesSync(parsed)
                return
            }
        }

        // Migrate legacy unencrypted JSON file into EncryptedSharedPreferences if present
        if (legacyPlaintextFile.exists()) {
            val raw = legacyPlaintextFile.readText()
            val arr = JSONArray(raw)
            val loaded = mutableListOf<StoredCookieEntry>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                loaded.add(
                    StoredCookieEntry(
                        domain = obj.optString("domain"),
                        includeSubdomains = obj.optBoolean("includeSubdomains", true),
                        path = obj.optString("path", "/"),
                        secure = obj.optBoolean("secure", false),
                        expiresAtMs = obj.optLong("expiresAtMs", 0L),
                        name = obj.optString("name"),
                        value = obj.optString("value"),
                        httpOnly = obj.optBoolean("httpOnly", false),
                    ),
                )
            }
            if (loaded.isNotEmpty()) {
                mergeEntriesSync(loaded)
                persistToDisk()
            }
            legacyPlaintextFile.delete()
        }
    }
}

internal fun CookieVaultManager.persistToDisk() {
    runCatching {
        val permanentMode = _keepForeverEnabled.value
        val respectExpiry = !permanentMode
        val nowMs = System.currentTimeMillis()
        val eternalExpSeconds = (nowMs / 1000L) + CookieVaultManager.TEN_YEARS_SECONDS

        val sb = StringBuilder("# Netscape HTTP Cookie File\n")
        var written = 0
        cookieCache.values.flatten().forEach { entry ->
            if (!entry.isExpired(nowMs = nowMs, respectExpiry = respectExpiry) &&
                !isInvalidClearedValue(entry.value)
            ) {
                val domainField = if (entry.includeSubdomains && !entry.domain.startsWith(".")) {
                    ".${entry.domain}"
                } else {
                    entry.domain
                }
                val prefix = if (entry.httpOnly) "#HttpOnly_" else ""
                val includeSubField = if (entry.includeSubdomains) "TRUE" else "FALSE"
                val secureField = if (entry.secure) "TRUE" else "FALSE"
                val expSeconds = when {
                    permanentMode && entry.expiresAtMs <= nowMs -> eternalExpSeconds
                    entry.expiresAtMs > 0L -> entry.expiresAtMs / 1000L
                    else -> eternalExpSeconds
                }
                sb.append(prefix)
                    .append(domainField).append('\t')
                    .append(includeSubField).append('\t')
                    .append(entry.path.ifBlank { "/" }).append('\t')
                    .append(secureField).append('\t')
                    .append(expSeconds).append('\t')
                    .append(entry.name).append('\t')
                    .append(entry.value).append('\n')
                written++
            }
        }
        if (written > 0) {
            sessionVault.saveCookies(sb.toString())
        } else {
            sessionVault.clearVault()
        }
    }
}

internal fun CookieVaultManager.isInvalidClearedValue(value: String): Boolean {
    val v = value.trim()
    return v.isEmpty() ||
        v.equals("deleted", ignoreCase = true) ||
        v.equals("\"\"", ignoreCase = true) ||
        v.equals("null", ignoreCase = true)
}

internal fun CookieVaultManager.isProtectedSessionCookie(name: String): Boolean {
    return CookieVaultManager.PROTECTED_SESSION_COOKIE_NAMES.contains(name.lowercase())
}
