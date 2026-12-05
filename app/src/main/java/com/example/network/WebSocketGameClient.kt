package com.example.network

import com.example.model.AvatarConfig
import com.example.model.ConnectionStatus
import com.example.model.DrawPoint
import com.example.model.DrawStroke
import com.example.model.RoomConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class WebSocketGameClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val okHttpClient = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var currentUrl: String = ""

    private val _status = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    private val _events = MutableSharedFlow<WsServerEvent>(extraBufferCapacity = 128)
    val events: SharedFlow<WsServerEvent> = _events.asSharedFlow()

    private val pendingMessages = mutableListOf<String>()

    fun connect(wsUrl: String, onConnected: (() -> Unit)? = null) {
        if (wsUrl.isBlank()) return
        if (currentUrl == wsUrl && _status.value == ConnectionStatus.CONNECTED && webSocket != null) {
            onConnected?.invoke()
            return
        }
        disconnect()
        currentUrl = wsUrl
        _status.value = ConnectionStatus.CONNECTING

        val request = Request.Builder().url(wsUrl).build()
        webSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _status.value = ConnectionStatus.CONNECTED
                synchronized(pendingMessages) {
                    pendingMessages.forEach { webSocket.send(it) }
                    pendingMessages.clear()
                }
                onConnected?.invoke()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val parsed = WebSocketProtocol.parseServerEvent(text)
                if (parsed != null) {
                    scope.launch {
                        _events.emit(parsed)
                    }
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                _status.value = ConnectionStatus.DISCONNECTED
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _status.value = ConnectionStatus.DISCONNECTED
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _status.value = ConnectionStatus.ERROR
                scope.launch {
                    _events.emit(
                        WsServerEvent.ErrorNotice(
                            t.localizedMessage ?: "WebSocket connection failed"
                        )
                    )
                }
            }
        })
    }

    fun disconnect() {
        runCatching { webSocket?.close(1000, "Client disconnected") }
        webSocket = null
        currentUrl = ""
        synchronized(pendingMessages) { pendingMessages.clear() }
        _status.value = ConnectionStatus.DISCONNECTED
    }

    private fun sendJson(obj: JSONObject) {
        val text = obj.toString()
        val ws = webSocket
        if (ws != null && _status.value == ConnectionStatus.CONNECTED) {
            ws.send(text)
        } else {
            synchronized(pendingMessages) {
                pendingMessages.add(text)
            }
        }
    }

    fun requestRooms() {
        sendJson(JSONObject().apply { put("type", "list_rooms") })
    }

    fun createRoom(nickname: String, avatar: AvatarConfig, roomName: String, config: RoomConfig) {
        sendJson(JSONObject().apply {
            put("type", "create_room")
            put("nickname", nickname)
            put("avatar", WebSocketProtocol.avatarToJson(avatar))
            put("roomName", roomName)
            put("config", WebSocketProtocol.configToJson(config))
        })
    }

    fun joinRoom(roomCode: String, nickname: String, avatar: AvatarConfig) {
        sendJson(JSONObject().apply {
            put("type", "join_room")
            put("roomCode", roomCode.trim().uppercase())
            put("nickname", nickname)
            put("avatar", WebSocketProtocol.avatarToJson(avatar))
        })
    }

    fun updateProfile(nickname: String, avatar: AvatarConfig) {
        sendJson(JSONObject().apply {
            put("type", "update_profile")
            put("nickname", nickname)
            put("avatar", WebSocketProtocol.avatarToJson(avatar))
        })
    }

    fun updateConfig(config: RoomConfig) {
        sendJson(JSONObject().apply {
            put("type", "update_config")
            put("config", WebSocketProtocol.configToJson(config))
        })
    }

    fun sendChatOrGuess(text: String) {
        sendJson(JSONObject().apply {
            put("type", "chat")
            put("text", text)
        })
    }

    fun startGame() {
        sendJson(JSONObject().apply { put("type", "start_game") })
    }

    fun playAgain() {
        sendJson(JSONObject().apply { put("type", "play_again") })
    }

    fun chooseWord(word: String) {
        sendJson(JSONObject().apply {
            put("type", "choose_word")
            put("word", word)
        })
    }

    fun sendStrokeStart(stroke: DrawStroke) {
        sendJson(JSONObject().apply {
            put("type", "stroke_start")
            put("stroke", WebSocketProtocol.strokeToJson(stroke))
        })
    }

    fun sendStrokeMove(strokeId: String, points: List<DrawPoint>) {
        if (points.isEmpty()) return
        sendJson(JSONObject().apply {
            put("type", "stroke_move")
            put("strokeId", strokeId)
            put("points", JSONArray().apply {
                points.forEach { pt ->
                    put(JSONObject().apply {
                        put("x", pt.x.toDouble())
                        put("y", pt.y.toDouble())
                    })
                }
            })
        })
    }

    fun sendStrokeEnd(strokeId: String) {
        sendJson(JSONObject().apply {
            put("type", "stroke_end")
            put("strokeId", strokeId)
        })
    }

    fun sendUndo() {
        sendJson(JSONObject().apply { put("type", "undo_stroke") })
    }

    fun sendClearCanvas() {
        sendJson(JSONObject().apply { put("type", "clear_canvas") })
    }

    fun leaveRoom() {
        sendJson(JSONObject().apply { put("type", "leave_room") })
    }
}
