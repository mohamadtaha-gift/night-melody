package com.nightmelody.pro

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight local persistence for user collections. All data stays on-device.
 * Track IDs are MediaStore IDs; missing files are filtered when a playlist is loaded.
 */
class LibraryCollections(context: Context) {
    private val prefs = context.getSharedPreferences("night_melody_library", Context.MODE_PRIVATE)

    fun favorites(): Set<Long> = prefs.getStringSet("favorites", emptySet())
        .orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    fun setFavorite(trackId: Long, favorite: Boolean) {
        val next = favorites().toMutableSet()
        if (favorite) next.add(trackId) else next.remove(trackId)
        prefs.edit().putStringSet("favorites", next.map(Long::toString).toSet()).apply()
    }

    fun playlists(): List<String> = prefs.getStringSet("playlist_names", emptySet())
        .orEmpty().toList().sorted()

    fun createPlaylist(name: String): Boolean {
        val clean = normalizePlaylistName(name)
        if (clean.isBlank() || clean in playlists()) return false
        val names = playlists().toMutableSet().apply { add(clean) }
        prefs.edit().putStringSet("playlist_names", names).putString("playlist_$clean", "[]").apply()
        return true
    }


    fun renamePlaylist(oldName: String, newName: String): Boolean {
        val clean = normalizePlaylistName(newName)
        if (oldName !in playlists() || clean.isBlank() || (clean != oldName && clean in playlists())) return false
        if (clean == oldName) return true
        val ids = playlistTrackIds(oldName)
        val art = playlistArtwork(oldName)
        val names = playlists().toMutableSet().apply { remove(oldName); add(clean) }
        prefs.edit().putStringSet("playlist_names", names)
            .putString("playlist_$clean", JSONArray(ids).toString())
            .remove("playlist_$oldName")
            .apply()
        if (art != null) setPlaylistArtwork(clean, art)
        prefs.edit().remove("playlist_art_$oldName").apply()
        return true
    }

