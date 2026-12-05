package com.example.network

import com.example.model.AvatarConfig
import com.example.model.ChatMessage
import com.example.model.ChatMessageKind
import com.example.model.DrawPoint
import com.example.model.DrawStroke
import com.example.model.GamePhase
import com.example.model.Player
import com.example.model.RoomConfig
import com.example.model.RoomSummary
import com.example.model.TurnState
import org.json.JSONArray
import org.json.JSONObject

sealed interface WsServerEvent {
    data class RoomListUpdated(val rooms: List<RoomSummary>) : WsServerEvent
    data class JoinedRoom(
        val roomCode: String,
        val roomName: String,
        val yourPlayerId: String,
        val config: RoomConfig,
        val players: List<Player>,
        val turnState: TurnState,
        val strokes: List<DrawStroke>,
        val chatHistory: List<ChatMessage>,
    ) : WsServerEvent

    data class RoomSnapshot(
        val roomCode: String,
        val roomName: String,
        val config: RoomConfig,
        val players: List<Player>,
        val turnState: TurnState,
    ) : WsServerEvent

    data class StrokeStarted(val stroke: DrawStroke) : WsServerEvent
    data class StrokeMoved(val strokeId: String, val points: List<DrawPoint>) : WsServerEvent
    data class StrokeEnded(val strokeId: String) : WsServerEvent
    data class StrokeUndone(val strokeId: String) : WsServerEvent
    data object CanvasCleared : WsServerEvent
    data class ChatReceived(val message: ChatMessage) : WsServerEvent
    data class TimerTicked(val secondsRemaining: Int, val maskedWord: String) : WsServerEvent
    data class ErrorNotice(val message: String) : WsServerEvent
}

object WebSocketProtocol {

    fun avatarToJson(avatar: AvatarConfig): JSONObject = JSONObject().apply {
        put("bg", avatar.bgIndex)
        put("skin", avatar.skinIndex)
        put("hair", avatar.hairIndex)
        put("eyes", avatar.eyesIndex)
        put("mouth", avatar.mouthIndex)
        put("acc", avatar.accessoryIndex)
    }

    fun avatarFromJson(obj: JSONObject?): AvatarConfig {
        if (obj == null) return AvatarConfig()
        return AvatarConfig(
            bgIndex = obj.optInt("bg", 0),
            skinIndex = obj.optInt("skin", 1),
            hairIndex = obj.optInt("hair", 2),
            eyesIndex = obj.optInt("eyes", 0),
            mouthIndex = obj.optInt("mouth", 1),
            accessoryIndex = obj.optInt("acc", 0),
        )
    }

