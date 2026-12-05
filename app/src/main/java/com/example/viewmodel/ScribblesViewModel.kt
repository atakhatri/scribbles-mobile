package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.audio.SoundEffect
import com.example.audio.SoundManager
import com.example.audio.SoundTrack
import com.example.data.WordBank
import com.example.model.AppScreen
import com.example.model.AvatarConfig
import com.example.model.ChatMessage
import com.example.model.ChatMessageKind
import com.example.model.ConnectionStatus
import com.example.model.DrawPoint
import com.example.model.DrawStroke
import com.example.model.GamePhase
import com.example.model.Player
import com.example.model.RoomConfig
import com.example.model.RoomSummary
import com.example.model.ScribblesNames
import com.example.model.TurnState
import com.example.network.LocalWebSocketHost
import com.example.network.WebSocketGameClient
import com.example.network.WsServerEvent
import com.example.update.ApkDownloadState
import com.example.update.AppUpdater
import com.example.update.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class ScribblesUiState(
    val nickname: String = ScribblesNames.randomNickname(),
    val avatar: AvatarConfig = AvatarConfig.random(),
    val isDarkTheme: Boolean = false,
    val isMuted: Boolean = false,
    val activeWsUrl: String = "",
    val lanInviteWsUrl: String = "",
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val currentScreen: AppScreen = AppScreen.HOME,
    val activeRooms: List<RoomSummary> = emptyList(),
    val roomCode: String = "",
    val roomName: String = "",
    val yourPlayerId: String = "",
    val players: List<Player> = emptyList(),
    val roomConfig: RoomConfig = RoomConfig(),
    val turnState: TurnState = TurnState(),
    val strokes: List<DrawStroke> = emptyList(),
    val activeStroke: DrawStroke? = null,
    val selectedColorArgb: Long = 0xFF131722L,
    val brushSizeNorm: Float = 0.016f,
    val isEraser: Boolean = false,
    val chatMessages: List<ChatMessage> = emptyList(),
    val errorBanner: String? = null,
    val celebrationNonce: Int = 0,
    val updateCheckResult: UpdateCheckResult = UpdateCheckResult.Idle,
    val apkDownloadState: ApkDownloadState = ApkDownloadState.Idle,
) {
    val you: Player?
        get() = players.find { it.id == yourPlayerId }

    val isYouAdmin: Boolean
        get() = you?.isAdmin == true

    val isYourTurnToDraw: Boolean
        get() = turnState.phase == GamePhase.DRAWING && turnState.drawerId == yourPlayerId

    val isYourTurnToPickWord: Boolean
        get() = turnState.phase == GamePhase.CHOOSING_WORD && turnState.drawerId == yourPlayerId

    fun buildInviteLink(): String {
        val base = "scribbles://join/$roomCode"
        return if (activeWsUrl.startsWith("wss://")) {
            "$base?ws=${Uri.encode(activeWsUrl)}"
        } else if (lanInviteWsUrl.isNotBlank() && !lanInviteWsUrl.contains("127.0.0.1")) {
            "$base?ws=${Uri.encode(lanInviteWsUrl)}"
        } else {
            base
        }
    }
}

class ScribblesViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("scribbles_prefs", Context.MODE_PRIVATE)
    private val playerToken: String = prefs.getString("player_token", null)
        ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("player_token", it).apply()
        }

    private val soundManager = SoundManager(application)
    private var localHost: LocalWebSocketHost? = null
    private val wsClient = WebSocketGameClient()

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<ScribblesUiState> = _uiState.asStateFlow()

    private var currentLocalStrokeId: String? = null
    private val pendingMoveBuffer = mutableListOf<DrawPoint>()
    private var apkDownloadJob: Job? = null

    init {
        wsClient.setOnReconnected {
            val state = _uiState.value
            if (state.currentScreen != AppScreen.HOME && state.roomCode.isNotBlank()) {
                wsClient.reconnectRoom(
                    roomCode = state.roomCode,
                    nickname = state.nickname.trim().ifEmpty { "DoodleAce" },
                    avatar = state.avatar,
                    playerToken = playerToken,
                )
            } else {
                wsClient.requestRooms()
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            WordBank.refreshOnlineTrendsBlocking()
        }

        viewModelScope.launch(Dispatchers.IO) {
            val configuredRenderUrl = BuildConfig.SCRIBBLES_WS_URL.trim()
            val targetUrl = if (configuredRenderUrl.startsWith("ws://") || configuredRenderUrl.startsWith("wss://")) {
                configuredRenderUrl
            } else {
                val host = LocalWebSocketHost().also {
                    it.start()
                    localHost = it
                }
                _uiState.update { it.copy(lanInviteWsUrl = host.getLanWsUrl()) }
                host.getLocalWsUrl()
            }

            _uiState.update { it.copy(activeWsUrl = targetUrl) }
            wsClient.connect(targetUrl) {
                wsClient.requestRooms()
            }
        }

        viewModelScope.launch {
            wsClient.status.collect { status ->
                _uiState.update { it.copy(connectionStatus = status) }
            }
        }

        viewModelScope.launch {
            wsClient.events.collect { event ->
                handleServerEvent(event)
            }
        }

        soundManager.playTrack(SoundTrack.BGM_LOBBY)
    }

    private fun loadInitialState(): ScribblesUiState {
        val nick = ScribblesNames.randomNickname()
        val avatar = AvatarConfig.random()
        val dark = prefs.getBoolean("dark_theme", false)
        val muted = prefs.getBoolean("muted", false)
        soundManager.setMuted(muted)
        return ScribblesUiState(
            nickname = nick,
            avatar = avatar,
            isDarkTheme = dark,
            isMuted = muted,
            selectedColorArgb = 0xFF131722L,
        )
    }

    private fun saveProfilePrefs(nickname: String, avatar: AvatarConfig) {
        prefs.edit()
            .putString("nickname", nickname)
            .putInt("av_bg", avatar.bgIndex)
            .putInt("av_skin", avatar.skinIndex)
            .putInt("av_hair", avatar.hairIndex)
            .putInt("av_eyes", avatar.eyesIndex)
            .putInt("av_mouth", avatar.mouthIndex)
            .putInt("av_acc", avatar.accessoryIndex)
            .apply()
    }

    private fun handleServerEvent(event: WsServerEvent) {
        when (event) {
            is WsServerEvent.RoomListUpdated -> {
                _uiState.update { it.copy(activeRooms = event.rooms) }
            }
            is WsServerEvent.JoinedRoom -> {
                val alreadyInThisRoom = _uiState.value.currentScreen != AppScreen.HOME &&
                    _uiState.value.roomCode == event.roomCode
                if (!alreadyInThisRoom) {
                    soundManager.playEffect(SoundEffect.JOIN_ROOM)
                }
                val dest = screenForPhase(event.turnState.phase)
                updateBgmForScreen(dest)
                _uiState.update {
                    it.copy(
                        roomCode = event.roomCode,
                        roomName = event.roomName,
                        yourPlayerId = event.yourPlayerId,
                        roomConfig = event.config,
                        players = event.players,
                        turnState = event.turnState,
                        strokes = event.strokes,
                        activeStroke = null,
                        chatMessages = event.chatHistory,
                        currentScreen = dest,
                        errorBanner = null,
                    )
                }
            }
            is WsServerEvent.RoomSnapshot -> {
                val prevPhase = _uiState.value.turnState.phase
                val nextPhase = event.turnState.phase
                val dest = screenForPhase(nextPhase)
                if (dest != _uiState.value.currentScreen) {
                    updateBgmForScreen(dest)
                }
                if (prevPhase != GamePhase.DRAWING && nextPhase == GamePhase.DRAWING) {
                    soundManager.playEffect(SoundEffect.ROUND_START)
                } else if (prevPhase != GamePhase.TURN_END && nextPhase == GamePhase.TURN_END) {
                    soundManager.playEffect(SoundEffect.TURN_END)
                } else if (prevPhase != GamePhase.GAME_OVER && nextPhase == GamePhase.GAME_OVER) {
                    soundManager.playEffect(SoundEffect.GAME_OVER)
                }

                val bumpCelebration = prevPhase != GamePhase.GAME_OVER && nextPhase == GamePhase.GAME_OVER
                _uiState.update {
                    it.copy(
                        roomCode = event.roomCode,
                        roomName = event.roomName,
                        roomConfig = event.config,
                        players = event.players,
                        turnState = event.turnState,
                        currentScreen = dest,
                        celebrationNonce = if (bumpCelebration) it.celebrationNonce + 1 else it.celebrationNonce,
                    )
                }
            }
            is WsServerEvent.StrokeStarted -> {
                _uiState.update { state ->
                    if (state.strokes.any { it.id == event.stroke.id }) state
                    else state.copy(strokes = state.strokes + event.stroke)
                }
            }
            is WsServerEvent.StrokeMoved -> {
                _uiState.update { state ->
                    val updated = state.strokes.map { s ->
                        if (s.id == event.strokeId) s.copy(points = s.points + event.points) else s
                    }
                    state.copy(strokes = updated)
                }
            }
            is WsServerEvent.StrokeEnded -> Unit
            is WsServerEvent.StrokeUndone -> {
                _uiState.update { state ->
                    state.copy(strokes = state.strokes.filterNot { it.id == event.strokeId })
                }
            }
            is WsServerEvent.CanvasCleared -> {
                _uiState.update { it.copy(strokes = emptyList(), activeStroke = null) }
            }
            is WsServerEvent.ChatReceived -> {
                val msg = event.message
                var bumpCelebration = false
                when (msg.kind) {
                    ChatMessageKind.CORRECT_GUESS -> {
                        soundManager.playEffect(SoundEffect.CORRECT_GUESS)
                        bumpCelebration = true
                    }
                    ChatMessageKind.CLOSE_GUESS -> soundManager.playEffect(SoundEffect.CLOSE_GUESS)
                    ChatMessageKind.CHAT -> {
                        if (msg.senderId != _uiState.value.yourPlayerId) {
                            soundManager.playEffect(SoundEffect.CHAT_PING, 0.55f)
                        }
                    }
                    ChatMessageKind.SYSTEM -> Unit
                }
                _uiState.update { state ->
                    state.copy(
                        chatMessages = (state.chatMessages + msg).takeLast(120),
                        celebrationNonce = if (bumpCelebration) state.celebrationNonce + 1 else state.celebrationNonce,
                    )
                }
            }
            is WsServerEvent.TimerTicked -> {
                if (_uiState.value.turnState.phase == GamePhase.DRAWING &&
                    event.secondsRemaining in 1..10
                ) {
                    soundManager.playEffect(SoundEffect.TIMER_TICK, 0.5f)
                }
                _uiState.update { state ->
                    state.copy(
                        turnState = state.turnState.copy(
                            secondsRemaining = event.secondsRemaining,
                            maskedWord = event.maskedWord.ifEmpty { state.turnState.maskedWord },
                        )
                    )
                }
            }
            is WsServerEvent.ErrorNotice -> {
                _uiState.update { it.copy(errorBanner = event.message) }
            }
        }
    }

    private fun screenForPhase(phase: GamePhase): AppScreen = when (phase) {
        GamePhase.LOBBY -> AppScreen.LOBBY
        GamePhase.CHOOSING_WORD, GamePhase.DRAWING, GamePhase.TURN_END -> AppScreen.IN_GAME
        GamePhase.GAME_OVER -> AppScreen.GAME_OVER
    }

    private fun updateBgmForScreen(screen: AppScreen) {
        when (screen) {
            AppScreen.HOME, AppScreen.LOBBY -> soundManager.playTrack(SoundTrack.BGM_LOBBY)
            AppScreen.IN_GAME -> soundManager.playTrack(SoundTrack.BGM_GAMEPLAY)
            AppScreen.GAME_OVER -> soundManager.playTrack(SoundTrack.BGM_VICTORY)
        }
    }

    fun updateProfile(nickname: String, avatar: AvatarConfig) {
        val cleanNick = nickname.trim().take(18).ifEmpty { ScribblesNames.randomNickname() }
        saveProfilePrefs(cleanNick, avatar)
        _uiState.update { it.copy(nickname = cleanNick, avatar = avatar) }
        if (_uiState.value.currentScreen != AppScreen.HOME) {
            wsClient.updateProfile(cleanNick, avatar)
        }
        soundManager.playEffect(SoundEffect.CLICK)
    }

    fun setNicknameDraft(nickname: String) {
        val clean = nickname.take(18)
        _uiState.update { it.copy(nickname = clean) }
        if (clean.isNotBlank()) {
            saveProfilePrefs(clean, _uiState.value.avatar)
        }
    }

    fun randomizeAvatar() {
        soundManager.playEffect(SoundEffect.CLICK)
        val next = AvatarConfig.random()
        _uiState.update { it.copy(avatar = next) }
        saveProfilePrefs(_uiState.value.nickname.ifBlank { ScribblesNames.randomNickname() }, next)
    }

    fun toggleDarkTheme() {
        soundManager.playEffect(SoundEffect.CLICK)
        val next = !_uiState.value.isDarkTheme
        prefs.edit().putBoolean("dark_theme", next).apply()
        _uiState.update { it.copy(isDarkTheme = next) }
    }

    fun toggleMuted() {
        val next = !_uiState.value.isMuted
        prefs.edit().putBoolean("muted", next).apply()
        soundManager.setMuted(next)
        _uiState.update { it.copy(isMuted = next) }
        if (!next) soundManager.playEffect(SoundEffect.CLICK)
    }

    fun checkForUpdates() {
        soundManager.playEffect(SoundEffect.CLICK)
        _uiState.update {
            it.copy(
                updateCheckResult = UpdateCheckResult.Checking,
                apkDownloadState = ApkDownloadState.Idle,
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val result = AppUpdater.checkForUpdateBlocking()
            _uiState.update { it.copy(updateCheckResult = result) }
        }
    }

    fun downloadUpdate(info: UpdateCheckResult.UpdateAvailable) {
        soundManager.playEffect(SoundEffect.CLICK)
        if (!info.isDirectApk) {
            AppUpdater.openReleasePage(getApplication(), info.apkUrl)
            return
        }
        apkDownloadJob?.cancel()
        _uiState.update {
            it.copy(
                apkDownloadState = ApkDownloadState.Downloading(
                    versionName = info.versionName,
                    progress = 0f,
                    downloadedBytes = 0L,
                    totalBytes = -1L,
                )
            )
        }
        apkDownloadJob = viewModelScope.launch(Dispatchers.IO) {
            val finalState = AppUpdater.downloadApkToCache(getApplication(), info) { progressState ->
                _uiState.update { it.copy(apkDownloadState = progressState) }
            }
            _uiState.update { it.copy(apkDownloadState = finalState) }
            if (finalState is ApkDownloadState.ReadyToInstall && !finalState.needsUnknownSourcesPermission) {
                withContext(Dispatchers.Main) {
                    AppUpdater.launchApkInstall(getApplication(), finalState.apkFile)
                }
            }
        }
    }

    fun installDownloadedApk() {
        soundManager.playEffect(SoundEffect.CLICK)
        val ready = _uiState.value.apkDownloadState as? ApkDownloadState.ReadyToInstall ?: return
        val needsPerm = !AppUpdater.canInstallPackages(getApplication())
        _uiState.update {
            it.copy(apkDownloadState = ready.copy(needsUnknownSourcesPermission = needsPerm))
        }
        AppUpdater.launchApkInstall(getApplication(), ready.apkFile)
    }

    fun cancelUpdateDownload() {
        soundManager.playEffect(SoundEffect.CLICK)
        apkDownloadJob?.cancel()
        apkDownloadJob = null
        _uiState.update { it.copy(apkDownloadState = ApkDownloadState.Idle) }
    }

    fun dismissUpdateDialog() {
        apkDownloadJob?.cancel()
        apkDownloadJob = null
        _uiState.update {
            it.copy(
                updateCheckResult = UpdateCheckResult.Idle,
                apkDownloadState = ApkDownloadState.Idle,
            )
        }
    }

    fun refreshRooms() {
        soundManager.playEffect(SoundEffect.CLICK)
        val url = _uiState.value.activeWsUrl
        if (url.isNotBlank() && _uiState.value.connectionStatus != ConnectionStatus.CONNECTED) {
            wsClient.connect(url) { wsClient.requestRooms() }
        } else {
            wsClient.requestRooms()
        }
    }

    fun createGameRoomDirectly() {
        soundManager.playEffect(SoundEffect.CLICK)
        val nick = _uiState.value.nickname.trim().ifEmpty { "DoodleAce" }
        saveProfilePrefs(nick, _uiState.value.avatar)
        val roomName = "$nick's Room"
        val url = _uiState.value.activeWsUrl
        wsClient.connect(url) {
            wsClient.createRoom(nick, _uiState.value.avatar, roomName, _uiState.value.roomConfig, playerToken)
        }
    }

    fun joinRoomByCode(rawInput: String) {
        soundManager.playEffect(SoundEffect.CLICK)
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(errorBanner = "Enter a room code or invite link first.") }
            return
        }
        val (code, overrideWs) = parseRoomCodeOrInvite(trimmed)
        if (code.isEmpty()) {
            _uiState.update { it.copy(errorBanner = "Invalid room code or invite link.") }
            return
        }
        val nick = _uiState.value.nickname.trim().ifEmpty { "DoodleAce" }
        saveProfilePrefs(nick, _uiState.value.avatar)
        val targetWs = overrideWs ?: _uiState.value.activeWsUrl
        wsClient.connect(targetWs) {
            wsClient.joinRoom(code, nick, _uiState.value.avatar, playerToken)
        }
    }

    fun handleIncomingDeepLink(uri: Uri?) {
        if (uri == null) return
        if (uri.scheme == "scribbles" && uri.host == "join") {
            val code = uri.pathSegments.firstOrNull()?.uppercase().orEmpty()
            val wsParam = uri.getQueryParameter("ws")
            if (code.isNotEmpty()) {
                val nick = _uiState.value.nickname.trim().ifEmpty { "DoodleAce" }
                val targetWs = wsParam?.takeIf { it.startsWith("ws") } ?: _uiState.value.activeWsUrl
                wsClient.connect(targetWs) {
                    wsClient.joinRoom(code, nick, _uiState.value.avatar, playerToken)
                }
            }
        }
    }

    private fun parseRoomCodeOrInvite(input: String): Pair<String, String?> {
        if (input.startsWith("scribbles://", ignoreCase = true)) {
            val uri = runCatching { Uri.parse(input) }.getOrNull() ?: return "" to null
            val code = uri.pathSegments.firstOrNull()?.uppercase().orEmpty()
            val ws = uri.getQueryParameter("ws")
            return code to ws
        }
        return input.uppercase() to null
    }

    fun updateRoomConfig(config: RoomConfig) {
        soundManager.playEffect(SoundEffect.CLICK)
        val clamped = config.copy(
            totalRounds = config.totalRounds.coerceIn(
                RoomConfig.MIN_ROUNDS,
                RoomConfig.MAX_ROUNDS,
            ),
            turnDurationSec = config.turnDurationSec.coerceIn(
                RoomConfig.MIN_TURN_SECONDS,
                RoomConfig.MAX_TURN_SECONDS,
            ),
        )
        _uiState.update { it.copy(roomConfig = clamped) }
        wsClient.updateConfig(clamped)
    }

    fun sendChatOrGuess(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        wsClient.sendChatOrGuess(trimmed)
    }

    fun startGame() {
        soundManager.playEffect(SoundEffect.CLICK)
        wsClient.startGame()
    }

    fun playAgain() {
        soundManager.playEffect(SoundEffect.CLICK)
        wsClient.playAgain()
    }

    fun chooseWord(word: String) {
        soundManager.playEffect(SoundEffect.CLICK)
        wsClient.chooseWord(word)
    }

    fun selectBrushColor(colorArgb: Long) {
        soundManager.playEffect(SoundEffect.CLICK, 0.4f)
        _uiState.update { it.copy(selectedColorArgb = colorArgb, isEraser = false) }
    }

    fun selectBrushSize(sizeNorm: Float) {
        soundManager.playEffect(SoundEffect.CLICK, 0.4f)
        _uiState.update { it.copy(brushSizeNorm = sizeNorm) }
    }

    fun toggleEraser() {
        soundManager.playEffect(SoundEffect.CLICK, 0.4f)
        _uiState.update { it.copy(isEraser = !it.isEraser) }
    }

    fun onDrawStart(point: DrawPoint) {
        if (!_uiState.value.isYourTurnToDraw) return
        val id = UUID.randomUUID().toString()
        currentLocalStrokeId = id
        pendingMoveBuffer.clear()
        val stroke = DrawStroke(
            id = id,
            colorArgb = if (_uiState.value.isEraser) 0xFFFFFFFFL else _uiState.value.selectedColorArgb,
            strokeWidthNorm = if (_uiState.value.isEraser) _uiState.value.brushSizeNorm * 1.8f else _uiState.value.brushSizeNorm,
            isEraser = _uiState.value.isEraser,
            points = listOf(point),
        )
        _uiState.update { it.copy(strokes = it.strokes + stroke) }
        wsClient.sendStrokeStart(stroke)
    }

    fun onDrawMove(point: DrawPoint) {
        val id = currentLocalStrokeId ?: return
        if (!_uiState.value.isYourTurnToDraw) return
        pendingMoveBuffer.add(point)
        _uiState.update { state ->
            val updated = state.strokes.map { s ->
                if (s.id == id) s.copy(points = s.points + point) else s
            }
            state.copy(strokes = updated)
        }
        if (pendingMoveBuffer.size >= 3) {
            wsClient.sendStrokeMove(id, pendingMoveBuffer.toList())
            pendingMoveBuffer.clear()
        }
    }

    fun onDrawEnd() {
        val id = currentLocalStrokeId ?: return
        if (pendingMoveBuffer.isNotEmpty()) {
            wsClient.sendStrokeMove(id, pendingMoveBuffer.toList())
            pendingMoveBuffer.clear()
        }
        wsClient.sendStrokeEnd(id)
        currentLocalStrokeId = null
    }

    fun undoStroke() {
        if (!_uiState.value.isYourTurnToDraw) return
        soundManager.playEffect(SoundEffect.CLICK, 0.5f)
        wsClient.sendUndo()
    }

    fun clearCanvas() {
        if (!_uiState.value.isYourTurnToDraw) return
        soundManager.playEffect(SoundEffect.CLICK, 0.5f)
        wsClient.sendClearCanvas()
    }

    fun leaveRoom() {
        soundManager.playEffect(SoundEffect.CLICK)
        wsClient.leaveRoom()
        updateBgmForScreen(AppScreen.HOME)
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.HOME,
                roomCode = "",
                roomName = "",
                players = emptyList(),
                strokes = emptyList(),
                chatMessages = emptyList(),
                turnState = TurnState(),
            )
        }
        wsClient.requestRooms()
    }

    fun dismissError() {
        _uiState.update { it.copy(errorBanner = null) }
    }

    fun onAppPaused() {
        soundManager.pauseTrack()
    }

    fun onAppResumed() {
        soundManager.resumeTrack()
        val ready = _uiState.value.apkDownloadState as? ApkDownloadState.ReadyToInstall
        if (ready != null && ready.needsUnknownSourcesPermission && AppUpdater.canInstallPackages(getApplication())) {
            _uiState.update {
                it.copy(apkDownloadState = ready.copy(needsUnknownSourcesPermission = false))
            }
            AppUpdater.launchApkInstall(getApplication(), ready.apkFile)
        }
        wsClient.ensureConnected {
            val state = _uiState.value
            if (state.currentScreen != AppScreen.HOME && state.roomCode.isNotBlank()) {
                wsClient.reconnectRoom(
                    roomCode = state.roomCode,
                    nickname = state.nickname.trim().ifEmpty { "DoodleAce" },
                    avatar = state.avatar,
                    playerToken = playerToken,
                )
            } else {
                wsClient.requestRooms()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        wsClient.disconnect()
        localHost?.stop()
        soundManager.release()
    }
}
