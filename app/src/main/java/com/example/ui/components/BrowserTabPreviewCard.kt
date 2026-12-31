package com.example.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrowserIncognitoAccent
import com.example.ui.theme.BrowserIncognitoBg
import com.example.ui.theme.BrowserIncognitoOnAccent
import com.example.ui.theme.BrowserIncognitoSurface
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosBgDark
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosScrim
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary

@Composable
internal fun SamsungStyleTabGridCard(
    item: BrowserTabPreviewItem,
    isCompact: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit,
) {
    val activeAccent = if (item.isIncognito) BrowserIncognitoAccent else PhotosAccentBlue
    val cardBg = if (item.isIncognito) BrowserIncognitoSurface else PhotosSurfaceDark
    val borderStroke = when {
        item.isActive -> BorderStroke(2.dp, activeAccent.copy(alpha = 0.9f))
        item.isIncognito -> BorderStroke(0.9.dp, BrowserIncognitoAccent.copy(alpha = 0.45f))
        else -> BorderStroke(0.8.dp, PhotosOutlineSubtle.copy(alpha = 0.5f))
    }

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(20.dp),
        border = borderStroke,
        shadowElevation = if (item.isActive) 10.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(if (isCompact) 1.72f else 0.74f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onSelect)
            .testTag("browser_tabs_grid_card_${item.index}"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                item.thumbnail != null -> {
                    Image(
                        bitmap = item.thumbnail.asImageBitmap(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                item.isHome -> {
                    StartPageMiniaturePreview(isIncognito = item.isIncognito)
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(cardBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(activeAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = item.title.take(1).uppercase().ifBlank { "W" },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = activeAccent,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = item.url.substringAfter("://").substringBefore("/"),
                                style = MaterialTheme.typography.labelSmall,
                                color = PhotosTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (item.isIncognito) {
                Surface(
                    color = BrowserIncognitoBg.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.6.dp, BrowserIncognitoAccent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = "Private tab",
                            tint = BrowserIncognitoAccent,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .testTag("browser_tabs_grid_close_${item.index}"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(PhotosScrim)
                        .border(0.7.dp, PhotosTextPrimary.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close tab",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                PhotosBgDark.copy(alpha = 0.78f),
                                PhotosBgDark.copy(alpha = 0.94f),
                            ),
                        ),
                    )
                    .padding(horizontal = 10.dp, vertical = 9.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (item.favicon != null) {
                        Image(
                            bitmap = item.favicon.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(activeAccent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (item.isIncognito) Icons.Rounded.VisibilityOff else Icons.Outlined.Public,
                                contentDescription = null,
                                tint = activeAccent,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }

                    Text(
                        text = item.title.ifBlank { if (item.isIncognito) "Private Tab" else "New Tab" },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun StartPageMiniaturePreview(isIncognito: Boolean) {
    val accent = if (isIncognito) BrowserIncognitoAccent else PhotosAccentBlue
    val bg = if (isIncognito) BrowserIncognitoBg else PhotosBgDark
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .padding(14.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 18.dp, bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(PhotosTextPrimary.copy(alpha = 0.08f))
                    .border(0.5.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(50)),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(PhotosTextPrimary.copy(alpha = 0.08f)),
                            )
                        }
                    }
                }
            }
        }
    }
}
