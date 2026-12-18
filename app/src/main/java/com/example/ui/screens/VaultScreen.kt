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

@Suppress("UNUSED_PARAMETER")
@Composable
fun VaultScreen(
    viewModel: BlackholeViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    vaultViewModel: VaultViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by vaultViewModel.uiState.collectAsStateWithLifecycle()
    val blackholeUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val noScreenshotEnabled by vaultViewModel.noScreenshotEnabled.collectAsStateWithLifecycle()
    val inspectorState by vaultViewModel.inspectorState.collectAsStateWithLifecycle()
    val rateLimiterStatus by vaultViewModel.rateLimiterStatus.collectAsStateWithLifecycle()
    val ytDlpBackendUrl by vaultViewModel.ytDlpBackendUrl.collectAsStateWithLifecycle()
    val vaultSyncedDomains by vaultViewModel.vaultSyncedDomains.collectAsStateWithLifecycle()
    val vaultStoredCookieCount by vaultViewModel.vaultStoredCookieCount.collectAsStateWithLifecycle()
    val vaultPermanentCookieLock by vaultViewModel.vaultPermanentCookieLock.collectAsStateWithLifecycle()
    val vaultBrowserStatusMessage by vaultViewModel.vaultBrowserStatusMessage.collectAsStateWithLifecycle()
    val browserScope = rememberCoroutineScope()
    val ephemeralSessionManager = remember {
        EphemeralSessionManager(initialEphemeralMode = !vaultPermanentCookieLock)
    }
    val vaultWebViewInspector = remember { VaultWebViewInspector() }
    val vaultWebViewMonitor = vaultWebViewInspector.monitor
    val activeDetectedVideo by vaultWebViewInspector.activeVideoTelemetry.collectAsStateWithLifecycle()
    val showInstagramSheet by vaultViewModel.showInstagramSheet.collectAsStateWithLifecycle()
    val instagramSheetUrl by vaultViewModel.instagramSheetUrl.collectAsStateWithLifecycle()
    val instagramDownloadState by vaultViewModel.instagramDownloadState.collectAsStateWithLifecycle()
    val instagramCooldownSec by vaultViewModel.instagramCooldownSec.collectAsStateWithLifecycle()
    val vaultCoverPath by vaultViewModel.vaultCoverPath.collectAsStateWithLifecycle()
    val vaultSessionVolume by vaultViewModel.vaultSessionVolume.collectAsStateWithLifecycle()
    var showVaultSettings by remember { mutableStateOf(false) }
    var vaultBrowserWebViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(instagramDownloadState) {
        if (instagramDownloadState is InstagramDownloadUiState.SavedToVault) {
            vaultViewModel.refreshPermissionAndEntries()
        }
    }

    LaunchedEffect(uiState.isLocked) {
        if (uiState.isLocked) {
            showVaultSettings = false
        }
    }

    // Enforce FLAG_SECURE reactively while VaultScreen is visible when enabled in Settings
    DisposableEffect(context, noScreenshotEnabled) {
        val activity = context.findActivity()
        if (noScreenshotEnabled) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    // Auto-lock on genuine backgrounding/leaving screen while keeping external system flows and config changes unlocked
    DisposableEffect(lifecycleOwner, vaultViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    val isChangingConfig = context.findActivity()?.isChangingConfigurations == true
                    if (!isChangingConfig && !vaultViewModel.isAwaitingExternalSystemFlow()) {
                        vaultViewModel.lockVaultNow()
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    vaultViewModel.endExternalSystemFlow()
                    vaultViewModel.refreshPermissionAndEntries()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (context.findActivity()?.isChangingConfigurations != true) {
                vaultViewModel.lockVaultNow()
            }
        }
    }

    BackHandler {
        when {
            inspectorState !is VaultInspectorUiState.Idle -> vaultViewModel.dismissInspector()
            uiState.activePlayback != null -> vaultViewModel.closePlayer()
            uiState.devicePicker.isOpen -> {
                if (!vaultViewModel.navigateUpDeviceDirectory()) {
                    vaultViewModel.closeDevicePicker()
                }
            }
            showVaultSettings -> showVaultSettings = false
            uiState.isPrivateBrowserOpen -> {
                val wv = vaultBrowserWebViewRef
                if (wv != null && wv.canGoBack()) {
                    wv.goBack()
                } else {
                    vaultViewModel.closePrivateBrowser()
                }
            }
            uiState.selectedCategory != null -> vaultViewModel.selectCategory(null)
            else -> {
                vaultViewModel.lockVaultNow()
                onBack()
            }
        }
    }

    var pendingPickCategory by remember { mutableStateOf(VaultCategory.VIDEOS) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { selectedUri: Uri? ->
        vaultViewModel.endExternalSystemFlow()
        if (selectedUri != null) {
            vaultViewModel.closeDevicePicker()
            vaultViewModel.moveMediaToVault(selectedUri, pendingPickCategory)
        }
    }

    val getContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { selectedUri: Uri? ->
        vaultViewModel.endExternalSystemFlow()
        if (selectedUri != null) {
            vaultViewModel.closeDevicePicker()
            vaultViewModel.moveMediaToVault(selectedUri, pendingPickCategory)
        }
    }

    val legacyIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        vaultViewModel.endExternalSystemFlow()
        val selectedUri = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data ?: result.data?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        } else {
            null
        }
        if (selectedUri != null) {
            vaultViewModel.closeDevicePicker()
            vaultViewModel.moveMediaToVault(selectedUri, pendingPickCategory)
        }
    }

    val visualMediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { selectedUri: Uri? ->
        vaultViewModel.endExternalSystemFlow()
        if (selectedUri != null) {
            vaultViewModel.closeDevicePicker()
            vaultViewModel.moveMediaToVault(selectedUri, pendingPickCategory)
        }
    }

    val vaultCoverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { selectedUri: Uri? ->
        vaultViewModel.endExternalSystemFlow()
        if (selectedUri != null) {
            vaultViewModel.setVaultCover(selectedUri)
        }
    }

    val vaultCoverOpenDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { selectedUri: Uri? ->
        vaultViewModel.endExternalSystemFlow()
        if (selectedUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    selectedUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            vaultViewModel.setVaultCover(selectedUri)
        }
    }

    val vaultCoverGetContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { selectedUri: Uri? ->
        vaultViewModel.endExternalSystemFlow()
        if (selectedUri != null) {
            vaultViewModel.setVaultCover(selectedUri)
        }
    }

    val vaultCoverLegacyPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        vaultViewModel.endExternalSystemFlow()
        val selectedUri = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data ?: result.data?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        } else {
            null
        }
        if (selectedUri != null) {
            vaultViewModel.setVaultCover(selectedUri)
        }
    }

    val launchVaultCoverPicker: () -> Unit = {
        vaultViewModel.beginExternalSystemFlow()
        val launchedPhotoPicker = if (ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(context)) {
            runCatching {
                vaultCoverPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
                true
            }.getOrDefault(false)
        } else {
            false
        }
        val launched = launchedPhotoPicker ||
            runCatching {
                vaultCoverOpenDocumentLauncher.launch(arrayOf("image/*"))
                true
            }.getOrDefault(false) ||
            runCatching {
                vaultCoverGetContentLauncher.launch("image/*")
                true
            }.getOrDefault(false) ||
            runCatching {
                val pickIntent = Intent(Intent.ACTION_PICK).apply {
                    setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                vaultCoverLegacyPickerLauncher.launch(pickIntent)
                true
            }.getOrDefault(false)

        if (!launched) {
            vaultViewModel.endExternalSystemFlow()
            vaultViewModel.reportStatusError("No compatible image picker found on this device.")
        }
    }

    val openTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri: Uri? ->
        vaultViewModel.endExternalSystemFlow()
        if (treeUri != null) {
            vaultViewModel.selectSafExternalFolder(treeUri)
        }
    }

    val mediaDeleteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        vaultViewModel.endExternalSystemFlow()
        vaultViewModel.consumePendingMediaDeleteSender(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(uiState.pendingDeleteRequest?.id) {
        val req = uiState.pendingDeleteRequest ?: return@LaunchedEffect
        vaultViewModel.beginExternalSystemFlow()
        val launched = runCatching {
            mediaDeleteRequestLauncher.launch(IntentSenderRequest.Builder(req.sender).build())
            true
        }.getOrDefault(false)
        if (!launched) {
            vaultViewModel.endExternalSystemFlow()
            vaultViewModel.consumePendingMediaDeleteSender(false)
        }
    }

    val openAppPermissionDetails: () -> Unit = {
        vaultViewModel.beginExternalSystemFlow()
        val detailsCandidates = buildAppDetailsSettingIntents(context.packageName)
        if (!launchSystemSettingsCandidates(context, detailsCandidates)) {
            vaultViewModel.endExternalSystemFlow()
        }
    }

    var lastPermissionPromptMs by remember { mutableStateOf(0L) }

    val runtimeMediaPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        vaultViewModel.endExternalSystemFlow()
        vaultViewModel.refreshPermissionAndEntries()
        val anyGranted = grants.values.any { it }
        if (!anyGranted && !uiState.hasAllFilesAccess) {
            val elapsed = android.os.SystemClock.elapsedRealtime() - lastPermissionPromptMs
            val perms = com.example.util.buildMediaPermissionsForSdk()
            val canShowRationale = com.example.util.hasAnyMissingPermissionRationale(context, perms)
            if (elapsed in 0L..500L || !canShowRationale) {
                // OS suppressed permission dialog ("Don't ask again") -> open App Settings directly
                openAppPermissionDetails()
            } else {
                vaultViewModel.reportStatusError("Please grant access to your device media and files to continue.")
            }
        }
    }

    val requestMediaAccessPermission: () -> Unit = {
        vaultViewModel.beginExternalSystemFlow()
        lastPermissionPromptMs = android.os.SystemClock.elapsedRealtime()
        val perms = com.example.util.buildMediaPermissionsForSdk()
        val launched = runCatching {
            runtimeMediaPermissionsLauncher.launch(perms)
            true
        }.getOrDefault(false)
        if (!launched) {
            vaultViewModel.endExternalSystemFlow()
            openAppPermissionDetails()
        }
    }

    val requestAllFilesAccess: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            vaultViewModel.beginExternalSystemFlow()
            val candidateIntents = buildAllFilesAccessSettingIntents(context.packageName)
            if (!launchSystemSettingsCandidates(context, candidateIntents)) {
                vaultViewModel.endExternalSystemFlow()
            }
        } else {
            if (uiState.hasMediaAccess && !uiState.hasAllFilesAccess) {
                openAppPermissionDetails()
            } else {
                requestMediaAccessPermission()
            }
        }
    }

    // Auto-request runtime storage/media permission on first Vault unlock if not granted yet
    var autoRequestedMediaOnUnlock by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isLocked) {
        if (!uiState.isLocked && !uiState.hasMediaAccess && !autoRequestedMediaOnUnlock) {
            autoRequestedMediaOnUnlock = true
            requestMediaAccessPermission()
        }
    }

    // Open reliable built-in Device Media & Files Explorer directly inside the Vault
    val openInAppDevicePicker: (VaultCategory, Boolean) -> Unit = { category, browseFolders ->
        pendingPickCategory = category
        vaultViewModel.openDevicePicker(category = category, browseFolders = browseFolders)
        if (!uiState.hasMediaAccess) {
            requestMediaAccessPermission()
        }
    }

    // Safely guarded optional OS picker fallback (never throws or crashes if system picker is missing)
    val launchSystemPickerFallback: (VaultCategory, Boolean) -> Unit = { category, preferFilesExplorer ->
        pendingPickCategory = category
        vaultViewModel.beginExternalSystemFlow()

        val pm = context.packageManager
        val mimeArray = when (category) {
            VaultCategory.PHOTOS -> arrayOf("image/*")
            VaultCategory.VIDEOS -> arrayOf("video/*")
            VaultCategory.FILES -> arrayOf("*/*")
        }
        val singleMime = mimeArray.first()

        val openDocIntent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = singleMime
            putExtra(Intent.EXTRA_MIME_TYPES, mimeArray)
        }
        val getContentIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = singleMime
        }
        val mediaPickIntent = when (category) {
            VaultCategory.PHOTOS -> Intent(
                Intent.ACTION_PICK,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            )
            VaultCategory.VIDEOS -> Intent(
                Intent.ACTION_PICK,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            )
            VaultCategory.FILES -> getContentIntent
        }

        val photoPickerAvailable = runCatching {
            ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(context)
        }.getOrDefault(false)
        val photoPickerType = when (category) {
            VaultCategory.PHOTOS -> ActivityResultContracts.PickVisualMedia.ImageOnly
            VaultCategory.VIDEOS -> ActivityResultContracts.PickVisualMedia.VideoOnly
            VaultCategory.FILES -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
        }

        val launched = if (preferFilesExplorer || category == VaultCategory.FILES) {
            when {
                openDocIntent.resolveActivity(pm) != null && runCatching {
                    openDocumentLauncher.launch(mimeArray)
                }.isSuccess -> true
                getContentIntent.resolveActivity(pm) != null && runCatching {
                    getContentLauncher.launch(singleMime)
                }.isSuccess -> true
                mediaPickIntent.resolveActivity(pm) != null && runCatching {
                    legacyIntentLauncher.launch(mediaPickIntent)
                }.isSuccess -> true
                else -> false
            }
        } else {
            when {
                photoPickerAvailable && runCatching {
                    visualMediaPickerLauncher.launch(PickVisualMediaRequest(photoPickerType))
                }.isSuccess -> true
                openDocIntent.resolveActivity(pm) != null && runCatching {
                    openDocumentLauncher.launch(mimeArray)
                }.isSuccess -> true
                mediaPickIntent.resolveActivity(pm) != null && runCatching {
                    legacyIntentLauncher.launch(mediaPickIntent)
                }.isSuccess -> true
                getContentIntent.resolveActivity(pm) != null && runCatching {
                    getContentLauncher.launch(singleMime)
                }.isSuccess -> true
                else -> false
            }
        }

        if (!launched) {
            vaultViewModel.endExternalSystemFlow()
            vaultViewModel.reportStatusError("System file picker is unavailable on this device — use the built-in browser instead.")
        }
    }

    var biometricError by remember { mutableStateOf<String?>(null) }

    val triggerBiometricAuth: () -> Unit = {
        val fragmentActivity = context.findFragmentActivity()
        if (fragmentActivity == null) {
            biometricError = "Unable to launch biometric prompt on this device."
        } else {
            val bioManager = BiometricManager.from(fragmentActivity)
            val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            } else {
                BiometricManager.Authenticators.BIOMETRIC_WEAK
            }

            when (bioManager.canAuthenticate(authenticators)) {
                BiometricManager.BIOMETRIC_SUCCESS -> {
                    biometricError = null
                    vaultViewModel.beginExternalSystemFlow()
                    val promptBuilder = BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Unlock Blackhole Vault")
                        .setSubtitle("Verify with biometrics or device lock to continue")

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        promptBuilder.setAllowedAuthenticators(authenticators)
                    } else {
                        @Suppress("DEPRECATION")
                        promptBuilder.setDeviceCredentialAllowed(true)
                    }

                    val launched = runCatching {
                        val promptInfo = promptBuilder.build()
                        val prompt = BiometricPrompt(
                            fragmentActivity,
                            ContextCompat.getMainExecutor(fragmentActivity),
                            object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(
                                    result: BiometricPrompt.AuthenticationResult,
                                ) {
                                    vaultViewModel.endExternalSystemFlow()
                                    biometricError = null
                                    vaultViewModel.unlockAfterBiometricVerification()
                                }

                                override fun onAuthenticationError(
                                    errorCode: Int,
                                    errString: CharSequence,
                                ) {
                                    vaultViewModel.endExternalSystemFlow()
                                    biometricError = errString.toString()
                                }

                                override fun onAuthenticationFailed() {
                                    biometricError = "Biometric did not match. Try again."
                                }
                            },
                        )
                        prompt.authenticate(promptInfo)
                    }

                    if (launched.isFailure) {
                        vaultViewModel.endExternalSystemFlow()
                        biometricError = launched.exceptionOrNull()?.message
                            ?: "Unable to open biometric prompt."
                    }
                }
                else -> {
                    biometricError = null
                    vaultViewModel.unlockAfterBiometricVerification(
                        noticeMessage = "No biometric enrolled — unlocked protected vault directly.",
                    )
                }
            }
        }
    }

    var autoPromptedOnEntry by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isLocked) {
        if (uiState.isLocked && !autoPromptedOnEntry) {
            autoPromptedOnEntry = true
            triggerBiometricAuth()
        }
    }

    val safeInsets = rememberSafeScreenInsets(cutoutExtraTop = 8.dp, minTop = 36.dp, minBottom = 16.dp)
    val activeCategory = uiState.selectedCategory

    val containerBgColor = if (uiState.isLocked) ObsidianVoid else com.example.ui.components.GalleryPureBlack

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("vault_screen"),
        containerColor = containerBgColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(containerBgColor),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (uiState.isLocked) {
                            Modifier.drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            PlasmaViolet.copy(alpha = 0.14f),
                                            NeonCyan.copy(alpha = 0.06f),
                                            Color.Transparent,
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.35f),
                                        radius = size.minDimension * 0.78f,
                                    ),
                                    radius = size.minDimension * 0.78f,
                                    center = Offset(size.width * 0.5f, size.height * 0.35f),
                                )
                            }
                        } else {
                            Modifier
                        },
                    )
                    .then(
                        Modifier,
                    ),
            ) {
                when {
                    uiState.isLocked -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = safeInsets.top, bottom = safeInsets.bottom),
                        ) {
                            VaultLockedGate(
                                uiState = uiState,
                                noScreenshotEnabled = noScreenshotEnabled,
                                biometricMessage = biometricError,
                                onBack = {
                                    vaultViewModel.lockVaultNow()
                                    onBack()
                                },
                                onTriggerBiometric = triggerBiometricAuth,
                                onDismissStatus = vaultViewModel::dismissStatus,
                            )
                        }
                    }
                    uiState.isPrivateBrowserOpen -> {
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
                        onBindWebViewRef = { wv -> vaultBrowserWebViewRef = wv },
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
                activeCategory == null -> {
                    VaultHomeCategoriesDashboard(
                        uiState = uiState,
                        cipher = vaultViewModel.getCipher(),
                        vaultCoverPath = vaultCoverPath,
                        onBack = {
                            vaultViewModel.lockVaultNow()
                            onBack()
                        },
                        onPickCoverPhoto = launchVaultCoverPicker,
                        onClearVaultCover = vaultViewModel::clearVaultCover,
                        onOpenSettings = { showVaultSettings = true },
                        onLockVaultNow = vaultViewModel::lockVaultNow,
                        onOpenCategory = { cat -> vaultViewModel.selectCategory(cat) },
                        onOpenPrivateBrowser = vaultViewModel::openPrivateBrowser,
                        onQuickImport = openInAppDevicePicker,
                        onOpenEntry = vaultViewModel::openEntry,
                        onRestoreEntries = vaultViewModel::restoreEntries,
                        onDeleteEntries = vaultViewModel::deleteEntries,
                        onRequestAllFilesAccess = requestAllFilesAccess,
                        onRetryDeletePendingOriginals = vaultViewModel::retryDeletePendingOriginals,
                        onDismissPendingOriginals = vaultViewModel::dismissPendingUnremovedOriginals,
                        onCancelTransfer = vaultViewModel::cancelActiveTransfer,
                        onDismissStatus = vaultViewModel::dismissStatus,
                        topSafeInset = safeInsets.top,
                    )
                }
                else -> {
                    VaultCategoryDetailScreen(
                        category = activeCategory,
                        uiState = uiState,
                        cipher = vaultViewModel.getCipher(),
                        vaultCoverPath = vaultCoverPath,
                        onBackToCategories = { vaultViewModel.selectCategory(null) },
                        onPickCoverPhoto = launchVaultCoverPicker,
                        onOpenSettings = { showVaultSettings = true },
                        onPickFromGallery = { openInAppDevicePicker(activeCategory, false) },
                        onPickFromPhoneFiles = { openInAppDevicePicker(activeCategory, true) },
                        onCancelTransfer = vaultViewModel::cancelActiveTransfer,
                        onOpenEntry = vaultViewModel::openEntry,
                        onRestoreEntries = vaultViewModel::restoreEntries,
                        onDeleteEntries = vaultViewModel::deleteEntries,
                        onDismissStatus = vaultViewModel::dismissStatus,
                        onRequestAllFilesAccess = requestAllFilesAccess,
                        onRetryDeletePendingOriginals = vaultViewModel::retryDeletePendingOriginals,
                        onDismissPendingOriginals = vaultViewModel::dismissPendingUnremovedOriginals,
                        topSafeInset = safeInsets.top,
                    )
                }
            }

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
                        onClose = { showVaultSettings = false },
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

            // Fullscreen edge-to-edge swipeable Google Photos media pager for Photos & Videos
            val playbackSession = uiState.activePlayback
            if (playbackSession != null && playbackSession.category != VaultCategory.FILES) {
                val pagerMediaEntries = remember(uiState.entries, activeCategory) {
                    uiState.entries
                        .filter { entry ->
                            when (activeCategory) {
                                VaultCategory.PHOTOS, VaultCategory.VIDEOS -> entry.category == activeCategory
                                else -> entry.category == VaultCategory.PHOTOS || entry.category == VaultCategory.VIDEOS
                            }
                        }
                        .sortedWith(
                            compareByDescending<com.example.vault.data.VaultFileEntry> { it.lastModifiedMs }
                                .thenBy { it.displayTitle },
                        )
                }
                VaultProtectedMediaPagerViewer(
                    mediaEntries = pagerMediaEntries,
                    initialUri = playbackSession.uriString,
                    cipher = vaultViewModel.getCipher(),
                    noScreenshotEnabled = noScreenshotEnabled,
                    sessionVolume = vaultSessionVolume,
                    onSessionVolumeChange = vaultViewModel::setVaultSessionVolume,
                    onRestoreEntry = { entry -> vaultViewModel.restoreEntry(entry) },
                    onDeleteEntry = { entry -> vaultViewModel.deleteEntry(entry) },
                    onClose = vaultViewModel::closePlayer,
                )
            }
        }
    }
}

