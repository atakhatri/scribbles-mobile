package com.example.network

import android.util.Base64
import com.example.data.WordBank
import com.example.model.ChatMessage
import com.example.model.ChatMessageKind
import com.example.model.DrawPoint
import com.example.model.DrawStroke
import com.example.model.GamePhase
import com.example.model.Player
import com.example.model.RoomConfig
import com.example.model.TurnState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Embedded RFC-6455 WebSocket game host fallback for local/LAN testing
 * when no external Render SCRIBBLES_WS_URL is configured yet.
 */
class LocalWebSocketHost {

    companion object {
        private const val RECONNECT_GRACE_MS = 45_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var running = false

    var boundPort: Int = 8765
        private set

    private val clients = ConcurrentHashMap<String, ClientConnection>()
    private val rooms = ConcurrentHashMap<String, HostedRoom>()

    private inner class ClientConnection(
        val id: String,
        val socket: Socket,
        val output: OutputStream,
        var roomCode: String? = null,
        var playerToken: String = id,
        var playerId: String = id,
    ) {
        fun send(json: JSONObject) {
            sendTextFrame(json.toString())
        }

        private fun sendTextFrame(text: String) {
            val payload = text.toByteArray(Charsets.UTF_8)
            val header = ByteArrayOutputStream()
            header.write(0x81)
            when {
                payload.size <= 125 -> header.write(payload.size)
                payload.size <= 65535 -> {
                    header.write(126)
                    header.write((payload.size ushr 8) and 0xFF)
                    header.write(payload.size and 0xFF)
                }
                else -> {
                    header.write(127)
                    val len = payload.size.toLong()
                    for (shift in 56 downTo 0 step 8) {
                        header.write(((len ushr shift) and 0xFF).toInt())
                    }
                }
            }
            val frame = header.toByteArray()
            synchronized(output) {
                runCatching {
                    output.write(frame)
                    output.write(payload)
                    output.flush()
                }
            }
        }

        fun sendPong(payload: ByteArray) {
            synchronized(output) {
                runCatching {
                    output.write(0x8A)
                    output.write(payload.size.coerceAtMost(125))
                    if (payload.isNotEmpty()) output.write(payload, 0, payload.size.coerceAtMost(125))
                    output.flush()
                }
            }
        }
    }

    private inner class HostedRoom(
        val code: String,
        var name: String,
        var config: RoomConfig = RoomConfig(),
    ) {
        val lock = Any()
        val players = mutableListOf<Player>()
        val playerTokens = mutableMapOf<String, String>() // token -> playerId
        val disconnectTimers = ConcurrentHashMap<String, Job>() // token -> grace timeout job
        val strokes = mutableListOf<DrawStroke>()
        val chatHistory = mutableListOf<ChatMessage>()
        val usedWords = mutableSetOf<String>()
        var turnState = TurnState()
        var turnJob: Job? = null
        var revealedIndices = mutableSetOf<Int>()
        var turnDrawerOrder = mutableListOf<String>()
    }

    fun start(): Int {
        if (running && serverSocket != null) return boundPort
        val ss = runCatching { ServerSocket(8765) }
            .getOrElse { ServerSocket(0) }
        serverSocket = ss
        boundPort = ss.localPort
        running = true

        scope.launch {
            WordBank.refreshOnlineTrendsBlocking()
        }

        acceptJob = scope.launch {
            while (running && !ss.isClosed) {
                val socket = runCatching { ss.accept() }.getOrNull() ?: break
                scope.launch { handleSocket(socket) }
            }
        }
        return boundPort
    }

    fun stop() {
        running = false
        acceptJob?.cancel()
        rooms.values.forEach { r ->
            r.turnJob?.cancel()
            r.disconnectTimers.values.forEach { it.cancel() }
        }
        clients.values.forEach { runCatching { it.socket.close() } }
        clients.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    fun getLocalWsUrl(): String = "ws://127.0.0.1:$boundPort"

    fun getLanWsUrl(): String {
        val lanIp = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                ?.hostAddress
        }.getOrNull()
        return if (lanIp != null) "ws://$lanIp:$boundPort" else getLocalWsUrl()
    }

    private fun handleSocket(socket: Socket) {
        val clientId = UUID.randomUUID().toString()
        runCatching {
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
            val output = socket.getOutputStream()

            val headers = mutableListOf<String>()
            while (true) {
                val line = readHttpLine(input) ?: return
                if (line.isEmpty()) break
                headers.add(line)
            }

            val wsKey = headers.firstOrNull { it.startsWith("Sec-WebSocket-Key:", ignoreCase = true) }
                ?.substringAfter(":")?.trim() ?: return

            val acceptDigest = MessageDigest.getInstance("SHA-1")
                .digest((wsKey + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray(Charsets.UTF_8))
            val acceptKey = Base64.encodeToString(acceptDigest, Base64.NO_WRAP)

            val response = buildString {
                append("HTTP/1.1 101 Switching Protocols\r\n")
                append("Upgrade: websocket\r\n")
                append("Connection: Upgrade\r\n")
                append("Sec-WebSocket-Accept: $acceptKey\r\n\r\n")
            }
            output.write(response.toByteArray(Charsets.UTF_8))
            output.flush()

            val conn = ClientConnection(clientId, socket, output)
            clients[clientId] = conn
            sendRoomList(conn)

            while (running && !socket.isClosed) {
                val b0 = try {
                    input.readUnsignedByte()
                } catch (_: EOFException) {
                    break
                }
                val b1 = input.readUnsignedByte()
                val opcode = b0 and 0x0F
                val masked = (b1 and 0x80) != 0
                var len = (b1 and 0x7F).toLong()
                if (len == 126L) {
                    len = input.readUnsignedShort().toLong()
                } else if (len == 127L) {
                    len = input.readLong()
                }
                val maskKey = if (masked) ByteArray(4).also { input.readFully(it) } else null
                val payload = ByteArray(len.toInt())
                input.readFully(payload)
                if (maskKey != null) {
                    for (i in payload.indices) {
                        payload[i] = (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
                    }
                }

                when (opcode) {
                    0x8 -> break
                    0x9 -> conn.sendPong(payload)
                    0x1 -> handleClientMessage(conn, String(payload, Charsets.UTF_8))
                }
            }
        }
        clients.remove(clientId)?.let { conn ->
            handleSocketDisconnect(conn)
        }
        runCatching { socket.close() }
    }

    private fun readHttpLine(input: DataInputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val ch = try {
                input.readUnsignedByte()
            } catch (_: EOFException) {
                return if (sb.isEmpty()) null else sb.toString()
            }
            if (ch == '\n'.code) break
            if (ch != '\r'.code) sb.append(ch.toChar())
        }
        return sb.toString()
    }

    private fun handleClientMessage(conn: ClientConnection, raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (json.optString("type")) {
            "list_rooms" -> sendRoomList(conn)
            "create_room" -> {
                conn.roomCode?.let { prev -> leaveRoomImmediate(conn.playerId, prev) }
                val token = json.optString("playerToken").trim().ifEmpty { conn.id }
                conn.playerToken = token
                conn.playerId = conn.id
                val nickname = json.optString("nickname", "Player").trim().take(18).ifEmpty { "Player" }
                val avatar = WebSocketProtocol.avatarFromJson(json.optJSONObject("avatar"))
                val roomName = "$nickname's Room"
                val parsedCfg = WebSocketProtocol.configFromJson(json.optJSONObject("config"))
                val config = parsedCfg.copy(
                    totalRounds = parsedCfg.totalRounds.coerceIn(
                        RoomConfig.MIN_ROUNDS,
                        RoomConfig.MAX_ROUNDS,
                    ),
                    turnDurationSec = parsedCfg.turnDurationSec.coerceIn(
                        RoomConfig.MIN_TURN_SECONDS,
                        RoomConfig.MAX_TURN_SECONDS,
                    ),
                )
                val code = generateRoomCode()
                val room = HostedRoom(code, roomName, config)

                room.players.add(
                    Player(
                        id = conn.playerId,
                        nickname = nickname,
                        avatar = avatar,
                        score = 0,
                        isAdmin = true,
                        isReady = true,
                        isConnected = true,
                    )
                )
                room.playerTokens[token] = conn.playerId
                room.chatHistory.add(
                    ChatMessage(
                        senderId = "system",
                        senderName = "Scribbles",
                        text = "$nickname created room $code! Invite friends with the code.",
                        kind = ChatMessageKind.SYSTEM,
                    )
                )
                rooms[code] = room
                conn.roomCode = code
                sendJoinedRoom(conn, room)
                broadcastRoomList()
            }
            "join_room", "reconnect_room" -> {
                val code = json.optString("roomCode").trim().uppercase()
                val room = rooms[code]
                if (room == null) {
                    conn.send(JSONObject().apply {
                        put("type", "error")
                        put("message", "Room $code was not found.")
                    })
                    return
                }
                val token = json.optString("playerToken").trim().ifEmpty { conn.id }
                conn.playerToken = token
                val nickname = json.optString("nickname", "Player").trim().take(18).ifEmpty { "Player" }
                val avatar = WebSocketProtocol.avatarFromJson(json.optJSONObject("avatar"))

                synchronized(room.lock) {
                    val matchedPlayerId = room.playerTokens[token]
                    val existingIdx = room.players.indexOfFirst {
                        it.id == matchedPlayerId || it.id == conn.playerId
                    }

                    if (existingIdx < 0 && room.players.size >= RoomConfig.MAX_PLAYERS) {
                        conn.send(JSONObject().apply {
                            put("type", "error")
                            put("message", "Room $code is full (max ${RoomConfig.MAX_PLAYERS} players).")
                        })
                        return
                    }

                    if (conn.roomCode != null && conn.roomCode != code) {
                        leaveRoomImmediate(conn.playerId, conn.roomCode!!)
                    }

                    if (existingIdx >= 0) {
                        room.disconnectTimers.remove(token)?.cancel()
                        val existing = room.players[existingIdx]
                        room.players[existingIdx] = existing.copy(
                            nickname = nickname,
                            avatar = avatar,
                            isConnected = true,
                        )
                        conn.playerId = existing.id
                        room.playerTokens[token] = existing.id
                        conn.roomCode = code
                        sendJoinedRoom(conn, room)
                        broadcastRoomSnapshot(room)
                    } else {
                        conn.playerId = conn.id
                        val becomeAdmin = room.players.isEmpty()
                        room.players.add(
                            Player(
                                id = conn.playerId,
                                nickname = nickname,
                                avatar = avatar,
                                score = 0,
                                isAdmin = becomeAdmin,
                                isReady = true,
                                isConnected = true,
                            )
                        )
                        if (becomeAdmin) {
                            room.name = "$nickname's Room"
                        }
                        room.playerTokens[token] = conn.playerId
                        conn.roomCode = code
                        val joinMsg = ChatMessage(
                            senderId = "system",
                            senderName = "Scribbles",
                            text = "$nickname joined the room!",
                            kind = ChatMessageKind.SYSTEM,
                        )
                        room.chatHistory.add(joinMsg)
                        sendJoinedRoom(conn, room)
                        broadcastToRoom(room, JSONObject().apply {
                            put("type", "chat_message")
                            put("message", WebSocketProtocol.chatToJson(joinMsg))
                        }, excludePlayerId = conn.playerId)
                        broadcastRoomSnapshot(room)
                        broadcastRoomList()
                    }
                }
            }
            "update_profile" -> {
                val room = conn.roomCode?.let { rooms[it] } ?: return
                val nickname = json.optString("nickname", "Player").trim().take(18).ifEmpty { "Player" }
                val avatar = WebSocketProtocol.avatarFromJson(json.optJSONObject("avatar"))
                synchronized(room.lock) {
                    val idx = room.players.indexOfFirst { it.id == conn.playerId }
                    if (idx >= 0) {
                        val updated = room.players[idx].copy(nickname = nickname, avatar = avatar)
                        room.players[idx] = updated
                        if (updated.isAdmin) {
                            room.name = "$nickname's Room"
                            broadcastRoomList()
                        }
                        broadcastRoomSnapshot(room)
                    }
                }
            }
            "update_config" -> {
                val room = conn.roomCode?.let { rooms[it] } ?: return
                val parsed = WebSocketProtocol.configFromJson(json.optJSONObject("config"))
                val newConfig = parsed.copy(
                    totalRounds = parsed.totalRounds.coerceIn(
                        RoomConfig.MIN_ROUNDS,
                        RoomConfig.MAX_ROUNDS,
                    ),
                    turnDurationSec = parsed.turnDurationSec.coerceIn(
                        RoomConfig.MIN_TURN_SECONDS,
                        RoomConfig.MAX_TURN_SECONDS,
                    ),
                )
                synchronized(room.lock) {
                    val sender = room.players.find { it.id == conn.playerId }
                    if (sender?.isAdmin == true && room.turnState.phase == GamePhase.LOBBY) {
                        room.config = newConfig
                        room.turnState = room.turnState.copy(
                            totalRounds = newConfig.totalRounds,
                            totalSeconds = newConfig.turnDurationSec,
                            secondsRemaining = newConfig.turnDurationSec,
                        )
                        broadcastRoomSnapshot(room)
                        broadcastRoomList()
                    }
                }
            }
            "chat" -> {
                val room = conn.roomCode?.let { rooms[it] } ?: return
                val text = json.optString("text").trim()
                if (text.isEmpty()) return
                handlePlayerChatOrGuess(room, conn.playerId, text)
            }
            "start_game" -> {
                val room = conn.roomCode?.let { rooms[it] } ?: return
                synchronized(room.lock) {
                    val sender = room.players.find { it.id == conn.playerId }
                    if (sender?.isAdmin == true && room.players.size >= 2) {
                        startMatch(room)
                    } else if (room.players.size < 2) {
                        conn.send(JSONObject().apply {
                            put("type", "error")
                            put("message", "At least 2 players are needed to start!")
                        })
                    }
                }
            }
            "play_again" -> {
                val room = conn.roomCode?.let { rooms[it] } ?: return
                synchronized(room.lock) {
                    room.turnJob?.cancel()
                    room.strokes.clear()
                    for (i in room.players.indices) {
                        room.players[i] = room.players[i].copy(
                            score = 0,
                            isDrawing = false,
                            hasGuessed = false,
                        )
                    }
                    room.turnState = TurnState(
                        phase = GamePhase.LOBBY,
                        totalRounds = room.config.totalRounds,
                        totalSeconds = room.config.turnDurationSec,
                        secondsRemaining = room.config.turnDurationSec,
                    )
                    broadcastCanvasClear(room)
                    broadcastRoomSnapshot(room)
                    broadcastRoomList()
                }
            }
            "choose_word" -> {
                val room = conn.roomCode?.let { rooms[it] } ?: return
                val word = json.optString("word").replace(Regex("\\s+"), " ").trim().take(22)
                synchronized(room.lock) {
                    if (room.turnState.phase == GamePhase.CHOOSING_WORD &&
                        room.turnState.drawerId == conn.playerId &&
                        word.length >= 2
                    ) {
                        beginDrawingPhase(room, word)
                    }
                }
            }
            "stroke_start" -> {
                val room = conn.roomCode?.let { rooms[it] } ?: return
                val strokeObj = json.optJSONObject("stroke") ?: return
                val stroke = WebSocketProtocol.strokeFromJson(strokeObj)
                synchronized(room.lock) {
                    if (room.turnState.drawerId == conn.playerId && room.turnState.phase == GamePhase.DRAWING) {
                        room.strokes.add(stroke)
                        broadcastToRoom(room, JSONObject().apply {
                            put("type", "stroke_start")
                            put("stroke", WebSocketProtocol.strokeToJson(stroke))
                        }, excludePlayerId = conn.playerId)
                    }
                }
            }
            "stroke_move" -> {
                val room = conn.roomCode?.let { rooms[it] } ?: return
                val strokeId = json.optString("strokeId")
                val arr = json.optJSONArray("points") ?: return
                val pts = buildList {
                    for (i in 0 until arr.length()) {
                        val p = arr.optJSONObject(i) ?: continue
                        add(DrawPoint(p.optDouble("x").toFloat(), p.optDouble("y").toFloat()))
                    }
                }
                synchronized(room.lock) {
                    if (room.turnState.drawerId == conn.playerId && room.turnState.phase == GamePhase.DRAWING) {
                        val idx = room.strokes.indexOfFirst { it.id == strokeId }
                        if (idx >= 0) {
                            val existing = room.strokes[idx]
                            room.strokes[idx] = existing.copy(points = existing.points + pts)
                        }
                        broadcastToRoom(room, JSONObject().apply {
                            put("type", "stroke_move")
                            put("strokeId", strokeId)
                            put("points", arr)
                        }, excludePlayerId = conn.playerId)
                    }
                }
            }
            "stroke_end" -> {
                val room = conn.roomCode?.let { rooms[it] } ?: return
                val strokeId = json.optString("strokeId")
                synchronized(room.lock) {
                    if (room.turnState.drawerId == conn.playerId && room.turnState.phase == GamePhase.DRAWING) {
                        broadcastToRoom(room, JSONObject().apply {
                            put("type", "stroke_end")
                            put("strokeId", strokeId)
                        }, excludePlayerId = conn.playerId)
                    }
                }
            }
            "undo_stroke" -> {
                val room = conn.roomCode?.let { rooms[it] } ?: return
                synchronized(room.lock) {
                    if (room.turnState.drawerId == conn.playerId && room.strokes.isNotEmpty()) {
                        val removed = room.strokes.removeAt(room.strokes.lastIndex)
                        broadcastToRoom(room, JSONObject().apply {
                            put("type", "undo_stroke")
                            put("strokeId", removed.id)
                        })
                    }
                }
            }
            "clear_canvas" -> {
                val room = conn.roomCode?.let { rooms[it] } ?: return
                synchronized(room.lock) {
                    if (room.turnState.drawerId == conn.playerId) {
                        room.strokes.clear()
                        broadcastCanvasClear(room)
                    }
                }
            }
            "leave_room" -> {
                val code = conn.roomCode ?: return
                conn.roomCode = null
                leaveRoomImmediate(conn.playerId, code)
            }
        }
    }

    private fun handleSocketDisconnect(conn: ClientConnection) {
        val code = conn.roomCode ?: return
        conn.roomCode = null
        val room = rooms[code] ?: return
        synchronized(room.lock) {
            val idx = room.players.indexOfFirst { it.id == conn.playerId }
            if (idx < 0) return
            val player = room.players[idx]
            room.players[idx] = player.copy(isConnected = false)
            broadcastRoomSnapshot(room)

            val token = conn.playerToken
            room.disconnectTimers.remove(token)?.cancel()
            val graceJob = scope.launch {
                delay(RECONNECT_GRACE_MS)
                val currentRoom = rooms[code] ?: return@launch
                synchronized(currentRoom.lock) {
                    val stillOffline = currentRoom.players.any { it.id == player.id && !it.isConnected }
                    if (stillOffline) {
                        leaveRoomImmediate(player.id, code)
                    }
                }
            }
            room.disconnectTimers[token] = graceJob
        }
    }

    private fun promoteNextAdminAndRenameRoom(room: HostedRoom) {
        if (room.players.isEmpty()) return
        val nextAdmin = room.players.firstOrNull { it.isConnected } ?: room.players[0]
        for (i in room.players.indices) {
            val p = room.players[i]
            room.players[i] = p.copy(isAdmin = (p.id == nextAdmin.id))
        }
        room.name = "${nextAdmin.nickname}'s Room"
        val msg = ChatMessage(
            senderId = "system",
            senderName = "Scribbles",
            text = "${nextAdmin.nickname} is now the host!",
            kind = ChatMessageKind.SYSTEM,
        )
        room.chatHistory.add(msg)
        broadcastChat(room, msg)
    }

    private fun leaveRoomImmediate(playerId: String, roomCode: String) {
        val room = rooms[roomCode] ?: return
        synchronized(room.lock) {
            val leftPlayer = room.players.find { it.id == playerId } ?: return
            room.players.removeAll { it.id == playerId }

            val deadTokens = room.playerTokens.filterValues { it == playerId }.keys.toList()
            deadTokens.forEach { tok ->
                room.playerTokens.remove(tok)
                room.disconnectTimers.remove(tok)?.cancel()
            }

            if (room.players.isEmpty()) {
                room.turnJob?.cancel()
                room.disconnectTimers.values.forEach { it.cancel() }
                rooms.remove(roomCode)
            } else {
                val msg = ChatMessage(
                    senderId = "system",
                    senderName = "Scribbles",
                    text = "${leftPlayer.nickname} left the room.",
                    kind = ChatMessageKind.SYSTEM,
                )
                room.chatHistory.add(msg)
                broadcastChat(room, msg)

                if (leftPlayer.isAdmin) {
                    promoteNextAdminAndRenameRoom(room)
                }

                if (room.turnState.phase != GamePhase.LOBBY && room.turnState.phase != GamePhase.GAME_OVER) {
                    if (room.players.size < 2) {
                        finishGame(room)
                    } else if (room.turnState.drawerId == playerId) {
                        endCurrentTurn(room, "${leftPlayer.nickname} left")
                    } else {
                        broadcastRoomSnapshot(room)
                    }
                } else {
                    broadcastRoomSnapshot(room)
                }
            }
            broadcastRoomList()
        }
    }

    private fun startMatch(room: HostedRoom) {
        room.turnJob?.cancel()
        room.usedWords.clear()
        room.strokes.clear()
        for (i in room.players.indices) {
            room.players[i] = room.players[i].copy(score = 0, isDrawing = false, hasGuessed = false)
        }
        room.turnDrawerOrder = room.players.map { it.id }.toMutableList()
        room.turnState = TurnState(
            phase = GamePhase.CHOOSING_WORD,
            currentRound = 1,
            totalRounds = room.config.totalRounds,
            turnIndexInRound = 0,
            totalTurnsInRound = room.turnDrawerOrder.size,
            totalSeconds = room.config.turnDurationSec,
        )
        broadcastRoomList()
        startNextTurn(room, round = 1, turnIdx = 0)
    }

    private fun startNextTurn(room: HostedRoom, round: Int, turnIdx: Int) {
        room.turnJob?.cancel()
        room.strokes.clear()
        room.revealedIndices.clear()
        broadcastCanvasClear(room)

        val activeIds = room.players.map { it.id }
        room.turnDrawerOrder = room.turnDrawerOrder.filter { it in activeIds }.toMutableList()
        activeIds.filterNot { it in room.turnDrawerOrder }.forEach { room.turnDrawerOrder.add(it) }

        if (room.turnDrawerOrder.size < 2 || round > room.config.totalRounds) {
            finishGame(room)
            return
        }
        if (turnIdx >= room.turnDrawerOrder.size) {
            if (round + 1 > room.config.totalRounds) {
                finishGame(room)
            } else {
                startNextTurn(room, round + 1, 0)
            }
            return
        }

        val drawerId = room.turnDrawerOrder[turnIdx]
        val drawer = room.players.find { it.id == drawerId }
        if (drawer == null) {
            startNextTurn(room, round, turnIdx + 1)
            return
        }

        for (i in room.players.indices) {
            room.players[i] = room.players[i].copy(
                isDrawing = room.players[i].id == drawerId,
                hasGuessed = false,
            )
        }

        val choices = WordBank.pickChoices(room.usedWords, count = 3)
        room.turnState = TurnState(
            phase = GamePhase.CHOOSING_WORD,
            currentRound = round,
            totalRounds = room.config.totalRounds,
            turnIndexInRound = turnIdx,
            totalTurnsInRound = room.turnDrawerOrder.size,
            drawerId = drawer.id,
            drawerName = drawer.nickname,
            maskedWord = "",
            secretWord = "",
            wordChoices = choices,
            secondsRemaining = RoomConfig.WORD_CHOICE_SECONDS,
            totalSeconds = room.config.turnDurationSec,
        )

        val sysMsg = ChatMessage(
            senderId = "system",
            senderName = "Scribbles",
            text = "Round $round/${room.config.totalRounds}: ${drawer.nickname} is picking a word...",
            kind = ChatMessageKind.SYSTEM,
        )
        room.chatHistory.add(sysMsg)
        broadcastChat(room, sysMsg)
        broadcastRoomSnapshot(room)

        room.turnJob = scope.launch {
            for (sec in RoomConfig.WORD_CHOICE_SECONDS downTo 1) {
                delay(1000)
                synchronized(room.lock) {
                    if (room.turnState.phase != GamePhase.CHOOSING_WORD) return@launch
                    room.turnState = room.turnState.copy(secondsRemaining = sec - 1)
                    broadcastTimerTick(room)
                }
            }
            synchronized(room.lock) {
                if (room.turnState.phase == GamePhase.CHOOSING_WORD) {
                    beginDrawingPhase(room, choices.first())
                }
            }
        }
    }

    private fun beginDrawingPhase(room: HostedRoom, chosenWord: String) {
        room.turnJob?.cancel()
        room.usedWords.add(chosenWord)
        room.revealedIndices.clear()
        val masked = WordBank.buildMaskedWord(chosenWord, emptySet())
        val duration = room.config.turnDurationSec.coerceIn(
            RoomConfig.MIN_TURN_SECONDS,
            RoomConfig.MAX_TURN_SECONDS,
        )

        room.turnState = room.turnState.copy(
            phase = GamePhase.DRAWING,
            secretWord = chosenWord,
            maskedWord = masked,
            wordChoices = emptyList(),
            secondsRemaining = duration,
            totalSeconds = duration,
        )

        val msg = ChatMessage(
            senderId = "system",
            senderName = "Scribbles",
            text = "${room.turnState.drawerName} is drawing! Start guessing!",
            kind = ChatMessageKind.SYSTEM,
        )
        room.chatHistory.add(msg)
        broadcastChat(room, msg)
        broadcastRoomSnapshot(room)

        room.turnJob = scope.launch {
            val hint1At = (duration * 0.55f).toInt()
            val hint2At = (duration * 0.25f).toInt()
            for (sec in duration downTo 1) {
                delay(1000)
                synchronized(room.lock) {
                    if (room.turnState.phase != GamePhase.DRAWING) return@launch
                    val nextSec = sec - 1
                    if (nextSec == hint1At || nextSec == hint2At) {
                        revealOneHintLetter(room, chosenWord)
                    }
                    room.turnState = room.turnState.copy(secondsRemaining = nextSec)
                    broadcastTimerTick(room)
                    if (nextSec <= 0) {
                        endCurrentTurn(room, "Time's up!")
                        return@launch
                    }
                }
            }
        }
    }

    private fun revealOneHintLetter(room: HostedRoom, word: String) {
        val candidates = word.indices.filter { word[it] != ' ' && it !in room.revealedIndices }
        if (candidates.isNotEmpty() && room.revealedIndices.size < (word.length / 2).coerceAtLeast(1)) {
            room.revealedIndices.add(candidates.random())
            room.turnState = room.turnState.copy(
                maskedWord = WordBank.buildMaskedWord(word, room.revealedIndices)
            )
        }
    }

    private fun handlePlayerChatOrGuess(room: HostedRoom, playerId: String, text: String) {
        synchronized(room.lock) {
            val playerIdx = room.players.indexOfFirst { it.id == playerId }
            if (playerIdx < 0) return
            val player = room.players[playerIdx]
            val turn = room.turnState

            if (turn.phase == GamePhase.DRAWING) {
                val target = turn.secretWord.trim()
                if (player.isDrawing) {
                    val sanitized = if (text.contains(target, ignoreCase = true)) "***" else text
                    val msg = ChatMessage(
                        senderId = player.id,
                        senderName = player.nickname,
                        senderAvatar = player.avatar,
                        text = sanitized,
                        kind = ChatMessageKind.CHAT,
                    )
                    room.chatHistory.add(msg)
                    broadcastChat(room, msg)
                    return
                }

                if (!player.hasGuessed && text.equals(target, ignoreCase = true)) {
                    val bonus = 100 + (turn.secondsRemaining * 2)
                    room.players[playerIdx] = player.copy(score = player.score + bonus, hasGuessed = true)

                    val drawerIdx = room.players.indexOfFirst { it.id == turn.drawerId }
                    if (drawerIdx >= 0) {
                        val drawer = room.players[drawerIdx]
                        room.players[drawerIdx] = drawer.copy(score = drawer.score + 45)
                    }

                    val winMsg = ChatMessage(
                        senderId = player.id,
                        senderName = player.nickname,
                        senderAvatar = player.avatar,
                        text = "${player.nickname} guessed the word! (+$bonus pts)",
                        kind = ChatMessageKind.CORRECT_GUESS,
                    )
                    room.chatHistory.add(winMsg)
                    broadcastChat(room, winMsg)
                    broadcastRoomSnapshot(room)

                    val everyoneGuessed = room.players.filter { !it.isDrawing }.all { it.hasGuessed }
                    if (everyoneGuessed) {
                        endCurrentTurn(room, "Everyone guessed it!")
                    }
                    return
                }

                if (!player.hasGuessed && target.length >= 3 && WordBank.levenshtein(text, target) <= 2) {
                    val closeMsg = ChatMessage(
                        senderId = player.id,
                        senderName = player.nickname,
                        senderAvatar = player.avatar,
                        text = "'$text' is super close!",
                        kind = ChatMessageKind.CLOSE_GUESS,
                    )
                    room.chatHistory.add(closeMsg)
                    broadcastChat(room, closeMsg)
                    return
                }
            }

            val normalMsg = ChatMessage(
                senderId = player.id,
                senderName = player.nickname,
                senderAvatar = player.avatar,
                text = text,
                kind = ChatMessageKind.CHAT,
            )
            room.chatHistory.add(normalMsg)
            broadcastChat(room, normalMsg)
        }
    }

    private fun endCurrentTurn(room: HostedRoom, reason: String) {
        room.turnJob?.cancel()
        val secret = room.turnState.secretWord
        val guessCount = room.players.count { !it.isDrawing && it.hasGuessed }
        val summary = if (guessCount > 0) "$reason ($guessCount guessed)" else reason

        room.turnState = room.turnState.copy(
            phase = GamePhase.TURN_END,
            revealedWordOnEnd = secret,
            lastRoundWinnerText = summary,
            secondsRemaining = 4,
        )

        val endMsg = ChatMessage(
            senderId = "system",
            senderName = "Scribbles",
            text = "Turn over! The word was \"$secret\".",
            kind = ChatMessageKind.SYSTEM,
        )
        room.chatHistory.add(endMsg)
        broadcastChat(room, endMsg)
        broadcastRoomSnapshot(room)

        val curRound = room.turnState.currentRound
        val nextTurn = room.turnState.turnIndexInRound + 1
        room.turnJob = scope.launch {
            delay(3600)
            synchronized(room.lock) {
                startNextTurn(room, curRound, nextTurn)
            }
        }
    }

    private fun finishGame(room: HostedRoom) {
        room.turnJob?.cancel()
        for (i in room.players.indices) {
            room.players[i] = room.players[i].copy(isDrawing = false, hasGuessed = false)
        }
        room.turnState = room.turnState.copy(
            phase = GamePhase.GAME_OVER,
            secondsRemaining = 0,
        )
        val winner = room.players.maxByOrNull { it.score }
        val msg = ChatMessage(
            senderId = "system",
            senderName = "Scribbles",
            text = "Game Over! ${winner?.nickname ?: "Champion"} wins with ${winner?.score ?: 0} pts!",
            kind = ChatMessageKind.SYSTEM,
        )
        room.chatHistory.add(msg)
        broadcastChat(room, msg)
        broadcastRoomSnapshot(room)
        broadcastRoomList()
    }

    private fun sendRoomList(conn: ClientConnection) {
        conn.send(buildRoomListJson())
    }

    private fun broadcastRoomList() {
        val payload = buildRoomListJson()
        clients.values.filter { it.roomCode == null }.forEach { it.send(payload) }
    }

    private fun buildRoomListJson(): JSONObject = JSONObject().apply {
        put("type", "room_list")
        put("rooms", JSONArray().apply {
            rooms.values.forEach { r ->
                put(JSONObject().apply {
                    put("code", r.code)
                    put("name", r.name)
                    put("hostName", r.players.firstOrNull { it.isAdmin }?.nickname ?: "Host")
                    put("playerCount", r.players.size)
                    put("maxPlayers", RoomConfig.MAX_PLAYERS)
                    put("status", if (r.turnState.phase == GamePhase.LOBBY) "In Lobby" else "In Game")
                    put("wsUrl", getLanWsUrl())
                })
            }
        })
    }

    private fun sendJoinedRoom(conn: ClientConnection, room: HostedRoom) {
        conn.send(JSONObject().apply {
            put("type", "joined_room")
            put("roomCode", room.code)
            put("roomName", room.name)
            put("yourPlayerId", conn.playerId)
            put("config", WebSocketProtocol.configToJson(room.config))
            put("players", JSONArray().apply { room.players.forEach { put(WebSocketProtocol.playerToJson(it)) } })
            put("turnState", WebSocketProtocol.turnToJson(room.turnState, conn.playerId))
            put("strokes", JSONArray().apply { room.strokes.forEach { put(WebSocketProtocol.strokeToJson(it)) } })
            put("chatHistory", JSONArray().apply { room.chatHistory.takeLast(80).forEach { put(WebSocketProtocol.chatToJson(it)) } })
        })
    }

    private fun broadcastRoomSnapshot(room: HostedRoom) {
        clients.values.filter { it.roomCode == room.code }.forEach { client ->
            client.send(JSONObject().apply {
                put("type", "room_snapshot")
                put("roomCode", room.code)
                put("roomName", room.name)
                put("config", WebSocketProtocol.configToJson(room.config))
                put("players", JSONArray().apply { room.players.forEach { put(WebSocketProtocol.playerToJson(it)) } })
                put("turnState", WebSocketProtocol.turnToJson(room.turnState, client.playerId))
            })
        }
    }

    private fun broadcastTimerTick(room: HostedRoom) {
        broadcastToRoom(room, JSONObject().apply {
            put("type", "timer_tick")
            put("secondsRemaining", room.turnState.secondsRemaining)
            put("maskedWord", room.turnState.maskedWord)
        })
    }

    private fun broadcastChat(room: HostedRoom, message: ChatMessage) {
        broadcastToRoom(room, JSONObject().apply {
            put("type", "chat_message")
            put("message", WebSocketProtocol.chatToJson(message))
        })
    }

    private fun broadcastCanvasClear(room: HostedRoom) {
        broadcastToRoom(room, JSONObject().apply { put("type", "clear_canvas") })
    }

    private fun broadcastToRoom(room: HostedRoom, payload: JSONObject, excludePlayerId: String? = null) {
        clients.values
            .filter { it.roomCode == room.code && it.playerId != excludePlayerId }
            .forEach { it.send(payload) }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        repeat(10) {
            val suffix = (1..4).map { chars.random() }.joinToString("")
            val code = "SCR-$suffix"
            if (!rooms.containsKey(code)) return code
        }
        return "SCR-${(1000..9999).random()}"
    }
}
