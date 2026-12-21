package com.nightmelody.pro

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Keeps the latest automatic artist-discovery results available to the UI.
 * The store intentionally contains catalog metadata and validated HTTPS store links only.
 */
internal object DiscoveredArtistTracksStore {
    private const val PREFS_NAME = "night_melody_discovery"
    private const val KEY_TRACKS = "discovered_tracks"
    private const val KEY_LAST_SCAN = "last_scan_at"

    fun save(context: Context, tracks: List<ArtistRelease>) {
        val json = JSONArray()
        ArtistDiscoveryPolicy.sanitize(tracks).forEach { track ->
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
                    add(
                        ArtistRelease(
                            title = item.optString("title"),
                            artist = item.optString("artist"),
                            album = item.optString("album"),
                            releaseDate = item.optString("releaseDate"),
                            storeUrl = item.optString("storeUrl")
                        )
                    )
                }
            }.let(ArtistDiscoveryPolicy::sanitize)
        }.getOrDefault(emptyList())
    }

    fun lastScanAt(context: Context): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_SCAN, 0L)
}
