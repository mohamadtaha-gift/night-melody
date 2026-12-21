package com.nightmelody.pro

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Keeps the latest automatic artist-discovery results available to the UI.
 * The store intentionally contains catalog metadata and HTTPS store links only.
 */
internal object DiscoveredArtistTracksStore {
    private const val PREFS_NAME = "night_melody_discovery"
    private const val KEY_TRACKS = "discovered_tracks"
    private const val KEY_LAST_SCAN = "last_scan_at"
    private const val MAX_TRACKS = 500

    fun save(context: Context, tracks: List<ArtistRelease>) {
        val unique = tracks.distinctBy {
            listOf(
                MusicTextNormalizer.normalize(it.artist),
                MusicTextNormalizer.normalize(it.title),
                MusicTextNormalizer.normalize(it.album)
            ).joinToString("|")
        }.take(MAX_TRACKS)
        val json = JSONArray()
        unique.forEach { track ->
            json.put(
                JSONObject()
                    .put("title", track.title)
                    .put("artist", track.artist)
                    .put("album", track.album)
                    .put("releaseDate", track.releaseDate)
                    .put("storeUrl", track.storeUrl)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TRACKS, json.toString())
            .putLong(KEY_LAST_SCAN, System.currentTimeMillis())
            .apply()
    }

    fun load(context: Context): List<ArtistRelease> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_TRACKS, null) ?: return emptyList()
        return runCatching {
            val json = JSONArray(raw)
            buildList {
                for (index in 0 until json.length()) {
                    val item = json.optJSONObject(index) ?: continue
                    val title = item.optString("title").trim()
                    val artist = item.optString("artist").trim()
                    val url = item.optString("storeUrl").trim()
                    if (title.isBlank() || artist.isBlank() ||
                        !url.startsWith("https://", ignoreCase = true)
                    ) continue
                    add(
                        ArtistRelease(
                            title = title,
                            artist = artist,
                            album = item.optString("album"),
                            releaseDate = item.optString("releaseDate"),
                            storeUrl = url
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun lastScanAt(context: Context): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_SCAN, 0L)
}