    fun playerToJson(p: Player): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("nickname", p.nickname)
        put("avatar", avatarToJson(p.avatar))
        put("score", p.score)
        put("isAdmin", p.isAdmin)
        put("isDrawing", p.isDrawing)
        put("hasGuessed", p.hasGuessed)
        put("isReady", p.isReady)
        put("isConnected", p.isConnected)
    }

    fun playerFromJson(obj: JSONObject): Player = Player(
        id = obj.optString("id"),
        nickname = obj.optString("nickname", "Player"),
        avatar = avatarFromJson(obj.optJSONObject("avatar")),
        score = obj.optInt("score", 0),
        isAdmin = obj.optBoolean("isAdmin", false),
        isDrawing = obj.optBoolean("isDrawing", false),
        hasGuessed = obj.optBoolean("hasGuessed", false),
        isReady = obj.optBoolean("isReady", true),
        isConnected = obj.optBoolean("isConnected", true),
    )

    fun strokeToJson(s: DrawStroke): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("color", s.colorArgb)
        put("width", s.strokeWidthNorm.toDouble())
        put("eraser", s.isEraser)
        put("points", JSONArray().apply {
            s.points.forEach { pt ->
                put(JSONObject().apply {
                    put("x", pt.x.toDouble())
                    put("y", pt.y.toDouble())
                })
            }
        })
    }

    fun strokeFromJson(obj: JSONObject): DrawStroke {
        val ptsArr = obj.optJSONArray("points") ?: JSONArray()
        val pts = buildList {
            for (i in 0 until ptsArr.length()) {
                val p = ptsArr.optJSONObject(i) ?: continue
                add(DrawPoint(p.optDouble("x", 0.0).toFloat(), p.optDouble("y", 0.0).toFloat()))
            }
        }
        return DrawStroke(
            id = obj.optString("id"),
            colorArgb = obj.optLong("color", 0xFF131722L),
            strokeWidthNorm = obj.optDouble("width", 0.014).toFloat(),
            isEraser = obj.optBoolean("eraser", false),
            points = pts,
        )
    }

    fun chatToJson(m: ChatMessage): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("senderId", m.senderId)
        put("senderName", m.senderName)
        if (m.senderAvatar != null) put("senderAvatar", avatarToJson(m.senderAvatar))
        put("text", m.text)
        put("kind", m.kind.name)
        put("ts", m.timestampMs)
    }

    fun chatFromJson(obj: JSONObject): ChatMessage = ChatMessage(
        id = obj.optString("id"),
        senderId = obj.optString("senderId"),
        senderName = obj.optString("senderName", "System"),
        senderAvatar = if (obj.has("senderAvatar")) avatarFromJson(obj.optJSONObject("senderAvatar")) else null,
        text = obj.optString("text"),
        kind = runCatching { ChatMessageKind.valueOf(obj.optString("kind", "CHAT")) }
            .getOrDefault(ChatMessageKind.CHAT),
        timestampMs = obj.optLong("ts", System.currentTimeMillis()),
    )

    fun configToJson(c: RoomConfig): JSONObject = JSONObject().apply {
        put("totalRounds", c.totalRounds)
        put("turnDurationSec", c.turnDurationSec)
    }

    fun configFromJson(obj: JSONObject?): RoomConfig {
        if (obj == null) return RoomConfig()
        return RoomConfig(
            totalRounds = obj.optInt("totalRounds", 3).coerceIn(1, 10),
            turnDurationSec = obj.optInt("turnDurationSec", RoomConfig.MIN_TURN_SECONDS)
                .coerceIn(RoomConfig.MIN_TURN_SECONDS, RoomConfig.MAX_TURN_SECONDS),
        )
    }

    fun turnToJson(t: TurnState, forPlayerId: String): JSONObject = JSONObject().apply {
        put("phase", t.phase.name)
        put("currentRound", t.currentRound)
        put("totalRounds", t.totalRounds)
        put("turnIndexInRound", t.turnIndexInRound)
        put("totalTurnsInRound", t.totalTurnsInRound)
        put("drawerId", t.drawerId)
        put("drawerName", t.drawerName)
        put("maskedWord", t.maskedWord)
        put("secretWord", if (t.drawerId == forPlayerId || t.phase == GamePhase.TURN_END) t.secretWord else "")
        put("wordChoices", JSONArray().apply {
            if (t.drawerId == forPlayerId) t.wordChoices.forEach { put(it) }
        })
        put("secondsRemaining", t.secondsRemaining)
        put("totalSeconds", t.totalSeconds)
        put("revealedWordOnEnd", t.revealedWordOnEnd)
        put("lastRoundWinnerText", t.lastRoundWinnerText)
    }

    fun turnFromJson(obj: JSONObject?): TurnState {
        if (obj == null) return TurnState()
        val choicesArr = obj.optJSONArray("wordChoices") ?: JSONArray()
        val choices = buildList {
            for (i in 0 until choicesArr.length()) {
                add(choicesArr.optString(i))
            }
        }
        return TurnState(
            phase = runCatching { GamePhase.valueOf(obj.optString("phase", "LOBBY")) }
                .getOrDefault(GamePhase.LOBBY),
            currentRound = obj.optInt("currentRound", 1),
            totalRounds = obj.optInt("totalRounds", 3),
            turnIndexInRound = obj.optInt("turnIndexInRound", 0),
            totalTurnsInRound = obj.optInt("totalTurnsInRound", 1),
            drawerId = obj.optString("drawerId", ""),
            drawerName = obj.optString("drawerName", ""),
            maskedWord = obj.optString("maskedWord", ""),
            secretWord = obj.optString("secretWord", ""),
            wordChoices = choices,
            secondsRemaining = obj.optInt("secondsRemaining", RoomConfig.MIN_TURN_SECONDS),
            totalSeconds = obj.optInt("totalSeconds", RoomConfig.MIN_TURN_SECONDS),
            revealedWordOnEnd = obj.optString("revealedWordOnEnd", ""),
            lastRoundWinnerText = obj.optString("lastRoundWinnerText", ""),
        )
    }

    fun parseServerEvent(rawJson: String): WsServerEvent? {
        val json = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        return when (json.optString("type")) {
            "room_list" -> {
                val arr = json.optJSONArray("rooms") ?: JSONArray()
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val r = arr.optJSONObject(i) ?: continue
                        add(
                            RoomSummary(
                                code = r.optString("code"),
                                name = r.optString("name"),
                                hostName = r.optString("hostName"),
                                playerCount = r.optInt("playerCount", 1),
                                maxPlayers = r.optInt("maxPlayers", RoomConfig.MAX_PLAYERS),
                                status = r.optString("status", "In Lobby"),
                                wsUrl = r.optString("wsUrl", ""),
                            )
                        )
                    }
                }
                WsServerEvent.RoomListUpdated(list)
            }
            "joined_room" -> {
                val playersArr = json.optJSONArray("players") ?: JSONArray()
                val players = buildList {
                    for (i in 0 until playersArr.length()) {
                        playersArr.optJSONObject(i)?.let { add(playerFromJson(it)) }
                    }
                }
                val strokesArr = json.optJSONArray("strokes") ?: JSONArray()
                val strokes = buildList {
                    for (i in 0 until strokesArr.length()) {
                        strokesArr.optJSONObject(i)?.let { add(strokeFromJson(it)) }
                    }
                }
                val chatArr = json.optJSONArray("chatHistory") ?: JSONArray()
                val chats = buildList {
                    for (i in 0 until chatArr.length()) {
                        chatArr.optJSONObject(i)?.let { add(chatFromJson(it)) }
                    }
                }
                WsServerEvent.JoinedRoom(
                    roomCode = json.optString("roomCode"),
                    roomName = json.optString("roomName"),
                    yourPlayerId = json.optString("yourPlayerId"),
                    config = configFromJson(json.optJSONObject("config")),
                    players = players,
                    turnState = turnFromJson(json.optJSONObject("turnState")),
                    strokes = strokes,
                    chatHistory = chats,
                )
            }
            "room_snapshot" -> {
                val playersArr = json.optJSONArray("players") ?: JSONArray()
                val players = buildList {
                    for (i in 0 until playersArr.length()) {
                        playersArr.optJSONObject(i)?.let { add(playerFromJson(it)) }
                    }
                }
                WsServerEvent.RoomSnapshot(
                    roomCode = json.optString("roomCode"),
                    roomName = json.optString("roomName"),
                    config = configFromJson(json.optJSONObject("config")),
                    players = players,
                    turnState = turnFromJson(json.optJSONObject("turnState")),
                )
            }
            "stroke_start" -> {
                val s = json.optJSONObject("stroke") ?: return null
                WsServerEvent.StrokeStarted(strokeFromJson(s))
            }
            "stroke_move" -> {
                val id = json.optString("strokeId")
                val arr = json.optJSONArray("points") ?: JSONArray()
                val pts = buildList {
                    for (i in 0 until arr.length()) {
                        val p = arr.optJSONObject(i) ?: continue
                        add(DrawPoint(p.optDouble("x").toFloat(), p.optDouble("y").toFloat()))
                    }
                }
                WsServerEvent.StrokeMoved(id, pts)
            }
            "stroke_end" -> WsServerEvent.StrokeEnded(json.optString("strokeId"))
            "undo_stroke" -> WsServerEvent.StrokeUndone(json.optString("strokeId"))
            "clear_canvas" -> WsServerEvent.CanvasCleared
            "chat_message" -> {
                val msg = json.optJSONObject("message") ?: return null
                WsServerEvent.ChatReceived(chatFromJson(msg))
            }
            "timer_tick" -> WsServerEvent.TimerTicked(
                secondsRemaining = json.optInt("secondsRemaining"),
                maskedWord = json.optString("maskedWord", ""),
            )
            "error" -> WsServerEvent.ErrorNotice(json.optString("message", "Connection error"))
            else -> null
        }
    }
}
