package com.example.ui.screens

import android.app.Activity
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.rememberSafeScreenInsets
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PlasmaViolet
import com.example.ui.viewmodel.BlackholeViewModel
import com.example.vault.browser.EphemeralSessionManager
import com.example.vault.browser.VaultInspectorUiState
import com.example.vault.browser.VaultWebViewInspector
import com.example.vault.data.VaultCategory
import com.example.vault.instagram.InstagramDownloadUiState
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
                        VaultPrivateBrowserHost(
                            uiState = uiState,
                            vaultViewModel = vaultViewModel,
                            vaultSyncedDomains = vaultSyncedDomains,
                            vaultStoredCookieCount = vaultStoredCookieCount,
                            vaultPermanentCookieLock = vaultPermanentCookieLock,
                            vaultBrowserStatusMessage = vaultBrowserStatusMessage,
                            vaultWebViewMonitor = vaultWebViewMonitor,
                            ephemeralSessionManager = ephemeralSessionManager,
                            rateLimiterStatus = rateLimiterStatus,
                            vaultWebViewInspector = vaultWebViewInspector,
                            activeDetectedVideo = activeDetectedVideo,
                            browserScope = browserScope,
                            getWebViewRef = { vaultBrowserWebViewRef },
                            onBindWebViewRef = { wv -> vaultBrowserWebViewRef = wv },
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

            VaultOverlaysHost(
                uiState = uiState,
                vaultViewModel = vaultViewModel,
                safeInsets = safeInsets,
                showVaultSettings = showVaultSettings,
                onDismissVaultSettings = { showVaultSettings = false },
                noScreenshotEnabled = noScreenshotEnabled,
                requestMediaAccessPermission = requestMediaAccessPermission,
                requestAllFilesAccess = requestAllFilesAccess,
                openTreeLauncher = openTreeLauncher,
                launchSystemPickerFallback = launchSystemPickerFallback,
                inspectorState = inspectorState,
                ytDlpBackendUrl = ytDlpBackendUrl,
                rateLimiterStatus = rateLimiterStatus,
                showInstagramSheet = showInstagramSheet,
                instagramSheetUrl = instagramSheetUrl,
                instagramDownloadState = instagramDownloadState,
                instagramCooldownSec = instagramCooldownSec,
            )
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
