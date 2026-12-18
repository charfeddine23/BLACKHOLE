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

@Immutable
internal data class BrowserThemePalette(
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val outline: Color,
    val scrim: Color,
    val isIncognito: Boolean,
)

@Composable
internal fun rememberBrowserPalette(isIncognito: Boolean): BrowserThemePalette {
    return remember(isIncognito) {
        if (isIncognito) {
            BrowserThemePalette(
                bg = BrowserIncognitoBg,
                surface = BrowserIncognitoSurface,
                surfaceElevated = BrowserIncognitoElevated,
                accent = BrowserIncognitoAccent,
                onAccent = BrowserIncognitoOnAccent,
                accentContainer = BrowserIncognitoContainer,
                textPrimary = BrowserIncognitoTextPrimary,
                textSecondary = BrowserIncognitoTextSecondary,
                outline = BrowserIncognitoOutline,
                scrim = PhotosScrim,
                isIncognito = true,
            )
        } else {
            BrowserThemePalette(
                bg = PhotosBgDark,
                surface = PhotosSurfaceDark,
                surfaceElevated = PhotosSurfaceElevated,
                accent = PhotosAccentBlue,
                onAccent = PhotosOnAccentBlue,
                accentContainer = PhotosAccentBlueContainer,
                textPrimary = PhotosTextPrimary,
                textSecondary = PhotosTextSecondary,
                outline = PhotosOutlineSubtle,
                scrim = PhotosScrim,
                isIncognito = false,
            )
        }
    }
}

internal enum class BrowserContextTargetType {
    LINK,
    IMAGE,
}

internal data class BrowserContextMenuTarget(
    val type: BrowserContextTargetType,
    val url: String,
    val linkUrl: String? = null,
)

internal data class ReaderModeArticle(
    val title: String,
    val host: String,
    val paragraphs: List<String>,
)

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
                                .padding(end = 4.dp)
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
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                                    .size(36.dp)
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

            // Compact Exit Pill returning to Videos Sheet or Vault
            Surface(
                color = palette.surfaceElevated,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(0.75.dp, palette.outline.copy(alpha = 0.45f)),
                modifier = Modifier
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

@Composable
private fun QuickOmniboxActionChip(
    palette: BrowserThemePalette,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
            )
        }
    }
}

