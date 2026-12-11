package com.example.ui.navigation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.local.AppPreferences
import com.example.ui.screens.BlackholeScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.buildAllFilesAccessSettingIntents
import com.example.ui.screens.buildAppDetailsSettingIntents
import com.example.ui.screens.launchSystemSettingsCandidates
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ChromeSilver
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.GlassStrokeBright
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PhotosAccentBlue
import com.example.ui.theme.PhotosAccentBlueContainer
import com.example.ui.theme.PhotosOnAccentBlue
import com.example.ui.theme.PhotosOutlineSubtle
import com.example.ui.theme.PhotosSurfaceDark
import com.example.ui.theme.PhotosSurfaceElevated
import com.example.ui.theme.PhotosTextPrimary
import com.example.ui.theme.PhotosTextSecondary
import com.example.ui.viewmodel.BlackholeViewModel
import com.example.util.buildMediaPermissionsForSdk
import com.example.util.hasAnyMissingPermissionRationale
import com.example.util.hasStoragePermission
import com.example.util.hasStrictMediaPermission
import kotlinx.serialization.Serializable

@Serializable
object BlackholeRoute

@Serializable
object VaultRoute

@Composable
fun BlackholeNavGraph(
    blackholeViewModel: BlackholeViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val appPrefs = remember(context) { AppPreferences.getInstance(context) }
    val navController = rememberNavController()

    var hasMediaAccess by remember { mutableStateOf(hasStrictMediaPermission(context)) }
    var hasStorageAccess by remember { mutableStateOf(hasStoragePermission(context)) }
    var showMediaStoragePrompt by remember { mutableStateOf(false) }
    var lastMediaPromptMs by remember { mutableLongStateOf(0L) }

    val refreshPermissionsState = {
        hasMediaAccess = hasStrictMediaPermission(context)
        hasStorageAccess = hasStoragePermission(context)
        if (hasMediaAccess && hasStorageAccess) {
            appPrefs.markMediaStorageSetupPrompted()
            showMediaStoragePrompt = false
        }
    }

    val mediaOnlyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshPermissionsState()
        if (!hasMediaAccess) {
            val elapsed = SystemClock.elapsedRealtime() - lastMediaPromptMs
            val mediaPerms = buildMediaPermissionsForSdk()
            val canShowRationale = hasAnyMissingPermissionRationale(context, mediaPerms)
            if (elapsed in 0L..450L || !canShowRationale) {
                launchSystemSettingsCandidates(
                    context,
                    buildAppDetailsSettingIntents(context.packageName),
                )
            }
        } else if (!hasStorageAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            launchSystemSettingsCandidates(
                context,
                buildAllFilesAccessSettingIntents(context.packageName),
            )
        }
    }

    val startupPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshPermissionsState()
        if (!hasMediaAccess || !hasStorageAccess) {
            showMediaStoragePrompt = true
        }
    }

    LaunchedEffect(Unit) {
        refreshPermissionsState()
        if (!appPrefs.hasRequestedStartupPermissions()) {
            appPrefs.markStartupPermissionsRequested()
            val missing = buildMissingStartupRuntimePermissions(context)
            if (missing.isNotEmpty()) {
                val launched = runCatching {
                    startupPermissionsLauncher.launch(missing)
                    true
                }.getOrDefault(false)
                if (!launched && (!hasMediaAccess || !hasStorageAccess)) {
                    showMediaStoragePrompt = true
                }
            } else if (!hasMediaAccess || !hasStorageAccess) {
                showMediaStoragePrompt = true
            }
        } else if ((!hasMediaAccess || !hasStorageAccess) && !appPrefs.hasPromptedMediaStorageSetup()) {
            showMediaStoragePrompt = true
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissionsState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = BlackholeRoute,
        ) {
            composable<BlackholeRoute>(
                enterTransition = { fadeIn(tween(240)) },
                exitTransition = { fadeOut(tween(220)) },
            ) {
                BlackholeScreen(
                    viewModel = blackholeViewModel,
                    onNavigateToVault = {
                        navController.navigate(VaultRoute) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable<VaultRoute>(
                enterTransition = { fadeIn(tween(240)) },
                exitTransition = { fadeOut(tween(220)) },
            ) {
                VaultScreen(
                    viewModel = blackholeViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }

        if (showMediaStoragePrompt && (!hasMediaAccess || !hasStorageAccess)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianVoid.copy(alpha = 0.80f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = PhotosSurfaceDark,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(0.9.dp, PhotosOutlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .testTag("startup_all_files_prompt"),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            color = PhotosAccentBlueContainer,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.85.dp, PhotosAccentBlue.copy(alpha = 0.45f)),
                            modifier = Modifier.size(56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = "Media and storage permissions",
                                    tint = PhotosAccentBlue,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Media & Storage Access",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = PhotosTextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Required to encrypt Vault files, save downloads to your gallery, and hide originals cleanly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PhotosTextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        StartupPermissionStatusPill(
                            label = "Media Access",
                            granted = hasMediaAccess,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        StartupPermissionStatusPill(
                            label = "All Files & Storage Access",
                            granted = hasStorageAccess,
                        )

                        Spacer(modifier = Modifier.height(20.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    appPrefs.markMediaStorageSetupPrompted()
                                    showMediaStoragePrompt = false
                                },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.9.dp, PhotosOutlineSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("startup_all_files_skip_button"),
                            ) {
                                Text("Later", color = PhotosTextPrimary)
                            }
                            Button(
                                onClick = {
                                    appPrefs.markMediaStorageSetupPrompted()
                                    if (!hasMediaAccess) {
                                        lastMediaPromptMs = SystemClock.elapsedRealtime()
                                        val launched = runCatching {
                                            mediaOnlyPermissionLauncher.launch(buildMediaPermissionsForSdk())
                                            true
                                        }.getOrDefault(false)
                                        if (!launched) {
                                            launchSystemSettingsCandidates(
                                                context,
                                                buildAppDetailsSettingIntents(context.packageName),
                                            )
                                        }
                                    } else if (!hasStorageAccess) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                            launchSystemSettingsCandidates(
                                                context,
                                                buildAllFilesAccessSettingIntents(context.packageName),
                                            )
                                        } else {
                                            lastMediaPromptMs = SystemClock.elapsedRealtime()
                                            mediaOnlyPermissionLauncher.launch(buildMediaPermissionsForSdk())
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PhotosAccentBlue,
                                    contentColor = PhotosOnAccentBlue,
                                ),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(48.dp)
                                    .testTag("startup_all_files_grant_button"),
                            ) {
                                Text(
                                    text = if (!hasMediaAccess) "Allow Media" else "Enable Storage",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StartupPermissionStatusPill(
    label: String,
    granted: Boolean,
) {
    val accent = if (granted) EmeraldPulse else AmberWarning
    Surface(
        color = PhotosSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = PhotosTextPrimary,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (granted) "Granted" else "Required",
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (granted) "Granted" else "Required",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
            }
        }
    }
}

internal fun buildMissingStartupRuntimePermissions(context: Context): Array<String> {
    val required = mutableListOf<String>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        required += Manifest.permission.POST_NOTIFICATIONS
    }
    required += buildMediaPermissionsForSdk()
    return required.filter { perm ->
        ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
    }.toTypedArray()
}
