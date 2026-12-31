package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.view.WindowManager
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.engine.extractor.InstagramUrlHelper
import com.example.ui.components.DownloadedVideosBrowserPanel
import com.example.ui.components.FloatingBlackholeDownloadOverlay
import com.example.ui.components.InstagramResolverSheet
import com.example.ui.components.PreDownloadInspectorSheet
import com.example.ui.components.collectLiveWebViewMediaCandidates
import com.example.ui.components.rememberSafeScreenInsets
import com.example.ui.theme.ChromeSilver
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.GlassStrokeBright
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PhotosMosaicBg
import com.example.ui.theme.PlasmaViolet
import com.example.ui.viewmodel.BlackholeViewModel
import com.example.vault.browser.EphemeralSessionManager
import com.example.vault.browser.VaultInspectorUiState
import com.example.vault.browser.VaultWebViewInspector
import com.example.vault.data.VaultCategory
import com.example.vault.instagram.InstagramDownloadUiState
import com.example.vault.ui.VaultUiState
import com.example.vault.ui.VaultViewModel
import kotlinx.coroutines.launch

import com.example.vault.ui.closeDevicePicker
import com.example.vault.ui.closePlayer
import com.example.vault.ui.clearPickerSelection
import com.example.vault.ui.clearVaultCover
import com.example.vault.ui.consumePendingMediaDeleteSender
import com.example.vault.ui.deleteActivePlayback
import com.example.vault.ui.deleteEntries
import com.example.vault.ui.deleteEntry
import com.example.vault.ui.dismissPendingUnremovedOriginals
import com.example.vault.ui.dismissStatus
import com.example.vault.ui.moveMediaToVault
import com.example.vault.ui.moveSelectedDeviceItemsToVault
import com.example.vault.ui.navigateToDeviceDirectory
import com.example.vault.ui.navigateUpDeviceDirectory
import com.example.vault.ui.openDevicePicker
import com.example.vault.ui.openEntry
import com.example.vault.ui.reportStatusError
import com.example.vault.ui.restoreActivePlayback
import com.example.vault.ui.restoreEntries
import com.example.vault.ui.restoreEntry
import com.example.vault.ui.retryDeletePendingOriginals
import com.example.vault.ui.revertToInternalVaultStorage
import com.example.vault.ui.selectPhoneDownloadsVaultStorage
import com.example.vault.ui.selectSafExternalFolder
import com.example.vault.ui.setDevicePickerBrowseMode
import com.example.vault.ui.setNoScreenshotEnabled
import com.example.vault.ui.setVaultCover
import com.example.vault.ui.togglePickerSelection
import com.example.vault.ui.cancelActiveTransfer

