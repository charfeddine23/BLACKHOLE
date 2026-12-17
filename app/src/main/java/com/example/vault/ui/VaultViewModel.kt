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

    private val appPreferences = AppPreferences.getInstance(application)
    private val clipboardDetector = ClipboardDetector(application.applicationContext)
    private val vaultCipher = VaultCipher(application.applicationContext)
    private val repository = SafVaultRepository(application.applicationContext, vaultCipher)
    private val deviceBrowser = DeviceMediaBrowser(application.applicationContext)
    private val requestRateLimiter = RequestRateLimiter()
    private val vaultCookieVault = CookieVaultManager.getInstance(
        context = application.applicationContext,
        profile = BrowserProfile.VAULT,
    )
    private val vaultWebViewSniffer by lazy {
        com.example.engine.extractor.WebViewStreamSniffer(
            application.applicationContext,
            vaultCookieVault,
        )
    }
    private val vaultInstagramDownloader = InstagramVaultDownloader(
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
    private val _vaultBrowserStatusMessage = MutableStateFlow<String?>(null)
    val vaultBrowserStatusMessage: StateFlow<String?> = _vaultBrowserStatusMessage.asStateFlow()

    val instagramDownloadState: StateFlow<InstagramDownloadUiState> = vaultInstagramDownloader.state
    val instagramCooldownSec: StateFlow<Int> = vaultInstagramDownloader.cooldownRemainingSec

    private val _showInstagramSheet = MutableStateFlow(false)
    val showInstagramSheet: StateFlow<Boolean> = _showInstagramSheet.asStateFlow()

    private val _instagramSheetUrl = MutableStateFlow("")
    val instagramSheetUrl: StateFlow<String> = _instagramSheetUrl.asStateFlow()

    private val browserDownloadEngine by lazy {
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

    private val _inspectorState = MutableStateFlow<VaultInspectorUiState>(VaultInspectorUiState.Idle)
    val inspectorState: StateFlow<VaultInspectorUiState> = _inspectorState.asStateFlow()

    private val _vaultSessionVolume = MutableStateFlow(0f)
    val vaultSessionVolume: StateFlow<Float> = _vaultSessionVolume.asStateFlow()

    private val _uiState = MutableStateFlow(VaultUiState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    private var activeTransferJob: Job? = null
    private var pickerLoadJob: Job? = null
    private var browserDownloadJob: Job? = null
    private var browserInspectJob: Job? = null
    private val browserDownloadCancelled = AtomicBoolean(false)

    @Volatile
    private var awaitingExternalSystemFlow: Boolean = false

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

    private suspend fun refreshStorageAndPermissionState(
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

    fun openDevicePicker(
        category: VaultCategory,
        browseFolders: Boolean = false,
    ) {
        val rootPath = deviceBrowser.getExternalStorageRoot().absolutePath
        _uiState.update {
            it.copy(
                devicePicker = VaultDevicePickerUiState(
                    isOpen = true,
                    category = category,
                    browseFoldersMode = browseFolders || category == VaultCategory.FILES,
                    isLoading = true,
                    items = emptyList(),
                    selectedUris = emptySet(),
                    currentDirectoryPath = if (browseFolders || category == VaultCategory.FILES) rootPath else null,
                    canNavigateUp = false,
                ),
            )
        }
        reloadDevicePickerItems()
    }

    fun setDevicePickerBrowseMode(browseFolders: Boolean) {
        val current = _uiState.value.devicePicker
        val rootPath = deviceBrowser.getExternalStorageRoot().absolutePath
        _uiState.update {
            it.copy(
                devicePicker = current.copy(
                    browseFoldersMode = browseFolders,
                    isLoading = true,
                    selectedUris = emptySet(),
                    currentDirectoryPath = if (browseFolders) (current.currentDirectoryPath ?: rootPath) else null,
                    canNavigateUp = browseFolders && current.currentDirectoryPath != null &&
                        current.currentDirectoryPath != rootPath,
                ),
            )
        }
        reloadDevicePickerItems()
    }

    fun navigateToDeviceDirectory(dirPath: String) {
        val rootPath = deviceBrowser.getExternalStorageRoot().absolutePath
        _uiState.update {
            it.copy(
                devicePicker = it.devicePicker.copy(
                    browseFoldersMode = true,
                    isLoading = true,
                    currentDirectoryPath = dirPath,
                    canNavigateUp = dirPath != rootPath,
                ),
            )
        }
        reloadDevicePickerItems()
    }

    fun navigateUpDeviceDirectory(): Boolean {
        val picker = _uiState.value.devicePicker
        if (!picker.isOpen || !picker.browseFoldersMode) return false
        val rootPath = deviceBrowser.getExternalStorageRoot().absolutePath
        val currPath = picker.currentDirectoryPath ?: return false
        if (currPath == rootPath) return false
        val parent = File(currPath).parentFile ?: return false
        val targetPath = if (parent.absolutePath.startsWith(rootPath)) parent.absolutePath else rootPath
        navigateToDeviceDirectory(targetPath)
        return true
    }

    fun reloadDevicePickerItems() {
        pickerLoadJob?.cancel()
        pickerLoadJob = viewModelScope.launch {
            val snapshot = _uiState.value.devicePicker
            if (!snapshot.isOpen) return@launch
            _uiState.update {
                it.copy(
                    hasMediaAccess = repository.hasMediaReadAccess(),
                    hasAllFilesAccess = repository.hasAllFilesAccess(),
                    devicePicker = it.devicePicker.copy(isLoading = true),
                )
            }
            val loadedItems = if (snapshot.browseFoldersMode) {
                val root = deviceBrowser.getExternalStorageRoot()
                val dir = snapshot.currentDirectoryPath?.let(::File) ?: root
                val dirItems = if (repository.hasAllFilesAccess() || dir.canRead()) {
                    deviceBrowser.listDeviceDirectory(dir)
                } else {
                    emptyList()
                }
                dirItems.ifEmpty {
                    if (dir.absolutePath == root.absolutePath && !repository.hasAllFilesAccess()) {
                        deviceBrowser.queryDeviceMedia(VaultCategory.FILES)
                    } else {
                        emptyList()
                    }
                }
            } else {
                deviceBrowser.queryDeviceMedia(snapshot.category)
            }
            _uiState.update {
                it.copy(
                    devicePicker = it.devicePicker.copy(
                        isLoading = false,
                        items = loadedItems,
                    ),
                )
            }
        }
    }

    fun togglePickerSelection(uriString: String) {
        _uiState.update { state ->
            val curr = state.devicePicker.selectedUris
            val next = if (uriString in curr) curr - uriString else curr + uriString
            state.copy(devicePicker = state.devicePicker.copy(selectedUris = next))
        }
    }

    fun clearPickerSelection() {
        _uiState.update { it.copy(devicePicker = it.devicePicker.copy(selectedUris = emptySet())) }
    }

    fun closeDevicePicker() {
        pickerLoadJob?.cancel()
        pickerLoadJob = null
        _uiState.update {
            it.copy(devicePicker = VaultDevicePickerUiState())
        }
    }

    fun moveSelectedDeviceItemsToVault() {
        if (activeTransferJob?.isActive == true) return
        val picker = _uiState.value.devicePicker
        val selectedItems = picker.items.filter { !it.isDirectory && it.uriString in picker.selectedUris }
        if (selectedItems.isEmpty()) return

        _uiState.update {
            it.copy(devicePicker = it.devicePicker.copy(isOpen = false, selectedUris = emptySet()))
        }

        activeTransferJob = viewModelScope.launch {
            var movedCount = 0
            var originalsDeletedCount = 0
            val pendingMediaUris = LinkedHashSet<Uri>()
            val pendingOriginals = mutableListOf<PendingOriginalDeletion>()
            var recoverableSenderQ: IntentSender? = null
            var lastCategory = picker.category

            try {
                for ((index, item) in selectedItems.withIndex()) {
                    val uri = Uri.parse(item.uriString)
                    repository.moveMediaToVault(
                        sourceUri = uri,
                        fallbackCategory = item.category,
                        deleteOriginal = true,
                    ).collect { progress ->
                        when (progress.stage) {
                            VaultTransferStage.COMPLETED -> {
                                movedCount++
                                if (progress.originalDeleted) {
                                    originalsDeletedCount++
                                } else {
                                    pendingMediaUris.add(uri)
                                    progress.resolvedMediaUris.forEach { rawUri ->
                                        runCatching { Uri.parse(rawUri) }.getOrNull()?.let { pendingMediaUris.add(it) }
                                    }
                                    pendingOriginals.add(
                                        PendingOriginalDeletion(
                                            uriString = item.uriString,
                                            filePath = progress.resolvedOriginalPath ?: item.filePath,
                                            displayName = progress.metadata.originalName,
                                            category = item.category,
                                            resolvedMediaUris = progress.resolvedMediaUris,
                                        ),
                                    )
                                    if (recoverableSenderQ == null && progress.recoverableDeleteSender != null) {
                                        recoverableSenderQ = progress.recoverableDeleteSender
                                    }
                                }
                                lastCategory = SafVaultRepository.classifyCategory(
                                    progress.metadata.originalName,
                                    progress.metadata.mimeType,
                                )
                            }
                            else -> {
                                val stepLabel = if (selectedItems.size > 1) {
                                    "(${index + 1}/${selectedItems.size}) ${progress.metadata.originalName}"
                                } else {
                                    progress.metadata.originalName
                                }
                                _uiState.update {
                                    it.copy(
                                        transferState = VaultTransferUiState.Running(
                                            progress = progress.fraction,
                                            bytesProcessed = progress.bytesProcessed,
                                            totalBytes = progress.totalBytes,
                                            stage = progress.stage,
                                            label = stepLabel,
                                        ),
                                        statusMessage = null,
                                    )
                                }
                            }
                        }
                    }
                }

                val deleteSender = if (pendingMediaUris.isNotEmpty()) {
                    repository.buildMediaStoreDeleteSender(pendingMediaUris.toList()) ?: recoverableSenderQ
                } else {
                    null
                }

                val deleteRequest = deleteSender?.let { sender ->
                    PendingMediaDeleteRequest(
                        sender = sender,
                        candidateUriStrings = pendingMediaUris.map { it.toString() },
                    )
                }

                val message = when {
                    movedCount == 0 -> "No files were moved."
                    originalsDeletedCount == movedCount ->
                        "Encrypted $movedCount file(s) in Vault and permanently deleted originals from device & gallery."
                    deleteRequest != null ->
                        "Encrypted $movedCount file(s) in Vault — approve the system dialog to permanently delete originals."
                    else ->
                        "Encrypted $movedCount file(s) in Vault, but could not remove originals without All Files Access."
                }

                _uiState.update {
                    it.copy(
                        transferState = VaultTransferUiState.Idle,
                        selectedCategory = it.selectedCategory ?: lastCategory,
                        statusMessage = message,
                        isErrorStatus = deleteRequest == null && pendingOriginals.isNotEmpty(),
                        pendingDeleteRequest = deleteRequest,
                        pendingUnremovedOriginals = (it.pendingUnremovedOriginals + pendingOriginals)
                            .distinctBy { entry -> entry.uriString },
                    )
                }
                refreshEntries()
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        transferState = VaultTransferUiState.Idle,
                        statusMessage = if (movedCount > 0) {
                            "Encrypted and moved $movedCount file(s); remaining transfer cancelled."
                        } else {
                            "File transfer cancelled."
                        },
                        isErrorStatus = false,
                    )
                }
                refreshEntries()
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        transferState = VaultTransferUiState.Idle,
                        statusMessage = t.message ?: "Failed to move and encrypt selected files into Vault.",
                        isErrorStatus = true,
                    )
                }
                refreshEntries()
            }
        }
    }

    fun consumePendingMediaDeleteSender(deletedBySystem: Boolean) {
        viewModelScope.launch {
            val candidateUriStrings = _uiState.value.pendingDeleteRequest?.candidateUriStrings.orEmpty()
            if (deletedBySystem && candidateUriStrings.isNotEmpty()) {
                repository.cleanupMediaStoreAfterSystemDelete(candidateUriStrings.map(Uri::parse))
            }
            val remainingUnremoved = if (deletedBySystem) {
                _uiState.value.pendingUnremovedOriginals.filterNot { item ->
                    val matchesBatch = item.uriString in candidateUriStrings ||
                        item.resolvedMediaUris.any { it in candidateUriStrings }
                    matchesBatch && repository.isMediaOriginalGone(item.uriString, item.filePath)
                }
            } else {
                _uiState.value.pendingUnremovedOriginals
            }

            val msg = when {
                deletedBySystem && remainingUnremoved.isEmpty() ->
                    "File encrypted and original copy permanently deleted from device & gallery."
                deletedBySystem ->
                    "Media removed; ${remainingUnremoved.size} file(s) still require All Files Access to delete originals."
                else ->
                    "Encrypted in Vault, but original copy remains on device — you can delete it below."
            }

            _uiState.update {
                it.copy(
                    pendingDeleteRequest = null,
                    pendingUnremovedOriginals = remainingUnremoved,
                    statusMessage = msg,
                    isErrorStatus = !deletedBySystem || remainingUnremoved.isNotEmpty(),
                )
            }
            refreshEntries()
        }
    }

    fun retryDeletePendingOriginals() {
        viewModelScope.launch {
            performPendingOriginalDeletions()
            refreshEntries()
        }
    }

    fun dismissPendingUnremovedOriginals() {
        _uiState.update { it.copy(pendingUnremovedOriginals = emptyList()) }
    }

    private suspend fun performPendingOriginalDeletions() {
        val pending = _uiState.value.pendingUnremovedOriginals
        if (pending.isEmpty()) return

        var deletedNow = 0
        val stillRemaining = mutableListOf<PendingOriginalDeletion>()
        val mediaUrisForSender = LinkedHashSet<Uri>()

        for (item in pending) {
            val deleted = repository.forceDeletePendingOriginal(item)
            if (deleted) {
                deletedNow++
            } else {
                stillRemaining.add(item)
                mediaUrisForSender.add(Uri.parse(item.uriString))
                item.resolvedMediaUris.forEach { raw ->
                    runCatching { Uri.parse(raw) }.getOrNull()?.let { mediaUrisForSender.add(it) }
                }
            }
        }

        val sender = if (stillRemaining.isNotEmpty()) {
            repository.buildMediaStoreDeleteSender(mediaUrisForSender.toList())
        } else {
            null
        }
        val deleteRequest = sender?.let {
            PendingMediaDeleteRequest(
                sender = it,
                candidateUriStrings = mediaUrisForSender.map { u -> u.toString() },
            )
        }

        val msg = when {
            stillRemaining.isEmpty() && deletedNow > 0 ->
                "Permanently deleted all original copies ($deletedNow) from device & gallery."
            deletedNow > 0 ->
                "Deleted $deletedNow copy(s); ${stillRemaining.size} file(s) require All Files Access."
            deleteRequest != null ->
                "Approve the system dialog to finish removing remaining copies from gallery."
            else ->
                "Could not delete ${stillRemaining.size} file(s) from device — enable All Files Access to continue."
        }

        _uiState.update {
            it.copy(
                pendingUnremovedOriginals = stillRemaining,
                pendingDeleteRequest = deleteRequest,
                statusMessage = msg,
                isErrorStatus = stillRemaining.isNotEmpty() && deleteRequest == null,
            )
        }
    }

    // ---- Internal Vault Storage Mode ----

    fun revertToInternalVaultStorage() {
        viewModelScope.launch {
            runCatching { repository.revertToInternalVaultStorage() }
            refreshStorageAndPermissionState(
                noticeMessage = "Isolated encrypted internal Vault enabled (AES-256).",
            )
            _uiState.update { it.copy(isErrorStatus = false) }
            refreshEntries()
        }
    }

    fun selectSafExternalFolder(treeUri: Uri) {
        viewModelScope.launch {
            val ok = runCatching { repository.persistSafTreeUri(treeUri) }.getOrDefault(false)
            if (ok) {
                refreshStorageAndPermissionState(
                    noticeMessage = "Custom external storage folder (SAF) activated.",
                )
                _uiState.update { it.copy(isErrorStatus = false) }
                refreshEntries()
            } else {
                reportStatusError("Cannot write to selected folder. Choose another folder and grant access.")
            }
        }
    }

    fun selectPhoneDownloadsVaultStorage() {
        viewModelScope.launch {
            val ok = runCatching { repository.activatePhoneDownloadsVault() }.getOrDefault(false)
            if (ok) {
                refreshStorageAndPermissionState(
                    noticeMessage = "Hidden Vault folder enabled inside phone storage.",
                )
                _uiState.update { it.copy(isErrorStatus = false) }
                refreshEntries()
            } else {
                reportStatusError("This mode requires granting All Files Access permission first.")
            }
        }
    }

    fun moveMediaToVault(
        sourceUri: Uri,
        fallbackCategory: VaultCategory = _uiState.value.selectedCategory ?: VaultCategory.VIDEOS,
    ) {
        if (activeTransferJob?.isActive == true) return
        if (_uiState.value.isLocked) {
            _uiState.update {
                it.copy(
                    statusMessage = "Unlock the Vault with biometrics first.",
                    isErrorStatus = true,
                )
            }
            return
        }

        activeTransferJob = viewModelScope.launch {
            try {
                repository.moveMediaToVault(
                    sourceUri = sourceUri,
                    fallbackCategory = fallbackCategory,
                    deleteOriginal = true,
                ).collect { progress ->
                    val label = progress.metadata.originalName
                    when (progress.stage) {
                        VaultTransferStage.COMPLETED -> {
                            val resolvedCategory = SafVaultRepository.classifyCategory(
                                progress.metadata.originalName,
                                progress.metadata.mimeType,
                            )
                            val candidateUris = (listOf(sourceUri) + progress.resolvedMediaUris.mapNotNull {
                                runCatching { Uri.parse(it) }.getOrNull()
                            }).distinct()
                            val deleteSender = if (!progress.originalDeleted) {
                                repository.buildMediaStoreDeleteSender(candidateUris)
                                    ?: progress.recoverableDeleteSender
                            } else {
                                null
                            }
                            val deleteRequest = deleteSender?.let { sender ->
                                PendingMediaDeleteRequest(
                                    sender = sender,
                                    candidateUriStrings = candidateUris.map { it.toString() },
                                )
                            }
                            val pendingEntry = if (!progress.originalDeleted) {
                                PendingOriginalDeletion(
                                    uriString = sourceUri.toString(),
                                    filePath = progress.resolvedOriginalPath,
                                    displayName = label,
                                    category = resolvedCategory,
                                    resolvedMediaUris = progress.resolvedMediaUris,
                                )
                            } else {
                                null
                            }
                            val msg = when {
                                progress.originalDeleted ->
                                    "Encrypted '$label' in Vault and permanently deleted original from device & gallery."
                                deleteRequest != null ->
                                    "Encrypted '$label' in Vault — approve removing the original from gallery."
                                else ->
                                    "Encrypted '$label' in Vault, but could not remove original without All Files Access."
                            }
                            _uiState.update {
                                it.copy(
                                    transferState = VaultTransferUiState.Idle,
                                    selectedCategory = it.selectedCategory ?: resolvedCategory,
                                    statusMessage = msg,
                                    isErrorStatus = !progress.originalDeleted && deleteRequest == null,
                                    pendingDeleteRequest = deleteRequest,
                                    pendingUnremovedOriginals = if (pendingEntry != null) {
                                        (it.pendingUnremovedOriginals + pendingEntry)
                                            .distinctBy { entry -> entry.uriString }
                                    } else {
                                        it.pendingUnremovedOriginals
                                    },
                                )
                            }
                            refreshEntries()
                        }
                        else -> {
                            _uiState.update {
                                it.copy(
                                    transferState = VaultTransferUiState.Running(
                                        progress = progress.fraction,
                                        bytesProcessed = progress.bytesProcessed,
                                        totalBytes = progress.totalBytes,
                                        stage = progress.stage,
                                        label = label,
                                    ),
                                    statusMessage = null,
                                )
                            }
                        }
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        transferState = VaultTransferUiState.Idle,
                        statusMessage = "File encryption and transfer to Vault cancelled.",
                        isErrorStatus = false,
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        transferState = VaultTransferUiState.Idle,
                        statusMessage = t.message ?: "Failed to move and encrypt selected file into Vault.",
                        isErrorStatus = true,
                    )
                }
            }
        }
    }

    fun openEntry(entry: VaultFileEntry) {
        if (_uiState.value.isLocked) {
            _uiState.update {
                it.copy(
                    statusMessage = "Vault is locked — authenticate with biometrics first.",
                    isErrorStatus = true,
                )
            }
            return
        }
        val localFile = entry.localFilePath?.let(::File)?.takeIf { it.exists() }
        _uiState.update {
            it.copy(
                activePlayback = VaultPlaybackSession(
                    uriString = entry.uriString,
                    localFile = localFile,
                    displayTitle = entry.displayTitle,
                    sizeBytes = entry.sizeBytes,
                    mimeType = entry.mimeType,
                    category = entry.category,
                    isEncrypted = entry.isEncrypted,
                ),
                statusMessage = null,
            )
        }
    }

    fun closePlayer() {
        VaultTempShareHelper.clearTempShareCache(getApplication())
        _uiState.update { it.copy(activePlayback = null) }
    }

    fun restoreEntry(entry: VaultFileEntry) {
        restoreEntries(listOf(entry))
    }

    fun deleteEntry(entry: VaultFileEntry) {
        deleteEntries(listOf(entry))
    }

    fun restoreEntries(entries: List<VaultFileEntry>) {
        if (entries.isEmpty()) return
        viewModelScope.launch {
            var restoredCount = 0
            for (entry in entries) {
                if (repository.restoreEntryToDevice(entry)) {
                    restoredCount++
                }
            }
            _uiState.update {
                it.copy(
                    statusMessage = when {
                        restoredCount == entries.size && entries.size == 1 ->
                            "Decrypted and restored '${entries.first().displayTitle}' to device storage."
                        restoredCount > 0 ->
                            "Decrypted and restored $restoredCount item(s) to device storage."
                        else ->
                            "Failed to restore selected items."
                    },
                    isErrorStatus = restoredCount == 0,
                )
            }
            refreshEntries()
        }
    }

    fun deleteEntries(entries: List<VaultFileEntry>) {
        if (entries.isEmpty()) return
        viewModelScope.launch {
            var deletedCount = 0
            for (entry in entries) {
                if (repository.deleteEntry(entry)) {
                    deletedCount++
                }
            }
            _uiState.update {
                it.copy(
                    statusMessage = when {
                        deletedCount == entries.size && entries.size == 1 ->
                            "Permanently deleted '${entries.first().displayTitle}' from Vault."
                        deletedCount > 0 ->
                            "Permanently deleted $deletedCount item(s) from Vault."
                        else ->
                            "Failed to delete selected items."
                    },
                    isErrorStatus = deletedCount == 0,
                )
            }
            refreshEntries()
        }
    }

    fun restoreActivePlayback() {
        val active = _uiState.value.activePlayback ?: return
        val matched = _uiState.value.entries.firstOrNull { it.uriString == active.uriString } ?: return
        closePlayer()
        restoreEntry(matched)
    }

    fun deleteActivePlayback() {
        val active = _uiState.value.activePlayback ?: return
        val matched = _uiState.value.entries.firstOrNull { it.uriString == active.uriString } ?: return
        closePlayer()
        deleteEntry(matched)
    }

    fun cancelActiveTransfer() {
        activeTransferJob?.cancel()
    }

    fun reportStatusError(message: String) {
        _uiState.update { it.copy(statusMessage = message, isErrorStatus = true) }
    }

    fun dismissStatus() {
        _uiState.update { it.copy(statusMessage = null, isErrorStatus = false) }
    }

    fun setNoScreenshotEnabled(enabled: Boolean) {
        appPreferences.setNoScreenshotEnabled(enabled)
    }

    fun setVaultCover(uri: Uri) {
        viewModelScope.launch {
            val appCtx = getApplication<Application>().applicationContext
            val savedPath = com.example.util.CoverImageStorage.saveCoverFromUri(
                context = appCtx,
                sourceUri = uri,
                prefix = "vault_cover",
                previousPath = appPreferences.vaultCoverPath.value,
            )
            if (savedPath != null) {
                appPreferences.setVaultCoverPath(savedPath)
                _uiState.update {
                    it.copy(
                        statusMessage = "Vault cover photo updated.",
                        isErrorStatus = false,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        statusMessage = "Unable to load selected cover photo.",
                        isErrorStatus = true,
                    )
                }
            }
        }
    }

    fun clearVaultCover() {
        viewModelScope.launch {
            val appCtx = getApplication<Application>().applicationContext
            val existing = appPreferences.vaultCoverPath.value
            appPreferences.setVaultCoverPath(null)
            com.example.util.CoverImageStorage.deleteCoverFile(appCtx, existing)
            _uiState.update {
                it.copy(
                    statusMessage = "Vault cover photo reset to default.",
                    isErrorStatus = false,
                )
            }
        }
    }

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
