package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.ChatMessage
import com.example.model.ChatMessageKind
import com.example.model.ConnectionStatus
import com.example.model.DrawPoint
import com.example.model.GamePhase
import com.example.model.Player
import com.example.ui.theme.LilacPop
import com.example.ui.components.ArcadeButton
import com.example.ui.components.AvatarGraphic
import com.example.ui.components.ConfettiBurstOverlay
import com.example.ui.components.DrawingCanvasCard
import com.example.ui.components.DrawingToolbar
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InGameScreen(
    state: ScribblesUiState,
    onChooseWord: (String) -> Unit,
    onDrawStart: (DrawPoint) -> Unit,
    onDrawMove: (DrawPoint) -> Unit,
    onDrawEnd: () -> Unit,
    onSelectColor: (Long) -> Unit,
    onSelectBrushSize: (Float) -> Unit,
    onToggleEraser: () -> Unit,
    onUndo: () -> Unit,
    onClearCanvas: () -> Unit,
    onSendGuessOrChat: (String) -> Unit,
    onLeaveRoom: () -> Unit,
) {
    val extra = LocalScribblesColors.current
    var guessInput by remember { mutableStateOf("") }
    var showScoreboardSheet by remember { mutableStateOf(false) }
    var showChatHistorySheet by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }

    BackHandler { showExitConfirm = true }

    val turn = state.turnState
    val isUrgent = turn.phase == GamePhase.DRAWING && turn.secondsRemaining in 1..10
    val pulseInfinite = rememberInfiniteTransition(label = "timer_pulse")
    val timerScale by pulseInfinite.animateFloat(
        initialValue = 1f,
        targetValue = if (isUrgent) 1.1f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(420),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "timer_scale",
    )

    GameBackground(drawableRes = R.drawable.bg_main_waves) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // TOP GAME HUD
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(2.dp, extra.inkBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    modifier = Modifier.scale(timerScale),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isUrgent) PopCoral else SplashOrange,
                                    contentColor = if (isUrgent) Color.White else InkOutline,
                                    border = BorderStroke(1.5.dp, extra.inkBorder),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Timer,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "${turn.secondsRemaining}s",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                            ),
                                        )
                                    }
                                }

                                Column {
                                    Text(
                                        text = "Round ${turn.currentRound}/${turn.totalRounds}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    val objectiveText = when {
                                        state.isYourTurnToDraw -> turn.secretWord.uppercase()
                                        turn.phase == GamePhase.CHOOSING_WORD -> "Picking word..."
                                        turn.phase == GamePhase.TURN_END -> turn.revealedWordOnEnd.uppercase()
                                        else -> turn.maskedWord
                                    }
                                    val wordLengthLabel = remember(
                                        turn.phase,
                                        turn.secretWord,
                                        turn.maskedWord,
                                        state.isYourTurnToDraw,
                                    ) {
                                        if (turn.phase != GamePhase.DRAWING) {
                                            ""
                                        } else if (state.isYourTurnToDraw && turn.secretWord.isNotBlank()) {
                                            val parts = turn.secretWord.trim()
                                                .split(Regex("\\s+"))
                                                .filter { it.isNotEmpty() }
                                            if (parts.isEmpty()) ""
                                            else if (parts.size == 1) "${parts[0].length} letters"
                                            else parts.joinToString("+") { it.length.toString() } + " letters"
                                        } else if (turn.maskedWord.isNotBlank()) {
                                            val segments = turn.maskedWord.trim()
                                                .split(Regex(" {3,}"))
                                                .map { seg -> seg.replace(" ", "").length }
                                                .filter { it > 0 }
                                            if (segments.isEmpty()) ""
                                            else if (segments.size == 1) "${segments[0]} letters"
                                            else segments.joinToString("+") + " letters"
                                        } else {
                                            ""
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = objectiveText.ifBlank { "_ _ _" },
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = if (state.isYourTurnToDraw) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (wordLengthLabel.isNotEmpty()) {
                                            RoleBadgePill(
                                                label = wordLengthLabel,
                                                bgColor = extra.badgeDrawingBg,
                                                fgColor = extra.badgeDrawingFg,
                                                modifier = Modifier.testTag("word_length_badge"),
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Surface(
                                    onClick = { showScoreboardSheet = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    border = BorderStroke(1.5.dp, extra.inkBorder),
                                    modifier = Modifier.testTag("scoreboard_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Groups,
                                            contentDescription = stringResource(R.string.cd_scoreboard),
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "${state.players.size}",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { showExitConfirm = true },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("leave_game_button"),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ExitToApp,
                                        contentDescription = stringResource(R.string.cd_leave_room),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (state.connectionStatus == ConnectionStatus.RECONNECTING) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = extra.badgeAdminBg,
                            contentColor = extra.badgeAdminFg,
                            border = BorderStroke(1.dp, extra.inkBorder),
                        ) {
                            Text(
                                text = "Connection hiccup — reconnecting automatically...",
                                style = MaterialTheme.typography.labelSmall,
                                color = extra.badgeAdminFg,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }

                    // CENTER DRAWING CANVAS
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        DrawingCanvasCard(
                            strokes = state.strokes,
                            canDraw = state.isYourTurnToDraw,
                            drawerName = turn.drawerName.ifBlank { "Artist" },
                            onDrawStart = onDrawStart,
                            onDrawMove = onDrawMove,
                            onDrawEnd = onDrawEnd,
                            modifier = Modifier.fillMaxSize(),
                        )

                        androidx.compose.animation.AnimatedVisibility(
                            visible = turn.phase == GamePhase.TURN_END,
                            enter = fadeIn() + scaleIn(),
                            exit = fadeOut(),
                            modifier = Modifier.align(Alignment.Center),
                        ) {
                            GameCard(
                                modifier = Modifier.padding(horizontal = 24.dp),
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                contentPadding = PaddingValues(18.dp),
                            ) {
                                Text(
                                    text = turn.lastRoundWinnerText.ifBlank { "Turn Over!" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "The word was ${turn.revealedWordOnEnd.uppercase()}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // DRAWING TOOLBAR
                    AnimatedVisibility(visible = state.isYourTurnToDraw) {
                        DrawingToolbar(
                            selectedColorArgb = state.selectedColorArgb,
                            brushSizeNorm = state.brushSizeNorm,
                            isEraser = state.isEraser,
                            onSelectColor = onSelectColor,
                            onSelectBrushSize = onSelectBrushSize,
                            onToggleEraser = onToggleEraser,
                            onUndo = onUndo,
                            onClear = onClearCanvas,
                        )
                    }

                    // COMPACT CHATBOX BELOW CANVAS (last 4 messages)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(2.dp, extra.inkBorder),
                    ) {
                        val recentMessages = state.chatMessages.takeLast(4)
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (recentMessages.isEmpty()) {
                                Text(
                                    text = "Guesses and chat will appear here...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                recentMessages.forEach { msg ->
                                    CompactChatLine(msg = msg)
                                }
                            }
                        }
                    }

                    // VERY BOTTOM INPUT BAR: [History] [Guess Input] [Paper Plane Send]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = { showChatHistorySheet = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(2.dp, extra.inkBorder),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("chat_history_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.History,
                                    contentDescription = stringResource(R.string.cd_chat_history),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = guessInput,
                            onValueChange = { guessInput = it },
                            placeholder = {
                                Text(
                                    if (state.isYourTurnToDraw) "Chat with players..."
                                    else if (state.you?.hasGuessed == true) "You guessed it! Chat..."
                                    else "Type your guess here..."
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = scribblesTextFieldColors(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                if (guessInput.isNotBlank()) {
                                    onSendGuessOrChat(guessInput)
                                    guessInput = ""
                                }
                            }),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("guess_input"),
                        )

                        Surface(
                            onClick = {
                                if (guessInput.isNotBlank()) {
                                    onSendGuessOrChat(guessInput)
                                    guessInput = ""
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = SplashOrange,
                            contentColor = InkOutline,
                            border = BorderStroke(2.dp, extra.inkBorder),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("send_guess_button"),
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

            ConfettiBurstOverlay(triggerNonce = state.celebrationNonce)
        }
    }

    // Word Choice Dialog (fixed 30s countdown, 3 words + Custom Word option)
    if (state.isYourTurnToPickWord && turn.wordChoices.isNotEmpty()) {
        var customWordMode by remember(turn.currentRound, turn.turnIndexInRound, turn.drawerId) {
            mutableStateOf(false)
        }
        var customWordInput by remember(turn.currentRound, turn.turnIndexInRound, turn.drawerId) {
            mutableStateOf("")
        }

        Dialog(onDismissRequest = {}) {
            GameCard(contentPadding = PaddingValues(20.dp)) {
                Text(
                    text = if (customWordMode) "Enter Custom Word" else "Pick a Word to Draw!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${turn.secondsRemaining}s to choose",
                    style = MaterialTheme.typography.labelMedium,
                    color = SplashOrange,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))

                if (!customWordMode) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        turn.wordChoices.take(3).forEachIndexed { idx, word ->
                            val btnColor = when (idx % 3) {
                                0 -> SplashOrange
                                1 -> PopTeal
                                else -> PopCoral
                            }
                            val txtColor = if (idx % 3 == 0) InkOutline else Color.White
                            val letterCount = word.count { it != ' ' }
                            ArcadeButton(
                                onClick = { onChooseWord(word) },
                                containerColor = btnColor,
                                contentColor = txtColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("word_choice_$idx"),
                            ) {
                                Text(
                                    text = "${word.uppercase()} ($letterCount)",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        ArcadeButton(
                            onClick = { customWordMode = true },
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_word_button"),
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = "CUSTOM WORD",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                } else {
                    val sanitizedCustom = customWordInput.replace(Regex("\\s+"), " ").trim()
                    val customLetters = sanitizedCustom.count { it != ' ' }
                    OutlinedTextField(
                        value = customWordInput,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isLetter() || it == ' ' }.take(20)
                            customWordInput = filtered
                        },
                        label = { Text("Your word or phrase") },
                        placeholder = { Text("e.g. Astronaut") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = scribblesTextFieldColors(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (sanitizedCustom.length >= 2) {
                                onChooseWord(sanitizedCustom)
                            }
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_word_input"),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "$customLetters letters",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ArcadeButton(
                            onClick = { customWordMode = false },
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cancel_custom_word_button"),
                        ) {
                            Text("BACK", style = MaterialTheme.typography.labelLarge)
                        }
                        ArcadeButton(
                            onClick = {
                                if (sanitizedCustom.length >= 2) {
                                    onChooseWord(sanitizedCustom)
                                }
                            },
                            enabled = sanitizedCustom.length >= 2,
                            containerColor = MintWin,
                            contentColor = Color.White,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("submit_custom_word_button"),
                        ) {
                            Text("DRAW THIS!", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    if (showExitConfirm) {
        Dialog(onDismissRequest = { showExitConfirm = false }) {
            GameCard(contentPadding = PaddingValues(20.dp)) {
                Text(
                    text = "Exit Match?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Are you sure you want to leave the ongoing game? You'll lose your current round progress.",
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
                        Text("EXIT", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    // Scoreboard Modal Bottom Sheet
    if (showScoreboardSheet) {
        ModalBottomSheet(
            onDismissRequest = { showScoreboardSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            ScoreboardSheetContent(
                players = state.players.sortedByDescending { it.score },
                yourPlayerId = state.yourPlayerId,
            )
        }
    }

    // Full Chat History Modal Bottom Sheet
    if (showChatHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showChatHistorySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = "Full Chat & Guess History",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.chatMessages, key = { it.id }) { msg ->
                        CompactChatLine(msg = msg, showAvatar = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactChatLine(
    msg: ChatMessage,
    showAvatar: Boolean = false,
) {
    val extra = LocalScribblesColors.current
    val (bg, fg) = when (msg.kind) {
        ChatMessageKind.CORRECT_GUESS -> extra.badgeGuessedBg to extra.badgeGuessedFg
        ChatMessageKind.CLOSE_GUESS -> extra.badgeAdminBg to extra.badgeAdminFg
        ChatMessageKind.SYSTEM -> extra.badgeDrawingBg to extra.badgeDrawingFg
        ChatMessageKind.CHAT -> Color.Transparent to MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showAvatar && msg.senderAvatar != null) {
            AvatarGraphic(avatar = msg.senderAvatar, size = 24.dp, borderWidth = 1.dp)
        }
        val lineText = when (msg.kind) {
            ChatMessageKind.CHAT -> "${msg.senderName}: ${msg.text}"
            else -> msg.text
        }
        Text(
            text = lineText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (msg.kind == ChatMessageKind.CORRECT_GUESS) FontWeight.Bold else FontWeight.Normal
            ),
            color = fg,
            maxLines = if (showAvatar) 3 else 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScoreboardSheetContent(
    players: List<Player>,
    yourPlayerId: String,
) {
    val extra = LocalScribblesColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Scoreboard & Players",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        players.forEachIndexed { index, player ->
            val isYou = player.id == yourPlayerId
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.5.dp, if (isYou) SplashOrange else extra.inkBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (index == 0) SplashOrange else MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "#${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (index == 0) InkOutline else MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        AvatarGraphic(avatar = player.avatar, size = 44.dp)

                        Column {
                            Text(
                                text = player.nickname,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(3.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (player.isAdmin) {
                                    RoleBadgePill("admin", extra.badgeAdminBg, extra.badgeAdminFg)
                                }
                                if (!player.isConnected) {
                                    RoleBadgePill("reconnecting", extra.badgeAdminBg, extra.badgeAdminFg)
                                }
                                if (player.isDrawing) {
                                    RoleBadgePill("drawing", extra.badgeDrawingBg, extra.badgeDrawingFg)
                                }
                                if (player.hasGuessed) {
                                    RoleBadgePill("guessed!", extra.badgeGuessedBg, extra.badgeGuessedFg)
                                }
                                if (isYou) {
                                    RoleBadgePill("you", extra.badgeYouBg, extra.badgeYouFg)
                                }
                            }
                        }
                    }

                    Text(
                        text = "${player.score} pts",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MintWin,
                    )
                }
            }
        }
    }
}
