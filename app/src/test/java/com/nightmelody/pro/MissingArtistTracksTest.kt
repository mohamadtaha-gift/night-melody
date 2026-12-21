package com.nightmelody.pro

import org.junit.Assert.assertEquals
import org.junit.Test

class MissingArtistTracksTest {
    @Test
    fun returnsOnlyCatalogTracksMissingFromLibrary() {
        val catalog = listOf(
            CatalogTrackIdentity("Night Drive", "Example Artist", "After Dark"),
            CatalogTrackIdentity("Blue Hour", "Example Artist", "After Dark")
        )
        val library = listOf(
            LocalTrackIdentity("Night Drive", "Example Artist", "After Dark")
        )

        assertEquals(
            listOf(CatalogTrackIdentity("Blue Hour", "Example Artist", "After Dark")),
            MissingArtistTracks.find(catalog, library)
        )
    }

    @Test
    fun matchesPersianArabicVariantsAndIgnoresCaseAndWhitespace() {
        val catalog = listOf(CatalogTrackIdentity("كيان", "ARTIST", "Album"))
        val library = listOf(LocalTrackIdentity("کیان", "artist", "  Album  "))

        assertEquals(emptyList<CatalogTrackIdentity>(), MissingArtistTracks.find(catalog, library))
    }

    @Test
    fun unknownLocalAlbumDoesNotCreateFalseMissingSuggestion() {
        val catalog = listOf(CatalogTrackIdentity("Same Song", "Artist", "Known Album"))
        val library = listOf(LocalTrackIdentity("Same Song", "Artist"))

        assertEquals(emptyList<CatalogTrackIdentity>(), MissingArtistTracks.find(catalog, library))
    }

    @Test
    fun doesNotMatchDifferentArtistsOrDifferentKnownAlbums() {
        val catalog = listOf(
            CatalogTrackIdentity("Same Song", "Artist A", "Album A"),
            CatalogTrackIdentity("Same Song", "Artist A", "Album B")
        )
        val library = listOf(LocalTrackIdentity("Same Song", "Artist A", "Album A"))

        assertEquals(
            listOf(CatalogTrackIdentity("Same Song", "Artist A", "Album B")),
            MissingArtistTracks.find(catalog, library)
        )
    }

    @Test
    fun ignoresCatalogEntriesWithoutIdentityAndDeduplicatesResults() {
        val catalog = listOf(
            CatalogTrackIdentity("", "Artist"),
            CatalogTrackIdentity("New Song", "Artist"),
            CatalogTrackIdentity("New Song", "Artist")
        )

        assertEquals(
            listOf(CatalogTrackIdentity("New Song", "Artist")),
            MissingArtistTracks.find(catalog, emptyList())
        )
    }
}
