package com.nightmelody.pro

import android.content.Context

/** Local watchlist of artists selected by the listener for release discovery. */
internal class FollowedArtistsStore(context: Context) {
    private val prefs = context.getSharedPreferences("night_melody_followed_artists", Context.MODE_PRIVATE)

    fun artists(): Set<String> = prefs.getStringSet(KEY, emptySet()).orEmpty()
        .map(String::trim).filter(String::isNotBlank).toSet()

    fun isFollowed(artist: String): Boolean {
        val normalized = MusicTextNormalizer.normalize(artist)
        return normalized.isNotBlank() && artists().any { MusicTextNormalizer.normalize(it) == normalized }
    }

    fun setFollowed(artist: String, followed: Boolean): Set<String> {
        val clean = artist.trim().take(160)
        if (clean.isBlank()) return artists()
        val next = artists().toMutableSet()
        val normalized = MusicTextNormalizer.normalize(clean)
        next.removeAll { MusicTextNormalizer.normalize(it) == normalized }
        if (followed) next.add(clean)
        prefs.edit().putStringSet(KEY, next).apply()
        return next
    }

    companion object {
        private const val KEY = "artists"
    }
}
