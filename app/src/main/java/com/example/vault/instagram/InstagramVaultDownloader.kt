package com.example.vault.instagram

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.example.engine.cookies.CookieVaultManager
import com.example.engine.extractor.InstagramUrlHelper
import com.example.engine.extractor.MetaVideoPowerExtractor
import com.example.engine.extractor.VideoStreamExtractor
import com.example.engine.extractor.WebViewStreamSniffer
import com.example.engine.media.HlsSegmentDownloader
import com.example.engine.media.LocalMediaMuxer
import com.example.engine.media.TurboHttpDownloader
import com.example.engine.model.ExtractedStream
import com.example.engine.model.ExtractionResult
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
        val mimeType: String = "video/mp4",
        val isImage: Boolean = false,
        val streamHeaders: Map<String, String> = emptyMap(),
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
    val mimeType: String = "video/mp4",
    val isImage: Boolean = false,
    val audioStreamUrl: String? = null,
    val streamHeaders: Map<String, String> = emptyMap(),
)

internal data class PublicInstagramPreview(
    val title: String = "",
    val thumbnailUrl: String? = null,
    val httpStatusCode: Int? = null,
    val errorMessage: String? = null,
)

/**
 * End-to-end Instagram Reels/Post/Photo resolver & Vault downloader:
 * - Normalizes & strips tracking params via [InstagramUrlHelper]
 * - Tries FastAPI backend (if configured) and cookie-free public extraction first (zero cookies forwarded externally)
 * - Falls back locally on-device to [VideoStreamExtractor] (profile-scoped [CookieVaultManager] + [WebViewStreamSniffer])
 *   when public endpoints require browser DOM or session cookies
 * - Supports video, HLS, split DASH audio+video muxing, single photos, and carousels into [SafVaultRepository]
 */
