package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BrowserPinnedSite
import com.example.data.local.BrowserSearchEngine
import com.example.data.local.SiteLogoFetcher
import com.example.ui.theme.ChromeSilver
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PhotosTextSecondary
import com.example.ui.theme.SamsungFrostedHeroFill
import com.example.ui.theme.SamsungFrostedSearchFill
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
    exitButtonLabel: String = "Videos",
    heroBannerDismissed: Boolean = false,
    isSearchActive: Boolean = false,
    isInlineUrlEditable: Boolean = false,
    inlineAddressText: String = "",
    onInlineAddressTextChange: (String) -> Unit = {},
    isInlineUrlFocused: Boolean = false,
    onInlineUrlFocusChange: (Boolean) -> Unit = {},
    inlineFocusRequester: FocusRequester = remember { FocusRequester() },
    inlineFocusRequestTrigger: Int = 0,
    detectedClipboardUrl: String? = null,
    onSubmitInlineUrl: (String) -> Unit = {},
    onPasteClipboardUrl: (String) -> Unit = {},
    onDismissInlineUrl: () -> Unit = {},
    onDismissHeroBanner: () -> Unit = {},
    onHeroPrimaryAction: () -> Unit = {},
    onExitBrowser: () -> Unit = {},
    onFocusSearchBar: () -> Unit,
    onOpenShortcut: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onAddPinnedSite: (label: String, url: String, previewLogoPath: String?) -> Boolean,
    onUpdatePinnedSite: (id: String, label: String, url: String, previewLogoPath: String?) -> Boolean,
    onDeletePinnedSite: (id: String) -> Boolean,
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var hasInlineRealFocus by remember { mutableStateOf(false) }
    var awaitingInlineProgrammaticFocus by remember { mutableStateOf(false) }

    LaunchedEffect(isInlineUrlEditable, inlineFocusRequestTrigger) {
        if (isInlineUrlEditable && inlineFocusRequestTrigger > 0) {
            awaitingInlineProgrammaticFocus = true
            withFrameNanos { }
            runCatching { inlineFocusRequester.requestFocus() }
            keyboardController?.show()
            delay(80L)
            if (!hasInlineRealFocus && isInlineUrlFocused) {
                runCatching { inlineFocusRequester.requestFocus() }
                keyboardController?.show()
            }
            delay(140L)
            awaitingInlineProgrammaticFocus = false
        }
    }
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
            .then(
                if (isInlineUrlEditable && isInlineUrlFocused) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onDismissInlineUrl() }
                } else {
                    Modifier
                },
            )
            .testTag("browser_start_page_home"),
    ) {
        SamsungAuroraHomeBackground(isVaultPrivateBrowser = isVaultPrivateBrowser)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isSearchActive) Modifier else Modifier.statusBarsPadding())
                .padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Top Header Row: Back pill on left + Sliders & Profile Badge on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = Color(0xCC121824),
                        shape = CircleShape,
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = onExitBrowser)
                            .testTag("browser_exit_fullscreen_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to $exitButtonLabel",
                                tint = ChromeSilver,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = exitButtonLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = ChromeSilver,
                            )
                        }
                    }

                    if (enableEditableSpeedDials && isEditingPinnedSites) {
                        Surface(
                            color = NeonCyan,
                            shape = CircleShape,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { isEditingPinnedSites = false }
                                .testTag("browser_edit_pinned_sites_button"),
                        ) {
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF041923),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }

                Surface(
                    color = Color(0xCC121824),
                    shape = CircleShape,
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenSettings)
                        .testTag("browser_start_settings_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Customize & Settings",
                            tint = ChromeSilver,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Smoked Obsidian Glass Promo Hero Card
            AnimatedVisibility(
                visible = !heroBannerDismissed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Surface(
                    color = SamsungFrostedHeroFill,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.24f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .padding(bottom = 18.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 14.dp, top = 16.dp, bottom = 18.dp),
                    ) {
                        // Tilted 3D Smoked-Obsidian Planet Orb on right
                        SamsungGlassPlanetOrb(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(116.dp)
                                .offset(x = 8.dp, y = 12.dp),
                        )

                        // Top-right close icon button
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable(onClick = onDismissHeroBanner),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss banner",
                                tint = ChromeSilver.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 108.dp),
                        ) {
                            Text(
                                text = if (isVaultPrivateBrowser) "Private Browser" else "Media Browser",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = ChromeSilver,
                            )
                            Text(
                                text = if (isVaultPrivateBrowser) "for Isolated Vault" else "for Downloads",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = NeonCyan,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (isVaultPrivateBrowser) {
                                    "Zero shared cookies, history, or traces."
                                } else {
                                    "Stream cleanly and save media faster."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = PhotosTextSecondary,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                color = NeonCyan,
                                shape = CircleShape,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable(onClick = onHeroPrimaryAction),
                            ) {
                                Text(
                                    text = if (isVaultPrivateBrowser) "Privacy Shield" else "View Downloads",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Color(0xFF041923),
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Centered Obsidian Smoked-Glass Search Pill ("Search or URL") — inline editable for Vault Browser
            Surface(
                color = SamsungFrostedSearchFill,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(
                    width = if (isInlineUrlEditable && isInlineUrlFocused) 1.35.dp else 1.dp,
                    color = NeonCyan.copy(alpha = if (isInlineUrlEditable && isInlineUrlFocused) 0.78f else 0.36f),
                ),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .minimumInteractiveComponentSize()
                    .height(52.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .then(
                        if (!isInlineUrlEditable) {
                            Modifier.clickable(onClick = onFocusSearchBar)
                        } else {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                onFocusSearchBar()
                            }
                        },
                    )
                    .testTag("browser_start_hero_search"),
            ) {
                if (isInlineUrlEditable) {
                    val submitInlineAction: () -> Unit = {
                        if (inlineAddressText.isNotBlank()) {
                            hasInlineRealFocus = false
                            awaitingInlineProgrammaticFocus = false
                            onInlineUrlFocusChange(false)
                            onSubmitInlineUrl(inlineAddressText)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = NeonCyan,
                            modifier = Modifier.size(21.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (inlineAddressText.isEmpty()) {
                                Text(
                                    text = "Search or URL",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = ChromeSilver.copy(alpha = 0.76f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = inlineAddressText,
                                onValueChange = onInlineAddressTextChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ChromeSilver,
                                ),
                                cursorBrush = SolidColor(NeonCyan),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Go,
                                ),
                                keyboardActions = KeyboardActions(
                                    onGo = { submitInlineAction() },
                                    onSearch = { submitInlineAction() },
                                    onDone = { submitInlineAction() },
                                    onSend = { submitInlineAction() },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(inlineFocusRequester)
                                    .onPreviewKeyEvent { keyEvent ->
                                        if (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) {
                                            if (keyEvent.type == KeyEventType.KeyUp) {
                                                submitInlineAction()
                                            }
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    .onFocusChanged { state ->
                                        val wasFocused = hasInlineRealFocus
                                        hasInlineRealFocus = state.isFocused
                                        if (state.isFocused) {
                                            awaitingInlineProgrammaticFocus = false
                                            if (!isInlineUrlFocused) {
                                                onInlineUrlFocusChange(true)
                                            }
                                        } else if (wasFocused && !awaitingInlineProgrammaticFocus && isInlineUrlFocused) {
                                            onInlineUrlFocusChange(false)
                                        }
                                    }
                                    .testTag("browser_start_inline_input"),
                            )
                        }

                        if (!detectedClipboardUrl.isNullOrBlank() &&
                            inlineAddressText.trim() != detectedClipboardUrl.trim()
                        ) {
                            Surface(
                                color = NeonCyan.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.75.dp, NeonCyan.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        onPasteClipboardUrl(detectedClipboardUrl)
                                        runCatching { inlineFocusRequester.requestFocus() }
                                    }
                                    .testTag("browser_start_paste_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentPaste,
                                        contentDescription = "Paste link",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Paste",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = NeonCyan,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        if (inlineAddressText.isNotEmpty()) {
                            IconButton(
                                onClick = { onInlineAddressTextChange("") },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .testTag("browser_start_clear_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear URL",
                                    tint = ChromeSilver.copy(alpha = 0.8f),
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            IconButton(
                                onClick = submitInlineAction,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(36.dp)
                                    .testTag("browser_start_go_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Go",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = NeonCyan,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .size(21.dp),
                        )
                        Text(
                            text = "Search or URL",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = ChromeSilver.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // 5-Column Samsung Browser Beta Speed Dial Grid (Crisp White Squircle Icons + White Labels)
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                                    { isEditingPinnedSites = true; openEditSiteModal(item) }
                                } else {
                                    null
                                },
                            )
                            .padding(vertical = 3.dp)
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
                                    shadow = Shadow(
                                        color = Color.Black.copy(alpha = 0.18f),
                                        offset = Offset(0f, 1f),
                                        blurRadius = 3f,
                                    ),
                                ),
                                color = Color.White,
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
                                    .background(Color(0xFF1A1D26))
                                    .clickable { openEditSiteModal(item) }
                                    .testTag("speed_dial_edit_${item.id}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit ${item.label}",
                                    tint = Color.White,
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
                                .padding(vertical = 3.dp)
                                .testTag("speed_dial_add_tile"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(17.dp))
                                    .background(Color(0xC0121824))
                                    .border(
                                        width = 0.9.dp,
                                        color = NeonCyan.copy(alpha = 0.30f),
                                        shape = RoundedCornerShape(17.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add new site",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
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
                                        tileColors = listOf(Color(0xFF3A82F6), Color(0xFF1E50C8)),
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
    val tileShape = RoundedCornerShape(17.dp)
    val borderColor = if (isEditing) palette.accent else Color.White.copy(alpha = 0.72f)
    val borderWidth = if (isEditing) 1.5.dp else 0.75.dp

    if (logo != null) {
        Surface(
            color = Color.White,
            shape = tileShape,
            shadowElevation = 2.dp,
            border = BorderStroke(borderWidth, borderColor),
            modifier = Modifier.size(52.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    bitmap = logo.bitmap.asImageBitmap(),
                    contentDescription = label,
                    contentScale = if (logo.hasTransparentEdges) ContentScale.Fit else ContentScale.Crop,
                    modifier = if (logo.hasTransparentEdges) {
                        Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    } else {
                        Modifier.fillMaxSize()
                    },
                )
            }
        }
    } else {
        val brandColor = tileColors.firstOrNull() ?: Color(0xFF1A73E8)
        Surface(
            color = Color.White,
            shape = tileShape,
            shadowElevation = 2.dp,
            border = BorderStroke(borderWidth, borderColor),
            modifier = Modifier.size(52.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isPlayIcon) {
                    Surface(
                        color = brandColor,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .width(34.dp)
                            .height(24.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = label,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (tileColors.size > 1) {
                                    Brush.linearGradient(tileColors)
                                } else {
                                    SolidColor(brandColor)
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = glyph,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = if (glyph.length > 2) 11.sp else 15.sp,
                            ),
                            color = Color.White,
                        )
                    }
                }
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
