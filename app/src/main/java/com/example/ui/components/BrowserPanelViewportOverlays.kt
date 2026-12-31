package com.example.ui.components

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
internal fun BoxScope.BrowserPullRefreshPill(
    palette: BrowserThemePalette,
    pullDragOffsetPx: Float,
    isPullRefreshing: Boolean,
    pullTriggerPx: Float,
) {
                // Pull-to-Refresh Floating Pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = pullDragOffsetPx > 14f || isPullRefreshing,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp),
                ) {
                    Surface(
                        color = palette.surfaceElevated,
                        shape = CircleShape,
                        border = BorderStroke(0.8.dp, palette.accent.copy(alpha = 0.55f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isPullRefreshing) {
                                CircularProgressIndicator(
                                    color = palette.accent,
                                    strokeWidth = 2.4.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                val ready = pullDragOffsetPx >= pullTriggerPx
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Pull to refresh",
                                    tint = if (ready) palette.accent else palette.textSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }


}

@Composable
internal fun BrowserFullscreenVideoOverlay(
    fsView: View,
) {
    AndroidView(
        factory = { ctx ->
            FrameLayout(ctx).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                (fsView.parent as? ViewGroup)?.removeView(fsView)
                addView(
                    fsView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
internal fun BrowserStatusAndFindBanners(
    palette: BrowserThemePalette,
    statusMessage: String?,
    localStatusBanner: String?,
    activeSubTray: BrowserSubTray?,
    isHomeTab: Boolean,
    findQuery: String,
    findMatchIndex: Int,
    findTotalMatches: Int,
    onDismissStatus: () -> Unit,
    onDismissBanner: () -> Unit,
    onFindQueryChange: (String) -> Unit,
    onFindPrev: () -> Unit,
    onFindNext: () -> Unit,
    onCloseFind: () -> Unit,
) {
            // Ephemeral Inline Status Toast Banner
            val combinedStatus = statusMessage ?: localStatusBanner
            AnimatedVisibility(
                visible = !combinedStatus.isNullOrBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                combinedStatus?.let { msg ->
                    Surface(
                        color = palette.surfaceElevated,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onDismissBanner()
                                        onDismissStatus()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss banner",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }


            // Inline Find-in-Page Tray
            AnimatedVisibility(
                visible = activeSubTray == BrowserSubTray.FIND,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Surface(
                    color = palette.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = palette.outline.copy(alpha = 0.3f), thickness = 0.6.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                color = palette.surfaceElevated,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(0.75.dp, palette.accent.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    BasicTextField(
                                        value = findQuery,
                                        onValueChange = { onFindQueryChange(it) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 13.sp,
                                            color = palette.textPrimary,
                                        ),
                                        cursorBrush = SolidColor(palette.accent),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("browser_find_input"),
                                    ) { inner ->
                                        if (findQuery.isEmpty()) {
                                            Text(
                                                text = "Find in page...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary,
                                            )
                                        }
                                        inner()
                                    }
                                    if (findQuery.isNotEmpty()) {
                                        Text(
                                            text = "$findMatchIndex/$findTotalMatches",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (findTotalMatches > 0) palette.accent else palette.textSecondary,
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { onFindPrev() },
                                enabled = findTotalMatches > 0,
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Previous match",
                                    tint = if (findTotalMatches > 0) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f),
                                )
                            }
                            IconButton(
                                onClick = { onFindNext() },
                                enabled = findTotalMatches > 0,
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Next match",
                                    tint = if (findTotalMatches > 0) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f),
                                )
                            }
                            IconButton(
                                onClick = {
                                    onCloseFind()
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close find in page",
                                    tint = palette.textSecondary,
                                )
                            }
                        }
                    }
                }
            }


}
