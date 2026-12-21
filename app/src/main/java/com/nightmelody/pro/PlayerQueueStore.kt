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

/** Persists the playback queue and resume point locally; it never copies audio files. */
class PlayerQueueStore(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val prefs = appContext.getSharedPreferences("night_melody_queue", Context.MODE_PRIVATE)

    fun save(player: ExoPlayer) {
        val items = JSONArray()
        for (index in 0 until player.mediaItemCount) {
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
            .putInt("index", player.currentMediaItemIndex)
            .putLong("position", player.currentPosition.coerceAtLeast(0L))
            .putBoolean("shuffle", player.shuffleModeEnabled)
            .putInt("repeat", player.repeatMode)
            .apply()
    }

    /** Save the lightweight playback cursor without rebuilding the full queue JSON. */
    fun saveProgress(player: ExoPlayer) {
        prefs.edit()
            .putInt("index", player.currentMediaItemIndex)
            .putLong("position", player.currentPosition.coerceAtLeast(0L))
            .putBoolean("shuffle", player.shuffleModeEnabled)
            .putInt("repeat", player.repeatMode)
            .apply()
    }

    fun load(): QueueSnapshot? = runCatching {
        val json = JSONArray(prefs.getString("items", "[]") ?: "[]")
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
        val savedIndex = prefs.getInt("index", 0).coerceIn(0, json.length() - 1)
        val restoredCurrent = entries.firstOrNull { it.first >= savedIndex } ?: entries.last()
        val items = entries.map { it.second }
        QueueSnapshot(
            items = items,
            index = entries.indexOf(restoredCurrent),
            positionMs = if (restoredCurrent.first == savedIndex) {
                prefs.getLong("position", 0L).coerceAtLeast(0L)
            } else {
                0L
            },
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
}
