package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerticalAlignBottom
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
            .background(palette.bg),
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
                    // Security / Incognito / Shield Button -> opens Site Info Sheet
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenSiteInfo)
                            .testTag("browser_omnibox_shield_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        val iconVector = when {
                            isTabIncognito -> Icons.Rounded.VisibilityOff
                            isHomeTab -> Icons.Rounded.Search
                            isHttps -> Icons.Rounded.Lock
                            else -> Icons.Rounded.WarningAmber
                        }
                        val iconTint = when {
                            isTabIncognito -> palette.accent
                            isHomeTab -> palette.textSecondary
                            isHttps -> EmeraldPulse
                            else -> AmberWarning
                        }
                        Icon(
                            imageVector = iconVector,
                            contentDescription = "معلومات الموقع والحماية",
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
                                onGo = {
                                    onUrlFocusChange(false)
                                    onSubmitInput(addressText)
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .onFocusChanged { state ->
                                    onUrlFocusChange(state.isFocused)
                                }
                                .testTag("browser_address_input"),
                        ) { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if ((isUrlFocused && addressText.isEmpty()) || (!isUrlFocused && isHomeTab)) {
                                    Text(
                                        text = if (isTabIncognito) "بحث خاص أو كتابة رابط" else "ابحث أو اكتب رابط الموقع",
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

                    if (isUrlFocused) {
                        if (addressText.isNotEmpty()) {
                            IconButton(
                                onClick = { onAddressTextChange("") },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("browser_omnibox_clear_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "مسح النص",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp),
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
                                    contentDescription = if (isLoading) "إيقاف التحميل" else "إعادة تحميل",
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
                        contentDescription = "العودة",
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
                        label = "نسخ الرابط",
                        onClick = onCopyUrl,
                    )
                    QuickOmniboxActionChip(
                        palette = palette,
                        icon = Icons.Rounded.Share,
                        label = "مشاركة",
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
                                text = "لصق وفتح الرابط من الحافظة",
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
                                contentDescription = "إكمال في شريط العنوان",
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
    onOpenTabs: () -> Unit,
    onToggleMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = palette.surface,
        tonalElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("browser_bottom_nav_bar"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = palette.outline.copy(alpha = 0.25f), thickness = 0.6.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 8.dp),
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
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "رجوع",
                        tint = if (canGoBack) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(22.dp),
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
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "تقدم",
                        tint = if (canGoForward) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(22.dp),
                    )
                }

                IconButton(
                    onClick = onHomeOrSearch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_nav_home"),
                ) {
                    Icon(
                        imageVector = if (isHomeTab) Icons.Rounded.Search else Icons.Outlined.Home,
                        contentDescription = if (isHomeTab) "البحث" else "الصفحة الرئيسية",
                        tint = palette.textPrimary,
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
                        modifier = Modifier
                            .size(22.dp)
                            .border(
                                width = 1.8.dp,
                                color = palette.textPrimary,
                                shape = RoundedCornerShape(6.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tabsCount.coerceAtMost(99).toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = palette.textPrimary,
                        )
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
                        contentDescription = "القائمة",
                        tint = if (isMenuOpen) palette.accent else palette.textPrimary,
                        modifier = Modifier.size(23.dp),
                    )
                    if (hasActiveVideoBadge) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(EmeraldPulse),
                        )
                    }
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
    isCurrentBookmarked: Boolean,
    isCurrentPinnedToHome: Boolean,
    isDesktopMode: Boolean,
    isForceDarkWeb: Boolean,
    isBottomAddressBar: Boolean,
    hasActiveVideoDetected: Boolean,
    onDismiss: () -> Unit,
    onReload: () -> Unit,
    onToggleBookmark: () -> Unit,
    onCaptureOrDownload: () -> Unit,
    onShareUrl: () -> Unit,
    onOpenSiteInfo: () -> Unit,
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
                tonalElevation = 8.dp,
                border = BorderStroke(0.75.dp, palette.outline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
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
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    // Drag handle
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(38.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(palette.outline),
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Top Quick Action Strip (Chrome/Samsung-style circular icon row)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MenuQuickActionButton(
                            palette = palette,
                            icon = Icons.Rounded.Refresh,
                            label = "تحديث",
                            enabled = !isHomeTab,
                            onClick = {
                                onReload()
                                onDismiss()
                            },
                            testTag = "browser_reload_button",
                        )
                        MenuQuickActionButton(
                            palette = palette,
                            icon = if (isCurrentBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            label = if (isCurrentBookmarked) "محفوظة" else "حفظ",
                            highlighted = isCurrentBookmarked,
                            enabled = !isHomeTab,
                            onClick = {
                                onToggleBookmark()
                                onDismiss()
                            },
                            testTag = "browser_bookmark_toggle_button",
                        )
                        MenuQuickActionButton(
                            palette = palette,
                            icon = Icons.Rounded.ArrowDownward,
                            label = "التقاط فيديو",
                            highlighted = hasActiveVideoDetected,
                            highlightColor = EmeraldPulse,
                            onClick = {
                                onCaptureOrDownload()
                                onDismiss()
                            },
                            testTag = "browser_pull_video_button",
                        )
                        MenuQuickActionButton(
                            palette = palette,
                            icon = Icons.Rounded.Share,
                            label = "مشاركة",
                            enabled = !isHomeTab,
                            onClick = {
                                onShareUrl()
                                onDismiss()
                            },
                            testTag = "browser_share_button",
                        )
                        MenuQuickActionButton(
                            palette = palette,
                            icon = Icons.Outlined.Info,
                            label = "الموقع",
                            onClick = {
                                onDismiss()
                                onOpenSiteInfo()
                            },
                            testTag = "browser_menu_site_info_button",
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = palette.outline.copy(alpha = 0.25f), thickness = 0.6.dp)
                    Spacer(modifier = Modifier.height(6.dp))

                    MenuListItem(
                        palette = palette,
                        icon = Icons.Rounded.Add,
                        title = "تبويب جديد",
                        onClick = {
                            onDismiss()
                            onNewTab()
                        },
                        testTag = "browser_menu_new_tab_button",
                    )
                    MenuListItem(
                        palette = palette,
                        icon = Icons.Rounded.VisibilityOff,
                        title = "تبويب خفي جديد",
                        accent = BrowserIncognitoAccent,
                        onClick = {
                            onDismiss()
                            onNewPrivateTab()
                        },
                        testTag = "browser_new_private_tab_button",
                    )

                    HorizontalDivider(
                        color = palette.outline.copy(alpha = 0.2f),
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )

                    MenuListItem(
                        palette = palette,
                        icon = Icons.Rounded.History,
                        title = "السجل",
                        onClick = {
                            onDismiss()
                            onOpenHistory()
                        },
                        testTag = "browser_history_tray_button",
                    )
                    MenuListItem(
                        palette = palette,
                        icon = Icons.Rounded.Download,
                        title = "التنزيلات",
                        onClick = {
                            onDismiss()
                            onOpenDownloads()
                        },
                        testTag = "browser_downloads_tray_button",
                    )
                    MenuListItem(
                        palette = palette,
                        icon = Icons.Rounded.Bookmarks,
                        title = "الإشارات المرجعية",
                        onClick = {
                            onDismiss()
                            onOpenBookmarks()
                        },
                        testTag = "browser_bookmarks_tray_button",
                    )

                    HorizontalDivider(
                        color = palette.outline.copy(alpha = 0.2f),
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )

                    if (!isHomeTab) {
                        MenuListItem(
                            palette = palette,
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            title = "وضع القراءة المريح",
                            onClick = {
                                onDismiss()
                                onOpenReaderMode()
                            },
                            testTag = "browser_reader_mode_button",
                        )
                        MenuListItem(
                            palette = palette,
                            icon = Icons.Rounded.Search,
                            title = "البحث في الصفحة",
                            onClick = {
                                onDismiss()
                                onOpenFindInPage()
                            },
                            testTag = "browser_find_button",
                        )
                        MenuListItem(
                            palette = palette,
                            icon = Icons.Rounded.PushPin,
                            title = if (isCurrentPinnedToHome) "إزالة من الصفحة الرئيسية" else "تثبيت في الصفحة الرئيسية",
                            highlighted = isCurrentPinnedToHome,
                            onClick = {
                                onTogglePinToHome()
                                onDismiss()
                            },
                            testTag = "browser_pin_to_home_button",
                        )
                    }

                    MenuSwitchItem(
                        palette = palette,
                        icon = Icons.Rounded.DarkMode,
                        title = "الوضع الداكن للمواقع",
                        checked = isForceDarkWeb,
                        onCheckedChange = onToggleForceDarkWeb,
                        testTag = "browser_force_dark_switch",
                    )
                    MenuSwitchItem(
                        palette = palette,
                        icon = Icons.Rounded.DesktopWindows,
                        title = "عرض إصدار سطح المكتب",
                        checked = isDesktopMode,
                        onCheckedChange = { onToggleDesktopMode() },
                        testTag = "browser_desktop_mode_button",
                    )
                    MenuSwitchItem(
                        palette = palette,
                        icon = Icons.Rounded.VerticalAlignBottom,
                        title = "شريط العنوان بالأسفل",
                        checked = isBottomAddressBar,
                        onCheckedChange = onToggleBottomAddressBar,
                        testTag = "browser_bottom_bar_switch",
                    )

                    HorizontalDivider(
                        color = palette.outline.copy(alpha = 0.2f),
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )

                    MenuListItem(
                        palette = palette,
                        icon = Icons.Outlined.Settings,
                        title = "إعدادات المتصفح والخصوصية",
                        onClick = {
                            onDismiss()
                            onOpenSettings()
                        },
                        testTag = "browser_open_settings_window_button",
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuQuickActionButton(
    palette: BrowserThemePalette,
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    highlightColor: Color = palette.accent,
    enabled: Boolean = true,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(60.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    when {
                        !enabled -> palette.surfaceElevated.copy(alpha = 0.45f)
                        highlighted -> highlightColor.copy(alpha = 0.20f)
                        else -> palette.surfaceElevated
                    },
                )
                .border(
                    width = if (highlighted) 1.dp else 0.6.dp,
                    color = if (highlighted) highlightColor.copy(alpha = 0.7f) else palette.outline.copy(alpha = 0.3f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = when {
                    !enabled -> palette.textSecondary.copy(alpha = 0.35f)
                    highlighted -> highlightColor
                    else -> palette.textPrimary
                },
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = if (enabled) palette.textSecondary else palette.textSecondary.copy(alpha = 0.35f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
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
private fun MenuSwitchItem(
    palette: BrowserThemePalette,
    icon: ImageVector,
    title: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) palette.accent else palette.textPrimary,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
            ),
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
            .ifBlank { "المتصفح" }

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
                                        "جلسة خاصة معزولة · لا يُحفظ السجل"
                                    } else {
                                        "التصفح القياسي الآمن"
                                    }
                                    isHttps -> "اتصال آمن ومشفر (HTTPS)"
                                    else -> "تحذير: اتصال غير مشفر (HTTP)"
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
                                    Text("مانع الإعلانات والتتبع", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                    Text(
                                        text = if (adBlockEnabled) "تم حظر $blockedAdsCount طلب تتبع وإعلان" else "معطّل مؤقتاً",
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
                                    Text("نفق Cloudflare 1.1.1.1 DNS", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                    Text(
                                        text = if (isVpnActive) "متصل ومشفر" else "غير متصل",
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
                                Text("مسح كوكيز الموقع", color = CrimsonAlert, maxLines = 1)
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
                                Text("مزامنة الكوكيز", fontWeight = FontWeight.Bold, maxLines = 1)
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
                                    "خزنة الكوكيز المشفرة مفعّلة ($storedCookieCount ملف)"
                                } else {
                                    "وضع الجلسة المؤقتة — تُمسح الكوكيز عند الإغلاق"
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
                                Text("مسح الجلسة", color = palette.accent, style = MaterialTheme.typography.labelMedium)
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
                                text = if (currentTarget.type == BrowserContextTargetType.IMAGE) "خيارات الصورة" else "خيارات الرابط",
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
                        title = "فتح في تبويب جديد",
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
                            title = "فتح في تبويب خفي",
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
                            icon = Icons.Rounded.Download,
                            title = if (isVaultPrivateBrowser) "تنزيل الصورة بأمان" else "حفظ الصورة على الجهاز",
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
                        title = if (currentTarget.type == BrowserContextTargetType.IMAGE) "نسخ رابط الصورة" else "نسخ الرابط",
                        testTag = "browser_context_copy_url",
                        onClick = {
                            onCopyLink(currentTarget.url)
                            onDismiss()
                        },
                    )
                    MenuListItem(
                        palette = palette,
                        icon = Icons.Rounded.Share,
                        title = "مشاركة الرابط",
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
                            contentDescription = "إغلاق وضع القراءة",
                            tint = paperText,
                        )
                    }
                    Text(
                        text = current.host.ifBlank { "وضع القراءة" },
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
                                text = "أ-",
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
                                text = "أ+",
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
                            text = current.title.ifBlank { "مقال بدون عنوان" },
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
                            text = "${current.host} · وقت القراءة التقريبي: $readMinutes دقيقة",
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
