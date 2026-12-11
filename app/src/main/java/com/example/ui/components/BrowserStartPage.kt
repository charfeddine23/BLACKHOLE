package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BrowserPinnedSite
import com.example.data.local.BrowserSearchEngine
import com.example.data.local.SiteLogoFetcher
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.LogoLightBacking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BrowserStartPageHome(
    palette: BrowserThemePalette,
    searchEngine: BrowserSearchEngine,
    pinnedSites: List<BrowserPinnedSite>,
    enableEditableSpeedDials: Boolean,
    isVaultPrivateBrowser: Boolean,
    syncedDomainsCount: Int,
    onFocusSearchBar: () -> Unit,
    onOpenShortcut: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSiteInfo: () -> Unit,
    onAddPinnedSite: (label: String, url: String, previewLogoPath: String?) -> Boolean,
    onUpdatePinnedSite: (id: String, label: String, url: String, previewLogoPath: String?) -> Boolean,
    onDeletePinnedSite: (id: String) -> Boolean,
) {
    val context = LocalContext.current
    var isEditingPinnedSites by remember { mutableStateOf(false) }
    var showSiteEditorDialog by remember { mutableStateOf(false) }
    var editingSite by remember { mutableStateOf<BrowserPinnedSite?>(null) }
    var siteLabelInput by remember { mutableStateOf("") }
    var siteUrlInput by remember { mutableStateOf("") }
    var previewLogoPath by remember { mutableStateOf<String?>(null) }
    var isFetchingPreviewLogo by remember { mutableStateOf(false) }
    var siteEditorError by remember { mutableStateOf<String?>(null) }

    fun openAddSiteModal() {
        editingSite = null
        siteLabelInput = ""
        siteUrlInput = "https://"
        previewLogoPath = null
        isFetchingPreviewLogo = false
        siteEditorError = null
        showSiteEditorDialog = true
    }

    fun openEditSiteModal(site: BrowserPinnedSite) {
        editingSite = site
        siteLabelInput = site.label
        siteUrlInput = site.url
        previewLogoPath = site.logoPath
        isFetchingPreviewLogo = false
        siteEditorError = null
        showSiteEditorDialog = true
    }

    LaunchedEffect(showSiteEditorDialog, siteUrlInput) {
        if (!showSiteEditorDialog) return@LaunchedEffect
        val trimmed = siteUrlInput.trim()
        val looksValidHost = trimmed.removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .contains(".")
        if (!looksValidHost) {
            previewLogoPath = null
            isFetchingPreviewLogo = false
            return@LaunchedEffect
        }
        delay(550L)
        isFetchingPreviewLogo = true
        val fetched = SiteLogoFetcher.fetchAndCacheLogoDeduplicated(context, trimmed)
        previewLogoPath = fetched
        isFetchingPreviewLogo = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .testTag("browser_start_page_home"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Clean Minimal Top Utility Row (Edit Speed Dials on start, Settings & Protection Badge on end)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (enableEditableSpeedDials) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            color = palette.surfaceElevated,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { openAddSiteModal() }
                                .testTag("browser_add_pinned_site_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add site",
                                    tint = palette.accent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Add",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                )
                            }
                        }

                        Surface(
                            color = if (isEditingPinnedSites) palette.accentContainer else palette.surfaceElevated,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { isEditingPinnedSites = !isEditingPinnedSites }
                                .testTag("browser_edit_pinned_sites_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit sites",
                                    tint = if (isEditingPinnedSites) palette.accent else palette.textSecondary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isEditingPinnedSites) "Done" else "Edit",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isEditingPinnedSites) palette.accent else palette.textPrimary,
                                )
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        color = palette.surfaceElevated,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenSiteInfo)
                            .testTag("browser_home_vault_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (syncedDomainsCount > 0) EmeraldPulse else palette.accent),
                            )
                            Text(
                                text = if (syncedDomainsCount > 0) "$syncedDomainsCount Protected" else "Protection",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = palette.textSecondary,
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("browser_start_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Browser settings",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // World-Class Browser Header (Calm Incognito vs Clean Standard Greeting)
            if (palette.isIncognito || isVaultPrivateBrowser) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(palette.accentContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (isVaultPrivateBrowser) "Vault Private Browser" else "Incognito Mode",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "History is never saved and session data stays isolated",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(palette.accentContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(27.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Fast & Private Browsing",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Centered Hero Search Pill (tap focuses Omnibox cleanly)
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(0.8.dp, palette.outline.copy(alpha = 0.5f)),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .height(50.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .clickable(onClick = onFocusSearchBar)
                    .testTag("browser_start_hero_search"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(21.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Search ${searchEngine.label} or type URL...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Clean 4-Column Quick Access Speed Dial Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
            ) {
                items(pinnedSites, key = { it.id }) { item ->
                    val tileColors = listOf(Color(item.colorStartHex), Color(item.colorEndHex))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = {
                                    if (enableEditableSpeedDials && isEditingPinnedSites) {
                                        openEditSiteModal(item)
                                    } else {
                                        onOpenShortcut(item.url)
                                    }
                                },
                                onLongClick = if (enableEditableSpeedDials) {
                                    { openEditSiteModal(item) }
                                } else {
                                    null
                                },
                            )
                            .padding(vertical = 4.dp)
                            .testTag("speed_dial_${item.label.lowercase().replace(" ", "_")}"),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SpeedDialSiteIconBox(
                                palette = palette,
                                label = item.label,
                                glyph = item.glyph,
                                isPlayIcon = item.isPlayIcon,
                                logoPath = item.logoPath,
                                tileColors = tileColors,
                                isEditing = isEditingPinnedSites && enableEditableSpeedDials,
                            )
                            Spacer(modifier = Modifier.height(7.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }

                        if (enableEditableSpeedDials && isEditingPinnedSites) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(CrimsonAlert)
                                    .clickable { onDeletePinnedSite(item.id) }
                                    .testTag("speed_dial_delete_${item.id}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Delete ${item.label}",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent)
                                    .clickable { openEditSiteModal(item) }
                                    .testTag("speed_dial_edit_${item.id}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit ${item.label}",
                                    tint = palette.onAccent,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                    }
                }

                if (enableEditableSpeedDials) {
                    item(key = "add_new_pinned_site_tile") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { openAddSiteModal() }
                                .padding(vertical = 4.dp)
                                .testTag("speed_dial_add_tile"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(palette.surfaceElevated)
                                    .border(
                                        width = 1.dp,
                                        color = palette.outline.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(18.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add new site",
                                    tint = palette.accent,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(7.dp))
                            Text(
                                text = "Add Site",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }

        // Add / Edit Pinned Site Modal
        if (enableEditableSpeedDials && showSiteEditorDialog) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { showSiteEditorDialog = false }
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = palette.surface,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(0.8.dp, palette.outline.copy(alpha = 0.5f)),
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {},
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    val previewTitle = siteLabelInput.trim().ifBlank {
                                        siteUrlInput.substringAfter("://")
                                            .substringBefore("/")
                                            .removePrefix("www.")
                                            .substringBefore(".")
                                            .ifBlank { "Web" }
                                    }
                                    SpeedDialSiteIconBox(
                                        palette = palette,
                                        label = previewTitle,
                                        glyph = previewTitle.take(2).replaceFirstChar { it.uppercaseChar() },
                                        isPlayIcon = false,
                                        logoPath = previewLogoPath,
                                        tileColors = listOf(palette.surfaceElevated, palette.surface),
                                        isEditing = false,
                                    )
                                    if (isFetchingPreviewLogo) {
                                        CircularProgressIndicator(
                                            color = palette.accent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = if (editingSite == null) "Add New Site" else "Edit Site",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.textPrimary,
                                    )
                                    Text(
                                        text = when {
                                            isFetchingPreviewLogo -> "Fetching site icon..."
                                            !previewLogoPath.isNullOrBlank() -> "Site icon fetched"
                                            else -> "Icon will be fetched automatically"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (!previewLogoPath.isNullOrBlank()) EmeraldPulse else palette.textSecondary,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showSiteEditorDialog = false },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = palette.textSecondary,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = siteLabelInput,
                            onValueChange = {
                                siteLabelInput = it
                                siteEditorError = null
                            },
                            label = { Text("Site Name") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.outline,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                focusedLabelColor = palette.accent,
                                unfocusedLabelColor = palette.textSecondary,
                                cursorColor = palette.accent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pinned_site_name_input"),
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = siteUrlInput,
                            onValueChange = {
                                siteUrlInput = it
                                siteEditorError = null
                            },
                            label = { Text("Website URL") },
                            placeholder = { Text("https://example.com") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.outline,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                focusedLabelColor = palette.accent,
                                unfocusedLabelColor = palette.textSecondary,
                                cursorColor = palette.accent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pinned_site_url_input"),
                        )

                        if (!siteEditorError.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = siteEditorError!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonAlert,
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val currentEdit = editingSite
                            if (currentEdit != null) {
                                OutlinedButton(
                                    onClick = {
                                        onDeletePinnedSite(currentEdit.id)
                                        showSiteEditorDialog = false
                                    },
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(0.9.dp, CrimsonAlert.copy(alpha = 0.7f)),
                                    modifier = Modifier.testTag("pinned_site_delete_button"),
                                ) {
                                    Text("Delete", color = CrimsonAlert)
                                }
                            }
                            OutlinedButton(
                                onClick = { showSiteEditorDialog = false },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.9.dp, palette.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pinned_site_cancel_button"),
                            ) {
                                Text("Cancel", color = palette.textPrimary)
                            }
                            Button(
                                onClick = {
                                    val saved = if (currentEdit == null) {
                                        onAddPinnedSite(siteLabelInput, siteUrlInput, previewLogoPath)
                                    } else {
                                        onUpdatePinnedSite(currentEdit.id, siteLabelInput, siteUrlInput, previewLogoPath)
                                    }
                                    if (saved) {
                                        showSiteEditorDialog = false
                                    } else {
                                        siteEditorError = "Enter a valid URL like https://example.com"
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pinned_site_save_button"),
                            ) {
                                Text("Save", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class DecodedSiteLogo(
    val bitmap: Bitmap,
    val hasTransparentEdges: Boolean,
    val needsLightCardBacking: Boolean,
)

@Composable
private fun SpeedDialSiteIconBox(
    palette: BrowserThemePalette,
    label: String,
    glyph: String,
    isPlayIcon: Boolean,
    logoPath: String?,
    tileColors: List<Color>,
    isEditing: Boolean,
) {
    var decodedLogo by remember(logoPath) { mutableStateOf<DecodedSiteLogo?>(null) }

    LaunchedEffect(logoPath) {
        if (logoPath.isNullOrBlank()) {
            decodedLogo = null
            return@LaunchedEffect
        }
        decodedLogo = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(logoPath)
                if (!file.exists() || file.length() <= 100L) return@runCatching null
                val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return@runCatching null
                analyzeDecodedSiteLogo(bmp)
            }.getOrNull()
        }
    }

    val logo = decodedLogo
    val tileShape = RoundedCornerShape(18.dp)
    val borderColor = if (isEditing) palette.accent else palette.outline.copy(alpha = 0.4f)
    val borderWidth = if (isEditing) 1.4.dp else 0.75.dp

    if (logo != null) {
        val backdropColor = when {
            !logo.hasTransparentEdges -> Color.Transparent
            logo.needsLightCardBacking -> LogoLightBacking
            else -> palette.surfaceElevated
        }
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(tileShape)
                .background(backdropColor)
                .border(width = borderWidth, color = borderColor, shape = tileShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = logo.bitmap.asImageBitmap(),
                contentDescription = label,
                contentScale = if (logo.hasTransparentEdges) ContentScale.Fit else ContentScale.Crop,
                modifier = if (logo.hasTransparentEdges) {
                    Modifier
                        .fillMaxSize()
                        .padding(7.dp)
                } else {
                    Modifier.fillMaxSize()
                },
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(tileShape)
                .background(
                    if (tileColors.size > 1) {
                        Brush.linearGradient(tileColors)
                    } else {
                        SolidColor(tileColors.first())
                    },
                )
                .border(width = borderWidth, color = borderColor, shape = tileShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isPlayIcon) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            } else {
                Text(
                    text = glyph,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (glyph.length > 2) 14.sp else 19.sp,
                    ),
                    color = Color.White,
                )
            }
        }
    }
}

private fun analyzeDecodedSiteLogo(bitmap: Bitmap): DecodedSiteLogo {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) {
        return DecodedSiteLogo(bitmap = bitmap, hasTransparentEdges = true, needsLightCardBacking = true)
    }
    var transparentSamples = 0
    val corners = listOf(
        0 to 0,
        (w - 1) to 0,
        0 to (h - 1),
        (w - 1) to (h - 1),
    )
    for ((cx, cy) in corners) {
        val alpha = android.graphics.Color.alpha(bitmap.getPixel(cx, cy))
        if (alpha < 210) transparentSamples++
    }
    val hasTransparentEdges = transparentSamples >= 2
    if (!hasTransparentEdges) {
        return DecodedSiteLogo(bitmap = bitmap, hasTransparentEdges = false, needsLightCardBacking = false)
    }

    var lumSum = 0.0
    var opaqueCount = 0
    val stepX = (w / 10).coerceAtLeast(1)
    val stepY = (h / 10).coerceAtLeast(1)
    var y = 0
    while (y < h) {
        var x = 0
        while (x < w) {
            val px = bitmap.getPixel(x, y)
            if (android.graphics.Color.alpha(px) > 120) {
                val r = android.graphics.Color.red(px) / 255.0
                val g = android.graphics.Color.green(px) / 255.0
                val b = android.graphics.Color.blue(px) / 255.0
                lumSum += (0.299 * r + 0.587 * g + 0.114 * b)
                opaqueCount++
            }
            x += stepX
        }
        y += stepY
    }
    val avgLum = if (opaqueCount > 0) lumSum / opaqueCount else 0.5
    return DecodedSiteLogo(
        bitmap = bitmap,
        hasTransparentEdges = true,
        needsLightCardBacking = avgLum < 0.72,
    )
}
