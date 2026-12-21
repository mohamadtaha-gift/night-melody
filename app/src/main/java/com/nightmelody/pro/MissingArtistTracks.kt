package com.nightmelody.pro

internal data class CatalogTrackIdentity(
    val title: String,
    val artist: String,
    val album: String = ""
)

internal data class LocalTrackIdentity(
    val title: String,
    val artist: String,
    val album: String = ""
)

/**
 * Finds catalog entries that are not represented in the local library.
 *
 * Title and artist are required for a match. Album is used only to distinguish
 * same-title recordings when both sides provide an album name; this avoids
 * treating an unknown local album as proof that a catalog track is missing.
 */
internal object MissingArtistTracks {
    fun find(
        catalog: List<CatalogTrackIdentity>,
        library: List<LocalTrackIdentity>
    ): List<CatalogTrackIdentity> {
        val normalizedLibrary = library.mapNotNull { track ->
            val title = MusicTextNormalizer.normalize(track.title)
            val artist = MusicTextNormalizer.normalize(track.artist)
            if (title.isBlank() || artist.isBlank()) null
            else Triple(title, artist, MusicTextNormalizer.normalize(track.album))
        }
        return catalog.filter { candidate ->
            val title = MusicTextNormalizer.normalize(candidate.title)
            val artist = MusicTextNormalizer.normalize(candidate.artist)
            val album = MusicTextNormalizer.normalize(candidate.album)
            if (title.isBlank() || artist.isBlank()) return@filter false
            normalizedLibrary.none { (localTitle, localArtist, localAlbum) ->
                localTitle == title &&
                    localArtist == artist &&
                    (album.isBlank() || localAlbum.isBlank() || localAlbum == album)
            }
        }.distinctBy {
            Triple(
                MusicTextNormalizer.normalize(it.title),
                MusicTextNormalizer.normalize(it.artist),
                MusicTextNormalizer.normalize(it.album)
            )
        }
    }
}
