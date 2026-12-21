package com.nightmelody.pro

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class QueueSnapshot(
    val items: List<MediaItem>,
    val index: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeatMode: Int
)

/** Persists a bounded playback queue and resume point locally; it never copies audio files. */
class PlayerQueueStore(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val prefs = appContext.getSharedPreferences("night_melody_queue", Context.MODE_PRIVATE)

    fun save(player: ExoPlayer) {
        val window = QueueRestorePolicy.window(
            itemCount = player.mediaItemCount,
            currentIndex = player.currentMediaItemIndex,
            maxItems = MAX_QUEUE_ITEMS
        ) ?: run {
            if (player.mediaItemCount == 0) {
                prefs.edit()
                    .putString("items", "[]")
                    .putInt("index", 0)
                    .putInt("window_start", 0)
                    .putInt("window_size", 0)
                    .putLong("position", 0L)
                    .apply()
            }
            return
        }
        val items = JSONArray()
        for (index in window.startIndex until window.endExclusive) {
            val item = player.getMediaItemAt(index)
            val metadata = item.mediaMetadata
            items.put(JSONObject().apply {
                put("uri", item.localConfiguration?.uri?.toString().orEmpty())
                put("id", item.mediaId)
                put("title", metadata.title?.toString().orEmpty())
                put("artist", metadata.artist?.toString().orEmpty())
                put("album", metadata.albumTitle?.toString().orEmpty())
                put("artwork", metadata.artworkUri?.toString().orEmpty())
            })
        }
        prefs.edit()
            .putString("items", items.toString())
            .putInt("index", window.currentIndexInWindow)
            .putInt("window_start", window.startIndex)
            .putInt("window_size", items.length())
            .putLong("position", player.currentPosition.coerceAtLeast(0L))
            .putBoolean("shuffle", player.shuffleModeEnabled)
            .putInt("repeat", player.repeatMode)
            .apply()
    }

    /** Save the cursor cheaply, rebuilding the bounded snapshot only when needed. */
    fun saveProgress(player: ExoPlayer) {
        val currentIndex = player.currentMediaItemIndex
        if (currentIndex !in 0 until player.mediaItemCount) return
        val windowStart = prefs.getInt("window_start", 0)
        val windowSize = prefs.getInt("window_size", 0)
        // Advancing beyond a 10k-item snapshot does not change the ExoPlayer timeline,
        // so waiting for onTimelineChanged would leave the saved queue stuck behind.
        if (QueueRestorePolicy.needsWindowRecenter(
                currentIndex = currentIndex,
                itemCount = player.mediaItemCount,
                windowStart = windowStart,
                windowSize = windowSize
            )
        ) {
            save(player)
            return
        }
        val relativeIndex = currentIndex - windowStart
        prefs.edit()
            .putInt("index", relativeIndex)
            .putLong("position", player.currentPosition.coerceAtLeast(0L))
            .putBoolean("shuffle", player.shuffleModeEnabled)
            .putInt("repeat", player.repeatMode)
            .apply()
    }

    fun load(): QueueSnapshot? = runCatching {
        val json = JSONArray(prefs.getString("items", "[]") ?: "[]")
        if (json.length() !in 1..MAX_QUEUE_ITEMS) return null
        val entries = (0 until json.length()).mapNotNull { index ->
            val row = json.optJSONObject(index) ?: return@mapNotNull null
            val uri = row.optString("uri").takeIf(::isRestorableAudioUri)
                ?: return@mapNotNull null
            if (!isAudioUriAvailable(Uri.parse(uri))) return@mapNotNull null
            val artwork = row.optString("artwork").takeIf(::isRestorableArtworkUri)
            val item = MediaItem.Builder()
                .setUri(Uri.parse(uri))
                .setMediaId(row.optString("id"))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(row.optString("title"))
                        .setArtist(row.optString("artist"))
                        .setAlbumTitle(row.optString("album"))
                        .setArtworkUri(artwork?.let(Uri::parse))
                        .build()
                ).build()
            index to item
        }
        if (entries.isEmpty()) return null
        val selection = QueueRestorePolicy.select(
            savedIndex = prefs.getInt("index", 0),
            savedPositionMs = prefs.getLong("position", 0L),
            survivingOriginalIndices = entries.map { it.first }
        ) ?: return null
        val items = entries.map { it.second }
        QueueSnapshot(
            items = items,
            index = selection.restoredIndex,
            positionMs = selection.positionMs,
            shuffle = prefs.getBoolean("shuffle", false),
            repeatMode = prefs.getInt("repeat", Player.REPEAT_MODE_OFF)
                .coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL)
        )
    }.getOrNull()

    private fun isRestorableAudioUri(value: String): Boolean {
        if (value.isBlank()) return false
        return runCatching {
            Uri.parse(value).scheme?.lowercase() in setOf("content", "file")
        }.getOrDefault(false)
    }

    /**
     * Drop queue entries that the platform can confirm no longer exist.
     * A null cursor or permission/provider exception is treated as unknown, not deleted,
     * so a temporary provider issue does not silently erase a valid queue entry.
     */
    private fun isAudioUriAvailable(uri: Uri): Boolean {
        return when (uri.scheme?.lowercase()) {
            "file" -> uri.path?.let { File(it).isFile } ?: false
            "content" -> runCatching {
                resolver.query(
                    uri,
                    arrayOf(MediaStore.Audio.Media._ID),
                    null,
                    null,
                    null
                )?.use { cursor -> cursor.moveToFirst() } ?: true
            }.getOrDefault(true)
            else -> false
        }
    }

    private fun isRestorableArtworkUri(value: String): Boolean {
        if (value.isBlank()) return false
        return runCatching {
            Uri.parse(value).scheme?.lowercase() in setOf("content", "file", "android.resource")
        }.getOrDefault(false)
    }

    private companion object {
        const val MAX_QUEUE_ITEMS = 10_000
    }
}
