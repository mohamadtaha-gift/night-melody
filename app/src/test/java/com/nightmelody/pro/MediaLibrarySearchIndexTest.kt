package com.nightmelody.pro

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaLibrarySearchIndexTest {
    private val tracks = listOf(
        MusicTrack(1L, "Blue Moon", "Aster", "Night Sessions", 180_000L, Uri.EMPTY),
        MusicTrack(2L, "Amber Sky", "Boreal", "Morning", 240_000L, Uri.EMPTY),
        MusicTrack(3L, "Night Drive", "Aster", "City Lights", 210_000L, Uri.EMPTY)
    )

    @Test
    fun searchesTitleArtistAndAlbumCaseInsensitively() {
        val index = MediaLibrarySearchIndex(tracks)

        assertEquals(listOf(1L), index.search("BLUE").map { it.id })
        assertEquals(listOf(1L, 3L), index.search("aster").map { it.id })
        assertEquals(listOf(1L), index.search("sessions").map { it.id })
    }

    @Test
    fun trimsQueriesAndReturnsEmptyForBlankOrUnmatchedText() {
        val index = MediaLibrarySearchIndex(tracks)

        assertEquals(listOf(2L), index.search("  AMBER  ").map { it.id })
        assertTrue(index.search("  ").isEmpty())
        assertTrue(index.search("not present").isEmpty())
    }
}
