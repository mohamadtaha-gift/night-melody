package com.nightmelody.pro

import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private lateinit var queueStore: PlayerQueueStore
    private val effects = AudioEffectsController()
    private lateinit var audioPrefs: android.content.SharedPreferences
    private val audioSettingsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        runCatching { effects.applySavedSettings(this) }
    }

    override fun onCreate() {
        super.onCreate()
        queueStore = PlayerQueueStore(this)
        audioPrefs = getSharedPreferences("night_melody_audio_effects", MODE_PRIVATE)
        audioPrefs.registerOnSharedPreferenceChangeListener(audioSettingsListener)
        val exo = ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_LOCAL)
            addListener(object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = persist()
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        runCatching {
                            if (effects.attach(audioSessionId)) effects.applySavedSettings(this@PlaybackService)
                        }
                    }
                    persist()
                }
                override fun onIsPlayingChanged(isPlaying: Boolean) = persist()
                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int
                ) = persist()
            })
        }
        player = exo
        mediaSession = MediaSession.Builder(this, exo).build()
        restoreQueue(exo)
    }

    private fun restoreQueue(exo: ExoPlayer) {
        val snapshot = queueStore.load() ?: return
        if (snapshot.items.isEmpty()) return
        runCatching {
            exo.setMediaItems(snapshot.items, snapshot.index.coerceIn(0, snapshot.items.lastIndex), snapshot.positionMs.coerceAtLeast(0L))
            exo.shuffleModeEnabled = snapshot.shuffle
            exo.repeatMode = snapshot.repeatMode.coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL)
            exo.prepare()
        }
    }

    private fun persist() {
        val exo = player ?: return
        if (exo.mediaItemCount == 0) return
        queueStore.save(exo)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        persist()
        if (player?.isPlaying != true) stopSelf()
    }

    override fun onDestroy() {
        persist()
        audioPrefs.unregisterOnSharedPreferenceChangeListener(audioSettingsListener)
        effects.release()
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        super.onDestroy()
    }
}
