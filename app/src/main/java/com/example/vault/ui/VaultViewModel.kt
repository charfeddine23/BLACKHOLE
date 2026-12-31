package com.example.vault.ui

import android.app.Application
import android.content.IntentSender
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.BrowserProfile
import com.example.engine.clipboard.ClipboardDetector
import com.example.engine.cookies.CookieVaultManager
import com.example.engine.extractor.InstagramUrlHelper
import com.example.vault.data.DeviceMediaBrowser
import com.example.vault.data.DeviceMediaItem
import com.example.vault.data.PendingOriginalDeletion
import com.example.vault.data.SafVaultRepository
import com.example.vault.data.VaultBrowserDownloadEngine
import com.example.vault.data.VaultBrowserDownloadPhase
import com.example.vault.data.VaultBrowserDownloadState
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultFileEntry
import com.example.vault.data.VaultStorageMode
import com.example.vault.browser.InterceptedMediaRequest
import com.example.vault.browser.RateLimitAcquireResult
import com.example.vault.browser.RateLimiterUiStatus
import com.example.vault.browser.RequestRateLimiter
import com.example.vault.browser.ResolvedMediaCandidate
import com.example.vault.browser.UrlSanitizer
import com.example.vault.browser.VaultCaptureSnapshot
import com.example.vault.browser.VaultInspectorUiState
import com.example.vault.browser.VaultWebSnapshot
import com.example.vault.data.VaultTempShareHelper
import com.example.vault.data.VaultTransferStage
import com.example.vault.instagram.InstagramDownloadUiState
import com.example.vault.instagram.InstagramVaultDownloader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

sealed interface VaultTransferUiState {
    data object Idle : VaultTransferUiState
    data class Running(
        val progress: Float,
        val bytesProcessed: Long,
        val totalBytes: Long,
        val stage: VaultTransferStage,
        val label: String,
    ) : VaultTransferUiState
}

data class VaultPlaybackSession(
    val uriString: String,
    val localFile: File?,
    val displayTitle: String,
    val sizeBytes: Long,
    val mimeType: String,
    val category: VaultCategory,
    val isEncrypted: Boolean = true,
)

data class VaultDevicePickerUiState(
    val isOpen: Boolean = false,
    val category: VaultCategory = VaultCategory.VIDEOS,
    val browseFoldersMode: Boolean = false,
    val isLoading: Boolean = false,
    val items: List<DeviceMediaItem> = emptyList(),
    val selectedUris: Set<String> = emptySet(),
    val currentDirectoryPath: String? = null,
    val canNavigateUp: Boolean = false,
)

data class PendingMediaDeleteRequest(
    val id: Long = System.nanoTime(),
    val sender: IntentSender,
    val candidateUriStrings: List<String>,
)

data class VaultUiState(
    val isLocked: Boolean = true,
    val biometricVerified: Boolean = false,
    val hasMediaAccess: Boolean = false,
    val hasAllFilesAccess: Boolean = false,
    val selectedCategory: VaultCategory? = null,
    val isExternalSafActive: Boolean = false,
    val storageMode: VaultStorageMode = VaultStorageMode.INTERNAL,
    val storageLabel: String = "Isolated Encrypted App Vault (AES-256)",
    val entries: List<VaultFileEntry> = emptyList(),
    val transferState: VaultTransferUiState = VaultTransferUiState.Idle,
    val statusMessage: String? = null,
    val isErrorStatus: Boolean = false,
    val activePlayback: VaultPlaybackSession? = null,
    val devicePicker: VaultDevicePickerUiState = VaultDevicePickerUiState(),
    val pendingDeleteRequest: PendingMediaDeleteRequest? = null,
    val pendingUnremovedOriginals: List<PendingOriginalDeletion> = emptyList(),
    val isPrivateBrowserOpen: Boolean = false,
    val browserDownloadState: VaultBrowserDownloadState = VaultBrowserDownloadState(),
)

class VaultViewModel(application: Application) : AndroidViewModel(application) {

