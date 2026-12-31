package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.example.data.local.OmniboxSuggestion
import com.example.data.local.OmniboxSuggestionSource
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BrowserIncognitoAccent
import com.example.ui.theme.BrowserIncognitoBg
import com.example.ui.theme.BrowserIncognitoContainer
import com.example.ui.theme.BrowserIncognitoElevated
import com.example.ui.theme.BrowserIncognitoOnAccent
import com.example.ui.theme.BrowserIncognitoOutline
import com.example.ui.theme.BrowserIncognitoSurface
import com.example.ui.theme.BrowserIncognitoTextPrimary
import com.example.ui.theme.BrowserIncognitoTextSecondary
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosBgDark
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosScrim
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.ui.theme.ReaderLightBg
import com.example.ui.theme.ReaderLightSecondary
import com.example.ui.theme.ReaderLightSurface
import com.example.ui.theme.ReaderLightText
import com.example.ui.theme.ReaderSepiaBg
import com.example.ui.theme.ReaderSepiaSecondary
import com.example.ui.theme.ReaderSepiaSurface
import com.example.ui.theme.ReaderSepiaText
import com.example.ui.theme.SamsungBottomBarBg
import com.example.ui.theme.SamsungBottomBarInk
import com.example.ui.theme.SamsungMenuBottom
import com.example.ui.theme.SamsungMenuInk
import com.example.ui.theme.SamsungMenuMid
import com.example.ui.theme.SamsungMenuTop
import com.example.ui.theme.SamsungOrbBlue