@Composable
internal fun VaultPrivateBrowserHost(
    uiState: VaultUiState,
    vaultViewModel: VaultViewModel,
    vaultSyncedDomains: List<String>,
    vaultStoredCookieCount: Int,
    vaultPermanentCookieLock: Boolean,
    vaultBrowserStatusMessage: String?,
    vaultWebViewMonitor: com.example.vault.browser.VaultWebViewMonitor,
    ephemeralSessionManager: EphemeralSessionManager,
    rateLimiterStatus: com.example.vault.browser.RateLimiterUiStatus,
    vaultWebViewInspector: VaultWebViewInspector,
    activeDetectedVideo: com.example.vault.browser.VideoElementTelemetry?,
    browserScope: kotlinx.coroutines.CoroutineScope,
    getWebViewRef: () -> WebView?,
    onBindWebViewRef: (WebView?) -> Unit,
) {
    val vaultBrowserWebViewRef = getWebViewRef()
                        DownloadedVideosBrowserPanel(
                        syncedDomains = vaultSyncedDomains,
                        storedCookieCount = vaultStoredCookieCount,
                        isPermanentCookieLock = vaultPermanentCookieLock,
                        statusMessage = vaultBrowserStatusMessage,
                        onAutoSyncCookies = { url -> vaultViewModel.syncVaultBrowserSession(url, silent = true) },
                        onManualSyncCookies = { url -> vaultViewModel.syncVaultBrowserSession(url, silent = false) },
                        onRestoreCookiesToBrowser = vaultViewModel::activateVaultBrowserCookies,
                        onTogglePermanentCookieLock = vaultViewModel::toggleVaultPermanentCookieLock,
                        onClearCookies = vaultViewModel::clearVaultBrowserCookies,
                        onPullCurrentPage = { pageUrl ->
                            if (InstagramUrlHelper.isInstagramMediaUrl(pageUrl)) {
                                vaultViewModel.openInstagramResolverSheet(initialUrl = pageUrl, autoResolve = true)
                            } else {
                                vaultViewModel.inspectCurrentPage(pageUrl = pageUrl)
                            }
                        },
                        webViewMonitor = vaultWebViewMonitor,
                        ephemeralSessionManager = ephemeralSessionManager,
                        rateLimiterStatus = rateLimiterStatus,
                        onPullCurrentPageWithMedia = { pageUrl, liveWebView, sniffedVideos, sniffedAudios, snapshot, interceptedMedia ->
                            val isInstagramPost = InstagramUrlHelper.isInstagramMediaUrl(pageUrl)
                            browserScope.launch {
                                val freshCapture = if (liveWebView != null) {
                                    vaultWebViewInspector.captureFreshPlaybackSnapshot(liveWebView, pageUrl)
                                } else {
                                    null
                                }
                                val domUrls = (snapshot?.domCandidateUrls.orEmpty() + freshCapture?.domCandidateUrls.orEmpty()).distinct()
                                val hasLiveStreams = sniffedVideos.isNotEmpty() ||
                                    interceptedMedia.any { !it.isLikelyAd } ||
                                    domUrls.any { !it.startsWith("blob:", ignoreCase = true) }
                                if (isInstagramPost && !hasLiveStreams) {
                                    vaultViewModel.openInstagramResolverSheet(initialUrl = pageUrl, autoResolve = true)
                                } else {
                                    if (isInstagramPost && vaultPermanentCookieLock) {
                                        vaultViewModel.syncVaultBrowserSession(pageUrl, silent = true)
                                    }
                                    vaultViewModel.inspectCurrentPage(
                                        pageUrl = pageUrl,
                                        snapshot = freshCapture,
                                        domVideoUrls = domUrls,
                                        sniffedVideoUrls = sniffedVideos,
                                        sniffedAudioUrls = sniffedAudios,
                                        interceptedMedia = interceptedMedia,
                                    )
                                }
                            }
                        },
                        onExitBrowser = vaultViewModel::closePrivateBrowser,
                        onDismissStatus = vaultViewModel::clearVaultBrowserStatusMessage,
                        onBindWebViewRef = { wv -> onBindWebViewRef(wv) },
                        isVaultPrivateBrowser = true,
                        enableEditableSpeedDials = true,
                        exitButtonLabel = "Vault",
                        onBeforeExternalFlow = vaultViewModel::beginExternalSystemFlow,
                        onDirectDownloadIntercepted = { dlUrl, mimetype ->
                            val activeWv = vaultBrowserWebViewRef
                            val pageUrl = activeWv?.url?.takeIf { it.startsWith("http", ignoreCase = true) } ?: dlUrl
                            browserScope.launch {
                                val freshCapture = if (activeWv != null) {
                                    vaultWebViewInspector.captureFreshPlaybackSnapshot(activeWv, pageUrl)
                                } else {
                                    null
                                }
                                val directRequest = com.example.vault.browser.InterceptedMediaRequest(
                                    url = dlUrl,
                                    pageUrl = pageUrl,
                                    referer = pageUrl,
                                    mimeHint = mimetype.orEmpty(),
                                    mediaKind = com.example.vault.browser.InterceptedMediaKind.VIDEO_DIRECT,
                                    capturedAtMs = System.currentTimeMillis(),
                                    isLikelyAd = false,
                                )
                                vaultViewModel.inspectCurrentPage(
                                    pageUrl = pageUrl,
                                    snapshot = freshCapture,
                                    domVideoUrls = freshCapture?.domCandidateUrls.orEmpty().distinct(),
                                    sniffedVideoUrls = listOf(dlUrl),
                                    interceptedMedia = listOf(directRequest),
                                )
                            }
                            true
                        },
                        viewportOverlayContent = { currentPageUrl, isHomeTab, activeWebView, sniffedVideos, sniffedAudios, getInterceptedMedia ->
                            FloatingBlackholeDownloadOverlay(
                                downloadState = uiState.browserDownloadState,
                                sniffedCandidatesCount = if (isHomeTab) 0 else sniffedVideos.size,
                                isPageActive = !isHomeTab,
                                activeDetectedVideo = if (isHomeTab) null else activeDetectedVideo,
                                rateLimiterStatus = rateLimiterStatus,
                                onTapBlackhole = {
                                    val isInstagramPost = !isHomeTab &&
                                        InstagramUrlHelper.isInstagramMediaUrl(currentPageUrl)
                                    val capturedIntercepted = if (isHomeTab) emptyList() else getInterceptedMedia()
                                    browserScope.launch {
                                        val freshCapture = if (!isHomeTab && activeWebView != null) {
                                            vaultWebViewInspector.captureFreshPlaybackSnapshot(activeWebView, currentPageUrl)
                                        } else {
                                            null
                                        }
                                        val domUrls = freshCapture?.domCandidateUrls.orEmpty().distinct()
                                        val hasLiveStreams = sniffedVideos.isNotEmpty() ||
                                            capturedIntercepted.any { !it.isLikelyAd } ||
                                            !activeDetectedVideo?.bestDirectHttpUrl.isNullOrBlank() ||
                                            domUrls.any { !it.startsWith("blob:", ignoreCase = true) }
                                        if (isInstagramPost && !hasLiveStreams) {
                                            vaultViewModel.openInstagramResolverSheet(
                                                initialUrl = currentPageUrl,
                                                autoResolve = true,
                                            )
                                        } else {
                                            if (isInstagramPost && vaultPermanentCookieLock) {
                                                vaultViewModel.syncVaultBrowserSession(currentPageUrl, silent = true)
                                            }
                                            vaultViewModel.inspectCurrentPage(
                                                pageUrl = currentPageUrl,
                                                snapshot = freshCapture,
                                                domVideoUrls = domUrls,
                                                sniffedVideoUrls = sniffedVideos,
                                                sniffedAudioUrls = sniffedAudios,
                                                interceptedMedia = capturedIntercepted,
                                            )
                                        }
                                    }
                                },
                                onSelectCandidate = vaultViewModel::downloadSelectedCandidate,
                                onCancelDownload = vaultViewModel::cancelBrowserDownload,
                                onDismissStatus = vaultViewModel::dismissBrowserDownloadStatus,
                            )
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("vault_private_browser_panel"),
                    )

}

@Composable
internal fun VaultOverlaysHost(
    uiState: VaultUiState,
    vaultViewModel: VaultViewModel,
    safeInsets: com.example.ui.components.SafeScreenInsets,
    showVaultSettings: Boolean,
    onDismissVaultSettings: () -> Unit,
    noScreenshotEnabled: Boolean,
    requestMediaAccessPermission: () -> Unit,
    requestAllFilesAccess: () -> Unit,
    openTreeLauncher: androidx.activity.result.ActivityResultLauncher<android.net.Uri?>,
    launchSystemPickerFallback: (VaultCategory, Boolean) -> Unit,
    inspectorState: VaultInspectorUiState,
    ytDlpBackendUrl: String,
    rateLimiterStatus: com.example.vault.browser.RateLimiterUiStatus,
    showInstagramSheet: Boolean,
    instagramSheetUrl: String,
    instagramDownloadState: InstagramDownloadUiState,
    instagramCooldownSec: Int,
) {
            if (!uiState.isLocked && showVaultSettings) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = safeInsets.top),
                ) {
                    VaultSettingsOverlay(
                        uiState = uiState,
                        noScreenshotEnabled = noScreenshotEnabled,
                        onToggleNoScreenshot = vaultViewModel::setNoScreenshotEnabled,
                        onLockVaultNow = vaultViewModel::lockVaultNow,
                        onRequestMediaPermission = requestMediaAccessPermission,
                        onRequestAllFilesAccess = requestAllFilesAccess,
                        onSelectInternalStorage = vaultViewModel::revertToInternalVaultStorage,
                        onSelectSafFolder = {
                            vaultViewModel.beginExternalSystemFlow()
                            val launched = runCatching {
                                openTreeLauncher.launch(null)
                                true
                            }.getOrDefault(false)
                            if (!launched) {
                                vaultViewModel.endExternalSystemFlow()
                                vaultViewModel.reportStatusError("Unable to open folder picker on this device.")
                            }
                        },
                        onSelectPhoneDownloadsStorage = vaultViewModel::selectPhoneDownloadsVaultStorage,
                        onDismissStatus = vaultViewModel::dismissStatus,
                        onClose = { onDismissVaultSettings() },
                    )
                }
            }

            if (!uiState.isLocked && uiState.devicePicker.isOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = safeInsets.top, bottom = safeInsets.bottom),
                ) {
                    VaultDevicePickerSheet(
                        pickerState = uiState.devicePicker,
                        hasMediaAccess = uiState.hasMediaAccess,
                        hasAllFilesAccess = uiState.hasAllFilesAccess,
                        onClose = vaultViewModel::closeDevicePicker,
                        onNavigateUpDirectory = { vaultViewModel.navigateUpDeviceDirectory() },
                        onOpenDirectory = vaultViewModel::navigateToDeviceDirectory,
                        onSwitchBrowseMode = vaultViewModel::setDevicePickerBrowseMode,
                        onToggleSelect = vaultViewModel::togglePickerSelection,
                        onClearSelection = vaultViewModel::clearPickerSelection,
                        onConfirmMoveSelected = vaultViewModel::moveSelectedDeviceItemsToVault,
                        onRequestMediaPermission = requestMediaAccessPermission,
                        onRequestAllFilesAccess = requestAllFilesAccess,
                        onOpenSystemPickerFallback = {
                            launchSystemPickerFallback(
                                uiState.devicePicker.category,
                                uiState.devicePicker.browseFoldersMode,
                            )
                        },
                    )
                }
            }

            if (uiState.activePlayback?.category == VaultCategory.FILES) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = safeInsets.top),
                ) {
                    VaultProtectedFileViewer(
                        session = uiState.activePlayback!!,
                        cipher = vaultViewModel.getCipher(),
                        noScreenshotEnabled = noScreenshotEnabled,
                        onBeforeExternalOpen = vaultViewModel::beginExternalSystemFlow,
                        onReportOpenError = vaultViewModel::reportStatusError,
                        onRestore = vaultViewModel::restoreActivePlayback,
                        onDelete = vaultViewModel::deleteActivePlayback,
                        onClose = vaultViewModel::closePlayer,
                    )
                }
            }

            if (inspectorState !is VaultInspectorUiState.Idle) {
                PreDownloadInspectorSheet(
                    state = inspectorState,
                    ytDlpBackendUrl = ytDlpBackendUrl,
                    onSelectCandidate = vaultViewModel::selectInspectorCandidate,
                    onReInspectUrl = vaultViewModel::reInspectManualUrl,
                    onConfirmDownload = vaultViewModel::confirmInspectorDownload,
                    onSaveYtDlpBackendUrl = vaultViewModel::setYtDlpBackendUrl,
                    onCancelOrDismiss = vaultViewModel::dismissInspector,
                    rateLimiterStatus = rateLimiterStatus,
                )
            }

            if (showInstagramSheet) {
                InstagramResolverSheet(
                    initialUrl = instagramSheetUrl,
                    state = instagramDownloadState,
                    cooldownRemainingSec = instagramCooldownSec,
                    backendBaseUrl = ytDlpBackendUrl,
                    onResolveUrl = vaultViewModel::resolveInstagramUrl,
                    onSelectCarouselItem = vaultViewModel::selectInstagramCarouselItem,
                    onDownloadToVault = vaultViewModel::downloadInstagramPreviewToVault,
                    onCancelDownload = vaultViewModel::cancelInstagramDownload,
                    onSaveBackendBaseUrl = vaultViewModel::setYtDlpBackendUrl,
                    onDismiss = vaultViewModel::dismissInstagramResolverSheet,
                )
            }

}
