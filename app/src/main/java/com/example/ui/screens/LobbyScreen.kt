package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.AvatarConfig
import com.example.model.ChatMessageKind
import com.example.model.ConnectionStatus
import com.example.model.RoomConfig
import com.example.ui.components.ArcadeButton
import com.example.ui.components.AvatarBuilderDialog
import com.example.ui.components.AvatarGraphic
import com.example.ui.components.DialRotator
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
fun LobbyScreen(
    state: ScribblesUiState,
    onUpdateProfile: (String, AvatarConfig) -> Unit,
    onUpdateConfig: (RoomConfig) -> Unit,
    onSendChat: (String) -> Unit,
    onStartGame: () -> Unit,
    onLeaveRoom: () -> Unit,
) {
    val context = LocalContext.current
    val extra = LocalScribblesColors.current
    var showProfilePopup by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var chatDraft by remember { mutableStateOf("") }
    var copiedBanner by remember { mutableStateOf(false) }
    val chatListState = rememberLazyListState()

    BackHandler { showExitConfirm = true }

    LaunchedEffect(state.chatMessages.size) {
        if (state.chatMessages.isNotEmpty()) {
            chatListState.animateScrollToItem(state.chatMessages.lastIndex)
        }
    }

    GameBackground(drawableRes = R.drawable.bg_profile_rings) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Top Lobby Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        IconButton(
                            onClick = { showExitConfirm = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("leave_lobby_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_leave_room),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        Column {
                            Text(
                                text = state.roomName.ifBlank { "Game Lobby" },
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val connLabel = if (state.connectionStatus == ConnectionStatus.RECONNECTING) {
                                "Reconnecting..."
                            } else {
                                "${state.players.size}/${RoomConfig.MAX_PLAYERS} players"
                            }
                            Text(
                                text = connLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.connectionStatus == ConnectionStatus.RECONNECTING) {
                                    SplashOrange
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }

                    Surface(
                        onClick = { showProfilePopup = true },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(2.dp, extra.inkBorder),
                        modifier = Modifier.testTag("lobby_edit_profile_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AvatarGraphic(avatar = state.avatar, size = 28.dp, borderWidth = 1.5.dp)
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.cd_edit_profile),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Room Code & Invite Strip
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(2.dp, extra.inkBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "ROOM CODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = state.roomCode,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = SplashOrange,
                                )
                                if (copiedBanner) {
                                    Text(
                                        text = "Invite copied!",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MintWin,
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Scribbles Invite", state.buildInviteLink()))
                                        copiedBanner = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    border = BorderStroke(1.5.dp, extra.inkBorder),
                                    modifier = Modifier.testTag("copy_invite_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.ContentCopy,
                                            contentDescription = stringResource(R.string.cd_copy_code),
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text("Copy", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                Surface(
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "Join my Scribbles game! Room code: ${state.roomCode}\nInvite link: ${state.buildInviteLink()}"
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Invite friends to Scribbles"))
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = PopTeal,
                                    contentColor = Color.White,
                                    border = BorderStroke(1.5.dp, extra.inkBorder),
                                    modifier = Modifier.testTag("share_invite_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Share,
                                            contentDescription = stringResource(R.string.cd_share_invite),
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text("Invite", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    // Connected Players Card (max 10 players)
                    GameCard(contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Players in Room",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            RoleBadgePill(
                                label = "${state.players.size}/${RoomConfig.MAX_PLAYERS}",
                                bgColor = extra.badgeDrawingBg,
                                fgColor = extra.badgeDrawingFg,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            state.players.forEach { player ->
                                val isYou = player.id == state.yourPlayerId
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    border = BorderStroke(1.5.dp, if (isYou) SplashOrange else extra.inkBorder),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        AvatarGraphic(avatar = player.avatar, size = 44.dp)
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            text = player.nickname,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (player.isAdmin) {
                                                RoleBadgePill("admin", extra.badgeAdminBg, extra.badgeAdminFg)
                                            }
                                            if (!player.isConnected) {
                                                RoleBadgePill("offline", extra.badgeAdminBg, extra.badgeAdminFg)
                                            } else if (isYou) {
                                                RoleBadgePill("you", extra.badgeYouBg, extra.badgeYouFg)
                                            } else if (!player.isAdmin) {
                                                RoleBadgePill("ready", extra.badgeReadyBg, extra.badgeReadyFg)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Separate Room Settings Card with Dial Rotators (Rounds 1-10, Turn Timer 120-180s)
                    GameCard(contentPadding = PaddingValues(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Filled.Tune,
                                contentDescription = null,
                                tint = SplashOrange,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Room Settings",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DialRotator(
                                label = "Rounds",
                                value = state.roomConfig.totalRounds,
                                minValue = RoomConfig.MIN_ROUNDS,
                                maxValue = RoomConfig.MAX_ROUNDS,
                                step = 1,
                                accentColor = SplashOrange,
                                enabled = state.isYouAdmin,
                                onValueChange = { nextRounds ->
                                    onUpdateConfig(state.roomConfig.copy(totalRounds = nextRounds))
                                },
                                modifier = Modifier.weight(1f),
                                testTagPrefix = "rounds_dial",
                            )
                            DialRotator(
                                label = "Turn Timer",
                                value = state.roomConfig.turnDurationSec,
                                minValue = RoomConfig.MIN_TURN_SECONDS,
                                maxValue = RoomConfig.MAX_TURN_SECONDS,
                                step = 5,
                                valueSuffix = "s",
                                accentColor = PopTeal,
                                enabled = state.isYouAdmin,
                                onValueChange = { nextSec ->
                                    onUpdateConfig(state.roomConfig.copy(turnDurationSec = nextSec))
                                },
                                modifier = Modifier.weight(1f),
                                testTagPrefix = "timer_dial",
                            )
                        }
                    }

                    // Lobby Chat Card
                    GameCard(contentPadding = PaddingValues(12.dp)) {
                        Text(
                            text = "Lobby Chat",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(6.dp))

                        LazyColumn(
                            state = chatListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 185.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(state.chatMessages, key = { it.id }) { msg ->
                                val isSystem = msg.kind == ChatMessageKind.SYSTEM
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (!isSystem && msg.senderAvatar != null) {
                                        AvatarGraphic(avatar = msg.senderAvatar, size = 24.dp, borderWidth = 1.dp)
                                    }
                                    Text(
                                        text = if (isSystem) msg.text else "${msg.senderName}: ${msg.text}",
                                        style = if (isSystem) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                                        color = if (isSystem) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("Ready!", "Let's go!", "Wait 1 min", "Hello!").forEach { quick ->
                                Surface(
                                    onClick = { onSendChat(quick) },
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ) {
                                    Text(
                                        text = quick,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = chatDraft,
                                onValueChange = { chatDraft = it },
                                placeholder = { Text("Coordinate with friends...") },
                                singleLine = true,
                                colors = scribblesTextFieldColors(),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = {
                                    if (chatDraft.isNotBlank()) {
                                        onSendChat(chatDraft)
                                        chatDraft = ""
                                    }
                                }),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("lobby_chat_input"),
                            )
                            Surface(
                                onClick = {
                                    if (chatDraft.isNotBlank()) {
                                        onSendChat(chatDraft)
                                        chatDraft = ""
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = SplashOrange,
                                contentColor = InkOutline,
                                border = BorderStroke(2.dp, extra.inkBorder),
                                modifier = Modifier
                                    .size(50.dp)
                                    .testTag("lobby_chat_send_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = stringResource(R.string.cd_send_message),
                                        tint = InkOutline,
                                    )
                                }
                            }
                        }
                    }
                }

                // Start Game CTA pinned at bottom
                ArcadeButton(
                    onClick = onStartGame,
                    enabled = state.isYouAdmin && state.players.size >= 2,
                    containerColor = MintWin,
                    contentColor = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("start_game_button"),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            !state.isYouAdmin -> "WAITING FOR HOST TO START..."
                            state.players.size < 2 -> "WAITING FOR FRIENDS (2+ PLAYERS)"
                            else -> "START GAME!"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (showProfilePopup) {
        AvatarBuilderDialog(
            initialNickname = state.nickname,
            initialAvatar = state.avatar,
            onDismiss = { showProfilePopup = false },
            onSave = { nick, av ->
                onUpdateProfile(nick, av)
                showProfilePopup = false
            },
        )
    }

    if (showExitConfirm) {
        Dialog(onDismissRequest = { showExitConfirm = false }) {
            GameCard(contentPadding = PaddingValues(20.dp)) {
                Text(
                    text = "Leave Room?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                val adminNote = if (state.isYouAdmin && state.players.size > 1) {
                    " Another player will become the host."
                } else {
                    ""
                }
                Text(
                    text = "Are you sure you want to leave ${state.roomName.ifBlank { "this room" }}?$adminNote",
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
                        onClick = { showExitConfirm = false },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cancel_leave_button"),
                    ) {
                        Text("STAY", style = MaterialTheme.typography.labelLarge)
                    }
                    ArcadeButton(
                        onClick = {
                            showExitConfirm = false
                            onLeaveRoom()
                        },
                        containerColor = PopCoral,
                        contentColor = Color.White,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_leave_button"),
                    ) {
                        Text("LEAVE", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
