package com.example.vault.instagram

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.example.engine.extractor.InstagramUrlHelper
import com.example.engine.extractor.MetaVideoPowerExtractor
import com.example.engine.extractor.VideoStreamExtractor
import com.example.engine.media.HlsSegmentDownloader
import com.example.engine.media.LocalMediaMuxer
import com.example.engine.media.TurboHttpDownloader
import com.example.engine.network.ClientSpoofer
import com.example.vault.browser.SafeWebViewConfig
import com.example.vault.data.SafVaultRepository
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultFileEntry
import com.example.vault.data.VaultTransferStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed interface InstagramDownloadUiState {
    data object Idle : InstagramDownloadUiState

    data class Resolving(
        val normalizedUrl: String,
        val cooldownRemainingSec: Int = 0,
    ) : InstagramDownloadUiState

    data class PreviewReady(
        val normalizedUrl: String,
        val title: String,
        val thumbnailUrl: String?,
        val durationSeconds: Double,
        val streamUrl: String,
        val qualityLabel: String,
        val sourceLabel: String,
        val audioStreamUrl: String? = null,
        val isHls: Boolean = false,
        val carouselItems: List<InstagramCarouselMedia> = emptyList(),
        val selectedCarouselIndex: Int = 0,
    ) : InstagramDownloadUiState

    data class Downloading(
        val normalizedUrl: String,
        val title: String,
        val progress: Float,
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : InstagramDownloadUiState

    data class SavedToVault(
        val normalizedUrl: String,
        val title: String,
        val savedLocation: String,
        val entry: VaultFileEntry? = null,
    ) : InstagramDownloadUiState

    data class Error(
        val message: String,
        val normalizedUrl: String? = null,
        val httpCode: Int? = null,
        val cooldownRemainingSec: Int = 0,
    ) : InstagramDownloadUiState
}

data class InstagramCarouselMedia(
    val title: String,
    val thumbnailUrl: String?,
    val durationSeconds: Double,
    val streamUrl: String,
    val qualityLabel: String,
    val isHls: Boolean = false,
)

private data class PublicInstagramPreview(
    val title: String = "",
    val thumbnailUrl: String? = null,
    val httpStatusCode: Int? = null,
    val errorMessage: String? = null,
)

/**
 * End-to-end, cookie-free Instagram Reels/Post resolver & Vault downloader:
 * - Normalizes & strips tracking params via [InstagramUrlHelper]
 * - Never reads or forwards `CookieManager` personal cookies (`CookieJar.NO_COOKIES`)
 * - Enforces single-flight execution and a strict 5-second client-side cooldown (+ 429/403 backoff)
 * - Calls FastAPI + yt-dlp `POST /api/instagram/resolve` via Retrofit (with cookie-free public fallback
 *   when no FastAPI server is configured or reachable locally)
 * - Downloads `.mp4` with live `0.0f..1.0f` OkHttp progress into a staging file, hands off to
 *   [SafVaultRepository], and deletes temporary staging files immediately.
 */
class InstagramVaultDownloader(
    context: Context,
    private val vaultRepository: SafVaultRepository = SafVaultRepository(context.applicationContext),
    private val backendBaseUrlProvider: () -> String = { "" },
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val singleFlightMutex = Mutex()

    private val jsonFormat = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    // Strictly isolated OkHttpClient: ZERO cookies stored or forwarded, sharing underlying thread pool.
    private val cookieFreeClient: OkHttpClient = VideoStreamExtractor.defaultOkHttpClient(CookieJar.NO_COOKIES)
        .newBuilder()
        .cookieJar(CookieJar.NO_COOKIES)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val cookieFreeMetaExtractor by lazy {
        MetaVideoPowerExtractor(client = cookieFreeClient, cookieVault = null)
    }

    private val stagingDir: File
        get() = File(appContext.cacheDir, STAGING_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    private val _state = MutableStateFlow<InstagramDownloadUiState>(InstagramDownloadUiState.Idle)
    val state: StateFlow<InstagramDownloadUiState> = _state.asStateFlow()

    private val _cooldownRemainingSec = MutableStateFlow(0)
    val cooldownRemainingSec: StateFlow<Int> = _cooldownRemainingSec.asStateFlow()

    @Volatile
    private var nextAllowedResolveElapsedMs: Long = 0L

    @Volatile
    private var consecutiveRateLimits: Int = 0

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var cooldownTickerJob: Job? = null

    @Volatile
    private var cachedBaseUrl: String = ""

    @Volatile
    private var cachedApi: InstagramResolverApi? = null

    fun resolveInstagramUrl(rawInput: String) {
        val sanitized = InstagramUrlHelper.extractAndNormalizeFromText(rawInput)
        if (sanitized.isNullOrBlank()) {
            _state.value = InstagramDownloadUiState.Error(
                message = "Enter or paste a valid public Instagram Reel, Post, or TV URL.",
                normalizedUrl = null,
            )
            return
        }

        val now = SystemClock.elapsedRealtime()
        val remainingMs = (nextAllowedResolveElapsedMs - now).coerceAtLeast(0L)
        if (remainingMs > 0L) {
            val sec = ((remainingMs + 999L) / 1000L).toInt()
            _cooldownRemainingSec.value = sec
            _state.value = InstagramDownloadUiState.Error(
                message = "Cooldown active (${sec}s remaining) to avoid Instagram rate limits.",
                normalizedUrl = sanitized,
                httpCode = 429,
                cooldownRemainingSec = sec,
            )
            startCooldownTicker()
            return
        }

        if (!singleFlightMutex.tryLock()) {
            return
        }

        activeJob?.cancel()
        activeJob = scope.launch {
            try {
                // Immediately arm standard 5-second client cooldown on request initiation
                armCooldown(CLIENT_COOLDOWN_MS)
                _state.value = InstagramDownloadUiState.Resolving(
                    normalizedUrl = sanitized,
                    cooldownRemainingSec = _cooldownRemainingSec.value,
                )

                val canonicalUrl = resolveShareOrShortInstagramUrl(sanitized)
                val backendApi = getOrCreateApi(backendBaseUrlProvider())

                if (backendApi != null) {
                    try {
                        val response = backendApi.resolveInstagram(
                            InstagramResolveRequest(pageUrl = canonicalUrl),
                        )
                        val carousel = response.carouselItems.mapIndexedNotNull { idx, dto ->
                            val itemStream = dto.streamUrl.trim()
                            if (!itemStream.startsWith("http", ignoreCase = true)) return@mapIndexedNotNull null
                            InstagramCarouselMedia(
                                title = dto.title.ifBlank {
                                    response.title.ifBlank { "Instagram_${response.shortcode ?: "Media"}_${idx + 1}" }
                                },
                                thumbnailUrl = dto.thumbnail?.takeIf { it.startsWith("http", true) }
                                    ?: response.thumbnail?.takeIf { it.startsWith("http", true) },
                                durationSeconds = dto.duration.coerceAtLeast(0.0),
                                streamUrl = itemStream,
                                qualityLabel = dto.qualityLabel.ifBlank { "HD" },
                                isHls = itemStream.contains(".m3u8", ignoreCase = true) ||
                                    dto.ext.equals("m3u8", ignoreCase = true),
                            )
                        }
                        val streamUrl = response.streamUrl.trim()
                            .takeIf { it.startsWith("http", ignoreCase = true) }
                            ?: carousel.firstOrNull()?.streamUrl.orEmpty()
                        if (streamUrl.startsWith("http", ignoreCase = true)) {
                            consecutiveRateLimits = 0
                            val firstCarousel = carousel.firstOrNull()
                            val isHlsStream = streamUrl.contains(".m3u8", ignoreCase = true) ||
                                response.ext.equals("m3u8", ignoreCase = true) ||
                                (firstCarousel?.isHls == true && streamUrl == firstCarousel.streamUrl)
                            _state.value = InstagramDownloadUiState.PreviewReady(
                                normalizedUrl = response.normalizedUrl.ifBlank { canonicalUrl },
                                title = firstCarousel?.title ?: response.title.ifBlank {
                                    "Instagram_${response.shortcode ?: "Reel"}"
                                },
                                thumbnailUrl = firstCarousel?.thumbnailUrl
                                    ?: response.thumbnail?.takeIf { it.startsWith("http", true) },
                                durationSeconds = (firstCarousel?.durationSeconds ?: response.duration).coerceAtLeast(0.0),
                                streamUrl = streamUrl,
                                qualityLabel = firstCarousel?.qualityLabel ?: response.qualityLabel.ifBlank { "HD" },
                                sourceLabel = if (carousel.size > 1) {
                                    "FastAPI yt-dlp Backend (${carousel.size} items)"
                                } else {
                                    "FastAPI yt-dlp Backend"
                                },
                                isHls = isHlsStream,
                                carouselItems = carousel,
                                selectedCarouselIndex = 0,
                            )
                            return@launch
                        } else if (!response.error.isNullOrBlank()) {
                            _state.value = InstagramDownloadUiState.Error(
                                message = response.error,
                                normalizedUrl = canonicalUrl,
                            )
                            return@launch
                        }
                    } catch (httpEx: HttpException) {
                        val code = httpEx.code()
                        val detail = parseBackendError(httpEx)
                        if (code == 429 || code == 403) {
                            val backoffSec = applyRateLimitBackoff()
                            _state.value = InstagramDownloadUiState.Error(
                                message = detail ?: when (code) {
                                    429 -> "Rate limited (HTTP 429). Wait ${backoffSec}s before retrying."
                                    else -> "Post is private, restricted, or blocked (HTTP 403)."
                                },
                                normalizedUrl = canonicalUrl,
                                httpCode = code,
                                cooldownRemainingSec = backoffSec,
                            )
                            return@launch
                        }
                        _state.value = InstagramDownloadUiState.Error(
                            message = detail ?: "Resolver server returned HTTP $code for this Instagram link.",
                            normalizedUrl = canonicalUrl,
                            httpCode = code,
                            cooldownRemainingSec = _cooldownRemainingSec.value,
                        )
                        return@launch
                    } catch (_: IOException) {
                        // Backend unreachable locally — fall through to cookie-free public extraction
                    }
                }

                // Cookie-free public fallback (never reads or sends CookieManager cookies)
                val publicOutcome = cookieFreeMetaExtractor.extractInstagram(canonicalUrl)
                val chosenStream = publicOutcome.streams
                    .firstOrNull { !it.isHls && it.streamUrl.startsWith("http", ignoreCase = true) }
                    ?: publicOutcome.streams.firstOrNull { it.streamUrl.startsWith("http", ignoreCase = true) }

                val previewMeta = runCatching {
                    fetchCookieFreePublicPreview(canonicalUrl)
                }.getOrNull()

                if (chosenStream != null) {
                    consecutiveRateLimits = 0
                    val title = previewMeta?.title?.takeIf { it.isNotBlank() }
                        ?: chosenStream.title.ifBlank { "Instagram Reel" }
                    val isHlsStream = chosenStream.isHls ||
                        chosenStream.streamUrl.contains(".m3u8", ignoreCase = true)
                    _state.value = InstagramDownloadUiState.PreviewReady(
                        normalizedUrl = publicOutcome.canonicalUrl.ifBlank { canonicalUrl },
                        title = title,
                        thumbnailUrl = previewMeta?.thumbnailUrl,
                        durationSeconds = 0.0,
                        streamUrl = chosenStream.streamUrl,
                        qualityLabel = chosenStream.qualityLabel.ifBlank { "HD" },
                        sourceLabel = if (backendApi != null) {
                            "Cookie-Free Fallback (Backend Unreachable)"
                        } else {
                            "Cookie-Free Public Resolver"
                        },
                        audioStreamUrl = chosenStream.audioStreamUrl,
                        isHls = isHlsStream,
                    )
                } else {
                    val isAuthOrLimit = publicOutcome.authChallenge || previewMeta?.httpStatusCode in listOf(403, 429)
                    if (isAuthOrLimit) {
                        applyRateLimitBackoff()
                    }
                    _state.value = InstagramDownloadUiState.Error(
                        message = if (publicOutcome.authChallenge) {
                            "Private or login-gated Instagram post. Configure your FastAPI yt-dlp server for full resolution."
                        } else {
                            previewMeta?.errorMessage
                                ?: "Could not isolate a combined MP4 stream. Start the FastAPI backend and retry."
                        },
                        normalizedUrl = canonicalUrl,
                        httpCode = previewMeta?.httpStatusCode,
                        cooldownRemainingSec = _cooldownRemainingSec.value,
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = if (t.message?.contains("follow-up", ignoreCase = true) == true) {
                    "تعذر تجاوز إعادة التوجيه المتكررة من إنستغرام. تأكد من صلاحية الرابط أو استخدم المتصفح."
                } else {
                    t.message ?: "Unexpected error while resolving Instagram video."
                }
                _state.value = InstagramDownloadUiState.Error(
                    message = msg,
                    normalizedUrl = sanitized,
                    cooldownRemainingSec = _cooldownRemainingSec.value,
                )
            } finally {
                singleFlightMutex.unlock()
            }
        }
    }

    fun downloadPreviewToVault() {
        val current = _state.value
        if (current !is InstagramDownloadUiState.PreviewReady) return
        if (!singleFlightMutex.tryLock()) return

        activeJob?.cancel()
        activeJob = scope.launch {
            val safeTitle = sanitizeFileTitle(current.title)
            val partFile = File(stagingDir, "${safeTitle}_${UUID.randomUUID().toString().take(8)}.mp4.part")
            val readyFile = File(stagingDir, "${safeTitle}_${UUID.randomUUID().toString().take(8)}.mp4")
            val tempAudio = File(stagingDir, "${safeTitle}_a_${UUID.randomUUID().toString().take(8)}.mp4")
            val tempMuxed = File(stagingDir, "${safeTitle}_m_${UUID.randomUUID().toString().take(8)}.mp4")

            try {
                _state.value = InstagramDownloadUiState.Downloading(
                    normalizedUrl = current.normalizedUrl,
                    title = current.title,
                    progress = 0.0f,
                    bytesDownloaded = 0L,
                    totalBytes = -1L,
                )

                val reqHeaders = ClientSpoofer.buildDownloadHeaders(
                    streamUrl = current.streamUrl,
                    streamHeaders = mapOf(
                        "User-Agent" to SafeWebViewConfig.STANDARD_ANDROID_CHROME_USER_AGENT,
                        "Referer" to "https://www.instagram.com/",
                    ),
                )

                if (current.isHls || current.streamUrl.contains(".m3u8", ignoreCase = true)) {
                    val hlsOk = HlsSegmentDownloader(cookieFreeClient).downloadHlsToFile(
                        playlistUrl = current.streamUrl,
                        headers = reqHeaders,
                        outputFile = readyFile,
                        isCancelled = { activeJob?.isCancelled == true },
                        onProgress = { downloaded, estTotal, _ ->
                            val fraction = if (estTotal > 0L) {
                                (downloaded.toFloat() / estTotal.toFloat()).coerceIn(0f, 0.94f)
                            } else {
                                0.35f
                            }
                            _state.value = InstagramDownloadUiState.Downloading(
                                normalizedUrl = current.normalizedUrl,
                                title = current.title,
                                progress = fraction,
                                bytesDownloaded = downloaded,
                                totalBytes = estTotal,
                            )
                        },
                        audioPlaylistUrl = current.audioStreamUrl,
                    )
                    if (!hlsOk || !readyFile.exists() || readyFile.length() < MIN_VIDEO_BYTES) {
                        _state.value = InstagramDownloadUiState.Error(
                            message = "Failed to download HLS Instagram stream.",
                            normalizedUrl = current.normalizedUrl,
                        )
                        return@launch
                    }
                } else {
                    val request = Request.Builder()
                        .url(current.streamUrl)
                        .get()
                        .apply { reqHeaders.forEach { (k, v) -> header(k, v) } }
                        .build()

                    cookieFreeClient.newCall(request).execute().use { response ->
                        val code = response.code
                        if (code == 403 || code == 429 || code == 401) {
                            val backoff = applyRateLimitBackoff()
                            _state.value = InstagramDownloadUiState.Error(
                                message = "Download rejected by CDN (HTTP $code). Wait ${backoff}s and re-resolve.",
                                normalizedUrl = current.normalizedUrl,
                                httpCode = code,
                                cooldownRemainingSec = backoff,
                            )
                            return@launch
                        }
                        if (!response.isSuccessful) {
                            _state.value = InstagramDownloadUiState.Error(
                                message = "Video stream returned HTTP $code.",
                                normalizedUrl = current.normalizedUrl,
                                httpCode = code,
                            )
                            return@launch
                        }

                        val body = response.body
                        if (body == null) {
                            _state.value = InstagramDownloadUiState.Error(
                                message = "Empty video response body.",
                                normalizedUrl = current.normalizedUrl,
                            )
                            return@launch
                        }

                        val totalBytes = body.contentLength()
                        var downloaded = 0L
                        var lastUiEmitMs = 0L
                        val buffer = ByteArray(16 * 1024)

                        body.byteStream().use { input ->
                            FileOutputStream(partFile).use { output ->
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    output.write(buffer, 0, read)
                                    downloaded += read

                                    val now = SystemClock.elapsedRealtime()
                                    if (now - lastUiEmitMs >= 90L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                        lastUiEmitMs = now
                                        val fraction = if (totalBytes > 0L) {
                                            (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.94f)
                                        } else {
                                            0.4f
                                        }
                                        _state.value = InstagramDownloadUiState.Downloading(
                                            normalizedUrl = current.normalizedUrl,
                                            title = current.title,
                                            progress = fraction,
                                            bytesDownloaded = downloaded,
                                            totalBytes = totalBytes,
                                        )
                                    }
                                }
                                output.flush()
                            }
                        }

                        if (!partFile.exists() || downloaded < MIN_VIDEO_BYTES) {
                            _state.value = InstagramDownloadUiState.Error(
                                message = "Downloaded file was incomplete or invalid.",
                                normalizedUrl = current.normalizedUrl,
                            )
                            return@launch
                        }

                        if (!partFile.renameTo(readyFile)) {
                            partFile.copyTo(readyFile, overwrite = true)
                            runCatching { partFile.delete() }
                        }
                    }
                }

                    val splitAudioUrl = current.audioStreamUrl?.trim().orEmpty()
                    if (splitAudioUrl.startsWith("http", ignoreCase = true)) {
                        val audioHeaders = ClientSpoofer.buildDownloadHeaders(splitAudioUrl, reqHeaders)
                        val audioOk = runCatching {
                            TurboHttpDownloader.downloadToFile(
                                client = cookieFreeClient,
                                url = splitAudioUrl,
                                headers = audioHeaders,
                                destination = tempAudio,
                                isCancelled = { false },
                                onBytes = { _, _ -> },
                            )
                        }.getOrDefault(false)
                        if (audioOk && tempAudio.exists() && tempAudio.length() > 1024L &&
                            LocalMediaMuxer.mergeVideoAndAudio(readyFile, tempAudio, tempMuxed) &&
                            tempMuxed.exists() && tempMuxed.length() > MIN_VIDEO_BYTES
                        ) {
                            tempMuxed.copyTo(readyFile, overwrite = true)
                        }
                    }

                    var vaultSaved = false
                    var savedName = readyFile.name
                    vaultRepository.moveMediaToVault(
                        sourceUri = Uri.fromFile(readyFile),
                        fallbackCategory = VaultCategory.VIDEOS,
                        deleteOriginal = true,
                    ).collect { transfer ->
                        when (transfer.stage) {
                            VaultTransferStage.COMPLETED -> {
                                vaultSaved = true
                                savedName = transfer.metadata.originalName
                            }
                            else -> {
                                val pct = (0.94f + (transfer.fraction * 0.06f)).coerceIn(0.94f, 0.99f)
                                _state.value = InstagramDownloadUiState.Downloading(
                                    normalizedUrl = current.normalizedUrl,
                                    title = current.title,
                                    progress = pct,
                                    bytesDownloaded = readyFile.length(),
                                    totalBytes = readyFile.length(),
                                )
                            }
                        }
                    }

                    if (!vaultSaved) {
                        _state.value = InstagramDownloadUiState.Error(
                            message = "Failed to encrypt and save video into the BlackHole Vault.",
                            normalizedUrl = current.normalizedUrl,
                        )
                        return@launch
                    }

                    val latestEntry = runCatching {
                        vaultRepository.listVaultEntries()
                            .filter { it.category == VaultCategory.VIDEOS }
                            .maxByOrNull { it.lastModifiedMs }
                    }.getOrNull()

                    _state.value = InstagramDownloadUiState.SavedToVault(
                        normalizedUrl = current.normalizedUrl,
                        title = current.title,
                        savedLocation = latestEntry?.uriString ?: savedName,
                        entry = latestEntry,
                    )
            } catch (ce: CancellationException) {
                _state.value = current
                throw ce
            } catch (t: Throwable) {
                val msg = if (t.message?.contains("follow-up", ignoreCase = true) == true) {
                    "تعذر تجاوز إعادة التوجيه المتكررة من خادم الوسائط. أعد فحص الرابط ثم حاول مجدداً."
                } else {
                    t.message ?: "Failed to download Instagram stream."
                }
                _state.value = InstagramDownloadUiState.Error(
                    message = msg,
                    normalizedUrl = current.normalizedUrl,
                )
            } finally {
                runCatching { partFile.delete() }
                runCatching { readyFile.delete() }
                runCatching { tempAudio.delete() }
                runCatching { tempMuxed.delete() }
                singleFlightMutex.unlock()
            }
        }
    }

    fun selectCarouselItem(index: Int) {
        val current = _state.value
        if (current !is InstagramDownloadUiState.PreviewReady) return
        val item = current.carouselItems.getOrNull(index) ?: return
        _state.value = current.copy(
            title = item.title,
            thumbnailUrl = item.thumbnailUrl ?: current.thumbnailUrl,
            durationSeconds = item.durationSeconds,
            streamUrl = item.streamUrl,
            qualityLabel = item.qualityLabel,
            isHls = item.isHls,
            audioStreamUrl = null,
            selectedCarouselIndex = index,
        )
    }

    fun cancelActiveOperation() {
        activeJob?.cancel()
        activeJob = null
    }

    fun resetState() {
        cancelActiveOperation()
        _state.value = InstagramDownloadUiState.Idle
    }

    private fun fetchCookieFreePublicPreview(cleanUrl: String): PublicInstagramPreview {
        val encoded = runCatching { URLEncoder.encode(cleanUrl, "UTF-8") }.getOrNull()
        if (!encoded.isNullOrBlank()) {
            val oembedReq = Request.Builder()
                .url("https://www.instagram.com/oembed/?url=$encoded")
                .header("User-Agent", SafeWebViewConfig.STANDARD_ANDROID_CHROME_USER_AGENT)
                .header("Accept", "application/json")
                .build()
            val oembedResult = runCatching {
                cookieFreeClient.newCall(oembedReq).execute().use { resp ->
                    if (resp.code == 429 || resp.code == 403) {
                        return@use PublicInstagramPreview(httpStatusCode = resp.code)
                    }
                    val body = if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
                    val obj = if (body.isNotBlank()) runCatching { JSONObject(body) }.getOrNull() else null
                    val thumb = obj?.optString("thumbnail_url")?.trim()?.takeIf { it.startsWith("http", true) }
                    val title = obj?.optString("title")?.trim().orEmpty()
                    if (thumb != null || title.isNotBlank()) {
                        PublicInstagramPreview(title = title, thumbnailUrl = thumb, httpStatusCode = resp.code)
                    } else {
                        null
                    }
                }
            }.getOrNull()
            if (oembedResult != null) return oembedResult
        }

        val htmlReq = Request.Builder()
            .url(cleanUrl)
            .header("User-Agent", SafeWebViewConfig.STANDARD_ANDROID_CHROME_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml")
            .build()
        return runCatching {
            cookieFreeClient.newCall(htmlReq).execute().use { resp ->
                if (resp.code == 429 || resp.code == 403) {
                    return@use PublicInstagramPreview(
                        httpStatusCode = resp.code,
                        errorMessage = "Instagram returned HTTP ${resp.code}. Wait before retrying.",
                    )
                }
                val html = if (resp.isSuccessful) resp.body?.string()?.take(65_536).orEmpty() else ""
                val title = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1).orEmpty()
                val thumb = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?.replace("&amp;", "&")
                    ?.takeIf { it.startsWith("http", true) }
                PublicInstagramPreview(title = title, thumbnailUrl = thumb, httpStatusCode = resp.code)
            }
        }.getOrDefault(PublicInstagramPreview())
    }

    private suspend fun resolveShareOrShortInstagramUrl(url: String): String = withContext(Dispatchers.IO) {
        val lower = url.lowercase(Locale.US)
        if (!lower.contains("/share/") && !lower.contains("instagr.am")) {
            return@withContext InstagramUrlHelper.canonicalizeMediaUrl(url) ?: url
        }

        val noRedirectClient = cookieFreeClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        var current = url
        for (hop in 0 until 5) {
            val req = Request.Builder()
                .url(current)
                .get()
                .header("User-Agent", SafeWebViewConfig.STANDARD_ANDROID_CHROME_USER_AGENT)
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()

            val next = runCatching {
                noRedirectClient.newCall(req).execute().use { resp ->
                    val location = resp.header("Location")?.trim()
                    if (resp.code in 300..399 && !location.isNullOrBlank()) {
                        val abs = runCatching { URI(current).resolve(location).toString() }.getOrDefault(location)
                        if (abs.contains("/accounts/login", true) || abs.contains("/login", true)) {
                            val nextParam = runCatching { Uri.parse(abs).getQueryParameter("next") }.getOrNull()
                            val decoded = nextParam?.let {
                                runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it)
                            }.orEmpty()
                            if (decoded.startsWith("/")) {
                                return@use "https://www.instagram.com$decoded"
                            } else if (decoded.startsWith("http", true)) {
                                return@use decoded
                            }
                            return@use null
                        }
                        return@use abs
                    }
                    null
                }
            }.getOrNull()

            if (next.isNullOrBlank() || next == current) break
            current = next
            val canonical = InstagramUrlHelper.canonicalizeMediaUrl(current)
            if (canonical != null && !canonical.contains("/share/", true) && !canonical.contains("instagr.am", true)) {
                return@withContext canonical
            }
        }
        InstagramUrlHelper.canonicalizeMediaUrl(current) ?: current
    }

    private fun armCooldown(durationMs: Long) {
        val target = SystemClock.elapsedRealtime() + durationMs
        if (target > nextAllowedResolveElapsedMs) {
            nextAllowedResolveElapsedMs = target
        }
        val remaining = ((nextAllowedResolveElapsedMs - SystemClock.elapsedRealtime() + 999L) / 1000L)
            .coerceAtLeast(0L).toInt()
        _cooldownRemainingSec.value = remaining
        startCooldownTicker()
    }

    private fun applyRateLimitBackoff(): Int {
        consecutiveRateLimits = (consecutiveRateLimits + 1).coerceAtMost(4)
        val backoffMs = (CLIENT_COOLDOWN_MS * (1 shl consecutiveRateLimits)).coerceAtMost(60_000L)
        armCooldown(backoffMs)
        return _cooldownRemainingSec.value
    }

    private fun startCooldownTicker() {
        if (cooldownTickerJob?.isActive == true) return
        cooldownTickerJob = scope.launch {
            while (true) {
                val remMs = (nextAllowedResolveElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                val sec = ((remMs + 999L) / 1000L).toInt()
                _cooldownRemainingSec.value = sec
                if (sec <= 0) break
                delay(500L)
            }
        }
    }

    private fun parseBackendError(ex: HttpException): String? {
        val raw = runCatching { ex.response()?.errorBody()?.string() }.getOrNull() ?: return null
        return runCatching {
            val parsed = jsonFormat.decodeFromString<InstagramBackendErrorBody>(raw)
            parsed.detail?.takeIf { it.isNotBlank() } ?: parsed.error?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun getOrCreateApi(rawBaseUrl: String): InstagramResolverApi? {
        val trimmed = rawBaseUrl.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }
        val normalized = if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        val existing = cachedApi
        if (existing != null && cachedBaseUrl == normalized) return existing
        return runCatching {
            Retrofit.Builder()
                .baseUrl(normalized)
                .client(cookieFreeClient)
                .addConverterFactory(jsonFormat.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(InstagramResolverApi::class.java)
                .also {
                    cachedBaseUrl = normalized
                    cachedApi = it
                }
        }.getOrNull()
    }

    private fun sanitizeFileTitle(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("""[\\/:*?"<>|\r\n]+"""), "_")
            .replace(Regex("""\s+"""), "_")
            .trim('_')
            .take(56)
        return if (cleaned.isBlank()) "Instagram_Reel" else cleaned
    }

    companion object {
        private const val CLIENT_COOLDOWN_MS = 5_000L
        private const val MIN_VIDEO_BYTES = 16_384L
        private const val STAGING_DIR_NAME = "instagram_vault_staging"
    }
}