@Composable
private fun OmniboxSuggestionsCard(
    palette: BrowserThemePalette,
    clipboardPreview: String?,
    suggestions: List<OmniboxSuggestion>,
    onPasteAndGo: (String) -> Unit,
    onSelectSuggestion: (OmniboxSuggestion) -> Unit,
    onFillSuggestion: (OmniboxSuggestion) -> Unit,
) {
    Surface(
        color = palette.surface,
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp)
            .testTag("browser_omnibox_suggestions"),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            if (!clipboardPreview.isNullOrBlank()) {
                item(key = "paste_and_go") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPasteAndGo(clipboardPreview) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("browser_omnibox_paste_go"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.accentContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPasteGo,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Paste & Open Clipboard Link",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accent,
                            )
                            Text(
                                text = clipboardPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    HorizontalDivider(color = palette.outline.copy(alpha = 0.25f), thickness = 0.6.dp)
                }
            }

            items(suggestions, key = { "${it.source}_${it.url}" }) { item ->
                val icon = when (item.source) {
                    OmniboxSuggestionSource.BOOKMARK -> Icons.Rounded.Bookmark
                    OmniboxSuggestionSource.HISTORY -> Icons.Rounded.History
                    OmniboxSuggestionSource.SEARCH -> Icons.Rounded.Search
                }
                val iconTint = when (item.source) {
                    OmniboxSuggestionSource.BOOKMARK -> palette.accent
                    OmniboxSuggestionSource.HISTORY -> palette.textSecondary
                    OmniboxSuggestionSource.SEARCH -> palette.textPrimary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSuggestion(item) }
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceElevated),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.source != OmniboxSuggestionSource.SEARCH) {
                            Text(
                                text = item.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (item.source != OmniboxSuggestionSource.SEARCH) {
                        IconButton(
                            onClick = { onFillSuggestion(item) },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.CallMade,
                                contentDescription = "Fill address bar",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BrowserBottomNavBar(
    palette: BrowserThemePalette,
    canGoBack: Boolean,
    canGoForward: Boolean,
    isHomeTab: Boolean,
    tabsCount: Int,
    hasActiveVideoBadge: Boolean,
    isMenuOpen: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHomeOrSearch: () -> Unit,
    onPullOrCaptureMedia: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenTabs: () -> Unit,
    onToggleMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = SamsungBottomBarBg,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("browser_bottom_nav_bar"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.09f), thickness = 0.6.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = canGoBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_nav_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = if (canGoBack) SamsungBottomBarInk else SamsungBottomBarInk.copy(alpha = 0.28f),
                        modifier = Modifier.size(25.dp),
                    )
                }

                IconButton(
                    onClick = onForward,
                    enabled = canGoForward,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_nav_forward"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Forward",
                        tint = if (canGoForward) SamsungBottomBarInk else SamsungBottomBarInk.copy(alpha = 0.28f),
                        modifier = Modifier.size(25.dp),
                    )
                }

                IconButton(
                    onClick = onHomeOrSearch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_nav_home"),
                ) {
                    Icon(
                        imageVector = if (isHomeTab) Icons.Rounded.Home else Icons.Outlined.Home,
                        contentDescription = "Home",
                        tint = SamsungBottomBarInk,
                        modifier = Modifier.size(23.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onPullOrCaptureMedia)
                        .testTag("browser_nav_sparkles"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Smart Capture",
                        tint = if (hasActiveVideoBadge) SamsungOrbBlue else SamsungBottomBarInk.copy(alpha = 0.62f),
                        modifier = Modifier.size(21.dp),
                    )
                    if (hasActiveVideoBadge) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(EmeraldPulse),
                        )
                    }
                }

                IconButton(
                    onClick = onOpenBookmarks,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_nav_bookmarks"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.StarOutline,
                        contentDescription = "Bookmarks",
                        tint = SamsungBottomBarInk,
                        modifier = Modifier.size(23.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenTabs)
                        .testTag("browser_tabs_count_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier.size(26.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Subtle stacked back-tab depth frame
                        Box(
                            modifier = Modifier
                                .offset(x = 2.2.dp, y = (-2.2).dp)
                                .size(18.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(
                                    width = 1.25.dp,
                                    color = SamsungBottomBarInk.copy(alpha = 0.42f),
                                    shape = RoundedCornerShape(6.dp),
                                ),
                        )
                        // Primary front tab card with clipped smooth rounded corners
                        Box(
                            modifier = Modifier
                                .offset(x = (-1.1).dp, y = 1.1.dp)
                                .size(19.dp)
                                .clip(RoundedCornerShape(6.5.dp))
                                .background(SamsungBottomBarBg)
                                .background(SamsungBottomBarInk.copy(alpha = 0.12f))
                                .border(
                                    width = 1.65.dp,
                                    color = SamsungBottomBarInk,
                                    shape = RoundedCornerShape(6.5.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tabsCount.coerceAtMost(99).toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                color = SamsungBottomBarInk,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onToggleMenu)
                        .testTag("browser_more_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Menu",
                        tint = if (isMenuOpen) SamsungOrbBlue else SamsungBottomBarInk,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun BrowserWorldMenuSheet(
    visible: Boolean,
    palette: BrowserThemePalette,
    isHomeTab: Boolean,
    isVaultPrivateBrowser: Boolean = false,
    isCurrentBookmarked: Boolean,
    isCurrentPinnedToHome: Boolean,
    isDesktopMode: Boolean,
    isForceDarkWeb: Boolean,
    isBottomAddressBar: Boolean,
    adBlockEnabled: Boolean = true,
    hasActiveVideoDetected: Boolean,
    onDismiss: () -> Unit,
    onReload: () -> Unit,
    onToggleBookmark: () -> Unit,
    onCaptureOrDownload: () -> Unit,
    onShareUrl: () -> Unit,
    onOpenSiteInfo: () -> Unit,
    onOpenAdBlockers: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAddPageTo: () -> Unit,
    onOpenTextSize: () -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenReaderMode: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleForceDarkWeb: (Boolean) -> Unit,
    onToggleBottomAddressBar: (Boolean) -> Unit,
    onTogglePinToHome: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomEnd,
        ) {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 18.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .padding(end = 12.dp, bottom = 10.dp)
                    .navigationBarsPadding()
                    .width(248.dp)
                    .heightIn(max = 560.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {}
                    .testTag("browser_settings_popup_menu"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    SamsungMenuTop,
                                    SamsungMenuMid,
                                    SamsungMenuBottom,
                                ),
                            ),
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.History,
                        title = "History",
                        enabled = true,
                        testTag = "browser_history_tray_button",
                        onClick = {
                            onDismiss()
                            onOpenHistory()
                        },
                    )
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.Download,
                        title = "Downloads",
                        enabled = true,
                        testTag = "browser_downloads_tray_button",
                        onClick = {
                            onDismiss()
                            onOpenDownloads()
                        },
                    )
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.BookmarkBorder,
                        title = "Saved pages",
                        enabled = true,
                        testTag = "browser_saved_pages_button",
                        onClick = {
                            onDismiss()
                            onOpenBookmarks()
                        },
                    )
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.Movie,
                        title = "Capture video",
                        enabled = !isHomeTab,
                        hasBadgeDot = hasActiveVideoDetected,
                        testTag = "browser_pull_video_button",
                        onClick = {
                            onDismiss()
                            onCaptureOrDownload()
                        },
                    )
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.AddCircleOutline,
                        title = "Add page to",
                        enabled = !isHomeTab,
                        isChecked = isCurrentBookmarked || isCurrentPinnedToHome,
                        testTag = "browser_pin_to_home_button",
                        onClick = {
                            onDismiss()
                            onOpenAddPageTo()
                        },
                    )
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.Settings,
                        title = "Settings",
                        enabled = true,
                        testTag = "browser_open_settings_window_button",
                        onClick = {
                            onDismiss()
                            onOpenSettings()
                        },
                    )

                    SamsungMenuDottedDivider()

                    SamsungMenuRowItem(
                        icon = Icons.Outlined.DesktopWindows,
                        title = "Desktop site",
                        enabled = !isHomeTab,
                        isChecked = isDesktopMode,
                        testTag = "browser_desktop_mode_button",
                        onClick = {
                            onToggleDesktopMode()
                            onDismiss()
                        },
                    )
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.Shield,
                        title = "Ad blockers",
                        enabled = true,
                        isChecked = adBlockEnabled,
                        testTag = "browser_adblock_menu_button",
                        onClick = {
                            onDismiss()
                            onOpenAdBlockers()
                        },
                    )
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.AdminPanelSettings,
                        title = "Privacy",
                        enabled = true,
                        testTag = "browser_menu_site_info_button",
                        onClick = {
                            onDismiss()
                            onOpenPrivacy()
                        },
                    )
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.DarkMode,
                        title = "Dark sites",
                        enabled = !isHomeTab,
                        isChecked = isForceDarkWeb,
                        testTag = "browser_force_dark_switch",
                        onClick = {
                            onToggleForceDarkWeb(!isForceDarkWeb)
                            onDismiss()
                        },
                    )
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.FindInPage,
                        title = "Find on page",
                        enabled = !isHomeTab,
                        testTag = "browser_find_button",
                        onClick = {
                            onDismiss()
                            onOpenFindInPage()
                        },
                    )
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.FormatSize,
                        title = "Text size",
                        enabled = true,
                        testTag = "browser_text_size_button",
                        onClick = {
                            onDismiss()
                            onOpenTextSize()
                        },
                    )
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.Language,
                        title = "Reader mode",
                        enabled = !isHomeTab,
                        testTag = "browser_reader_mode_button",
                        onClick = {
                            onDismiss()
                            onOpenReaderMode()
                        },
                    )
                    if (!isVaultPrivateBrowser) {
                        SamsungMenuRowItem(
                            icon = Icons.Outlined.AddBox,
                            title = "New tab",
                            enabled = true,
                            testTag = "browser_menu_new_tab_button",
                            onClick = {
                                onDismiss()
                                onNewTab()
                            },
                        )
                    }
                    SamsungMenuRowItem(
                        icon = Icons.Rounded.VisibilityOff,
                        title = "New private tab",
                        enabled = true,
                        testTag = "browser_menu_new_private_tab_button",
                        onClick = {
                            onDismiss()
                            onNewPrivateTab()
                        },
                    )
                    SamsungMenuRowItem(
                        icon = Icons.Outlined.Share,
                        title = "Share",
                        enabled = !isHomeTab,
                        testTag = "browser_share_button",
                        onClick = {
                            onDismiss()
                            onShareUrl()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SamsungMenuRowItem(
    icon: ImageVector,
    title: String,
    enabled: Boolean,
    isChecked: Boolean = false,
    hasBadgeDot: Boolean = false,
    testTag: String,
    onClick: () -> Unit,
) {
    val contentAlpha = if (enabled) 1f else 0.34f
    val tint = if (isChecked && enabled) SamsungOrbBlue else SamsungMenuInk.copy(alpha = contentAlpha)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                fontWeight = if (isChecked && enabled) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (isChecked && enabled) SamsungOrbBlue else SamsungMenuInk.copy(alpha = contentAlpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (hasBadgeDot && enabled) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(EmeraldPulse),
            )
        } else if (isChecked && enabled) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = SamsungOrbBlue,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun SamsungMenuDottedDivider() {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .height(1.dp),
    ) {
        drawLine(
            color = SamsungMenuInk.copy(alpha = 0.16f),
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 8f), 0f),
        )
    }
}

