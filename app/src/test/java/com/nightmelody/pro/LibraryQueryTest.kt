package com.nightmelody.pro

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryQueryTest {
    private val tracks = listOf(
        MusicTrack(1L, "Blue Moon", "Aster", "Night", 180_000L, Uri.EMPTY),
        MusicTrack(2L, "Amber Sky", "Boreal", "Dawn", 240_000L, Uri.EMPTY),
        MusicTrack(3L, "Blue Hour", "Boreal", "Night", 120_000L, Uri.EMPTY)
    )

    @Test
    fun filtersAcrossTitleArtistAndAlbumWithoutChangingSource() {
        val result = filterAndSortTracks(
            source = tracks,
            query = "  NIGHT ",
            favoritesOnly = false,
            favoriteIds = emptySet(),
            sortMode = LibrarySortMode.TITLE,
            playCounts = emptyMap(),
            recentOrder = emptyMap()
        )

        assertEquals(listOf(1L, 3L), result.map { it.id })
        assertEquals(listOf(1L, 2L, 3L), tracks.map { it.id })
    }

    @Test
    fun favoritesFilterIsAppliedBeforeSorting() {
        val result = filterAndSortTracks(
            source = tracks,
            query = "",
            favoritesOnly = true,
            favoriteIds = setOf(2L, 3L),
            sortMode = LibrarySortMode.DURATION,
            playCounts = emptyMap(),
            recentOrder = emptyMap()
        )

        assertEquals(listOf(2L, 3L), result.map { it.id })
    }

    @Test
    fun mostPlayedAndRecentModesUseProvidedSnapshots() {
        val popular = filterAndSortTracks(
            tracks, "", false, emptySet(), LibrarySortMode.MOST_PLAYED,
            mapOf(1L to 2, 2L to 8, 3L to 4), emptyMap()
        )
        val recent = filterAndSortTracks(
            tracks, "", false, emptySet(), LibrarySortMode.RECENTLY_PLAYED,
            emptyMap(), mapOf(3L to 0, 1L to 1)
        )

        assertEquals(listOf(2L, 3L, 1L), popular.map { it.id })
        assertEquals(listOf(3L, 1L, 2L), recent.map { it.id })
    }

    @Test
    fun emptyQueryReturnsAllTracksAndUnknownFavoriteReturnsNone() {
        val all = filterAndSortTracks(
            tracks, "  ", false, emptySet(), LibrarySortMode.TITLE, emptyMap(), emptyMap()
        )
        val none = filterAndSortTracks(
            tracks, "", true, setOf(999L), LibrarySortMode.TITLE, emptyMap(), emptyMap()
        )

        assertEquals(3, all.size)
        assertTrue(none.isEmpty())
        assertFalse(all.isEmpty())
    }
}
