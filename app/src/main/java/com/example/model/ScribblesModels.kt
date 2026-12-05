package com.example.model

import java.util.UUID

enum class AppScreen {
    HOME,
    LOBBY,
    IN_GAME,
    GAME_OVER,
}

enum class GamePhase {
    LOBBY,
    CHOOSING_WORD,
    DRAWING,
    TURN_END,
    GAME_OVER,
}

enum class ChatMessageKind {
    CHAT,
    SYSTEM,
    CORRECT_GUESS,
    CLOSE_GUESS,
}

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ERROR,
}

data class AvatarConfig(
    val bgIndex: Int = 0,
    val skinIndex: Int = 1,
    val hairIndex: Int = 2,
    val eyesIndex: Int = 0,
    val mouthIndex: Int = 1,
    val accessoryIndex: Int = 0,
) {
    companion object {
        const val BG_COUNT = 8
        const val SKIN_COUNT = 6
        const val HAIR_COUNT = 8
        const val EYES_COUNT = 6
        const val MOUTH_COUNT = 6
        const val ACCESSORY_COUNT = 6

        fun random(): AvatarConfig = AvatarConfig(
            bgIndex = (0 until BG_COUNT).random(),
            skinIndex = (0 until SKIN_COUNT).random(),
            hairIndex = (0 until HAIR_COUNT).random(),
            eyesIndex = (0 until EYES_COUNT).random(),
            mouthIndex = (0 until MOUTH_COUNT).random(),
            accessoryIndex = (0 until ACCESSORY_COUNT).random(),
        )
    }
}

object ScribblesNames {
    private val prefixes = listOf(
        "Doodle", "Sketch", "Ink", "Pixel", "Chalk", "Neon", "Color", "Brush",
        "Crayon", "Pastel", "Marker", "Canvas", "Spark", "Pop", "Splash", "Art"
    )
    private val suffixes = listOf(
        "Ace", "Fox", "Panda", "Otter", "Wiz", "Hero", "Kiwi", "Cat",
        "Lynx", "Wolf", "Duck", "Owl", "Frog", "Bear", "Jay", "Bee"
    )

    fun randomNickname(): String = "${prefixes.random()}${suffixes.random()}"
}

data class Player(
    val id: String,
    val nickname: String,
    val avatar: AvatarConfig = AvatarConfig(),
    val score: Int = 0,
    val isAdmin: Boolean = false,
    val isDrawing: Boolean = false,
    val hasGuessed: Boolean = false,
    val isReady: Boolean = true,
    val isConnected: Boolean = true,
)

data class DrawPoint(
    val x: Float,
    val y: Float,
)

data class DrawStroke(
    val id: String = UUID.randomUUID().toString(),
    val colorArgb: Long,
    val strokeWidthNorm: Float,
    val isEraser: Boolean = false,
    val points: List<DrawPoint> = emptyList(),
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val senderId: String,
    val senderName: String,
    val senderAvatar: AvatarConfig? = null,
    val text: String,
    val kind: ChatMessageKind = ChatMessageKind.CHAT,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class RoomSummary(
    val code: String,
    val name: String,
    val hostName: String,
    val playerCount: Int,
    val maxPlayers: Int = 10,
    val status: String = "In Lobby",
    val wsUrl: String = "",
)

data class RoomConfig(
    val totalRounds: Int = 3,
    val turnDurationSec: Int = 120,
) {
    companion object {
        const val MAX_PLAYERS = 10
        const val MIN_ROUNDS = 1
        const val MAX_ROUNDS = 10
        const val MIN_TURN_SECONDS = 120
        const val MAX_TURN_SECONDS = 180
        const val WORD_CHOICE_SECONDS = 30
    }
}

data class TurnState(
    val phase: GamePhase = GamePhase.LOBBY,
    val currentRound: Int = 1,
    val totalRounds: Int = 3,
    val turnIndexInRound: Int = 0,
    val totalTurnsInRound: Int = 1,
    val drawerId: String = "",
    val drawerName: String = "",
    val maskedWord: String = "",
    val secretWord: String = "",
    val wordChoices: List<String> = emptyList(),
    val secondsRemaining: Int = RoomConfig.MIN_TURN_SECONDS,
    val totalSeconds: Int = RoomConfig.MIN_TURN_SECONDS,
    val revealedWordOnEnd: String = "",
    val lastRoundWinnerText: String = "",
)
