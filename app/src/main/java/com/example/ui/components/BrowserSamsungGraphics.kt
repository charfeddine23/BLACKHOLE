package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SamsungAuroraCyan
import com.example.ui.theme.SamsungAuroraLavender
import com.example.ui.theme.SamsungAuroraMist
import com.example.ui.theme.SamsungAuroraPeriwinkle
import com.example.ui.theme.SamsungAuroraPink
import com.example.ui.theme.SamsungOnboardBottom
import com.example.ui.theme.SamsungOnboardContinueBg
import com.example.ui.theme.SamsungOnboardMid
import com.example.ui.theme.SamsungOnboardTitleInk
import com.example.ui.theme.SamsungOnboardTop
import com.example.ui.theme.SamsungOrbBlue
import com.example.ui.theme.SamsungOrbCyan
import com.example.ui.theme.SamsungOrbViolet
import com.example.ui.theme.SamsungVaultAuroraCyan
import com.example.ui.theme.SamsungVaultAuroraLavender
import com.example.ui.theme.SamsungVaultAuroraMist
import com.example.ui.theme.SamsungVaultAuroraPeriwinkle
import com.example.ui.theme.SamsungVaultAuroraViolet

@Composable
internal fun SamsungAuroraHomeBackground(
    isVaultPrivateBrowser: Boolean,
    modifier: Modifier = Modifier,
) {
    val primaryGlow = if (isVaultPrivateBrowser) SamsungVaultAuroraCyan else SamsungAuroraCyan
    val secondaryGlow = if (isVaultPrivateBrowser) SamsungVaultAuroraPeriwinkle else SamsungAuroraPeriwinkle
    val topBase = if (isVaultPrivateBrowser) Color(0xFF04070B) else Color(0xFF060910)
    val midBase = if (isVaultPrivateBrowser) Color(0xFF070C13) else Color(0xFF0A101C)
    val bottomBase = Color(0xFF030407)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to topBase,
                    0.42f to midBase,
                    0.82f to Color(0xFF06080E),
                    1.00f to bottomBase,
                ),
            ),
        )
        // Upper-left luminous cyan/emerald atmospheric nebula
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryGlow.copy(alpha = 0.16f),
                    primaryGlow.copy(alpha = 0.05f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.18f, size.height * 0.12f),
                radius = size.width * 0.85f,
            ),
            center = Offset(size.width * 0.18f, size.height * 0.12f),
            radius = size.width * 0.85f,
        )
        // Upper-right deep sapphire obsidian sheen
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryGlow.copy(alpha = 0.14f),
                    secondaryGlow.copy(alpha = 0.04f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.88f, size.height * 0.24f),
                radius = size.width * 0.72f,
            ),
            center = Offset(size.width * 0.88f, size.height * 0.24f),
            radius = size.width * 0.72f,
        )
        // Subtle Blackhole event-horizon ambient halo behind search & speed dials
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SamsungOrbCyan.copy(alpha = 0.07f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.50f, size.height * 0.48f),
                radius = size.width * 0.78f,
            ),
            center = Offset(size.width * 0.50f, size.height * 0.48f),
            radius = size.width * 0.78f,
        )
        // Subtle luxury hairline orbital rings echoing Blackhole identity
        drawCircle(
            color = primaryGlow.copy(alpha = 0.07f),
            radius = size.minDimension * 0.56f,
            center = Offset(size.width * 0.50f, size.height * 0.34f),
            style = Stroke(width = 1.2f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.035f),
            radius = size.minDimension * 0.82f,
            center = Offset(size.width * 0.50f, size.height * 0.34f),
            style = Stroke(width = 1.0f),
        )
    }
}

