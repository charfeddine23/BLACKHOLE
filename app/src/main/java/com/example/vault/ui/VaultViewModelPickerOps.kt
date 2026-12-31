package com.example.vault.ui

import android.content.IntentSender
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.example.vault.data.PendingOriginalDeletion
import com.example.vault.data.SafVaultRepository
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultTransferStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

internal fun VaultViewModel.openDevicePicker(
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

internal fun VaultViewModel.setDevicePickerBrowseMode(browseFolders: Boolean) {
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

internal fun VaultViewModel.navigateToDeviceDirectory(dirPath: String) {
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

internal fun VaultViewModel.navigateUpDeviceDirectory(): Boolean {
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

internal fun VaultViewModel.reloadDevicePickerItems() {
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

internal fun VaultViewModel.togglePickerSelection(uriString: String) {
    _uiState.update { state ->
        val curr = state.devicePicker.selectedUris
        val next = if (uriString in curr) curr - uriString else curr + uriString
        state.copy(devicePicker = state.devicePicker.copy(selectedUris = next))
    }
}

internal fun VaultViewModel.clearPickerSelection() {
    _uiState.update { it.copy(devicePicker = it.devicePicker.copy(selectedUris = emptySet())) }
}

internal fun VaultViewModel.closeDevicePicker() {
    pickerLoadJob?.cancel()
    pickerLoadJob = null
    _uiState.update {
        it.copy(devicePicker = VaultDevicePickerUiState())
    }
}

internal fun VaultViewModel.moveSelectedDeviceItemsToVault() {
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

internal fun VaultViewModel.consumePendingMediaDeleteSender(deletedBySystem: Boolean) {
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

internal fun VaultViewModel.retryDeletePendingOriginals() {
    viewModelScope.launch {
        performPendingOriginalDeletions()
        refreshEntries()
    }
}

internal fun VaultViewModel.dismissPendingUnremovedOriginals() {
    _uiState.update { it.copy(pendingUnremovedOriginals = emptyList()) }
}

internal suspend fun VaultViewModel.performPendingOriginalDeletions() {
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
