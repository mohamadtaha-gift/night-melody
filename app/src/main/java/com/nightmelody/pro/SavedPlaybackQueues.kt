package com.nightmelody.pro

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import org.json.JSONArray
import org.json.JSONObject

/** Stores named playback queues independently from the active resume queue. */
class SavedPlaybackQueues(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("night_melody_saved_queues", Context.MODE_PRIVATE)

    fun names(): List<String> = prefs.getStringSet("names", emptySet()).orEmpty().toList().sorted()

    fun save(name: String, player: Player): Boolean {
        val cleanName = name.trim().take(48)
        // Keep the save and restore limits identical so we never create a queue
        // that this same implementation will later refuse to restore.
        if (cleanName.isBlank() || player.mediaItemCount !in 1..MAX_QUEUE_ITEMS) return false
        val items = JSONArray()
        for (index in 0 until player.mediaItemCount) {
            val item = player.getMediaItemAt(index)
            val metadata = item.mediaMetadata
            val uri = item.localConfiguration?.uri?.toString().orEmpty()
            val parsedUri = runCatching { Uri.parse(uri) }.getOrNull() ?: return false
            if (parsedUri.scheme?.lowercase() !in AUDIO_URI_SCHEMES) return false
            val artwork = metadata.artworkUri?.toString().orEmpty().takeIf { value ->
                value.isNotBlank() && runCatching {
                    Uri.parse(value).scheme?.lowercase() in ARTWORK_URI_SCHEMES
                }.getOrDefault(false)
            }.orEmpty()
            items.put(JSONObject().apply {
                put("uri", uri)
                put("id", item.mediaId)
                put("title", metadata.title?.toString().orEmpty())
                put("artist", metadata.artist?.toString().orEmpty())
                put("album", metadata.albumTitle?.toString().orEmpty())
                put("artwork", artwork)
            })
        }
        if (items.length() == 0) return false
        val snapshot = JSONObject().apply {
            put("items", items)
            put("index", player.currentMediaItemIndex.coerceIn(0, items.length() - 1))
            put("position", player.currentPosition.coerceAtLeast(0L))
            put("shuffle", player.shuffleModeEnabled)
            put("repeat", player.repeatMode)
        }
        val nextNames = names().toMutableSet().apply { add(cleanName) }
        prefs.edit().putString("queue_$cleanName", snapshot.toString())
            .putStringSet("names", nextNames).apply()
        return true
    }

    fun restore(name: String, player: Player): Boolean = runCatching {
        if (name !in names()) return false
        val raw = prefs.getString("queue_$name", null) ?: return false
        val snapshot = JSONObject(raw)
        val json = snapshot.optJSONArray("items") ?: return false
        if (json.length() !in 1..MAX_QUEUE_ITEMS) return false
        // Reject an incomplete snapshot instead of silently dropping entries and
        // restoring the saved current index against a different queue ordering.
        val items = (0 until json.length()).map { index ->
            val row = json.optJSONObject(index) ?: return false
            val uri = runCatching { Uri.parse(row.optString("uri")) }.getOrNull()
                ?: return false
            if (uri.scheme?.lowercase() !in AUDIO_URI_SCHEMES) return false
            val artwork = row.optString("artwork").takeIf { value ->
                value.isNotBlank() && runCatching {
                    Uri.parse(value).scheme?.lowercase() in ARTWORK_URI_SCHEMES
                }.getOrDefault(false)
            }
            MediaItem.Builder().setUri(uri).setMediaId(row.optString("id"))
                .setMediaMetadata(MediaMetadata.Builder()
                    .setTitle(row.optString("title"))
                    .setArtist(row.optString("artist"))
                    .setAlbumTitle(row.optString("album"))
                    .setArtworkUri(artwork?.let(Uri::parse))
                    .build())
                .build()
        }
        if (items.isEmpty()) return false
        val index = snapshot.optInt("index", 0).coerceIn(0, items.lastIndex)
        val position = snapshot.optLong("position", 0L).coerceAtLeast(0L)
        player.setMediaItems(items, index, position)
        player.shuffleModeEnabled = snapshot.optBoolean("shuffle", false)
        player.repeatMode = snapshot.optInt("repeat", Player.REPEAT_MODE_OFF)
            .coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL)
        player.prepare()
        player.play()
        true
    }.getOrDefault(false)

    fun delete(name: String) {
        if (name !in names()) return
        prefs.edit().remove("queue_$name")
            .putStringSet("names", names().toMutableSet().apply { remove(name) })
            .apply()
    }

    private companion object {
        const val MAX_QUEUE_ITEMS = 10_000
        val AUDIO_URI_SCHEMES = setOf("content", "file")
        val ARTWORK_URI_SCHEMES = setOf("content", "file", "android.resource")
    }
}