@Composable
internal fun BrowserSmartOmniboxBar(
    palette: BrowserThemePalette,
    isHomeTab: Boolean,
    isTabIncognito: Boolean,
    pageUrl: String,
    addressText: String,
    onAddressTextChange: (String) -> Unit,
    isUrlFocused: Boolean,
    onUrlFocusChange: (Boolean) -> Unit,
    focusRequester: FocusRequester,
    focusRequestTrigger: Int = 0,
    onDismissOmnibox: () -> Unit = { onUrlFocusChange(false) },
    progress: Int,
    isVpnActive: Boolean,
    isDesktopMode: Boolean,
    adBlockEnabled: Boolean,
    clipboardPreview: String?,
    suggestions: List<OmniboxSuggestion>,
    isBottomPlacement: Boolean,
    exitButtonLabel: String,
    isVaultPrivateBrowser: Boolean,
    onSubmitInput: (String) -> Unit,
    onPasteAndGo: (String) -> Unit,
    onOpenSiteInfo: () -> Unit,
    onReloadOrStop: () -> Unit,
    onShareUrl: () -> Unit,
    onCopyUrl: () -> Unit,
    onToggleVpn: () -> Unit,
    onExitBrowser: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    var hasRealFocus by remember { mutableStateOf(false) }
    var awaitingProgrammaticFocus by remember { mutableStateOf(false) }

    LaunchedEffect(focusRequestTrigger) {
        if (focusRequestTrigger > 0) {
            awaitingProgrammaticFocus = true
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
            delay(80L)
            if (!hasRealFocus && isUrlFocused) {
                runCatching { focusRequester.requestFocus() }
                keyboardController?.show()
            }
            delay(140L)
            awaitingProgrammaticFocus = false
        }
    }

    val isHttps = pageUrl.startsWith("https://", ignoreCase = true)
    val isLoading = !isHomeTab && progress in 1..99
    val displayHost = remember(pageUrl) {
        pageUrl.substringAfter("://", pageUrl)
            .substringBefore("/")
            .removePrefix("www.")
            .ifBlank { pageUrl }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.bg)
            .then(if (!isBottomPlacement) Modifier.statusBarsPadding() else Modifier),
    ) {
        if (isBottomPlacement) {
            AnimatedVisibility(
                visible = isUrlFocused && (suggestions.isNotEmpty() || !clipboardPreview.isNullOrBlank()),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                OmniboxSuggestionsCard(
                    palette = palette,
                    clipboardPreview = clipboardPreview,
                    suggestions = suggestions,
                    onPasteAndGo = onPasteAndGo,
                    onSelectSuggestion = { onSubmitInput(it.url) },
                    onFillSuggestion = { onAddressTextChange(it.url) },
                )
            }
            if (isLoading) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    color = palette.accent,
                    trackColor = palette.outline.copy(alpha = 0.25f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Main Omnibox Pill
            Surface(
                color = if (isUrlFocused) palette.surfaceElevated else palette.surface,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(
                    width = if (isUrlFocused) 1.2.dp else 0.75.dp,
                    color = if (isUrlFocused) palette.accent.copy(alpha = 0.75f) else palette.outline.copy(alpha = 0.45f),
                ),
                tonalElevation = if (isUrlFocused) 4.dp else 1.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Back button when editing on Home, otherwise Site Info / Shield Button
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(
                                onClick = {
                                    if (isUrlFocused && isHomeTab) {
                                        onDismissOmnibox()
                                    } else {
                                        onOpenSiteInfo()
                                    }
                                },
                            )
                            .testTag("browser_omnibox_shield_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        val iconVector = when {
                            isUrlFocused && isHomeTab -> Icons.AutoMirrored.Rounded.ArrowBack
                            isTabIncognito -> Icons.Rounded.VisibilityOff
                            isHomeTab -> Icons.Rounded.Search
                            isHttps -> Icons.Rounded.Lock
                            else -> Icons.Rounded.WarningAmber
                        }
                        val iconTint = when {
                            isUrlFocused && isHomeTab -> palette.textPrimary
                            isTabIncognito -> palette.accent
                            isHomeTab -> palette.textSecondary
                            isHttps -> EmeraldPulse
                            else -> AmberWarning
                        }
                        Icon(
                            imageVector = iconVector,
                            contentDescription = if (isUrlFocused && isHomeTab) {
                                "Close search"
                            } else {
                                "Site info and security"
                            },
                            tint = iconTint,
                            modifier = Modifier.size(18.dp),
                        )
                        if (adBlockEnabled && !isHomeTab) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldPulse),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        val submitAction: () -> Unit = {
                            if (addressText.isNotBlank()) {
                                hasRealFocus = false
                                awaitingProgrammaticFocus = false
                                onUrlFocusChange(false)
                                onSubmitInput(addressText)
                            }
                        }
                        BasicTextField(
                            value = if (isUrlFocused) addressText else if (isHomeTab) "" else displayHost,
                            onValueChange = { onAddressTextChange(it) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                color = palette.textPrimary,
                            ),
                            cursorBrush = SolidColor(palette.accent),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go,
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = { submitAction() },
                                onSearch = { submitAction() },
                                onDone = { submitAction() },
                                onSend = { submitAction() },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) {
                                        if (keyEvent.type == KeyEventType.KeyUp) {
                                            submitAction()
                                        }
                                        true
                                    } else {
                                        false
                                    }
                                }
                                .onFocusChanged { state ->
                                    val wasFocused = hasRealFocus
                                    hasRealFocus = state.isFocused
                                    if (state.isFocused) {
                                        awaitingProgrammaticFocus = false
                                        if (!isUrlFocused) {
                                            onUrlFocusChange(true)
                                        }
                                    } else if (wasFocused && !awaitingProgrammaticFocus && isUrlFocused) {
                                        onUrlFocusChange(false)
                                    }
                                }
                                .testTag("browser_address_input"),
                        ) { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if ((isUrlFocused && addressText.isEmpty()) || (!isUrlFocused && isHomeTab)) {
                                    Text(
                                        text = if (isTabIncognito) "Private search or enter URL" else "Search or enter website URL",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                        color = palette.textSecondary.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                innerTextField()
                            }
                        }
                    }

                    val showRightPastePill = !clipboardPreview.isNullOrBlank() &&
                        addressText.trim() != clipboardPreview.trim() &&
                        (isUrlFocused || isVaultPrivateBrowser)

                    if (showRightPastePill) {
                        Surface(
                            color = palette.accentContainer.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.75.dp, palette.accent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .padding(end = 2.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    onAddressTextChange(clipboardPreview!!)
                                    if (!isUrlFocused) {
                                        onUrlFocusChange(true)
                                    }
                                    runCatching { focusRequester.requestFocus() }
                                }
                                .testTag("browser_omnibox_paste_pill"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = "Paste link",
                                    tint = palette.accent,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "Paste",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = palette.accent,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    if (isUrlFocused) {
                        if (addressText.isNotEmpty()) {
                            IconButton(
                                onClick = { onAddressTextChange("") },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(36.dp)
                                    .testTag("browser_omnibox_clear_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear text",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (addressText.isNotBlank()) {
                                        hasRealFocus = false
                                        awaitingProgrammaticFocus = false
                                        onUrlFocusChange(false)
                                        onSubmitInput(addressText)
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(36.dp)
                                    .testTag("browser_omnibox_go_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Go",
                                    tint = palette.accent,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    } else {
                        if (isVpnActive) {
                            Surface(
                                color = EmeraldPulse.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onToggleVpn() }
                                    .padding(end = 2.dp)
                                    .testTag("browser_address_vpn_pill"),
                            ) {
                                Text(
                                    text = "1.1.1.1",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = EmeraldPulse,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (isDesktopMode && !isHomeTab) {
                            Surface(
                                color = palette.accent.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.padding(end = 2.dp),
                            ) {
                                Text(
                                    text = "PC",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (!isHomeTab) {
                            IconButton(
                                onClick = onReloadOrStop,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("browser_url_reload_button"),
                            ) {
                                Icon(
                                    imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                    contentDescription = if (isLoading) "Stop loading" else "Reload page",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Compact Exit Pill returning to Videos Sheet or Vault (hidden while typing URL so URL bar never gets squeezed)
            if (!isUrlFocused) {
                Surface(
                    color = palette.surfaceElevated,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(0.75.dp, palette.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onExitBrowser)
                        .testTag("browser_exit_fullscreen_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                    Icon(
                        imageVector = if (isVaultPrivateBrowser) Icons.Rounded.Lock else Icons.Outlined.Movie,
                        contentDescription = "Back",
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = exitButtonLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                    )
                }
            }
            }
        }

        if (!isBottomPlacement) {
            if (isLoading) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    color = palette.accent,
                    trackColor = palette.outline.copy(alpha = 0.25f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                )
            } else {
                HorizontalDivider(color = palette.outline.copy(alpha = 0.28f), thickness = 0.6.dp)
            }

            AnimatedVisibility(
                visible = isUrlFocused && (suggestions.isNotEmpty() || !clipboardPreview.isNullOrBlank()),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                OmniboxSuggestionsCard(
                    palette = palette,
                    clipboardPreview = clipboardPreview,
                    suggestions = suggestions,
                    onPasteAndGo = onPasteAndGo,
                    onSelectSuggestion = { onSubmitInput(it.url) },
                    onFillSuggestion = { onAddressTextChange(it.url) },
                )
            }

            AnimatedVisibility(
                visible = isUrlFocused && !isHomeTab && addressText.isNotBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surface)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickOmniboxActionChip(
                        palette = palette,
                        icon = Icons.Rounded.ContentCopy,
                        label = "Copy Link",
                        onClick = onCopyUrl,
                    )
                    QuickOmniboxActionChip(
                        palette = palette,
                        icon = Icons.Rounded.Share,
                        label = "Share",
                        onClick = onShareUrl,
                    )
                }
            }
        }
    }
}
