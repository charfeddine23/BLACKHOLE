package com.example.vault.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.example.vault.data.PendingOriginalDeletion
import com.example.vault.data.SafVaultRepository
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultFileEntry
import com.example.vault.data.VaultTempShareHelper
import com.example.vault.data.VaultTransferStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

import com.example.vault.data.restoreEntryToDevice
import com.example.vault.data.deleteEntry

internal fun VaultViewModel.revertToInternalVaultStorage() {
    viewModelScope.launch {
        runCatching { repository.revertToInternalVaultStorage() }
        refreshStorageAndPermissionState(
            noticeMessage = "Isolated encrypted internal Vault enabled (AES-256).",
        )
        _uiState.update { it.copy(isErrorStatus = false) }
        refreshEntries()
    }
}

internal fun VaultViewModel.selectSafExternalFolder(treeUri: Uri) {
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

internal fun VaultViewModel.selectPhoneDownloadsVaultStorage() {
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

internal fun VaultViewModel.moveMediaToVault(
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

internal fun VaultViewModel.openEntry(entry: VaultFileEntry) {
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

internal fun VaultViewModel.closePlayer() {
    VaultTempShareHelper.clearTempShareCache(getApplication())
    _uiState.update { it.copy(activePlayback = null) }
}

internal fun VaultViewModel.restoreEntry(entry: VaultFileEntry) {
    restoreEntries(listOf(entry))
}

internal fun VaultViewModel.deleteEntry(entry: VaultFileEntry) {
    deleteEntries(listOf(entry))
}

internal fun VaultViewModel.restoreEntries(entries: List<VaultFileEntry>) {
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

internal fun VaultViewModel.deleteEntries(entries: List<VaultFileEntry>) {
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

internal fun VaultViewModel.restoreActivePlayback() {
    val active = _uiState.value.activePlayback ?: return
    val matched = _uiState.value.entries.firstOrNull { it.uriString == active.uriString } ?: return
    closePlayer()
    restoreEntry(matched)
}

internal fun VaultViewModel.deleteActivePlayback() {
    val active = _uiState.value.activePlayback ?: return
    val matched = _uiState.value.entries.firstOrNull { it.uriString == active.uriString } ?: return
    closePlayer()
    deleteEntry(matched)
}

internal fun VaultViewModel.cancelActiveTransfer() {
    activeTransferJob?.cancel()
}

internal fun VaultViewModel.reportStatusError(message: String) {
    _uiState.update { it.copy(statusMessage = message, isErrorStatus = true) }
}

internal fun VaultViewModel.dismissStatus() {
    _uiState.update { it.copy(statusMessage = null, isErrorStatus = false) }
}

internal fun VaultViewModel.setNoScreenshotEnabled(enabled: Boolean) {
    appPreferences.setNoScreenshotEnabled(enabled)
}

internal fun VaultViewModel.setVaultCover(uri: Uri) {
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

internal fun VaultViewModel.clearVaultCover() {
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
