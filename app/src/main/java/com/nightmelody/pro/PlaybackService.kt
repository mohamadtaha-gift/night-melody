package com.nightmelody.pro

import android.net.Uri
import android.provider.MediaStore
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/**
 * Owns the playback engine and exposes a browsable media tree to system clients
 * (including Android Auto). All MediaStore work is kept off the main thread.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {
    private var mediaLibrarySession: MediaLibrarySession? = null
    private var player: ExoPlayer? = null
    private lateinit var queueStore: PlayerQueueStore
    private val effects = AudioEffectsController()
    private var currentReplayGainDb: Float = 0f
    private var currentReplayGainTags = ReplayGainTags()
    private lateinit var replayGainPrefs: android.content.SharedPreferences
    private val replayGainSettingsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        player?.let { applyReplayGain(it, currentReplayGainTags) }
    }
    private val ioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "NightMelody-MediaLibrary").apply { isDaemon = true }
    }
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

    @Volatile private var cachedTracks: List<MusicTrack> = emptyList()
    @Volatile private var searchIndex: MediaLibrarySearchIndex? = null
    @Volatile private var tracksLoadedAtMs: Long = 0L
    @Volatile private var mediaStoreGeneration: Long = 0L
    @Volatile private var cachedGeneration: Long = -1L

    private val mediaStoreObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            mediaStoreGeneration += 1L
        }
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = browsableItem(ROOT_ID, getString(R.string.app_name))
            return submit { LibraryResult.ofItem(root, params) }
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = submit {
            val tracks = loadTracksCached()
            val children = when {
                parentId == ROOT_ID -> listOf(
                    browsableItem(TRACKS_ID, getString(R.string.nav_tracks)),
                    browsableItem(ALBUMS_ID, getString(R.string.nav_albums)),
                    browsableItem(ARTISTS_ID, getString(R.string.nav_artists)),
                    browsableItem(FOLDERS_ID, getString(R.string.nav_folders))
                )
                parentId == TRACKS_ID -> tracks.map { it.toMediaItem() }
                parentId == ALBUMS_ID -> tracks
                    .distinctBy {
                        MusicTextNormalizer.normalize(it.album) to MusicTextNormalizer.normalize(it.artist)
                    }
                    .sortedWith(
                        compareBy<MusicTrack, String>(String.CASE_INSENSITIVE_ORDER) { it.album }
                            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.artist }
                    )
                    .map { browsableItem(albumId(it.album, it.artist), it.album, it.artist) }
                parentId == ARTISTS_ID -> tracks
                    .map { it.artist }
                    .distinctBy(MusicTextNormalizer::normalize)
                    .sortedWith(String.CASE_INSENSITIVE_ORDER)
                    .map { browsableItem(artistId(it), it, getString(R.string.nav_artists)) }
                parentId == FOLDERS_ID -> tracks.mapNotNull { it.folderPath }.distinct()
                    .sortedWith(String.CASE_INSENSITIVE_ORDER)
                    .map { browsableItem(folderId(it), it.substringAfterLast('/'), it) }
                parentId.startsWith(ALBUM_PREFIX) -> {
                    val parts = parentId.split(':', limit = 3)
                    if (parts.size == 3) {
                        val album = Uri.decode(parts[1])
                        val artist = Uri.decode(parts[2])
                        tracks.filter {
                            MusicTextNormalizer.normalize(it.album) == MusicTextNormalizer.normalize(album) &&
                                MusicTextNormalizer.normalize(it.artist) == MusicTextNormalizer.normalize(artist)
                        }.map { it.toMediaItem() }
                    } else emptyList()
                }
                parentId.startsWith(ARTIST_PREFIX) -> {
                    val artist = Uri.decode(parentId.removePrefix(ARTIST_PREFIX))
                    tracks.filter {
                        MusicTextNormalizer.normalize(it.artist) == MusicTextNormalizer.normalize(artist)
                    }.map { it.toMediaItem() }
                }
                parentId.startsWith(FOLDER_PREFIX) -> {
                    val folder = Uri.decode(parentId.removePrefix(FOLDER_PREFIX))
                    tracks.filter { it.folderPath == folder }.map { it.toMediaItem() }
                }
                else -> emptyList()
            }
            val safePage = page.coerceAtLeast(0).toLong()
            val safeSize = pageSize.coerceAtLeast(0).toLong()
            val start = (safePage * safeSize).coerceAtMost(children.size.toLong()).toInt()
            val end = (start.toLong() + safeSize).coerceAtMost(children.size.toLong()).toInt()
            LibraryResult.ofItemList(ImmutableList.copyOf(children.subList(start, end)), params)
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> = submit {
            val item = when {
                mediaId == ROOT_ID -> browsableItem(ROOT_ID, getString(R.string.app_name))
                mediaId == TRACKS_ID -> browsableItem(TRACKS_ID, getString(R.string.nav_tracks))
                mediaId == ALBUMS_ID -> browsableItem(ALBUMS_ID, getString(R.string.nav_albums))
                mediaId == ARTISTS_ID -> browsableItem(ARTISTS_ID, getString(R.string.nav_artists))
                mediaId == FOLDERS_ID -> browsableItem(FOLDERS_ID, getString(R.string.nav_folders))
                mediaId.startsWith(ALBUM_PREFIX) -> {
                    val parts = mediaId.split(':', limit = 3)
                    if (parts.size == 3) browsableItem(
                        mediaId,
                        Uri.decode(parts[1]),
                        Uri.decode(parts[2])
                    ) else null
                }
                mediaId.startsWith(ARTIST_PREFIX) -> {
                    val artist = Uri.decode(mediaId.removePrefix(ARTIST_PREFIX))
                    browsableItem(mediaId, artist, getString(R.string.nav_artists))
                }
                mediaId.startsWith(FOLDER_PREFIX) -> {
                    val folder = Uri.decode(mediaId.removePrefix(FOLDER_PREFIX))
                    browsableItem(mediaId, folder.substringAfterLast('/'), folder)
                }
                else -> loadTracksCached().firstOrNull { it.id.toString() == mediaId }?.toMediaItem()
            }
            if (item == null) LibraryResult.ofError(androidx.media3.session.SessionError.ERROR_BAD_VALUE)
            else LibraryResult.ofItem(item, null)
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> = submit {
            val normalized = query.trim()
            val resultCount = if (normalized.isEmpty()) 0 else {
                loadTracksCached()
                searchIndex?.search(normalized)?.size ?: 0
            }
            if (normalized.isNotEmpty()) {
                progressSaveHandler.post {
                    session.notifySearchResultChanged(browser, query, resultCount, params)
                }
            }
            LibraryResult.ofVoid(params)
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = submit {
            val normalized = query.trim()
            val matches = if (normalized.isEmpty()) {
                emptyList()
            } else {
                loadTracksCached()
                searchIndex?.search(normalized).orEmpty().map { it.toMediaItem() }
            }
            val start = (page.coerceAtLeast(0).toLong() * pageSize.coerceAtLeast(0).toLong())
                .coerceAtMost(matches.size.toLong()).toInt()
            val end = (start.toLong() + pageSize.coerceAtLeast(0).toLong())
                .coerceAtMost(matches.size.toLong()).toInt()
            LibraryResult.ofItemList(ImmutableList.copyOf(matches.subList(start, end)), params)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>
        ): ListenableFuture<List<MediaItem>> = submit {
            val tracks = loadTracksCached()
            mediaItems.map { requested ->
                // Resolve each requested library ID exactly once. Expanding every item
                // into its album queue duplicates tracks when clients submit a queue.
                tracks.firstOrNull { it.id.toString() == requested.mediaId }
                    ?.toMediaItem()
                    ?: requested
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        queueStore = PlayerQueueStore(this)
        contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            mediaStoreObserver
        )
        contentResolver.registerContentObserver(
            MediaStore.Audio.Media.INTERNAL_CONTENT_URI,
            true,
            mediaStoreObserver
        )
        audioPrefs = getSharedPreferences("night_melody_audio_effects", MODE_PRIVATE)
        audioPrefs.registerOnSharedPreferenceChangeListener(audioSettingsListener)
        replayGainPrefs = getSharedPreferences("night_melody_replay_gain", MODE_PRIVATE)
        replayGainPrefs.registerOnSharedPreferenceChangeListener(replayGainSettingsListener)
        val exo = ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_LOCAL)
            addListener(object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    getSharedPreferences("night_melody_playback", MODE_PRIVATE)
                        .edit().putInt("audio_session_id", audioSessionId).apply()
                }
                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    Log.e("NightMelodyPlayback", "PlaybackService player error code=${error.errorCode}", error)
                }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    currentReplayGainTags = ReplayGainTags()
                    currentReplayGainDb = 0f
                    volume = 1f
                    effects.setReplayGainGain(0f)
                    saveProgress()
                }
                override fun onMetadata(metadata: androidx.media3.common.Metadata) {
                    currentReplayGainTags = ReplayGain.readTags(metadata)
                    player?.let { applyReplayGain(it, currentReplayGainTags) }
                }
                override fun onTracksChanged(tracks: Tracks) {
                    // Static file tags live on the selected track Formats; onMetadata alone
                    // only covers metadata emitted during playback on some extractors.
                    val formatMetadata = tracks.groups.asSequence()
                        .filter { it.isSelected }
                        .flatMap { group ->
                            (0 until group.length).asSequence()
                                .mapNotNull { index -> group.getTrackFormat(index).metadata }
                        }
                        .toList()
                    currentReplayGainTags = ReplayGain.readTags(formatMetadata)
                    player?.let { applyReplayGain(it, currentReplayGainTags) }
                }
                override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = persist()
                override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = saveProgress()
                override fun onRepeatModeChanged(repeatMode: Int) = saveProgress()
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        runCatching {
                            if (effects.attach(audioSessionId)) {
                                effects.applySavedSettings(this@PlaybackService)
                                effects.setReplayGainGain(currentReplayGainDb)
                            }
                            player?.volume = ReplayGain.attenuationVolume(currentReplayGainDb)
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
        mediaLibrarySession = MediaLibrarySession.Builder(this, exo, libraryCallback).build()
        restoreQueue(exo)
    }

    private fun applyReplayGain(exo: ExoPlayer, tags: ReplayGainTags) {
        val mode = runCatching {
            ReplayGainMode.valueOf(replayGainPrefs.getString("mode", "OFF") ?: "OFF")
        }.getOrDefault(ReplayGainMode.OFF)
        currentReplayGainDb = ReplayGain.gainDb(
            tags = tags,
            mode = mode,
            preampDb = replayGainPrefs.getFloat("preamp_db", 0f),
            preventClipping = replayGainPrefs.getBoolean("prevent_clipping", true)
        )
        exo.volume = ReplayGain.attenuationVolume(currentReplayGainDb)
        effects.setReplayGainGain(currentReplayGainDb)
    }

    private fun <T> submit(block: () -> T): ListenableFuture<T> {
        val future = SettableFuture.create<T>()
        try {
            ioExecutor.execute {
                try {
                    future.set(block())
                } catch (failure: Exception) {
                    Log.e("NightMelodyLibrary", "Media library request failed", failure)
                    future.setException(failure)
                }
            }
        } catch (rejected: RejectedExecutionException) {
            future.setException(rejected)
        }
        return future
    }

    private fun loadTracksCached(): List<MusicTrack> {
        val now = android.os.SystemClock.elapsedRealtime()
        val generation = mediaStoreGeneration
        if (
            tracksLoadedAtMs > 0L &&
            cachedGeneration == generation &&
            now - tracksLoadedAtMs < CACHE_TTL_MS
        ) return cachedTracks

        val loaded = MusicRepository(this).loadTracks()
        cachedTracks = loaded
        searchIndex = MediaLibrarySearchIndex(loaded)
        cachedGeneration = generation
        tracksLoadedAtMs = if (mediaStoreGeneration == generation) now else 0L
        return loaded
    }

    private fun browsableItem(id: String, title: String, subtitle: String? = null): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    .build()
            )
            .build()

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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaLibrarySession

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        persist()
        if (player?.isPlaying != true) stopSelf()
    }

    override fun onDestroy() {
        progressSaveHandler.removeCallbacks(progressSaveTask)
        persist()
        runCatching { contentResolver.unregisterContentObserver(mediaStoreObserver) }
        audioPrefs.unregisterOnSharedPreferenceChangeListener(audioSettingsListener)
        replayGainPrefs.unregisterOnSharedPreferenceChangeListener(replayGainSettingsListener)
        effects.release()
        mediaLibrarySession?.release()
        mediaLibrarySession = null
        player?.release()
        player = null
        ioExecutor.shutdown()
        super.onDestroy()
    }

    private companion object {
        const val ROOT_ID = "night_melody_root"
        const val TRACKS_ID = "night_melody_tracks"
        const val ALBUMS_ID = "night_melody_albums"
        const val ARTISTS_ID = "night_melody_artists"
        const val FOLDERS_ID = "night_melody_folders"
        const val ALBUM_PREFIX = "album:"
        const val ARTIST_PREFIX = "artist:"
        const val FOLDER_PREFIX = "folder:"
        const val CACHE_TTL_MS = 30_000L

        fun albumId(album: String, artist: String) = "album:${Uri.encode(album)}:${Uri.encode(artist)}"
        fun artistId(artist: String) = "artist:${Uri.encode(artist)}"
        fun folderId(folder: String) = "folder:${Uri.encode(folder)}"
    }
}
