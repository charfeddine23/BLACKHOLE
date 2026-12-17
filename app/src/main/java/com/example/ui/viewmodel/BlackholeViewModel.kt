package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.BlackholeDatabase
import com.example.data.local.BrowserProfile
import com.example.data.local.DownloadedVideoEntity
import com.example.data.repository.VideoVaultRepository
import com.example.engine.clipboard.ClipboardDetector
import com.example.engine.cookies.CookieVaultManager
import com.example.engine.extractor.InstagramUrlHelper
import com.example.engine.extractor.WebViewStreamSniffer
import com.example.engine.model.DownloadPhase
import com.example.engine.model.DownloadTelemetry
import com.example.engine.model.PlatformBadge
import com.example.engine.service.DownloadStateCoordinator
import com.example.engine.updater.AppUpdateManager
import com.example.engine.updater.InAppInstallOutcome
import com.example.engine.updater.UpdateCheckState
import com.example.engine.updater.UpdateInstallStatusBus
import com.example.service.BlackholeDownloadService
import com.example.vault.data.SafVaultRepository
import com.example.vault.instagram.InstagramDownloadUiState
import com.example.vault.instagram.InstagramVaultDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class BlackholeUiState(
    val inputUrl: String = "",
    val detectedPlatform: PlatformBadge = PlatformBadge.WEB_MEDIA,
    val telemetry: DownloadTelemetry = DownloadTelemetry(),
    val videoCount: Int = 0,
    val updateState: UpdateCheckState = UpdateCheckState.Idle,
    val syncedDomains: List<String> = emptyList(),
    val storedCookieCount: Int = 0,
    val isPermanentCookieLock: Boolean = true,
    val vaultStatusMessage: String? = null,
)

class BlackholeViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val appPreferences = AppPreferences.getInstance(context)
    private val clipboardDetector = ClipboardDetector(context)
    private val cookieVault = CookieVaultManager.getInstance(context, BrowserProfile.STANDARD)
    private val webViewSniffer by lazy { WebViewStreamSniffer(context, cookieVault) }
    private val appUpdateManager = AppUpdateManager()
    private val repository = VideoVaultRepository(
        context = context,
        videoDao = BlackholeDatabase.getInstance(context).downloadedVideoDao(),
    )

    private val safVaultRepository = SafVaultRepository(context)
    private val instagramVaultDownloader = InstagramVaultDownloader(
        context = context,
        vaultRepository = safVaultRepository,
        backendBaseUrlProvider = { appPreferences.ytDlpBackendUrl.value },
        cookieVault = cookieVault,
        webViewSniffer = webViewSniffer,
    )

    val ytDlpBackendUrl: StateFlow<String> = appPreferences.ytDlpBackendUrl
    val downloadsCoverPath: StateFlow<String?> = appPreferences.downloadsCoverPath
    val instagramDownloadState: StateFlow<InstagramDownloadUiState> = instagramVaultDownloader.state
    val instagramCooldownSec: StateFlow<Int> = instagramVaultDownloader.cooldownRemainingSec

    private val _showInstagramSheet = MutableStateFlow(false)
    val showInstagramSheet: StateFlow<Boolean> = _showInstagramSheet.asStateFlow()

    private val _instagramSheetUrl = MutableStateFlow("")
    val instagramSheetUrl: StateFlow<String> = _instagramSheetUrl.asStateFlow()

    private val _inputUrl = MutableStateFlow("")
    private val _updateState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    private val _vaultStatusMessage = MutableStateFlow<String?>(null)
    private val _requestInstallPermission = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val requestInstallPermission: SharedFlow<Unit> = _requestInstallPermission.asSharedFlow()

    private var lastUpdateCheckElapsedMs: Long = 0L
    private var activeUpdateJob: Job? = null
    private var pendingInstallApk: File? = null
    private var hasPromptedAutoInstallForTag: String? = null

    val videos: StateFlow<List<DownloadedVideoEntity>> = repository.allVideos
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val coreSnapshotFlow = combine(
        _inputUrl,
        DownloadStateCoordinator.telemetry,
        videos,
        _updateState,
    ) { url, telemetry, videoList, update ->
        BlackholeUiState(
            inputUrl = url,
            detectedPlatform = PlatformBadge.fromUrl(url),
            telemetry = telemetry,
            videoCount = videoList.size,
            updateState = update,
        )
    }

    val uiState: StateFlow<BlackholeUiState> = combine(
        coreSnapshotFlow,
        cookieVault.syncedDomains,
        cookieVault.storedCookieCount,
        cookieVault.keepForeverEnabled,
        _vaultStatusMessage,
    ) { base, domains, cookieCount, keepForever, vaultMsg ->
        base.copy(
            syncedDomains = domains,
            storedCookieCount = cookieCount,
            isPermanentCookieLock = keepForever,
            vaultStatusMessage = vaultMsg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BlackholeUiState(),
    )

    init {
        UpdateInstallStatusBus.onStatusCallback = { installed, error ->
            if (installed) {
                pendingInstallApk = null
                _updateState.value = UpdateCheckState.Idle
            } else if (!error.isNullOrBlank()) {
                _updateState.value = UpdateCheckState.Error(error)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            appUpdateManager.cleanupInstalledUpdates(context)
        }
        viewModelScope.launch {
            cookieVault.restoreVaultCookiesToWebView()
        }
        refreshClipboardOnLaunch()
        checkForUpdates(force = true)
    }

    override fun onCleared() {
        super.onCleared()
        UpdateInstallStatusBus.onStatusCallback = null
    }

    fun checkForUpdatesOnEntry() {
        val waitingApk = pendingInstallApk
        if (waitingApk != null && waitingApk.exists() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls())
        ) {
            pendingInstallApk = null
            viewModelScope.launch { triggerApkInstall(waitingApk) }
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (lastUpdateCheckElapsedMs != 0L && now - lastUpdateCheckElapsedMs < ENTRY_CHECK_COOLDOWN_MS) {
            return
        }
        checkForUpdates(force = false)
    }

    fun checkForUpdates(force: Boolean = false) {
        val current = _updateState.value
        if (current is UpdateCheckState.Checking ||
            current is UpdateCheckState.Downloading ||
            (!force && current is UpdateCheckState.ReadyToInstall)
        ) {
            return
        }
        if (activeUpdateJob?.isActive == true) return

        lastUpdateCheckElapsedMs = SystemClock.elapsedRealtime()
        activeUpdateJob = viewModelScope.launch {
            _updateState.value = UpdateCheckState.Checking
            val result = appUpdateManager.checkLatestRelease()
            when (result) {
                is UpdateCheckState.UpdateAvailable -> {
                    val release = result.release
                    if (release.apkDownloadUrl.isNullOrBlank()) {
                        _updateState.value = UpdateCheckState.Error("Release APK asset missing.")
                        return@launch
                    }

                    // Silent perimeter-ring download (0% -> 100%, full 360° turn) with zero popup windows
                    _updateState.value = UpdateCheckState.Downloading(release, 0.02f)
                    val apkFile = appUpdateManager.downloadApkInApp(
                        context = context,
                        release = release,
                    ) { progress ->
                        _updateState.value = UpdateCheckState.Downloading(release, progress)
                    }

                    if (apkFile != null) {
                        _updateState.value = UpdateCheckState.ReadyToInstall(release, apkFile)
                        delay(450L)
                        if (hasPromptedAutoInstallForTag != release.tagName || force) {
                            hasPromptedAutoInstallForTag = release.tagName
                            triggerApkInstall(apkFile)
                        }
                    } else {
                        _updateState.value = UpdateCheckState.Error("Failed to download update APK.")
                    }
                }
                is UpdateCheckState.UpToDate, is UpdateCheckState.Error -> {
                    _updateState.value = result
                }
                else -> _updateState.value = result
            }
        }
    }

    private suspend fun triggerApkInstall(apkFile: File) {
        when (val outcome = appUpdateManager.installApkInApp(context, apkFile)) {
            InAppInstallOutcome.SessionCommitted -> Unit
            InAppInstallOutcome.NeedsInstallPermission -> {
                pendingInstallApk = apkFile
                _requestInstallPermission.tryEmit(Unit)
            }
            is InAppInstallOutcome.Failed -> {
                _updateState.value = UpdateCheckState.Error(outcome.message)
            }
        }
    }

    fun refreshClipboardOnLaunch() {
        val currentPhase = DownloadStateCoordinator.telemetry.value.phase
        if (currentPhase == DownloadPhase.ABSORBING ||
            currentPhase == DownloadPhase.DOWNLOADING ||
            currentPhase == DownloadPhase.MERGING
        ) {
            return
        }
        val detected = clipboardDetector.readClipboardUrl()
        if (detected != null) {
            _inputUrl.value = detected.url
            DownloadStateCoordinator.armClipboardUrl(detected.url, detected.platform)
        }
    }

    fun triggerGravityPull() {
        val activePhase = DownloadStateCoordinator.telemetry.value.phase
        if (activePhase == DownloadPhase.ABSORBING ||
            activePhase == DownloadPhase.DOWNLOADING ||
            activePhase == DownloadPhase.MERGING
        ) {
            return
        }

        val candidateRaw = clipboardDetector.readClipboardUrl()?.url
            ?: _inputUrl.value.trim()
        val validUrl = clipboardDetector.extractFirstValidUrl(candidateRaw)
        if (validUrl == null) {
            DownloadStateCoordinator.setError(
                sourceUrl = candidateRaw,
                platform = PlatformBadge.WEB_MEDIA,
                message = "No valid HTTP/HTTPS video link detected on clipboard.",
            )
            return
        }

        _inputUrl.value = validUrl
        val platform = PlatformBadge.fromUrl(validUrl)
        DownloadStateCoordinator.setAbsorbing(validUrl, platform)
        BlackholeDownloadService.startGravityPull(context, validUrl)
    }

    fun onSharedUrlReceived(rawText: String) {
        val igNormalized = InstagramUrlHelper.extractAndNormalizeFromText(rawText)
        if (igNormalized != null) {
            _inputUrl.value = igNormalized
            DownloadStateCoordinator.armClipboardUrl(igNormalized, PlatformBadge.INSTAGRAM)
            openInstagramResolverSheet(initialUrl = igNormalized, autoResolve = true)
            return
        }

        val validUrl = clipboardDetector.extractFirstValidUrl(rawText.trim()) ?: return
        _inputUrl.value = validUrl
        val platform = PlatformBadge.fromUrl(validUrl)
        DownloadStateCoordinator.armClipboardUrl(validUrl, platform)
        val activePhase = DownloadStateCoordinator.telemetry.value.phase
        if (activePhase != DownloadPhase.ABSORBING &&
            activePhase != DownloadPhase.DOWNLOADING &&
            activePhase != DownloadPhase.MERGING
        ) {
            DownloadStateCoordinator.setAbsorbing(validUrl, platform)
            BlackholeDownloadService.startGravityPull(context, validUrl)
        }
    }

    fun openInstagramResolverSheet(initialUrl: String? = null, autoResolve: Boolean = false) {
        val raw = initialUrl?.trim().orEmpty().ifBlank {
            clipboardDetector.readClipboardUrl()?.url ?: _inputUrl.value.trim()
        }
        val normalized = InstagramUrlHelper.extractAndNormalizeFromText(raw) ?: raw
        _instagramSheetUrl.value = normalized
        _showInstagramSheet.value = true
        if (autoResolve && InstagramUrlHelper.extractAndNormalizeFromText(normalized) != null) {
            instagramVaultDownloader.resolveInstagramUrl(normalized)
        }
    }

    fun dismissInstagramResolverSheet() {
        _showInstagramSheet.value = false
        val current = instagramVaultDownloader.state.value
        if (current is InstagramDownloadUiState.SavedToVault || current is InstagramDownloadUiState.Error) {
            instagramVaultDownloader.resetState()
        }
    }

    fun resolveInstagramUrl(rawUrl: String) {
        val normalized = InstagramUrlHelper.extractAndNormalizeFromText(rawUrl) ?: rawUrl.trim()
        _instagramSheetUrl.value = normalized
        instagramVaultDownloader.resolveInstagramUrl(normalized)
    }

    fun selectInstagramCarouselItem(index: Int) {
        instagramVaultDownloader.selectCarouselItem(index)
    }

    fun downloadInstagramPreviewToVault() {
        instagramVaultDownloader.downloadPreviewToVault()
    }

    fun cancelInstagramDownload() {
        instagramVaultDownloader.cancelActiveOperation()
    }

    fun setYtDlpBackendUrl(url: String) {
        appPreferences.setYtDlpBackendUrl(url)
    }

    fun triggerGravityPullForUrl(rawUrl: String) {
        val activePhase = DownloadStateCoordinator.telemetry.value.phase
        if (activePhase == DownloadPhase.ABSORBING ||
            activePhase == DownloadPhase.DOWNLOADING ||
            activePhase == DownloadPhase.MERGING
        ) {
            return
        }
        val validUrl = clipboardDetector.extractFirstValidUrl(rawUrl.trim())
            ?: return
        _inputUrl.value = validUrl
        val platform = PlatformBadge.fromUrl(validUrl)
        DownloadStateCoordinator.setAbsorbing(validUrl, platform)
        BlackholeDownloadService.startGravityPull(context, validUrl)
    }

    fun deleteVideo(video: DownloadedVideoEntity) {
        viewModelScope.launch {
            repository.deleteVideo(video)
        }
    }

    fun restoreBrowserCookies() {
        viewModelScope.launch {
            cookieVault.activateProfileSessionInWebView()
        }
    }

    fun togglePermanentCookieLock() {
        val next = !cookieVault.keepForeverEnabled.value
        cookieVault.setKeepForeverEnabled(next)
        _vaultStatusMessage.value = if (next) {
            "Permanent AES-256 lock ON — login cookies stay saved forever."
        } else {
            "Standard cookie expiration enabled."
        }
    }

    fun syncWebViewSession(url: String, silent: Boolean = false) {
        viewModelScope.launch {
            val syncedCount = cookieVault.syncFromWebView(url)
            if (!silent || syncedCount > 0) {
                _vaultStatusMessage.value = if (syncedCount > 0) {
                    "Encrypted & saved $syncedCount session cookies forever in AES-256 Vault."
                } else {
                    "No session cookies captured yet — sign in once, then tap Sync."
                }
            }
        }
    }

    fun clearAllCookies() {
        viewModelScope.launch {
            cookieVault.clearAllCookies()
            _vaultStatusMessage.value = "Encrypted Cookie Vault cleared."
        }
    }

    fun clearVaultStatusMessage() {
        _vaultStatusMessage.value = null
    }

    fun setDownloadsCover(uri: Uri) {
        viewModelScope.launch {
            val savedPath = com.example.util.CoverImageStorage.saveCoverFromUri(
                context = context,
                sourceUri = uri,
                prefix = "downloads_cover",
                previousPath = appPreferences.downloadsCoverPath.value,
            )
            if (savedPath != null) {
                appPreferences.setDownloadsCoverPath(savedPath)
                _vaultStatusMessage.value = "Downloads cover photo updated."
            } else {
                _vaultStatusMessage.value = "Unable to load selected cover photo."
            }
        }
    }

    fun clearDownloadsCover() {
        viewModelScope.launch {
            val existing = appPreferences.downloadsCoverPath.value
            appPreferences.setDownloadsCoverPath(null)
            com.example.util.CoverImageStorage.deleteCoverFile(context, existing)
            _vaultStatusMessage.value = "Downloads cover photo reset to default."
        }
    }

    companion object {
        private const val ENTRY_CHECK_COOLDOWN_MS = 15_000L
    }
}
