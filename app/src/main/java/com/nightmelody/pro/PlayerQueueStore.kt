package com.nightmelody.pro

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import org.json.JSONArray
import org.json.JSONObject

data class QueueSnapshot(
    val items: List<MediaItem>,
    val index: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeatMode: Int
)

/** Persists the playback queue and resume point locally; it never copies audio files. */
class PlayerQueueStore(context: Context) {
    private val prefs = context.getSharedPreferences("night_melody_queue", Context.MODE_PRIVATE)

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

    fun load(): QueueSnapshot? = runCatching {
        val json = JSONArray(prefs.getString("items", "[]") ?: "[]")
        val items = (0 until json.length()).mapNotNull { index ->
            val row = json.optJSONObject(index) ?: return@mapNotNull null
            val uri = row.optString("uri").takeIf(::isRestorableAudioUri)
                ?: return@mapNotNull null
            val artwork = row.optString("artwork").takeIf(::isRestorableArtworkUri)
            MediaItem.Builder()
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
        }
        if (items.isEmpty()) return null
        QueueSnapshot(
            items = items,
            index = prefs.getInt("index", 0).coerceIn(0, items.lastIndex),
            positionMs = prefs.getLong("position", 0L).coerceAtLeast(0L),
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

    private fun isRestorableArtworkUri(value: String): Boolean {
        if (value.isBlank()) return false
        return runCatching {
            Uri.parse(value).scheme?.lowercase() in setOf("content", "file", "android.resource")
        }.getOrDefault(false)
    }
}