    internal val appPreferences = AppPreferences.getInstance(application)
    internal val clipboardDetector = ClipboardDetector(application.applicationContext)
    internal val vaultCipher = VaultCipher(application.applicationContext)
    internal val repository = SafVaultRepository(application.applicationContext, vaultCipher)
    internal val deviceBrowser = DeviceMediaBrowser(application.applicationContext)
    internal val requestRateLimiter = RequestRateLimiter()
    internal val vaultCookieVault = CookieVaultManager.getInstance(
        context = application.applicationContext,
        profile = BrowserProfile.VAULT,
    )
    internal val vaultWebViewSniffer by lazy {
        com.example.engine.extractor.WebViewStreamSniffer(
            application.applicationContext,
            vaultCookieVault,
        )
    }
    internal val vaultInstagramDownloader = InstagramVaultDownloader(
        context = application.applicationContext,
        vaultRepository = repository,
        backendBaseUrlProvider = { appPreferences.ytDlpBackendUrl.value },
        cookieVault = vaultCookieVault,
        webViewSniffer = vaultWebViewSniffer,
    )
    val rateLimiterStatus: StateFlow<RateLimiterUiStatus> = requestRateLimiter.status

    val vaultSyncedDomains: StateFlow<List<String>> = vaultCookieVault.syncedDomains
    val vaultStoredCookieCount: StateFlow<Int> = vaultCookieVault.storedCookieCount
    val vaultPermanentCookieLock: StateFlow<Boolean> = vaultCookieVault.keepForeverEnabled
    internal val _vaultBrowserStatusMessage = MutableStateFlow<String?>(null)
    val vaultBrowserStatusMessage: StateFlow<String?> = _vaultBrowserStatusMessage.asStateFlow()

    val instagramDownloadState: StateFlow<InstagramDownloadUiState> = vaultInstagramDownloader.state
    val instagramCooldownSec: StateFlow<Int> = vaultInstagramDownloader.cooldownRemainingSec

    internal val _showInstagramSheet = MutableStateFlow(false)
    val showInstagramSheet: StateFlow<Boolean> = _showInstagramSheet.asStateFlow()

    internal val _instagramSheetUrl = MutableStateFlow("")
    val instagramSheetUrl: StateFlow<String> = _instagramSheetUrl.asStateFlow()

    internal val browserDownloadEngine by lazy {
        VaultBrowserDownloadEngine(
            context = application.applicationContext,
            vaultRepository = repository,
            cookieVault = vaultCookieVault,
            rateLimiter = requestRateLimiter,
            backendBaseUrlProvider = { appPreferences.ytDlpBackendUrl.value },
        )
    }

    val noScreenshotEnabled: StateFlow<Boolean> = appPreferences.noScreenshotEnabled
    val ytDlpBackendUrl: StateFlow<String> = appPreferences.ytDlpBackendUrl
    val vaultCoverPath: StateFlow<String?> = appPreferences.vaultCoverPath

    internal val _inspectorState = MutableStateFlow<VaultInspectorUiState>(VaultInspectorUiState.Idle)
    val inspectorState: StateFlow<VaultInspectorUiState> = _inspectorState.asStateFlow()

    internal val _vaultSessionVolume = MutableStateFlow(0f)
    val vaultSessionVolume: StateFlow<Float> = _vaultSessionVolume.asStateFlow()