@Composable
internal fun SamsungGlassPlanetOrb(
    modifier: Modifier = Modifier,
    ringStrokeRatio: Float = 0.155f,
    tiltDegrees: Float = -42f,
) {
    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)
        val sphereRadius = minDim * 0.34f
        val ringRx = minDim * 0.47f
        val ringRy = minDim * 0.155f
        val ringWidth = minDim * ringStrokeRatio

        // Soft ambient cyan-sapphire Blackhole rim bloom
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SamsungOrbCyan.copy(alpha = 0.32f),
                    SamsungOrbCyan.copy(alpha = 0.09f),
                    Color.Transparent,
                ),
                center = Offset(center.x + sphereRadius * 0.55f, center.y - sphereRadius * 0.55f),
                radius = minDim * 0.48f,
            ),
            center = Offset(center.x + sphereRadius * 0.55f, center.y - sphereRadius * 0.55f),
            radius = minDim * 0.48f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SamsungOrbBlue.copy(alpha = 0.24f),
                    Color.Transparent,
                ),
                center = Offset(center.x - sphereRadius * 0.65f, center.y + sphereRadius * 0.55f),
                radius = minDim * 0.42f,
            ),
            center = Offset(center.x - sphereRadius * 0.65f, center.y + sphereRadius * 0.55f),
            radius = minDim * 0.42f,
        )

        val ringGradient = Brush.linearGradient(
            colors = listOf(
                SamsungOrbBlue,
                SamsungOrbCyan,
                SamsungOrbViolet,
            ),
            start = Offset(center.x - ringRx, center.y + ringRx * 0.4f),
            end = Offset(center.x + ringRx, center.y - ringRx * 0.4f),
        )
        val ringBounds = Rect(
            left = center.x - ringRx,
            top = center.y - ringRy,
            right = center.x + ringRx,
            bottom = center.y + ringRy,
        )

        // 1. Back half of the ring (upper arc, behind the obsidian sphere)
        rotate(degrees = tiltDegrees, pivot = center) {
            val backPath = Path().apply {
                addArc(ringBounds, 180f, 180f)
            }
            drawPath(
                path = backPath,
                brush = ringGradient,
                style = Stroke(width = ringWidth, cap = StrokeCap.Round),
            )
        }

        // 2. Dark smoked-obsidian 3D sphere core
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF283A58),
                    Color(0xFF141D2E),
                    Color(0xFF090D16),
                    Color(0xFF04060A),
                ),
                center = Offset(center.x - sphereRadius * 0.25f, center.y - sphereRadius * 0.28f),
                radius = sphereRadius * 1.45f,
            ),
            radius = sphereRadius,
            center = center,
        )
        // Crisp cyan-silver specular rim highlight
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.55f),
                    Color.Transparent,
                    SamsungOrbCyan.copy(alpha = 0.42f),
                ),
                start = Offset(center.x - sphereRadius, center.y - sphereRadius),
                end = Offset(center.x + sphereRadius, center.y + sphereRadius),
            ),
            radius = sphereRadius,
            center = center,
            style = Stroke(width = (minDim * 0.014f).coerceAtLeast(1.8f)),
        )

        // 3. Front half of the ring (lower arc crossing in front of the sphere)
        rotate(degrees = tiltDegrees, pivot = center) {
            val frontPath = Path().apply {
                addArc(ringBounds, -6f, 192f)
            }
            drawPath(
                path = frontPath,
                brush = ringGradient,
                style = Stroke(width = ringWidth, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
internal fun BrowserOnboardingScreen(
    isVaultPrivateBrowser: Boolean,
    onContinue: () -> Unit,
    onExitBrowser: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeLegalDialogTitle by remember { mutableStateOf<String?>(null) }

    BackHandler(onBack = onExitBrowser)

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("browser_onboarding_screen"),
    ) {
        // Luxury Obsidian & Luminous Cyan Blackhole onboarding backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to SamsungOnboardTop,
                        0.48f to SamsungOnboardMid,
                        1.00f to SamsungOnboardBottom,
                    ),
                ),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SamsungOrbCyan.copy(alpha = 0.16f),
                        SamsungOrbBlue.copy(alpha = 0.07f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.50f, size.height * 0.36f),
                    radius = size.width * 0.70f,
                ),
                center = Offset(size.width * 0.50f, size.height * 0.36f),
                radius = size.width * 0.70f,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Subtle back chip at top-left so user can exit if desired
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.Start,
            ) {
                Surface(
                    color = Color(0xCC131926),
                    shape = CircleShape,
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onExitBrowser),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = SamsungOnboardTitleInk,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isVaultPrivateBrowser) "Vault" else "Downloads",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = SamsungOnboardTitleInk,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = if (isVaultPrivateBrowser) {
                    "Browse isolated,\nstay private"
                } else {
                    "Browse smart, stay\nprivate"
                },
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 29.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = SamsungOnboardTitleInk,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.weight(0.55f))

            SamsungGlassPlanetOrb(
                modifier = Modifier.size(238.dp),
            )

            Spacer(modifier = Modifier.weight(0.65f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    text = if (isVaultPrivateBrowser) {
                        "Your Vault browser stays completely isolated with zero shared cookies, bookmarks, or browsing history."
                    } else {
                        "Say hello to a more seamless and intelligent browsing experience. One that's packed with tools that boost productivity and put privacy first."
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.5.sp,
                        lineHeight = 22.sp,
                    ),
                    color = Color(0xFFD5DCE8),
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = Color(0xFF132238),
                        shape = CircleShape,
                        border = BorderStroke(0.8.dp, SamsungOrbCyan.copy(alpha = 0.45f)),
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = SamsungOrbCyan,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }

                    val legalAnnotated = buildAnnotatedString {
                        append("By continuing, you agree to the ")
                        pushStringAnnotation(tag = "TERMS", annotation = "Terms and Conditions")
                        withStyle(
                            SpanStyle(
                                color = SamsungOrbCyan,
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ) {
                            append("Terms and Conditions")
                        }
                        pop()
                        append(" and ")
                        pushStringAnnotation(tag = "PRIVACY", annotation = "Privacy Notice")
                        withStyle(
                            SpanStyle(
                                color = SamsungOrbCyan,
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ) {
                            append("Privacy Notice.")
                        }
                        pop()
                    }

                    @Suppress("DEPRECATION")
                    ClickableText(
                        text = legalAnnotated,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = Color(0xFFB5C0D4),
                        ),
                        onClick = { offset ->
                            legalAnnotated.getStringAnnotations(offset, offset)
                                .firstOrNull()?.let { ann ->
                                    activeLegalDialogTitle = ann.item
                                }
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = onContinue,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SamsungOrbCyan,
                    contentColor = Color(0xFF041923),
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .width(210.dp)
                    .height(54.dp)
                    .testTag("browser_onboarding_continue_button"),
            ) {
                Text(
                    text = "Continue",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(26.dp))
        }
    }

    activeLegalDialogTitle?.let { dialogTitle ->
        AlertDialog(
            onDismissRequest = { activeLegalDialogTitle = null },
            title = {
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Text(
                    text = if (isVaultPrivateBrowser) {
                        "Vault Private Browser runs inside an isolated profile. Cookies, bookmarks, speed dials, and history are never shared with the Downloads Browser."
                    } else {
                        "Downloads Browser stores your bookmarks, speed dials, and downloads independently from the Vault Private Browser."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = { activeLegalDialogTitle = null }) {
                    Text("Close")
                }
            },
        )
    }
}
