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
internal fun SearchEngineWindowContent(
    palette: BrowserThemePalette,
    selected: BrowserSearchEngine,
    onSelect: (BrowserSearchEngine) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Choose the default search engine used when typing queries in the address bar.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        BrowserSearchEngine.entries.forEach { engine ->
            val isSelected = engine == selected
            Surface(
                color = if (isSelected) palette.accentContainer.copy(alpha = 0.45f) else palette.surfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = if (isSelected) 1.2.dp else 0.7.dp,
                    color = if (isSelected) palette.accent.copy(alpha = 0.75f) else palette.outline.copy(alpha = 0.35f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelect(engine) }
                    .testTag("browser_search_engine_option_${engine.name.lowercase()}"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) palette.accent else palette.textSecondary,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = engine.label,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSelected) palette.accent else palette.textPrimary,
                        )
                        Text(
                            text = engine.searchTemplate.substringAfter("://").substringBefore("/"),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TextSizeWindowContent(
    palette: BrowserThemePalette,
    isHomeTab: Boolean,
    zoomPercent: Int,
    onSetZoomPercent: (Int) -> Unit,
    onResetZoom: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            color = palette.surfaceElevated,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(0.75.dp, palette.outline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val scaleFactor = (zoomPercent / 100f).coerceIn(0.65f, 1.85f)
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Live Text Preview ($zoomPercent%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Web page typography scales smoothly to match your preferred reading comfort.",
                    fontSize = (14f * scaleFactor).sp,
                    lineHeight = (21f * scaleFactor).sp,
                    color = palette.textPrimary,
                )
            }
        }

        if (isHomeTab) {
            Text(
                text = "Open any web page to apply zoom level directly.",
                style = MaterialTheme.typography.labelSmall,
                color = AmberWarning,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(
                onClick = { onSetZoomPercent((zoomPercent - 20).coerceIn(50, 250)) },
                enabled = !isHomeTab,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceElevated)
                    .testTag("browser_zoom_out_button"),
            ) {
                Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out", tint = palette.textPrimary)
            }

            Slider(
                value = zoomPercent.toFloat(),
                onValueChange = { onSetZoomPercent(it.roundToInt()) },
                valueRange = 50f..250f,
                steps = 9,
                enabled = !isHomeTab,
                colors = SliderDefaults.colors(
                    thumbColor = palette.accent,
                    activeTrackColor = palette.accent,
                    inactiveTrackColor = palette.outline.copy(alpha = 0.35f),
                ),
                modifier = Modifier.weight(1f),
            )

            IconButton(
                onClick = { onSetZoomPercent((zoomPercent + 20).coerceIn(50, 250)) },
                enabled = !isHomeTab,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceElevated)
                    .testTag("browser_zoom_in_button"),
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in", tint = palette.accent)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(75, 100, 125, 150, 200).forEach { preset ->
                val active = zoomPercent == preset
                Surface(
                    color = if (active) palette.accentContainer else palette.surfaceElevated,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        0.8.dp,
                        if (active) palette.accent else palette.outline.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = !isHomeTab) { onSetZoomPercent(preset) },
                ) {
                    Text(
                        text = "$preset%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (active) palette.accent else palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onResetZoom,
            enabled = !isHomeTab && zoomPercent != 100,
            border = BorderStroke(0.9.dp, palette.outline),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("browser_zoom_reset_button"),
        ) {
            Text("Reset to 100%", color = palette.textPrimary)
        }
    }
}

@Composable
internal fun VpnWindowContent(
    palette: BrowserThemePalette,
    isVpnActive: Boolean,
    queriesResolved: Long,
    onToggleVpn: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            color = if (isVpnActive) EmeraldPulse.copy(alpha = 0.14f) else palette.surfaceElevated,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(
                0.9.dp,
                if (isVpnActive) EmeraldPulse.copy(alpha = 0.55f) else palette.outline.copy(alpha = 0.4f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(if (isVpnActive) EmeraldPulse.copy(alpha = 0.2f) else palette.bg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isVpnActive) Icons.Rounded.CheckCircle else Icons.Rounded.VpnLock,
                        contentDescription = null,
                        tint = if (isVpnActive) EmeraldPulse else palette.textPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isVpnActive) "Connected to 1.1.1.1 DNS" else "Not Connected to 1.1.1.1 DNS",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = if (isVpnActive) {
                            if (queriesResolved > 0L) {
                                "Encrypted 1.1.1.1 tunnel active · $queriesResolved DNS queries protected"
                            } else {
                                "Encrypted Cloudflare 1.1.1.1 tunnel secures your DNS queries on-device"
                            }
                        } else {
                            "Enable encrypted Cloudflare 1.1.1.1 DNS for stronger privacy and speed"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isVpnActive) EmeraldPulse else palette.textSecondary,
                    )
                }
            }
        }

        Button(
            onClick = onToggleVpn,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isVpnActive) CrimsonAlert else EmeraldPulse,
                contentColor = if (isVpnActive) Color.White else palette.onAccent,
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("browser_window_vpn_toggle"),
        ) {
            Icon(Icons.Rounded.VpnLock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isVpnActive) "Disconnect 1.1.1.1 VPN" else "Connect 1.1.1.1 VPN",
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