    internal val _uiState = MutableStateFlow(VaultUiState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    internal var activeTransferJob: Job? = null
    internal var pickerLoadJob: Job? = null
    internal var browserDownloadJob: Job? = null
    internal var browserInspectJob: Job? = null
    internal val browserDownloadCancelled = AtomicBoolean(false)

    @Volatile
    internal var awaitingExternalSystemFlow: Boolean = false

    init {
        viewModelScope.launch(Dispatchers.IO) {
            VaultTempShareHelper.clearTempShareCache(getApplication())
            refreshStorageAndPermissionState()
        }
    }

    fun getCipher(): VaultCipher = vaultCipher

    fun beginExternalSystemFlow() {
        awaitingExternalSystemFlow = true
    }

    fun endExternalSystemFlow() {
        awaitingExternalSystemFlow = false
    }

    fun isAwaitingExternalSystemFlow(): Boolean = awaitingExternalSystemFlow

    fun setVaultSessionVolume(volume: Float) {
        _vaultSessionVolume.value = volume.coerceIn(0f, 1f)
    }

    fun unlockAfterBiometricVerification(noticeMessage: String? = null) {
        _vaultSessionVolume.value = 0f
        viewModelScope.launch {
            refreshStorageAndPermissionState(noticeMessage = noticeMessage, unlock = true)
            if (_uiState.value.hasAllFilesAccess && _uiState.value.pendingUnremovedOriginals.isNotEmpty()) {
                performPendingOriginalDeletions()
            }
            refreshEntries()
        }
    }

    fun refreshPermissionAndEntries() {
        viewModelScope.launch {
            refreshStorageAndPermissionState()
            if (!_uiState.value.isLocked) {
                if (_uiState.value.hasAllFilesAccess && _uiState.value.pendingUnremovedOriginals.isNotEmpty()) {
                    performPendingOriginalDeletions()
                }
                refreshEntries()
                if (_uiState.value.devicePicker.isOpen) {
                    reloadDevicePickerItems()
                }
            }
        }
    }

    internal suspend fun refreshStorageAndPermissionState(
        noticeMessage: String? = _uiState.value.statusMessage,
        unlock: Boolean = false,
    ) {
        val hasFilesAccess = repository.hasAllFilesAccess()
        val hasMedia = repository.hasMediaReadAccess()
        val mode = runCatching { repository.getActiveStorageMode() }.getOrDefault(VaultStorageMode.INTERNAL)
        val label = runCatching { repository.getStorageDisplayLabel() }
            .getOrDefault("Isolated Encrypted App Vault (AES-256)")
        _uiState.update {
            it.copy(
                isLocked = if (unlock) false else it.isLocked,
                biometricVerified = if (unlock) true else it.biometricVerified,
                hasMediaAccess = hasMedia,
                hasAllFilesAccess = hasFilesAccess,
                isExternalSafActive = mode != VaultStorageMode.INTERNAL,
                storageMode = mode,
                storageLabel = label,
                statusMessage = noticeMessage,
                isErrorStatus = if (unlock) false else it.isErrorStatus,
            )
        }
    }

    fun selectCategory(category: VaultCategory?) {
        _uiState.update {
            it.copy(
                selectedCategory = category,
                isPrivateBrowserOpen = false,
                statusMessage = null,
            )
        }
    }

    fun openPrivateBrowser() {
        activateVaultBrowserCookies()
        _uiState.update {
            it.copy(
                isPrivateBrowserOpen = true,
                selectedCategory = null,
                statusMessage = null,
            )
        }
    }

    fun closePrivateBrowser() {
        _uiState.update { it.copy(isPrivateBrowserOpen = false) }
        wipeLiveSessionOnVaultBrowserExit()
    }

    fun activateVaultBrowserCookies() {
        viewModelScope.launch {
            vaultCookieVault.activateProfileSessionInWebView()
        }
    }

    fun wipeLiveSessionOnVaultBrowserExit() {
        viewModelScope.launch {
            vaultCookieVault.wipeLiveChromiumSessionData()
        }
    }

    fun toggleVaultPermanentCookieLock() {
        val next = !vaultCookieVault.keepForeverEnabled.value
        vaultCookieVault.setKeepForeverEnabled(next)
        _vaultBrowserStatusMessage.value = if (next) {
            "Isolated Vault session lock ON — logins stay inside Vault only."
        } else {
            "Ephemeral Vault session mode ON — cookies wipe on exit."
        }
    }

    fun syncVaultBrowserSession(url: String, silent: Boolean = false) {
        viewModelScope.launch {
            val syncedCount = vaultCookieVault.syncFromWebView(url)
            if (!silent || syncedCount > 0) {
                _vaultBrowserStatusMessage.value = if (syncedCount > 0) {
                    "Encrypted & isolated $syncedCount Vault session cookies."
                } else {
                    "No Vault session cookies captured yet — sign in once, then tap Sync."
                }
            }
        }
    }

    fun clearVaultBrowserCookies() {
        viewModelScope.launch {
            vaultCookieVault.clearAllCookies()
            _vaultBrowserStatusMessage.value = "Isolated Vault cookie store cleared."
        }
    }

    fun clearVaultBrowserStatusMessage() {
        _vaultBrowserStatusMessage.value = null
    }

    fun downloadSelectedCandidate(candidate: ResolvedMediaCandidate) {
        if (_uiState.value.isLocked || browserDownloadJob?.isActive == true) return
        val currentDlState = _uiState.value.browserDownloadState
        val pageUrl = currentDlState.activePageUrl.ifBlank { candidate.stream.streamUrl }
        val pageTitle = currentDlState.title.takeIf { it.isNotBlank() } ?: candidate.stream.title
        browserDownloadCancelled.set(false)
        browserDownloadJob = viewModelScope.launch {
            try {
                val ok = browserDownloadEngine.downloadResolvedCandidateToVault(
                    candidate = candidate,
                    pageUrl = pageUrl,
                    pageTitle = pageTitle,
                    isCancelled = { browserDownloadCancelled.get() },
                    onState = { dlState ->
                        _uiState.update { it.copy(browserDownloadState = dlState) }
                    },
                )
                if (ok) {
                    refreshEntries()
                    delay(4_000L)
                    if (_uiState.value.browserDownloadState.phase == VaultBrowserDownloadPhase.COMPLETED) {
                        _uiState.update { it.copy(browserDownloadState = VaultBrowserDownloadState()) }
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        browserDownloadState = VaultBrowserDownloadState(
                            phase = VaultBrowserDownloadPhase.IDLE,
                        ),
                    )
                }
            }
        }
    }

    fun setYtDlpBackendUrl(url: String) {
        appPreferences.setYtDlpBackendUrl(url)
    }

    fun openInstagramResolverSheet(initialUrl: String? = null, autoResolve: Boolean = false) {
        if (_uiState.value.isLocked) return
        val raw = initialUrl?.trim().orEmpty().ifBlank {
            clipboardDetector.readClipboardUrl()?.url.orEmpty()
        }
        val normalized = InstagramUrlHelper.extractAndNormalizeFromText(raw) ?: raw
        _instagramSheetUrl.value = normalized
        _showInstagramSheet.value = true
        if (autoResolve && InstagramUrlHelper.extractAndNormalizeFromText(normalized) != null) {
            vaultInstagramDownloader.resolveInstagramUrl(normalized)
        }
    }

    fun dismissInstagramResolverSheet() {
        _showInstagramSheet.value = false
        val current = vaultInstagramDownloader.state.value
        if (current is InstagramDownloadUiState.SavedToVault || current is InstagramDownloadUiState.Error) {
            vaultInstagramDownloader.resetState()
        }
    }

    fun resolveInstagramUrl(rawUrl: String) {
        val normalized = InstagramUrlHelper.extractAndNormalizeFromText(rawUrl) ?: rawUrl.trim()
        _instagramSheetUrl.value = normalized
        vaultInstagramDownloader.resolveInstagramUrl(normalized)
    }

    fun selectInstagramCarouselItem(index: Int) {
        vaultInstagramDownloader.selectCarouselItem(index)
    }

    fun downloadInstagramPreviewToVault() {
        vaultInstagramDownloader.downloadPreviewToVault()
    }

    fun cancelInstagramDownload() {
        vaultInstagramDownloader.cancelActiveOperation()
    }

    fun inspectCurrentPage(
        pageUrl: String,
        snapshot: VaultCaptureSnapshot? = null,
        domVideoUrls: List<String> = emptyList(),
        sniffedVideoUrls: List<String> = emptyList(),
        sniffedAudioUrls: List<String> = emptyList(),
        interceptedMedia: List<InterceptedMediaRequest> = emptyList(),
    ) {
        if (_uiState.value.isLocked) return
        if (browserDownloadJob?.isActive == true) return
        val sanitized = UrlSanitizer.sanitizePublicUrl(pageUrl)
        val cleanPageUrl = sanitized.sanitizedUrl.ifBlank { pageUrl.trim() }

        when (val acquired = requestRateLimiter.tryAcquire()) {
            is RateLimitAcquireResult.Blocked -> {
                _inspectorState.value = VaultInspectorUiState.Failed(
                    reason = acquired.reason,
                    pageUrl = cleanPageUrl,
                    lastUrlInput = cleanPageUrl,
                )
                return
            }
            RateLimitAcquireResult.Acquired -> Unit
        }

        browserInspectJob?.cancel()
        _inspectorState.value = VaultInspectorUiState.Inspecting(
            pageUrl = cleanPageUrl,
            snapshot = snapshot,
        )
        browserInspectJob = viewModelScope.launch {
            var observedHttpStatus: Int? = null
            try {
                val extraVideos = (snapshot?.domCandidateUrls.orEmpty() + domVideoUrls + sniffedVideoUrls).distinct()
                val result = browserDownloadEngine.inspectStreamMetadata(
                    pageUrl = cleanPageUrl,
                    snapshot = snapshot,
                    interceptedMedia = interceptedMedia,
                    extraSniffedVideos = extraVideos,
                    extraSniffedAudios = sniffedAudioUrls.distinct(),
                )
                if (result is VaultInspectorUiState.PreviewReady) {
                    observedHttpStatus = 200
                }
                _inspectorState.value = result
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                _inspectorState.value = VaultInspectorUiState.Failed(
                    reason = t.message ?: "Unable to inspect URL.",
                    pageUrl = cleanPageUrl,
                    lastUrlInput = cleanPageUrl,
                )
            } finally {
                requestRateLimiter.releaseAndArmCooldown(observedHttpStatus)
            }
        }
    }

    fun reInspectManualUrl(customUrl: String) {
        val trimmed = customUrl.trim()
        if (trimmed.isBlank()) return
        inspectCurrentPage(
            pageUrl = trimmed,
            snapshot = null,
            domVideoUrls = emptyList(),
            sniffedVideoUrls = emptyList(),
            sniffedAudioUrls = emptyList(),
            interceptedMedia = emptyList(),
        )
    }

    fun selectInspectorCandidate(index: Int) {
        val current = _inspectorState.value as? VaultInspectorUiState.PreviewReady ?: return
        _inspectorState.value = VaultInspectorUiState.PreviewReady(
            metadata = current.metadata.withSelectedIndex(index),
        )
    }

    fun confirmInspectorDownload(overrideStreamUrl: String? = null) {
        if (_uiState.value.isLocked || browserDownloadJob?.isActive == true) return
        val current = _inspectorState.value as? VaultInspectorUiState.PreviewReady ?: return
        val meta = current.metadata
        val baseCandidate = meta.selectedCandidate ?: return
        val manualUrl = overrideStreamUrl?.trim()?.takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }
        val finalCandidate = if (manualUrl != null &&
            manualUrl != meta.pageUrl &&
            manualUrl != baseCandidate.stream.streamUrl
        ) {
            baseCandidate.copy(
                stream = baseCandidate.stream.copy(
                    streamUrl = manualUrl,
                    isHls = manualUrl.contains(".m3u8", ignoreCase = true),
                ),
            )
        } else {
            baseCandidate
        }

        browserDownloadCancelled.set(false)
        _inspectorState.value = VaultInspectorUiState.Downloading(
            metadata = meta,
            selectedCandidate = finalCandidate,
            progress = 0.02f,
            stageLabel = "Starting download to Vault...",
        )

        browserDownloadJob = viewModelScope.launch {
            try {
                val sanitizedOrigin = UrlSanitizer.sanitizePublicUrl(meta.pageUrl).cleanOrigin
                    .ifBlank { meta.referer }
                val ok = browserDownloadEngine.downloadResolvedCandidateToVault(
                    candidate = finalCandidate,
                    pageUrl = meta.pageUrl,
                    pageTitle = meta.title,
                    sessionReferer = sanitizedOrigin,
                    isCancelled = { browserDownloadCancelled.get() },
                    onState = { dlState ->
                        _uiState.update { it.copy(browserDownloadState = dlState) }
                        when (dlState.phase) {
                            VaultBrowserDownloadPhase.DOWNLOADING,
                            VaultBrowserDownloadPhase.MERGING,
                            VaultBrowserDownloadPhase.ENCRYPTING,
                            VaultBrowserDownloadPhase.EXTRACTING,
                            VaultBrowserDownloadPhase.INSPECTING,
                            -> {
                                _inspectorState.value = VaultInspectorUiState.Downloading(
                                    metadata = meta,
                                    selectedCandidate = finalCandidate,
                                    progress = dlState.progress,
                                    bytesDownloaded = dlState.bytesDownloaded,
                                    totalBytes = dlState.totalBytes,
                                    speedBytesPerSec = dlState.speedBytesPerSec,
                                    stageLabel = dlState.message ?: "Downloading...",
                                )
                            }
                            VaultBrowserDownloadPhase.COMPLETED -> {
                                _inspectorState.value = VaultInspectorUiState.Completed(
                                    title = meta.title,
                                    pageUrl = meta.pageUrl,
                                )
                            }
                            VaultBrowserDownloadPhase.ERROR -> {
                                _inspectorState.value = VaultInspectorUiState.Failed(
                                    reason = dlState.message ?: "Video download failed.",
                                    pageUrl = meta.pageUrl,
                                    lastUrlInput = finalCandidate.stream.streamUrl,
                                    debugDetails = meta.debugTrace,
                                )
                            }
                            else -> Unit
                        }
                    },
                )
                if (ok) {
                    refreshEntries()
                    delay(3_200L)
                    if (_uiState.value.browserDownloadState.phase == VaultBrowserDownloadPhase.COMPLETED) {
                        _uiState.update { it.copy(browserDownloadState = VaultBrowserDownloadState()) }
                    }
                    if (_inspectorState.value is VaultInspectorUiState.Completed) {
                        _inspectorState.value = VaultInspectorUiState.Idle
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(browserDownloadState = VaultBrowserDownloadState()) }
                _inspectorState.value = VaultInspectorUiState.Idle
            }
        }
    }

    fun dismissInspector() {
        browserInspectJob?.cancel()
        browserInspectJob = null
        val current = _inspectorState.value
        if (current is VaultInspectorUiState.Downloading) {
            cancelBrowserDownload()
        }
        _inspectorState.value = VaultInspectorUiState.Idle
    }

    fun cancelBrowserDownload() {
        browserDownloadCancelled.set(true)
        browserDownloadJob?.cancel()
        browserDownloadJob = null
        _uiState.update {
            it.copy(
                browserDownloadState = VaultBrowserDownloadState(
                    phase = VaultBrowserDownloadPhase.IDLE,
                ),
            )
        }
        if (_inspectorState.value is VaultInspectorUiState.Downloading) {
            _inspectorState.value = VaultInspectorUiState.Idle
        }
    }

    fun dismissBrowserDownloadStatus() {
        if (!_uiState.value.browserDownloadState.isActive) {
            _uiState.update { it.copy(browserDownloadState = VaultBrowserDownloadState()) }
        }
    }

    fun lockVaultNow() {
        awaitingExternalSystemFlow = false
        _vaultSessionVolume.value = 0f
        activeTransferJob?.cancel()
        activeTransferJob = null
        pickerLoadJob?.cancel()
        pickerLoadJob = null
        browserInspectJob?.cancel()
        browserInspectJob = null
        browserDownloadCancelled.set(true)
        browserDownloadJob?.cancel()
        browserDownloadJob = null
        _showInstagramSheet.value = false
        vaultInstagramDownloader.cancelActiveOperation()
        vaultInstagramDownloader.resetState()
        _inspectorState.value = VaultInspectorUiState.Idle
        VaultTempShareHelper.clearTempShareCache(getApplication())
        _uiState.update {
            it.copy(
                isLocked = true,
                biometricVerified = false,
                selectedCategory = null,
                isPrivateBrowserOpen = false,
                browserDownloadState = VaultBrowserDownloadState(),
                entries = emptyList(),
                activePlayback = null,
                transferState = VaultTransferUiState.Idle,
                devicePicker = VaultDevicePickerUiState(),
                pendingDeleteRequest = null,
            )
        }
    }

    fun refreshEntries() {
        viewModelScope.launch {
            val items = runCatching { repository.listVaultEntries() }.getOrDefault(emptyList())
            val hasFilesAccess = repository.hasAllFilesAccess()
            val hasMedia = repository.hasMediaReadAccess()
            val mode = runCatching { repository.getActiveStorageMode() }.getOrDefault(VaultStorageMode.INTERNAL)
            val label = runCatching { repository.getStorageDisplayLabel() }
                .getOrDefault("Isolated Encrypted App Vault (AES-256)")
            _uiState.update {
                it.copy(
                    entries = items,
                    hasMediaAccess = hasMedia,
                    hasAllFilesAccess = hasFilesAccess,
                    isExternalSafActive = mode != VaultStorageMode.INTERNAL,
                    storageMode = mode,
                    storageLabel = label,
                )
            }
        }
    }

    // ---- Built-In In-App Device Media & Files Explorer ----


    override fun onCleared() {
        super.onCleared()
        activeTransferJob?.cancel()
        pickerLoadJob?.cancel()
        browserInspectJob?.cancel()
        browserDownloadCancelled.set(true)
        browserDownloadJob?.cancel()
        requestRateLimiter.close()
        VaultTempShareHelper.clearTempShareCache(getApplication())
    }
}
