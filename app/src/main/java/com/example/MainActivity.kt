package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppScreen
import com.example.ui.screens.GameOverScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InGameScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.theme.ScribblesTheme
import com.example.viewmodel.ScribblesViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: ScribblesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.handleIncomingDeepLink(intent?.data)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (state.isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (state.isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
            }

            LaunchedEffect(state.currentScreen) {
                if (state.currentScreen == AppScreen.LOBBY || state.currentScreen == AppScreen.IN_GAME) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            ScribblesTheme(darkTheme = state.isDarkTheme) {
                Crossfade(
                    targetState = state.currentScreen,
                    animationSpec = tween(260),
                    label = "scribbles_screen_transition",
                ) { screen ->
                    when (screen) {
                        AppScreen.HOME -> HomeScreen(
                            state = state,
                            onNicknameChange = viewModel::setNicknameDraft,
                            onSaveProfile = viewModel::updateProfile,
                            onRandomizeAvatar = viewModel::randomizeAvatar,
                            onCreateRoom = viewModel::createGameRoomDirectly,
                            onJoinRoomCode = viewModel::joinRoomByCode,
                            onRefreshRooms = viewModel::refreshRooms,
                            onToggleTheme = viewModel::toggleDarkTheme,
                            onToggleMute = viewModel::toggleMuted,
                            onCheckForUpdates = viewModel::checkForUpdates,
                            onDownloadUpdate = viewModel::downloadUpdate,
                            onInstallDownloadedApk = viewModel::installDownloadedApk,
                            onCancelUpdateDownload = viewModel::cancelUpdateDownload,
                            onDismissUpdateDialog = viewModel::dismissUpdateDialog,
                            onDismissError = viewModel::dismissError,
                        )
                        AppScreen.LOBBY -> LobbyScreen(
                            state = state,
                            onUpdateProfile = viewModel::updateProfile,
                            onUpdateConfig = viewModel::updateRoomConfig,
                            onSendChat = viewModel::sendChatOrGuess,
                            onStartGame = viewModel::startGame,
                            onLeaveRoom = viewModel::leaveRoom,
                        )
                        AppScreen.IN_GAME -> InGameScreen(
                            state = state,
                            onChooseWord = viewModel::chooseWord,
                            onDrawStart = viewModel::onDrawStart,
                            onDrawMove = viewModel::onDrawMove,
                            onDrawEnd = viewModel::onDrawEnd,
                            onSelectColor = viewModel::selectBrushColor,
                            onSelectBrushSize = viewModel::selectBrushSize,
                            onToggleEraser = viewModel::toggleEraser,
                            onUndo = viewModel::undoStroke,
                            onClearCanvas = viewModel::clearCanvas,
                            onSendGuessOrChat = viewModel::sendChatOrGuess,
                            onLeaveRoom = viewModel::leaveRoom,
                        )
                        AppScreen.GAME_OVER -> GameOverScreen(
                            state = state,
                            onPlayAgain = viewModel::playAgain,
                            onBackHome = viewModel::leaveRoom,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.handleIncomingDeepLink(intent.data)
    }

    override fun onPause() {
        super.onPause()
        viewModel.onAppPaused()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}
