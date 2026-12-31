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
internal fun SamsungMenuRowItem(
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
internal fun SamsungMenuDottedDivider() {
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
internal fun MenuListItem(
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
