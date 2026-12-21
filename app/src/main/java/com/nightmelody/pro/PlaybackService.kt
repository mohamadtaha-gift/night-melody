package com.nightmelody.pro

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import android.util.Log
import androidx.media3.common.PlaybackException
import android.os.Handler
import android.os.Looper

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private lateinit var queueStore: PlayerQueueStore
    private val effects = AudioEffectsController()
    private val progressSaveHandler = Handler(Looper.getMainLooper())
    private val progressSaveTask = object : Runnable {
        override fun run() {
            val exo = player ?: return
            if (exo.isPlaying) {
                runCatching { queueStore.saveProgress(exo) }
                progressSaveHandler.postDelayed(this, 5_000L)
            }
        }
    }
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
                override fun onPlayerError(error: PlaybackException) {
                    Log.e("NightMelodyPlayback", "PlaybackService player error code=${error.errorCode}", error)
                }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = saveProgress()
                override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = persist()
                override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = saveProgress()
                override fun onRepeatModeChanged(repeatMode: Int) = saveProgress()
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        runCatching {
                            if (effects.attach(audioSessionId)) effects.applySavedSettings(this@PlaybackService)
                        }
                    }
                    saveProgress()
                }
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    saveProgress()
                    progressSaveHandler.removeCallbacks(progressSaveTask)
                    if (isPlaying) progressSaveHandler.postDelayed(progressSaveTask, 5_000L)
                }
                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int
                ) = saveProgress()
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
        runCatching { queueStore.save(exo) }
    }

    private fun saveProgress() {
        val exo = player ?: return
        runCatching { queueStore.saveProgress(exo) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        persist()
        if (player?.isPlaying != true) stopSelf()
    }

    override fun onDestroy() {
        progressSaveHandler.removeCallbacks(progressSaveTask)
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
