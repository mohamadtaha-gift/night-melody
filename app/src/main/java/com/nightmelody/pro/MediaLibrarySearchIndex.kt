package com.nightmelody.pro

import java.util.Locale

/**
 * Immutable search snapshot rebuilt only when the MediaStore library changes.
 * Pre-normalizing searchable fields avoids repeated case-folding across queries.
 */
internal class MediaLibrarySearchIndex(tracks: List<MusicTrack>) {
    private data class Entry(
        val track: MusicTrack,
        val title: String,
        val artist: String,
        val album: String
    )

    private val entries = tracks.map { track ->
        Entry(
            track = track,
            title = MusicTextNormalizer.normalize(track.title),
            artist = MusicTextNormalizer.normalize(track.artist),
            album = MusicTextNormalizer.normalize(track.album)
        )
    }

    fun search(query: String): List<MusicTrack> {
        val normalized = MusicTextNormalizer.normalize(query)
        if (normalized.isEmpty()) return emptyList()
        return entries.asSequence()
            .filter { entry ->
                entry.title.contains(normalized) ||
                    entry.artist.contains(normalized) ||
                    entry.album.contains(normalized)
            }
            .map(Entry::track)
            .toList()
    }
}