@Composable
private fun MenuListItem(
    palette: BrowserThemePalette,
    icon: ImageVector,
    title: String,
    accent: Color = palette.textPrimary,
    highlighted: Boolean = false,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) palette.accent else accent,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = if (highlighted) palette.accent else palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun BrowserSiteInfoSheet(
    visible: Boolean,
    palette: BrowserThemePalette,
    isHomeTab: Boolean,
    pageUrl: String,
    isIncognitoTab: Boolean,
    isVaultPrivateBrowser: Boolean,
    isPermanentCookieLock: Boolean,
    adBlockEnabled: Boolean,
    blockedAdsCount: Int,
    isVpnActive: Boolean,
    storedCookieCount: Int,
    onDismiss: () -> Unit,
    onSetAdBlockEnabled: (Boolean) -> Unit,
    onToggleVpn: () -> Unit,
    onClearSiteCookies: (String) -> Unit,
    onSyncSiteCookies: (String) -> Unit,
    onClearAllSession: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        val isHttps = pageUrl.startsWith("https://", ignoreCase = true)
        val host = pageUrl.substringAfter("://", "")
            .substringBefore("/")
            .ifBlank { "Browser" }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                border = BorderStroke(0.75.dp, palette.outline.copy(alpha = 0.4f)),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {}
                    .testTag("browser_site_info_sheet"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(38.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(palette.outline),
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isHomeTab -> palette.accentContainer
                                        isHttps -> EmeraldPulse.copy(alpha = 0.16f)
                                        else -> AmberWarning.copy(alpha = 0.16f)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = when {
                                    isHomeTab -> Icons.Rounded.Shield
                                    isHttps -> Icons.Rounded.Lock
                                    else -> Icons.Rounded.WarningAmber
                                },
                                contentDescription = null,
                                tint = when {
                                    isHomeTab -> palette.accent
                                    isHttps -> EmeraldPulse
                                    else -> AmberWarning
                                },
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = host,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when {
                                    isHomeTab -> if (isVaultPrivateBrowser || isIncognitoTab) {
                                        "Isolated private session · No history saved"
                                    } else {
                                        "Session & DNS protection"
                                    }
                                    isHttps -> "Secure encrypted connection (HTTPS)"
                                    else -> "Warning: Unencrypted connection (HTTP)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    isHomeTab -> palette.textSecondary
                                    isHttps -> EmeraldPulse
                                    else -> AmberWarning
                                },
                            )
                        }
                    }

                    // Privacy & Isolation Status Card
                    Surface(
                        color = palette.surfaceElevated,
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Block, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Ad & Tracker Blocker", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                    Text(
                                        text = if (adBlockEnabled) "Blocked $blockedAdsCount ads & trackers" else "Temporarily disabled",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                    )
                                }
                                Switch(
                                    checked = adBlockEnabled,
                                    onCheckedChange = onSetAdBlockEnabled,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = palette.onAccent,
                                        checkedTrackColor = palette.accent,
                                    ),
                                )
                            }

                            HorizontalDivider(color = palette.outline.copy(alpha = 0.25f), thickness = 0.6.dp)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.VpnLock, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Cloudflare 1.1.1.1 DNS Tunnel", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                    Text(
                                        text = if (isVpnActive) "Connected & encrypted" else "Disconnected",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isVpnActive) EmeraldPulse else palette.textSecondary,
                                    )
                                }
                                Switch(
                                    checked = isVpnActive,
                                    onCheckedChange = { onToggleVpn() },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = palette.onAccent,
                                        checkedTrackColor = EmeraldPulse,
                                    ),
                                )
                            }
                        }
                    }

                    if (!isHomeTab && pageUrl.startsWith("http", ignoreCase = true)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onClearSiteCookies(pageUrl)
                                    onDismiss()
                                },
                                border = BorderStroke(0.8.dp, CrimsonAlert.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Clear Site Cookies", color = CrimsonAlert, maxLines = 1)
                            }

                            Button(
                                onClick = {
                                    onSyncSiteCookies(pageUrl)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sync Cookies", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isPermanentCookieLock) {
                                    "Encrypted Cookie Vault active ($storedCookieCount items)"
                                } else {
                                    "Ephemeral session — cookies cleared on exit"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = {
                                    onClearAllSession()
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(50),
                            ) {
                                Text("Clear Session", color = palette.accent, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BrowserContextMenuSheet(
    target: BrowserContextMenuTarget?,
    palette: BrowserThemePalette,
    isVaultPrivateBrowser: Boolean,
    onDismiss: () -> Unit,
    onOpenInNewTab: (String, Boolean) -> Unit,
    onCopyLink: (String) -> Unit,
    onShareLink: (String) -> Unit,
    onSaveImage: (String) -> Unit,
) {
    AnimatedVisibility(
        visible = target != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        val currentTarget = target ?: return@AnimatedVisibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(0.75.dp, palette.outline.copy(alpha = 0.45f)),
                tonalElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 420.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {}
                    .testTag("browser_context_menu_sheet"),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.accentContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (currentTarget.type == BrowserContextTargetType.IMAGE) {
                                    Icons.Rounded.Image
                                } else {
                                    Icons.Rounded.Link
                                },
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (currentTarget.type == BrowserContextTargetType.IMAGE) "Image Options" else "Link Options",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                            )
                            Text(
                                text = currentTarget.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = palette.outline.copy(alpha = 0.25f), thickness = 0.6.dp)
                    Spacer(modifier = Modifier.height(6.dp))

                    val openUrl = currentTarget.linkUrl ?: currentTarget.url
                    MenuListItem(
                        palette = palette,
                        icon = Icons.Rounded.OpenInNew,
                        title = "Open in New Tab",
                        testTag = "browser_context_open_new_tab",
                        onClick = {
                            onOpenInNewTab(openUrl, isVaultPrivateBrowser)
                            onDismiss()
                        },
                    )
                    if (!isVaultPrivateBrowser) {
                        MenuListItem(
                            palette = palette,
                            icon = Icons.Rounded.VisibilityOff,
                            title = "Open in Incognito Tab",
                            accent = BrowserIncognitoAccent,
                            testTag = "browser_context_open_incognito",
                            onClick = {
                                onOpenInNewTab(openUrl, true)
                                onDismiss()
                            },
                        )
                    }
                    if (currentTarget.type == BrowserContextTargetType.IMAGE) {
                        MenuListItem(
                            palette = palette,
                            icon = Icons.Outlined.Download,
                            title = if (isVaultPrivateBrowser) "Download Image Privately" else "Save Image to Device",
                            highlighted = true,
                            testTag = "browser_context_save_image",
                            onClick = {
                                onSaveImage(currentTarget.url)
                                onDismiss()
                            },
                        )
                    }
                    MenuListItem(
                        palette = palette,
                        icon = Icons.Rounded.ContentCopy,
                        title = if (currentTarget.type == BrowserContextTargetType.IMAGE) "Copy Image URL" else "Copy Link",
                        testTag = "browser_context_copy_url",
                        onClick = {
                            onCopyLink(currentTarget.url)
                            onDismiss()
                        },
                    )
                    MenuListItem(
                        palette = palette,
                        icon = Icons.Rounded.Share,
                        title = "Share Link",
                        testTag = "browser_context_share_url",
                        onClick = {
                            onShareLink(currentTarget.url)
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun BrowserReaderModeSheet(
    article: ReaderModeArticle?,
    palette: BrowserThemePalette,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(
        visible = article != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        val current = article ?: return@AnimatedVisibility
        var fontSizeSp by remember { mutableIntStateOf(17) }
        var themeIndex by remember { mutableIntStateOf(0) } // 0: Dark, 1: Sepia, 2: Light

        val paperBg = when (themeIndex) {
            1 -> ReaderSepiaBg
            2 -> ReaderLightBg
            else -> palette.bg
        }
        val paperText = when (themeIndex) {
            1 -> ReaderSepiaText
            2 -> ReaderLightText
            else -> palette.textPrimary
        }
        val paperSecondary = when (themeIndex) {
            1 -> ReaderSepiaSecondary
            2 -> ReaderLightSecondary
            else -> palette.textSecondary
        }

        Surface(
            color = paperBg,
            modifier = Modifier
                .fillMaxSize()
                .testTag("browser_reader_mode_overlay"),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Reader Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Reader Mode",
                            tint = paperText,
                        )
                    }
                    Text(
                        text = current.host.ifBlank { "Reader Mode" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = paperSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    // Font size controls
                    Surface(
                        color = paperSecondary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "A-",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = paperText,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { fontSizeSp = (fontSizeSp - 2).coerceAtLeast(13) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                            Text(
                                text = "${fontSizeSp}",
                                style = MaterialTheme.typography.labelSmall,
                                color = paperSecondary,
                            )
                            Text(
                                text = "A+",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = paperText,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { fontSizeSp = (fontSizeSp + 2).coerceAtMost(26) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Paper Theme Dots
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            0 to palette.bg,
                            1 to ReaderSepiaSurface,
                            2 to ReaderLightSurface,
                        ).forEach { (idx, dotColor) ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .border(
                                        width = if (themeIndex == idx) 2.dp else 1.dp,
                                        color = if (themeIndex == idx) palette.accent else paperSecondary.copy(alpha = 0.5f),
                                        shape = CircleShape,
                                    )
                                    .clickable { themeIndex = idx },
                            )
                        }
                    }
                }

                HorizontalDivider(color = paperSecondary.copy(alpha = 0.2f), thickness = 0.6.dp)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Text(
                            text = current.title.ifBlank { "Untitled Article" },
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                lineHeight = (fontSizeSp + 12).sp,
                            ),
                            color = paperText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val wordsCount = current.paragraphs.sumOf { it.split(Regex("\\s+")).size }
                        val readMinutes = (wordsCount / 180).coerceAtLeast(1)
                        Text(
                            text = "${current.host} · Approx. $readMinutes min read",
                            style = MaterialTheme.typography.labelMedium,
                            color = paperSecondary,
                        )
                    }

                    items(current.paragraphs) { paragraph ->
                        Text(
                            text = paragraph,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.65f).sp,
                            color = paperText,
                        )
                    }
                }
            }
        }
    }
}