    fun playlistArtwork(name: String): android.net.Uri? =
        prefs.getString("playlist_art_$name", null)?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }

    fun setPlaylistArtwork(name: String, uri: android.net.Uri?) {
        if (name !in playlists()) return
        prefs.edit().apply {
            if (uri == null) remove("playlist_art_$name")
            else putString("playlist_art_$name", uri.toString())
        }.apply()
    }


    fun albumArtworkKey(album: String, artist: String): String = "$album\u001F$artist"

    fun albumArtwork(album: String, artist: String): android.net.Uri? =
        prefs.getString("album_art_${albumArtworkKey(album, artist)}", null)
            ?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }

    fun setAlbumArtwork(album: String, artist: String, uri: android.net.Uri?) {
        val key = albumArtworkKey(album, artist)
        prefs.edit().apply {
            if (uri == null) remove("album_art_$key")
            else putString("album_art_$key", uri.toString())
        }.apply()
    }

    fun deletePlaylist(name: String) {
        val names = playlists().toMutableSet().apply { remove(name) }
        prefs.edit().putStringSet("playlist_names", names).remove("playlist_$name").remove("playlist_art_$name").apply()
    }

    fun playlistTrackIds(name: String): List<Long> {
        val raw = prefs.getString("playlist_$name", "[]") ?: "[]"
        return runCatching {
            val json = JSONArray(raw)
            (0 until json.length()).mapNotNull { json.optLong(it).takeIf { id -> id > 0L } }
        }.getOrDefault(emptyList())
    }

    fun addToPlaylist(name: String, trackId: Long) {
        if (name !in playlists() || trackId <= 0L) return
        val ids = playlistTrackIds(name).toMutableList()
        if (trackId !in ids) ids.add(trackId)
        prefs.edit().putString("playlist_$name", JSONArray(ids).toString()).apply()
    }

    fun removeFromPlaylist(name: String, trackId: Long) {
        val ids = playlistTrackIds(name).filterNot { it == trackId }
        prefs.edit().putString("playlist_$name", JSONArray(ids).toString()).apply()
    }

    fun recordPlay(trackId: Long) {
        val plays = prefs.getString("play_counts", "{}") ?: "{}"
        val json = runCatching { JSONObject(plays) }.getOrElse { JSONObject() }
        json.put(trackId.toString(), json.optInt(trackId.toString(), 0) + 1)
        val history = recentlyPlayed().filterNot { it == trackId }.toMutableList()
        history.add(0, trackId)
        prefs.edit().putString("play_counts", json.toString())
            .putString("recent_history", JSONArray(history.take(200)).toString())
            .putLong("last_played_track", trackId)
            .putLong("last_played_at", System.currentTimeMillis()).apply()
    }

    fun recentlyPlayed(): List<Long> {
        val raw = prefs.getString("recent_history", "[]") ?: "[]"
        return runCatching {
            val json = JSONArray(raw)
            (0 until json.length()).mapNotNull { json.optLong(it).takeIf { id -> id > 0L } }
        }.getOrDefault(emptyList())
    }

    /** Clears the listening timeline without changing lifetime play counts or favorites. */
    fun clearHistory() {
        prefs.edit()
            .putString("recent_history", "[]")
            .remove("last_played_track")
            .remove("last_played_at")
            .apply()
    }

    /** Reads the play-count index once for sorting large libraries. */
    fun playCounts(): Map<Long, Int> {
        val json = runCatching { JSONObject(prefs.getString("play_counts", "{}") ?: "{}") }
            .getOrElse { JSONObject() }
        val result = mutableMapOf<Long, Int>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val trackId = key.toLongOrNull() ?: continue
            result[trackId] = json.optInt(key, 0).coerceAtLeast(0)
        }
        return result
    }

    fun playCount(trackId: Long): Int = playCounts()[trackId] ?: 0

    fun lastPlayedTrack(): Long = prefs.getLong("last_played_track", -1L)

    fun exportJson(): String {
        val root = JSONObject()
        root.put("version", 3)
        root.put("favorites", JSONArray(favorites().toList()))
        val lists = JSONObject()
        val covers = JSONObject()
        playlists().forEach {
            lists.put(it, JSONArray(playlistTrackIds(it)))
            playlistArtwork(it)?.let { uri -> covers.put(it, uri.toString()) }
        }
        root.put("playlists", lists)
        root.put("playlist_artwork", covers)
        val albumCovers = JSONObject()
        prefs.all.forEach { (key, value) ->
            if (key.startsWith("album_art_") && value is String) albumCovers.put(key, value)
        }
        root.put("album_artwork", albumCovers)
        root.put("play_counts", JSONObject(prefs.getString("play_counts", "{}") ?: "{}"))
        root.put("recent_history", JSONArray(recentlyPlayed()))
        root.put("last_played_track", lastPlayedTrack())
        root.put("last_played_at", prefs.getLong("last_played_at", 0L).coerceAtLeast(0L))
        return root.toString(2)
    }

    fun importJson(content: String): Boolean = runCatching {
        if (content.length > 2 * 1024 * 1024) return false
        val root = JSONObject(content)
        val backupVersion = root.optInt("version", -1)
        if (backupVersion !in 1..3) return false
        val favoritesJson = root.optJSONArray("favorites") ?: return false
        val lists = root.optJSONObject("playlists") ?: return false
        val covers = root.optJSONObject("playlist_artwork") ?: JSONObject()
        val albumCovers = root.optJSONObject("album_artwork") ?: JSONObject()
        if (lists.length() > 500 || favoritesJson.length() > 100_000) return false
        val names = mutableSetOf<String>()
        val editor = prefs.edit()
        val existingKeys = prefs.all.keys
        existingKeys.filter { it.startsWith("playlist_") || it.startsWith("playlist_art_") || it.startsWith("album_art_") }
            .forEach(editor::remove)
        val listNames = lists.names() ?: JSONArray()
        for (i in 0 until listNames.length()) {
            val originalName = listNames.optString(i)
            val name = originalName.trim().take(48)
            if (name.isBlank() || !names.add(name)) return false
            val tracks = lists.optJSONArray(originalName) ?: return false
            if (tracks.length() > 10_000) return false
            val cleanIds = JSONArray()
            for (index in 0 until tracks.length()) {
                val id = tracks.optLong(index, -1L)
                if (id > 0L) cleanIds.put(id)
            }
            editor.putString("playlist_$name", cleanIds.toString())
            val cover = covers.optString(originalName).takeIf(::isSafeArtworkUri)
            if (cover != null) editor.putString("playlist_art_$name", cover)
        }
        val favorites = (0 until favoritesJson.length())
            .mapNotNull { favoritesJson.optLong(it, -1L).takeIf { id -> id > 0L } }
        val albumKeys = albumCovers.keys()
        while (albumKeys.hasNext()) {
            val key = albumKeys.next()
            val value = albumCovers.optString(key)
            if (key.startsWith("album_art_") && isSafeArtworkUri(value)) editor.putString(key, value)
        }
        val rawPlayCounts = root.optJSONObject("play_counts") ?: JSONObject()
        val playCounts = JSONObject()
        val countKeys = rawPlayCounts.keys()
        while (countKeys.hasNext()) {
            val key = countKeys.next()
            val trackId = key.toLongOrNull() ?: continue
            if (trackId > 0L) playCounts.put(key, rawPlayCounts.optInt(key, 0).coerceIn(0, 1_000_000))
        }
        val rawHistory = root.optJSONArray("recent_history") ?: JSONArray()
        val historyIds = LinkedHashSet<Long>()
        for (index in 0 until minOf(rawHistory.length(), 200)) {
            val id = rawHistory.optLong(index, -1L)
            if (id > 0L) historyIds.add(id)
        }
        val restoredLastPlayed = root.optLong("last_played_track", historyIds.firstOrNull() ?: -1L)
            .takeIf { it > 0L && it in historyIds }
            ?: historyIds.firstOrNull()
            ?: -1L
        val restoredLastPlayedAt = root.optLong("last_played_at", 0L).coerceAtLeast(0L)
        editor.putStringSet("favorites", favorites.take(100_000).map(Long::toString).toSet())
            .putStringSet("playlist_names", names)
            .putString("play_counts", playCounts.toString())
            .putString("recent_history", JSONArray(historyIds).toString())
            .putLong("last_played_track", restoredLastPlayed)
            .putLong("last_played_at", restoredLastPlayedAt)
            .apply()
        true
    }.getOrDefault(false)

    private fun isSafeArtworkUri(value: String): Boolean {
        if (value.isBlank()) return false
        return runCatching {
            android.net.Uri.parse(value).scheme?.lowercase() in setOf("content", "file", "android.resource")
        }.getOrDefault(false)
    }
}
