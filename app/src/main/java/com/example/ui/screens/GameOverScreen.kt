package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Player
import com.example.ui.components.ArcadeButton
import com.example.ui.components.AvatarGraphic
import com.example.ui.components.ConfettiBurstOverlay
import com.example.ui.components.GameBackground
import com.example.ui.components.GameCard
import com.example.ui.components.RoleBadgePill
import com.example.ui.theme.InkOutline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalScribblesColors
import com.example.ui.theme.MintWin
import com.example.ui.theme.PopTeal
import com.example.ui.theme.SplashOrange
import com.example.ui.theme.SunnyYellow
import com.example.viewmodel.ScribblesUiState

@Composable
fun GameOverScreen(
    state: ScribblesUiState,
    onPlayAgain: () -> Unit,
    onBackHome: () -> Unit,
) {
    BackHandler { onBackHome() }

    val sortedPlayers = state.players.sortedByDescending { it.score }
    val winner = sortedPlayers.firstOrNull()
    val extra = LocalScribblesColors.current

    GameBackground(
        drawableRes = R.drawable.bg_game_over_sunburst,
        scrimAlphaLight = 0.30f,
        scrimAlphaDark = 0.78f,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SplashOrange,
                        contentColor = InkOutline,
                        border = BorderStroke(2.5.dp, extra.inkBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = InkOutline,
                            )
                            Text(
                                text = "GAME OVER!",
                                style = MaterialTheme.typography.headlineMedium,
                                color = InkOutline,
                            )
                        }
                    }

                    if (winner != null) {
                        GameCard(contentPadding = PaddingValues(18.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "CHAMPION",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SplashOrange,
                                )
                                Spacer(Modifier.height(8.dp))
                                AvatarGraphic(avatar = winner.avatar, size = 96.dp, borderWidth = 3.dp)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = winner.nickname,
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = "${winner.score} pts",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                    ),
                                    color = MintWin,
                                )
                            }
                        }
                    }

                    if (sortedPlayers.size >= 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            sortedPlayers.getOrNull(1)?.let { second ->
                                PodiumCard(
                                    rank = 2,
                                    player = second,
                                    accent = Color(0xFFCBD5E1),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            sortedPlayers.getOrNull(0)?.let { first ->
                                PodiumCard(
                                    rank = 1,
                                    player = first,
                                    accent = SunnyYellow,
                                    modifier = Modifier.weight(1.1f),
                                )
                            }
                            sortedPlayers.getOrNull(2)?.let { third ->
                                PodiumCard(
                                    rank = 3,
                                    player = third,
                                    accent = Color(0xFFF59E0B),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    GameCard(contentPadding = PaddingValues(14.dp)) {
                        Text(
                            text = "Final Standings",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            sortedPlayers.forEachIndexed { idx, p ->
                                val isYou = p.id == state.yourPlayerId
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    border = BorderStroke(1.5.dp, if (isYou) SplashOrange else extra.inkBorder),
                                    modifier = Modifier.fillMaxWidth(),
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
                                            Text(
                                                text = "#${idx + 1}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            AvatarGraphic(avatar = p.avatar, size = 38.dp)
                                            Column {
                                                Text(
                                                    text = p.nickname,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    if (p.isAdmin) RoleBadgePill("admin", extra.badgeAdminBg, extra.badgeAdminFg)
                                                    if (isYou) RoleBadgePill("you", extra.badgeYouBg, extra.badgeYouFg)
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${p.score} pts",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                            ),
                                            color = MintWin,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ArcadeButton(
                            onClick = onBackHome,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("game_over_home_button"),
                        ) {
                            Icon(Icons.Filled.Home, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Home", style = MaterialTheme.typography.labelLarge)
                        }

                        ArcadeButton(
                            onClick = onPlayAgain,
                            containerColor = PopTeal,
                            contentColor = Color.White,
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("play_again_button"),
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Play Again", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            ConfettiBurstOverlay(triggerNonce = state.celebrationNonce)
        }
    }
}

@Composable
private fun PodiumCard(
    rank: Int,
    player: Player,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val extra = LocalScribblesColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(2.dp, extra.inkBorder),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = accent,
                contentColor = InkOutline,
                border = BorderStroke(1.5.dp, extra.inkBorder),
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkOutline,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            AvatarGraphic(avatar = player.avatar, size = if (rank == 1) 56.dp else 44.dp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = player.nickname,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${player.score}",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                ),
                color = MintWin,
            )
        }
    }
}