class InstagramVaultDownloader(
    context: Context,
    internal val vaultRepository: SafVaultRepository = SafVaultRepository(context.applicationContext),
    internal val backendBaseUrlProvider: () -> String = { "" },
    internal val cookieVault: CookieVaultManager? = null,
    internal val webViewSniffer: WebViewStreamSniffer? = null,
) {
    internal val appContext = context.applicationContext
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal val singleFlightMutex = Mutex()

    internal val jsonFormat = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    // Strictly isolated OkHttpClient: ZERO cookies stored or forwarded for public / FastAPI calls
    internal val cookieFreeClient: OkHttpClient = VideoStreamExtractor.defaultOkHttpClient(CookieJar.NO_COOKIES)
        .newBuilder()
        .cookieJar(CookieJar.NO_COOKIES)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    internal val cookieFreeMetaExtractor by lazy {
        MetaVideoPowerExtractor(client = cookieFreeClient, cookieVault = null)
    }

    internal val localFallbackExtractor: VideoStreamExtractor by lazy {
        val localClient = if (cookieVault != null) {
            VideoStreamExtractor.createWithVault(cookieVault)
        } else {
            cookieFreeClient
        }
        VideoStreamExtractor(
            client = localClient,
            webViewSniffer = webViewSniffer,
            cookieVault = cookieVault,
        )
    }

    internal val stagingDir: File
        get() = File(appContext.cacheDir, STAGING_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    internal val _state = MutableStateFlow<InstagramDownloadUiState>(InstagramDownloadUiState.Idle)
    val state: StateFlow<InstagramDownloadUiState> = _state.asStateFlow()

    internal val _cooldownRemainingSec = MutableStateFlow(0)
    val cooldownRemainingSec: StateFlow<Int> = _cooldownRemainingSec.asStateFlow()

    @Volatile
    internal var nextAllowedResolveElapsedMs: Long = 0L

    @Volatile
    internal var consecutiveRateLimits: Int = 0

    @Volatile
    internal var activeJob: Job? = null

    @Volatile
    internal var cooldownTickerJob: Job? = null

    @Volatile
    internal var cachedBaseUrl: String = ""

    @Volatile
    internal var cachedApi: InstagramResolverApi? = null

    fun resolveInstagramUrl(rawInput: String) {
        val sanitized = InstagramUrlHelper.extractAndNormalizeFromText(rawInput)
        if (sanitized.isNullOrBlank()) {
            _state.value = InstagramDownloadUiState.Error(
                message = "Enter or paste a valid Instagram Reel, Post, Story, or Share URL.",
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
                            val itemIsImg = isImageMimeOrUrl(dto.ext, itemStream)
                            InstagramCarouselMedia(
                                title = dto.title.ifBlank {
                                    response.title.ifBlank { "Instagram_${response.shortcode ?: "Media"}_${idx + 1}" }
                                },
                                thumbnailUrl = dto.thumbnail?.takeIf { it.startsWith("http", true) }
                                    ?: response.thumbnail?.takeIf { it.startsWith("http", true) },
                                durationSeconds = dto.duration.coerceAtLeast(0.0),
                                streamUrl = itemStream,
                                qualityLabel = dto.qualityLabel.ifBlank { if (itemIsImg) "PHOTO" else "HD" },
                                isHls = itemStream.contains(".m3u8", ignoreCase = true) ||
                                    dto.ext.equals("m3u8", ignoreCase = true),
                                mimeType = resolveMimeFromHint(dto.ext, itemStream),
                                isImage = itemIsImg,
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
                            val rootIsImg = firstCarousel?.isImage ?: isImageMimeOrUrl(response.ext, streamUrl)
                            _state.value = InstagramDownloadUiState.PreviewReady(
                                normalizedUrl = response.normalizedUrl.ifBlank { canonicalUrl },
                                title = firstCarousel?.title ?: response.title.ifBlank {
                                    "Instagram_${response.shortcode ?: "Reel"}"
                                },
                                thumbnailUrl = firstCarousel?.thumbnailUrl
                                    ?: response.thumbnail?.takeIf { it.startsWith("http", true) }
                                    ?: if (rootIsImg) streamUrl else null,
                                durationSeconds = (firstCarousel?.durationSeconds ?: response.duration).coerceAtLeast(0.0),
                                streamUrl = streamUrl,
                                qualityLabel = firstCarousel?.qualityLabel ?: response.qualityLabel.ifBlank {
                                    if (rootIsImg) "PHOTO" else "HD"
                                },
                                sourceLabel = if (carousel.size > 1) {
                                    "FastAPI yt-dlp Backend (${carousel.size} items)"
                                } else {
                                    "FastAPI yt-dlp Backend"
                                },
                                isHls = isHlsStream,
                                mimeType = firstCarousel?.mimeType ?: resolveMimeFromHint(response.ext, streamUrl),
                                isImage = rootIsImg,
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
                        if (code in 400..499) {
                            _state.value = InstagramDownloadUiState.Error(
                                message = detail ?: "Resolver server returned HTTP $code for this Instagram link.",
                                normalizedUrl = canonicalUrl,
                                httpCode = code,
                                cooldownRemainingSec = _cooldownRemainingSec.value,
                            )
                            return@launch
                        }
                        // 5xx backend failures fall through to on-device resolution
                    } catch (_: IOException) {
                        // Backend unreachable locally — fall through to cookie-free & local extraction
                    }
                }

                // Step 1: Cookie-free public resolver
                val publicOutcome = cookieFreeMetaExtractor.extractInstagram(canonicalUrl)
                val resolvedUrl = publicOutcome.canonicalUrl.ifBlank { canonicalUrl }
                val publicStreams = publicOutcome.streams.filter { it.streamUrl.startsWith("http", ignoreCase = true) }

                val previewMeta = runCatching {
                    fetchCookieFreePublicPreview(resolvedUrl)
                }.getOrNull()

                if (publicStreams.isNotEmpty()) {
                    emitPreviewFromStreams(
                        resolvedUrl = resolvedUrl,
                        streams = publicStreams,
                        previewMeta = previewMeta,
                        sourceLabel = if (backendApi != null) {
                            "Public Resolver (Backend Unreachable)"
                        } else {
                            "Public Instagram Resolver"
                        },
                    )
                    return@launch
                }

                // Step 2: On-device fallback using isolated Browser/Vault session + headless WebView sniffer
                when (val localOutcome = localFallbackExtractor.extractHighestQuality(resolvedUrl)) {
                    is ExtractionResult.Success -> {
                        val allStreams = localOutcome.candidates
                            .ifEmpty { listOf(localOutcome.bestStream) }
                            .filter { it.streamUrl.startsWith("http", ignoreCase = true) }
                        if (allStreams.isNotEmpty()) {
                            emitPreviewFromStreams(
                                resolvedUrl = resolvedUrl,
                                streams = allStreams,
                                previewMeta = previewMeta,
                                sourceLabel = "On-Device WebView Resolver",
                            )
                            return@launch
                        }
                    }

                    is ExtractionResult.NeedsAuth -> {
                        applyRateLimitBackoff()
                        _state.value = InstagramDownloadUiState.Error(
                            message = "This Instagram post requires an active login session. Sign in inside the Browser tab once, then retry.",
                            normalizedUrl = resolvedUrl,
                            httpCode = 401,
                            cooldownRemainingSec = _cooldownRemainingSec.value,
                        )
                        return@launch
                    }

                    is ExtractionResult.Error -> {
                        // Fall through to combined diagnostic error below
                    }
                }

                val isAuthOrLimit = publicOutcome.authChallenge || previewMeta?.httpStatusCode in listOf(401, 403, 429)
                if (isAuthOrLimit) {
                    applyRateLimitBackoff()
                }
                _state.value = InstagramDownloadUiState.Error(
                    message = if (publicOutcome.authChallenge) {
                        "Instagram requires sign-in for this post. Open the Browser tab, log into Instagram once, and try again."
                    } else {
                        previewMeta?.errorMessage
                            ?: "Could not extract media from this Instagram link. Check that the post is public or sign in via Browser and retry."
                    },
                    normalizedUrl = resolvedUrl,
                    httpCode = previewMeta?.httpStatusCode,
                    cooldownRemainingSec = _cooldownRemainingSec.value,
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = if (t.message?.contains("follow-up", ignoreCase = true) == true) {
                    "Unable to bypass redirect loop from Instagram. Check the URL or sign in via Browser."
                } else {
                    t.message ?: "Unexpected error while resolving Instagram media."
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

    internal fun emitPreviewFromStreams(
        resolvedUrl: String,
        streams: List<ExtractedStream>,
        previewMeta: PublicInstagramPreview?,
        sourceLabel: String,
    ) {
        consecutiveRateLimits = 0
        val chosenStream = streams.firstOrNull { !it.isHls && !it.mimeType.startsWith("image/", ignoreCase = true) }
            ?: streams.firstOrNull { !it.mimeType.startsWith("image/", ignoreCase = true) }
            ?: streams.first()

        val photoItems = streams.filter { it.mimeType.startsWith("image/", ignoreCase = true) }
            .distinctBy { it.streamUrl }
        val chosenIsImage = chosenStream.mimeType.startsWith("image/", ignoreCase = true) ||
            isImageMimeOrUrl("", chosenStream.streamUrl)

        val carousel = if (photoItems.size > 1 && chosenIsImage) {
            photoItems.mapIndexed { idx, stream ->
                InstagramCarouselMedia(
                    title = stream.title.ifBlank { previewMeta?.title?.takeIf { it.isNotBlank() } ?: "Instagram Photo ${idx + 1}" },
                    thumbnailUrl = stream.streamUrl,
                    durationSeconds = 0.0,
                    streamUrl = stream.streamUrl,
                    qualityLabel = stream.qualityLabel.ifBlank { "PHOTO" },
                    isHls = false,
                    mimeType = stream.mimeType,
                    isImage = true,
                    streamHeaders = stream.headers,
                )
            }
        } else {
            emptyList()
        }

        val title = previewMeta?.title?.takeIf { it.isNotBlank() }
            ?: chosenStream.title.ifBlank { if (chosenIsImage) "Instagram Photo" else "Instagram Reel" }
        val isHlsStream = !chosenIsImage && (chosenStream.isHls || chosenStream.streamUrl.contains(".m3u8", ignoreCase = true))
        val thumb = previewMeta?.thumbnailUrl ?: if (chosenIsImage) chosenStream.streamUrl else null

        _state.value = InstagramDownloadUiState.PreviewReady(
            normalizedUrl = resolvedUrl,
            title = title,
            thumbnailUrl = thumb,
            durationSeconds = 0.0,
            streamUrl = chosenStream.streamUrl,
            qualityLabel = chosenStream.qualityLabel.ifBlank { if (chosenIsImage) "PHOTO" else "HD" },
            sourceLabel = if (carousel.size > 1) "$sourceLabel (${carousel.size} photos)" else sourceLabel,
            audioStreamUrl = if (chosenIsImage) null else chosenStream.audioStreamUrl,
            isHls = isHlsStream,
            mimeType = if (chosenIsImage) resolveMimeFromHint(chosenStream.mimeType, chosenStream.streamUrl) else chosenStream.mimeType,
            isImage = chosenIsImage,
            streamHeaders = chosenStream.headers,
            carouselItems = carousel,
            selectedCarouselIndex = 0,
        )
    }

    fun downloadPreviewToVault() {
        val current = _state.value
        if (current !is InstagramDownloadUiState.PreviewReady) return
        if (!singleFlightMutex.tryLock()) return

        activeJob?.cancel()
        activeJob = scope.launch {
            val isPhoto = current.isImage ||
                current.mimeType.startsWith("image/", ignoreCase = true) ||
                isImageMimeOrUrl("", current.streamUrl)
            val ext = resolveExtension(isPhoto = isPhoto, mimeType = current.mimeType, url = current.streamUrl)
            val minBytes = if (isPhoto) MIN_IMAGE_BYTES else MIN_VIDEO_BYTES
            val targetCategory = if (isPhoto) VaultCategory.PHOTOS else VaultCategory.VIDEOS

            val safeTitle = sanitizeFileTitle(current.title)
            val token = UUID.randomUUID().toString().take(8)
            val partFile = File(stagingDir, "${safeTitle}_$token.$ext.part")
            val readyFile = File(stagingDir, "${safeTitle}_$token.$ext")
            val tempAudio = File(stagingDir, "${safeTitle}_a_$token.mp4")
            val tempMuxed = File(stagingDir, "${safeTitle}_m_$token.mp4")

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
                    streamHeaders = current.streamHeaders + mapOf(
                        "User-Agent" to SafeWebViewConfig.STANDARD_ANDROID_CHROME_USER_AGENT,
                        "Referer" to "https://www.instagram.com/",
                    ),
                )

                if (!isPhoto && (current.isHls || current.streamUrl.contains(".m3u8", ignoreCase = true))) {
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
                    if (!hlsOk || !readyFile.exists() || readyFile.length() < minBytes) {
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
                                message = "Media stream returned HTTP $code.",
                                normalizedUrl = current.normalizedUrl,
                                httpCode = code,
                            )
                            return@launch
                        }

                        val respContentType = response.header("Content-Type")?.lowercase().orEmpty()
                        if (respContentType.startsWith("text/html") || respContentType == "application/json") {
                            _state.value = InstagramDownloadUiState.Error(
                                message = "Instagram returned a webpage instead of a media file. Re-resolve the link and retry.",
                                normalizedUrl = current.normalizedUrl,
                            )
                            return@launch
                        }

                        val body = response.body
                        if (body == null) {
                            _state.value = InstagramDownloadUiState.Error(
                                message = "Empty media response body.",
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

                        if (!partFile.exists() || downloaded < minBytes) {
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

                if (!isPhoto) {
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
                }

                var vaultSaved = false
                var savedName = readyFile.name
                vaultRepository.moveMediaToVault(
                    sourceUri = Uri.fromFile(readyFile),
                    fallbackCategory = targetCategory,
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
                        message = "Failed to encrypt and save media into the BlackHole Vault.",
                        normalizedUrl = current.normalizedUrl,
                    )
                    return@launch
                }

                val latestEntry = runCatching {
                    vaultRepository.listVaultEntries()
                        .filter { it.category == targetCategory }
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
                    "Unable to bypass redirect loop from media server. Re-inspect the URL and try again."
                } else {
                    t.message ?: "Failed to download Instagram media."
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
            mimeType = item.mimeType,
            isImage = item.isImage,
            audioStreamUrl = item.audioStreamUrl,
            streamHeaders = item.streamHeaders,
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


    companion object {
        internal const val CLIENT_COOLDOWN_MS = 5_000L
        internal const val MIN_VIDEO_BYTES = 16_384L
        internal const val MIN_IMAGE_BYTES = 1_024L
        internal const val STAGING_DIR_NAME = "instagram_vault_staging"
    }
}