@Composable
private fun VaultLockedGate(
    uiState: VaultUiState,
    noScreenshotEnabled: Boolean,
    biometricMessage: String?,
    onBack: () -> Unit,
    onTriggerBiometric: () -> Unit,
    onDismissStatus: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("vault_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = ChromeSilver,
                )
            }

            Surface(
                color = EmeraldPulse.copy(alpha = 0.14f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(0.8.dp, EmeraldPulse.copy(alpha = 0.55f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = EmeraldPulse,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (noScreenshotEnabled) "FLAG_SECURE · BIOMETRIC ONLY" else "BIOMETRIC PROTECTED",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPulse,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(52.dp))

        Surface(
            color = com.example.ui.theme.PhotosSurfaceDark,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(0.9.dp, com.example.ui.theme.PhotosOutlineSubtle),
            modifier = Modifier.widthIn(max = 460.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    com.example.ui.theme.PhotosAccentBlue.copy(alpha = 0.25f),
                                    com.example.ui.theme.PhotosAccentBlueContainer.copy(alpha = 0.45f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = "Biometric Vault Lock",
                        tint = com.example.ui.theme.PhotosAccentBlue,
                        modifier = Modifier.size(44.dp),
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Protected Vault",
                    style = MaterialTheme.typography.headlineMedium,
                    color = com.example.ui.theme.PhotosTextPrimary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (noScreenshotEnabled) {
                        "Biometric Locked · FLAG_SECURE\nAuthenticate to view and protect your private media"
                    } else {
                        "Biometric Locked\nAuthenticate to view and protect your private media"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = com.example.ui.theme.PhotosTextSecondary,
                    textAlign = TextAlign.Center,
                )

                if (!biometricMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = biometricMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = PlasmaViolet,
                        textAlign = TextAlign.Center,
                    )
                }

                uiState.statusMessage?.takeIf { it.isNotBlank() }?.let { status ->
                    val statusColor = if (uiState.isErrorStatus) CrimsonAlert else EmeraldPulse
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        color = statusColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.85.dp, statusColor.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onDismissStatus() }
                            .testTag("vault_locked_status_banner"),
                    ) {
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = onTriggerBiometric,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = com.example.ui.theme.PhotosAccentBlue,
                        contentColor = com.example.ui.theme.PhotosOnAccentBlue,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("vault_biometric_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = "Unlock with biometric",
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Unlock with Biometrics",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }

            }
        }
    }
}

internal fun buildAllFilesAccessSettingIntents(packageName: String): List<Intent> {
    val packageUri = Uri.parse("package:$packageName")
    val fromPartsUri = Uri.fromParts("package", packageName, null)
    val list = mutableListOf<Intent>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        list += Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, packageUri)
        list += Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = fromPartsUri
        }
        list += Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
        list += Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
    }
    list += buildAppDetailsSettingIntents(packageName)
    return list
}

internal fun buildAppDetailsSettingIntents(packageName: String): List<Intent> {
    val packageUri = Uri.parse("package:$packageName")
    return listOf(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri),
        Intent("miui.intent.action.APP_PERM_EDITOR").apply {
            putExtra("extra_pkgname", packageName)
        },
        Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )
}

internal fun launchSystemSettingsCandidates(
    context: Context,
    candidates: List<Intent>,
): Boolean {
    val activity = context.findActivity()
    val appContext = context.applicationContext ?: context
    for (candidate in candidates) {
        val launchedFromActivity = if (activity != null) {
            runCatching {
                activity.startActivity(Intent(candidate))
                true
            }.getOrDefault(false)
        } else {
            false
        }
        if (launchedFromActivity) return true

        val launchedNewTask = runCatching {
            appContext.startActivity(Intent(candidate).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
        if (launchedNewTask) return true
    }
    return false
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
