package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import androidx.annotation.RawRes

/**
 * Sound & Music engine for Scribbles.
 *
 * Place optional .mp3 files inside `app/src/main/res/raw/` matching the names below.
 * Missing files fail gracefully without errors so the game always stays playable.
 */
enum class SoundTrack(val rawName: String) {
    BGM_LOBBY("bgm_lobby"),
    BGM_GAMEPLAY("bgm_gameplay"),
    BGM_VICTORY("bgm_victory"),
}

enum class SoundEffect(val rawName: String) {
    CLICK("sfx_click"),
    JOIN_ROOM("sfx_join"),
    ROUND_START("sfx_round_start"),
    CORRECT_GUESS("sfx_correct_guess"),
    CLOSE_GUESS("sfx_close_guess"),
    TIMER_TICK("sfx_tick"),
    TURN_END("sfx_turn_end"),
    GAME_OVER("sfx_game_over"),
    CHAT_PING("sfx_chat"),
}

class SoundManager(context: Context) {
    private val appContext = context.applicationContext
    private var mediaPlayer: MediaPlayer? = null
    private var currentTrack: SoundTrack? = null
    private var isMuted: Boolean = false

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val loadedSfx = mutableMapOf<SoundEffect, Int>()

    init {
        SoundEffect.entries.forEach { effect ->
            val resId = resolveRawResId(effect.rawName)
            if (resId != 0) {
                runCatching {
                    loadedSfx[effect] = soundPool.load(appContext, resId, 1)
                }
            }
        }
    }

    @RawRes
    private fun resolveRawResId(rawName: String): Int {
        return appContext.resources.getIdentifier(rawName, "raw", appContext.packageName)
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        if (muted) {
            pauseTrack()
        } else {
            currentTrack?.let { playTrack(it, forceRestart = false) }
        }
    }

    fun playEffect(effect: SoundEffect, volume: Float = 0.85f) {
        if (isMuted) return
        val soundId = loadedSfx[effect] ?: return
        runCatching {
            soundPool.play(soundId, volume, volume, 1, 0, 1f)
        }
    }

    fun playTrack(track: SoundTrack, forceRestart: Boolean = false) {
        if (currentTrack == track && mediaPlayer != null && !forceRestart) {
            if (!isMuted && mediaPlayer?.isPlaying == false) {
                runCatching { mediaPlayer?.start() }
            }
            return
        }
        currentTrack = track
        stopMediaPlayer()
        if (isMuted) return

        val resId = resolveRawResId(track.rawName)
        if (resId == 0) return

        runCatching {
            val mp = MediaPlayer.create(appContext, resId)
            if (mp != null) {
                mp.isLooping = track != SoundTrack.BGM_VICTORY
                mp.setVolume(0.45f, 0.45f)
                mp.start()
                mediaPlayer = mp
            }
        }.onFailure { err ->
            Log.w("SoundManager", "Unable to play track ${track.rawName}", err)
        }
    }

    fun pauseTrack() {
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
    }

    fun resumeTrack() {
        if (!isMuted) {
            currentTrack?.let { playTrack(it, forceRestart = false) }
        }
    }

    private fun stopMediaPlayer() {
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun release() {
        stopMediaPlayer()
        runCatching { soundPool.release() }
    }
}
