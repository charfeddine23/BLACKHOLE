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
                                    .minimumInteractiveComponentSize()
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
