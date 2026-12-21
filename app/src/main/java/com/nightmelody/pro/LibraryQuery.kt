package com.nightmelody.pro

import androidx.annotation.StringRes
import java.util.Locale

/**
 * Stable, locale-independent library ordering choices.
 *
 * UI labels are resources; persisted/business logic never depends on translated text.
 */
enum class LibrarySortMode(@StringRes val labelRes: Int) {
    TITLE(R.string.sort_title),
    ARTIST(R.string.sort_artist),
    ALBUM(R.string.sort_album),
    MOST_PLAYED(R.string.sort_popular),
    RECENTLY_PLAYED(R.string.sort_recent),
    DURATION(R.string.sort_duration)
}

/**
 * Applies the same search, favorites and ordering rules to every library surface.
 *
 * Counts and recency are passed in as snapshots so sorting never performs a
 * SharedPreferences read for every comparison.
 */
internal fun filterAndSortTracks(
    source: List<MusicTrack>,
    query: String,
    favoritesOnly: Boolean,
    favoriteIds: Set<Long>,
    sortMode: LibrarySortMode,
    playCounts: Map<Long, Int>,
    recentOrder: Map<Long, Int>
): List<MusicTrack> {
    val normalizedQuery = MusicTextNormalizer.normalize(query)
    val matchingTracks = source.filter { track ->
        val matchesQuery = normalizedQuery.isEmpty() ||
            MusicTextNormalizer.normalize(track.title).contains(normalizedQuery) ||
            MusicTextNormalizer.normalize(track.artist).contains(normalizedQuery) ||
            MusicTextNormalizer.normalize(track.album).contains(normalizedQuery)
        matchesQuery && (!favoritesOnly || track.id in favoriteIds)
    }

    return when (sortMode) {
        LibrarySortMode.ARTIST -> matchingTracks.sortedWith(
            compareBy<MusicTrack> { it.artist.lowercase(Locale.ROOT) }
                .thenBy { it.title.lowercase(Locale.ROOT) }
        )
        LibrarySortMode.ALBUM -> matchingTracks.sortedWith(
            compareBy<MusicTrack> { it.album.lowercase(Locale.ROOT) }
                .thenBy { it.title.lowercase(Locale.ROOT) }
                .thenBy { it.artist.lowercase(Locale.ROOT) }
        )
        LibrarySortMode.MOST_PLAYED -> matchingTracks.sortedWith(
            compareByDescending<MusicTrack> { playCounts[it.id] ?: 0 }
                .thenBy { it.title.lowercase(Locale.ROOT) }
        )
        LibrarySortMode.RECENTLY_PLAYED -> matchingTracks.sortedWith(
            compareBy<MusicTrack> { recentOrder[it.id] ?: Int.MAX_VALUE }
                .thenBy { it.title.lowercase(Locale.ROOT) }
        )
        LibrarySortMode.DURATION -> matchingTracks.sortedWith(
            compareByDescending<MusicTrack> { it.durationMs }
                .thenBy { it.title.lowercase(Locale.ROOT) }
        )
        LibrarySortMode.TITLE -> matchingTracks.sortedBy { it.title.lowercase(Locale.ROOT) }
    }
}
