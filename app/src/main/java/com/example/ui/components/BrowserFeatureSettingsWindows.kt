package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BrowserBookmark
import com.example.data.local.BrowserDownloadRecord
import com.example.data.local.BrowserHistoryEntry
import com.example.data.local.BrowserSearchEngine
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BrowserIncognitoAccent
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.util.formatByteSize
import com.example.vault.browser.VideoElementTelemetry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun SettingsWindowContent(
    palette: BrowserThemePalette,
    searchEngine: BrowserSearchEngine,
    isDesktopMode: Boolean,
    isForceDarkWeb: Boolean,
    isBottomAddressBar: Boolean,
    zoomPercent: Int,
    adBlockEnabled: Boolean,
    blockedAdsCount: Int,
    isVpnActive: Boolean,
    isPermanentCookieLock: Boolean,
    isVaultPrivateBrowser: Boolean = false,
    isIncognitoTab: Boolean = false,
    storedCookieCount: Int,
    bookmarksCount: Int,
    historyCount: Int,
    downloadsCount: Int,
    enableEditableSpeedDials: Boolean,
    onOpenSubWindow: (BrowserFeatureWindow) -> Unit,
    onToggleDesktopMode: () -> Unit,
    onSetForceDarkWeb: (Boolean) -> Unit,
    onSetBottomAddressBar: (Boolean) -> Unit,
    onSetAdBlockEnabled: (Boolean) -> Unit,
    onToggleVpn: () -> Unit,
    onResetPinnedSites: () -> Unit,
) {
    var confirmResetHome by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WindowSectionCard(palette = palette, title = "Appearance & Browsing") {
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Outlined.Public,
                title = "Default Search Engine",
                subtitle = searchEngine.label,
                onClick = { onOpenSubWindow(BrowserFeatureWindow.SEARCH_ENGINE) },
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.VerticalAlignBottom,
                title = "Bottom Address Bar",
                subtitle = if (isBottomAddressBar) "Bar anchored at bottom for easier reach" else "Bar anchored at top",
                checked = isBottomAddressBar,
                onCheckedChange = onSetBottomAddressBar,
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.DarkMode,
                title = "Force Dark Pages",
                subtitle = if (isForceDarkWeb) "Converts bright websites to dark theme" else "Original website theme",
                checked = isForceDarkWeb,
                onCheckedChange = onSetForceDarkWeb,
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.DesktopWindows,
                title = "Desktop Site Mode",
                subtitle = if (isDesktopMode) "Requesting desktop pages" else "Mobile layout active",
                checked = isDesktopMode,
                onCheckedChange = { onToggleDesktopMode() },
            )
            WindowDivider(palette)
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.ZoomIn,
                title = "Text Size & Page Zoom",
                subtitle = "Current scale: $zoomPercent%",
                onClick = { onOpenSubWindow(BrowserFeatureWindow.TEXT_SIZE) },
            )
        }

        WindowSectionCard(palette = palette, title = "Privacy & Security") {
            WindowSettingNavRow(
                palette = palette,
                icon = if (isVaultPrivateBrowser || isIncognitoTab) Icons.Rounded.VisibilityOff else Icons.Rounded.Shield,
                title = "Browsing Protection Mode",
                subtitle = if (isVaultPrivateBrowser || isIncognitoTab) {
                    "Isolated private session · No history saved"
                } else {
                    "Standard secure browsing"
                },
                onClick = { onOpenSubWindow(BrowserFeatureWindow.PRIVACY) },
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.Block,
                title = "Ad & Tracker Blocker",
                subtitle = if (adBlockEnabled) "$blockedAdsCount ads & trackers blocked" else "Disabled",
                checked = adBlockEnabled,
                onCheckedChange = onSetAdBlockEnabled,
                onRowClick = { onOpenSubWindow(BrowserFeatureWindow.AD_BLOCKERS) },
            )
            WindowDivider(palette)
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Rounded.VpnLock,
                title = "1.1.1.1 Cloudflare DNS VPN",
                subtitle = if (isVpnActive) "Tunnel connected & active" else "Disconnected",
                checked = isVpnActive,
                accent = EmeraldPulse,
                onCheckedChange = { onToggleVpn() },
                onRowClick = { onOpenSubWindow(BrowserFeatureWindow.VPN) },
            )
            WindowDivider(palette)
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.VerifiedUser,
                title = "Privacy & Cookie Vault",
                subtitle = "${if (isPermanentCookieLock) "AES-256 encrypted lock" else "Ephemeral session"} · $storedCookieCount items",
                accent = EmeraldPulse,
                onClick = { onOpenSubWindow(BrowserFeatureWindow.PRIVACY) },
            )
        }

        WindowSectionCard(palette = palette, title = "Data & Start Page") {
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.Download,
                title = "Downloads Log",
                subtitle = "$downloadsCount items",
                onClick = { onOpenSubWindow(BrowserFeatureWindow.DOWNLOADS) },
            )
            WindowDivider(palette)
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.Bookmarks,
                title = "Bookmarks",
                subtitle = "$bookmarksCount saved pages",
                onClick = { onOpenSubWindow(BrowserFeatureWindow.BOOKMARKS) },
            )
            WindowDivider(palette)
            WindowSettingNavRow(
                palette = palette,
                icon = Icons.Rounded.History,
                title = "Browsing History",
                subtitle = "$historyCount visits",
                onClick = { onOpenSubWindow(BrowserFeatureWindow.HISTORY) },
            )
            if (enableEditableSpeedDials) {
                WindowDivider(palette)
                WindowSettingNavRow(
                    palette = palette,
                    icon = Icons.Rounded.PushPin,
                    title = if (confirmResetHome) "Tap again to reset shortcuts" else "Reset Default Start Page Sites",
                    subtitle = "Restore default pinned site grid",
                    accent = if (confirmResetHome) AmberWarning else palette.textSecondary,
                    onClick = {
                        if (confirmResetHome) {
                            confirmResetHome = false
                            onResetPinnedSites()
                        } else {
                            confirmResetHome = true
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun AdBlockersWindowContent(
    palette: BrowserThemePalette,
    adBlockEnabled: Boolean,
    blockedAdsCount: Int,
    isHomeTab: Boolean,
    onSetAdBlockEnabled: (Boolean) -> Unit,
    onReloadCurrentPage: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            color = if (adBlockEnabled) palette.accentContainer.copy(alpha = 0.45f) else palette.surfaceElevated,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(
                0.85.dp,
                if (adBlockEnabled) palette.accent.copy(alpha = 0.5f) else palette.outline.copy(alpha = 0.35f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (adBlockEnabled) palette.accentContainer else palette.bg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (adBlockEnabled) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (adBlockEnabled) "Protection Active" else "Protection Paused",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "$blockedAdsCount ad & tracker requests blocked",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (adBlockEnabled) palette.accent else palette.textSecondary,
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
        }

        WindowSectionCard(palette = palette, title = "Blocked Networks & Rules") {
            Text(
                text = "Intercepts ad servers, tracking pixels, VAST/VMAP video ads, DoubleClick, Taboola, and Outbrain requests before they load.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                lineHeight = 20.sp,
            )
        }

        if (!isHomeTab) {
            OutlinedButton(
                onClick = onReloadCurrentPage,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reload Page to Apply", color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
internal fun PrivacyWindowContent(
    palette: BrowserThemePalette,
    isHomeTab: Boolean,
    isPermanentCookieLock: Boolean,
    syncedDomains: List<String>,
    storedCookieCount: Int,
    onTogglePermanentCookieLock: () -> Unit,
    onManualSyncCookies: () -> Unit,
    onOpenPrivateTab: () -> Unit,
    onClearBrowserCache: () -> Unit,
    onClearCookies: () -> Unit,
) {
    var confirmClearVault by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WindowSectionCard(palette = palette, title = "Cookie Vault & Session Lock") {
            WindowSettingSwitchRow(
                palette = palette,
                icon = Icons.Outlined.Lock,
                title = "AES-256 Encrypted Cookies",
                subtitle = if (isPermanentCookieLock) "Sessions stay encrypted locally" else "Ephemeral mode — cookies never persisted",
                checked = isPermanentCookieLock,
                accent = EmeraldPulse,
                onCheckedChange = { onTogglePermanentCookieLock() },
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onManualSyncCookies,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPulse,
                    contentColor = palette.onAccent,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isHomeTab) "Sync Cookies" else "Sync Site Cookies",
                    fontWeight = FontWeight.Bold,
                )
            }
            if (syncedDomains.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Synced Domains ($storedCookieCount cookies):",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    syncedDomains.forEach { domain ->
                        Surface(
                            color = EmeraldPulse.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.6.dp, EmeraldPulse.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = domain,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPulse,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        WindowActionTile(
            palette = palette,
            icon = Icons.Rounded.VisibilityOff,
            title = "Open New Incognito Tab",
            subtitle = "Isolated session with no saved history or cache",
            accent = BrowserIncognitoAccent,
            onClick = onOpenPrivateTab,
        )

        WindowActionTile(
            palette = palette,
            icon = Icons.Rounded.DeleteSweep,
            title = "Clear Cache & History",
            subtitle = "Remove cached files and browsing history",
            accent = AmberWarning,
            onClick = onClearBrowserCache,
        )

        if (storedCookieCount > 0) {
            WindowActionTile(
                palette = palette,
                icon = Icons.Outlined.DeleteOutline,
                title = if (confirmClearVault) "Tap again to confirm wipe" else "Wipe Encrypted Cookie Vault",
                subtitle = "Delete all stored session cookies ($storedCookieCount)",
                accent = CrimsonAlert,
                onClick = {
                    if (confirmClearVault) {
                        confirmClearVault = false
                        onClearCookies()
                    } else {
                        confirmClearVault = true
                    }
                },
            )
        }
    }
}
