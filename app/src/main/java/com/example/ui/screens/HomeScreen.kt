package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.R
import com.example.model.AvatarConfig
import com.example.model.ConnectionStatus
import com.example.model.RoomSummary
import com.example.update.ApkDownloadState
import com.example.update.UpdateCheckResult
import java.util.Locale
import kotlin.math.roundToInt
import com.example.ui.components.ArcadeButton
import com.example.ui.components.AvatarBuilderDialog
import com.example.ui.components.AvatarGraphic
import com.example.ui.components.GameBackground
import com.example.ui.components.GameCard
import com.example.ui.components.RoleBadgePill
import com.example.ui.theme.InkOutline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalScribblesColors
import com.example.ui.theme.MintWin
import com.example.ui.theme.PopCoral
import com.example.ui.theme.PopTeal
import com.example.ui.theme.SplashOrange
import com.example.ui.theme.scribblesTextFieldColors
import com.example.viewmodel.ScribblesUiState

@Composable
fun HomeScreen(
    state: ScribblesUiState,
    onNicknameChange: (String) -> Unit,
    onSaveProfile: (String, AvatarConfig) -> Unit,
    onRandomizeAvatar: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoomCode: (String) -> Unit,
    onRefreshRooms: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleMute: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (UpdateCheckResult.UpdateAvailable) -> Unit,
    onInstallDownloadedApk: () -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onDismissUpdateDialog: () -> Unit,
    onDismissError: () -> Unit,
) {
    var showAvatarModal by remember { mutableStateOf(false) }
    var showSettingsSidebar by remember { mutableStateOf(false) }
    var roomCodeInput by remember { mutableStateOf("") }

    if (showSettingsSidebar) {
        BackHandler { showSettingsSidebar = false }
    }

    GameBackground(drawableRes = R.drawable.bg_main_popart) {
        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                val isWide = maxWidth >= 680.dp

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Top Game Header Bar (clean title + status on left, Settings sidebar button on right)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 960.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "SCRIBBLES",
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            WsStatusPill(status = state.connectionStatus)
                        }

                        Surface(
                            onClick = { showSettingsSidebar = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(2.dp, LocalScribblesColors.current.inkBorder),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("settings_sidebar_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = "Open settings",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    if (state.errorBanner != null) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 960.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = PopCoral,
                            contentColor = Color.White,
                            border = BorderStroke(1.5.dp, LocalScribblesColors.current.inkBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = state.errorBanner,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onDismissError) {
                                    Text("OK", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    if (isWide) {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 960.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                PlayerSetupCard(
                                    state = state,
                                    onNicknameChange = onNicknameChange,
                                    onOpenAvatarBuilder = { showAvatarModal = true },
                                    onRandomizeAvatar = onRandomizeAvatar,
                                    onCreateRoom = onCreateRoom,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                RoomsHubCard(
                                    rooms = state.activeRooms,
                                    roomCodeInput = roomCodeInput,
                                    onRoomCodeInput = { roomCodeInput = it },
                                    onJoinCode = { onJoinRoomCode(roomCodeInput) },
                                    onJoinListedRoom = { onJoinRoomCode(it.code) },
                                    onRefreshRooms = onRefreshRooms,
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            PlayerSetupCard(
                                state = state,
                                onNicknameChange = onNicknameChange,
                                onOpenAvatarBuilder = { showAvatarModal = true },
                                onRandomizeAvatar = onRandomizeAvatar,
                                onCreateRoom = onCreateRoom,
                            )
                            RoomsHubCard(
                                rooms = state.activeRooms,
                                roomCodeInput = roomCodeInput,
                                onRoomCodeInput = { roomCodeInput = it },
                                onJoinCode = { onJoinRoomCode(roomCodeInput) },
                                onJoinListedRoom = { onJoinRoomCode(it.code) },
                                onRefreshRooms = onRefreshRooms,
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }

            // Right-Side Settings Sidebar Drawer
            AnimatedVisibility(
                visible = showSettingsSidebar,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { showSettingsSidebar = false },
                        )
                )
            }

            AnimatedVisibility(
                visible = showSettingsSidebar,
                enter = slideInHorizontally(initialOffsetX = { it }),
                exit = slideOutHorizontally(targetOffsetX = { it }),
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                SettingsSidebarSheet(
                    isDarkTheme = state.isDarkTheme,
                    isMuted = state.isMuted,
                    isCheckingUpdate = state.updateCheckResult is UpdateCheckResult.Checking,
                    onToggleTheme = onToggleTheme,
                    onToggleMute = onToggleMute,
                    onCheckForUpdates = onCheckForUpdates,
                    onClose = { showSettingsSidebar = false },
                )
            }
        }
    }

    if (showAvatarModal) {
        AvatarBuilderDialog(
            initialNickname = state.nickname,
            initialAvatar = state.avatar,
            onDismiss = { showAvatarModal = false },
            onSave = { nick, av ->
                onSaveProfile(nick, av)
                showAvatarModal = false
            },
        )
    }

    if (state.updateCheckResult !is UpdateCheckResult.Idle) {
        UpdateStatusDialog(
            result = state.updateCheckResult,
            downloadState = state.apkDownloadState,
            onDownload = onDownloadUpdate,
            onInstallApk = onInstallDownloadedApk,
            onCancelDownload = onCancelUpdateDownload,
            onDismiss = onDismissUpdateDialog,
        )
    }
}

@Composable
private fun SettingsSidebarSheet(
    isDarkTheme: Boolean,
    isMuted: Boolean,
    isCheckingUpdate: Boolean,
    onToggleTheme: () -> Unit,
    onToggleMute: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onClose: () -> Unit,
) {
    val extra = LocalScribblesColors.current
    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(min = 270.dp, max = 320.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(2.dp, extra.inkBorder),
        shape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp),
        shadowElevation = 12.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_settings_sidebar"),
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close settings",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Dark/Light Mode Row
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.5.dp, extra.inkBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            if (isDarkTheme) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                            contentDescription = stringResource(R.string.cd_theme_toggle),
                            tint = SplashOrange,
                        )
                        Column {
                            Text(
                                text = "Dark Mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (isDarkTheme) "Midnight ink" else "Sunny sketch",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = { onToggleTheme() },
                        modifier = Modifier.testTag("theme_toggle_switch"),
                    )
                }
            }

            // Sound Toggle Row
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.5.dp, extra.inkBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = stringResource(R.string.cd_sound_toggle),
                            tint = PopTeal,
                        )
                        Column {
                            Text(
                                text = "Game Audio",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (isMuted) "Muted" else "Music & SFX on",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = !isMuted,
                        onCheckedChange = { onToggleMute() },
                        modifier = Modifier.testTag("sound_toggle_switch"),
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ArcadeButton(
                    onClick = onCheckForUpdates,
                    enabled = !isCheckingUpdate,
                    containerColor = PopTeal,
                    contentColor = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("check_updates_button"),
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("CHECKING...", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(
                            Icons.Filled.SystemUpdate,
                            contentDescription = "Check for updates",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("CHECK FOR UPDATES", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateStatusDialog(
    result: UpdateCheckResult,
    downloadState: ApkDownloadState,
    onDownload: (UpdateCheckResult.UpdateAvailable) -> Unit,
    onInstallApk: () -> Unit,
    onCancelDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = {
            if (downloadState !is ApkDownloadState.Downloading) onDismiss()
        }
    ) {
        GameCard(contentPadding = PaddingValues(20.dp)) {
            when (downloadState) {
                is ApkDownloadState.Downloading -> {
                    Text(
                        text = "Downloading Update...",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SplashOrange,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Scribbles v${downloadState.versionName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))

                    val rawProgress = downloadState.progress
                    if (rawProgress != null) {
                        val animProgress by animateFloatAsState(
                            targetValue = rawProgress.coerceIn(0f, 1f),
                            label = "apk_download_progress",
                        )
                        LinearProgressIndicator(
                            progress = { animProgress },
                            color = MintWin,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(50))
                                .testTag("update_progress_bar"),
                        )
                    } else {
                        LinearProgressIndicator(
                            color = MintWin,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(50))
                                .testTag("update_progress_bar"),
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    val downloadedMb = String.format(
                        Locale.US,
                        "%.1f MB",
                        downloadState.downloadedBytes / (1024f * 1024f),
                    )
                    val totalMbText = if (downloadState.totalBytes > 0) {
                        val totalMb = String.format(
                            Locale.US,
                            "%.1f MB",
                            downloadState.totalBytes / (1024f * 1024f),
                        )
                        "$downloadedMb / $totalMb"
                    } else {
                        "$downloadedMb downloaded"
                    }
                    val pctText = rawProgress?.let { "${(it * 100f).roundToInt().coerceIn(0, 100)}%" } ?: "..."

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = pctText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MintWin,
                        )
                        Text(
                            text = totalMbText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    ArcadeButton(
                        onClick = onCancelDownload,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cancel_download_button"),
                    ) {
                        Text("CANCEL DOWNLOAD", style = MaterialTheme.typography.labelLarge)
                    }
                }
                is ApkDownloadState.ReadyToInstall -> {
                    Text(
                        text = "Download Complete!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MintWin,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (downloadState.needsUnknownSourcesPermission) {
                            "Scribbles v${downloadState.versionName} is downloaded! Allow app installs for Scribbles once, then the update popup will open."
                        } else {
                            "Scribbles v${downloadState.versionName} is ready to install right now."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ArcadeButton(
                            onClick = onDismiss,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("LATER", style = MaterialTheme.typography.labelLarge)
                        }
                        ArcadeButton(
                            onClick = onInstallApk,
                            containerColor = MintWin,
                            contentColor = Color.White,
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("install_update_button"),
                        ) {
                            Text(
                                text = if (downloadState.needsUnknownSourcesPermission) {
                                    "ALLOW & INSTALL"
                                } else {
                                    "INSTALL UPDATE"
                                },
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
                is ApkDownloadState.Failed -> {
                    Text(
                        text = "Download Failed",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PopCoral,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = downloadState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ArcadeButton(
                            onClick = onDismiss,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("CLOSE", style = MaterialTheme.typography.labelLarge)
                        }
                        if (result is UpdateCheckResult.UpdateAvailable) {
                            ArcadeButton(
                                onClick = { onDownload(result) },
                                containerColor = SplashOrange,
                                contentColor = InkOutline,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("RETRY", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                ApkDownloadState.Idle -> {
                    when (result) {
                        UpdateCheckResult.Idle -> Unit
                        UpdateCheckResult.Checking -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(color = SplashOrange)
                                Text(
                                    text = "Checking for updates...",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        is UpdateCheckResult.UpToDate -> {
                            Text(
                                text = "You're Up to Date!",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MintWin,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Scribbles v${result.currentVersionName} is already the latest version.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(16.dp))
                            ArcadeButton(
                                onClick = onDismiss,
                                containerColor = SplashOrange,
                                contentColor = InkOutline,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("AWESOME", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        is UpdateCheckResult.UpdateAvailable -> {
                            Text(
                                text = "Update Available: v${result.versionName}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = SplashOrange,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = result.releaseNotes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ArcadeButton(
                                    onClick = onDismiss,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("LATER", style = MaterialTheme.typography.labelLarge)
                                }
                                ArcadeButton(
                                    onClick = { onDownload(result) },
                                    containerColor = MintWin,
                                    contentColor = Color.White,
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .testTag("download_update_button"),
                                ) {
                                    Text(
                                        text = if (result.isDirectApk) "DOWNLOAD" else "OPEN RELEASE",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                        is UpdateCheckResult.Error -> {
                            Text(
                                text = "Update Check",
                                style = MaterialTheme.typography.headlineMedium,
                                color = PopCoral,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = result.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(16.dp))
                            ArcadeButton(
                                onClick = onDismiss,
                                containerColor = SplashOrange,
                                contentColor = InkOutline,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("CLOSE", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WsStatusPill(status: ConnectionStatus) {
    val (label, dotColor) = when (status) {
        ConnectionStatus.CONNECTED -> "WebSocket Live" to MintWin
        ConnectionStatus.CONNECTING -> "Connecting..." to SplashOrange
        ConnectionStatus.RECONNECTING -> "Reconnecting..." to SplashOrange
        ConnectionStatus.ERROR -> "Reconnecting..." to PopCoral
        ConnectionStatus.DISCONNECTED -> "Offline" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlayerSetupCard(
    state: ScribblesUiState,
    onNicknameChange: (String) -> Unit,
    onOpenAvatarBuilder: () -> Unit,
    onRandomizeAvatar: () -> Unit,
    onCreateRoom: () -> Unit,
) {
    val extra = LocalScribblesColors.current
    GameCard(contentPadding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .clickable(onClick = onOpenAvatarBuilder)
                    .testTag("home_avatar_preview"),
            ) {
                AvatarGraphic(
                    avatar = state.avatar,
                    size = 86.dp,
                    borderWidth = 3.dp,
                )
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    shape = CircleShape,
                    color = SplashOrange,
                    border = BorderStroke(1.5.dp, extra.inkBorder),
                ) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.cd_edit_profile),
                        tint = InkOutline,
                        modifier = Modifier
                            .padding(5.dp)
                            .size(14.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                    value = state.nickname,
                    onValueChange = onNicknameChange,
                    label = { Text("Nickname") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = scribblesTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_nickname_input"),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onOpenAvatarBuilder,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        border = BorderStroke(1.5.dp, extra.inkBorder),
                        modifier = Modifier.testTag("open_avatar_builder_button"),
                    ) {
                        Text(
                            text = "Avatar Builder",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                    Surface(
                        onClick = onRandomizeAvatar,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        border = BorderStroke(1.5.dp, extra.inkBorder),
                        modifier = Modifier.testTag("home_randomize_avatar"),
                    ) {
                        Icon(
                            Icons.Filled.Casino,
                            contentDescription = stringResource(R.string.cd_randomize_avatar),
                            modifier = Modifier
                                .padding(7.dp)
                                .size(18.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Single room creation CTA that directly creates a lobby
        ArcadeButton(
            onClick = onCreateRoom,
            containerColor = SplashOrange,
            contentColor = InkOutline,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("create_room_button"),
        ) {
            Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "CREATE ROOM",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun RoomsHubCard(
    rooms: List<RoomSummary>,
    roomCodeInput: String,
    onRoomCodeInput: (String) -> Unit,
    onJoinCode: () -> Unit,
    onJoinListedRoom: (RoomSummary) -> Unit,
    onRefreshRooms: () -> Unit,
) {
    val extra = LocalScribblesColors.current
    GameCard(contentPadding = PaddingValues(18.dp)) {
        Text(
            text = "Join by Code or Invite",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = roomCodeInput,
                onValueChange = onRoomCodeInput,
                placeholder = { Text("SCR-XXXX or invite link") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = scribblesTextFieldColors(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("join_room_code_input"),
            )
            ArcadeButton(
                onClick = onJoinCode,
                containerColor = PopCoral,
                contentColor = Color.White,
                modifier = Modifier
                    .width(96.dp)
                    .testTag("join_code_button"),
            ) {
                Text("JOIN", style = MaterialTheme.typography.labelLarge)
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Filled.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = "Active Rooms (${rooms.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = onRefreshRooms,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("refresh_rooms_button"),
            ) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "Refresh rooms",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (rooms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Filled.Brush,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "No open rooms right now. Tap CREATE ROOM or enter a friend's code!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rooms.forEach { room ->
                    Surface(
                        onClick = { onJoinListedRoom(room) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.5.dp, extra.inkBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_card_${room.code}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = room.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = room.code,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    RoleBadgePill(
                                        label = "${room.playerCount}/${room.maxPlayers}",
                                        bgColor = extra.badgeDrawingBg,
                                        fgColor = extra.badgeDrawingFg,
                                    )
                                    RoleBadgePill(
                                        label = room.status,
                                        bgColor = if (room.status == "In Lobby") extra.badgeGuessedBg else extra.badgeAdminBg,
                                        fgColor = if (room.status == "In Lobby") extra.badgeGuessedFg else extra.badgeAdminFg,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PopTeal,
                                contentColor = Color.White,
                                border = BorderStroke(1.5.dp, extra.inkBorder),
                            ) {
                                Text(
                                    text = "Join",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
