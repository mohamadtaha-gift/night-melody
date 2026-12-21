package com.nightmelody.pro

internal data class ArtistDiscoveryResult(
    val artist: String,
    val missingTracks: List<ArtistRelease>,
    val errorMessage: String? = null
)

/**
 * Performs an explicit catalog scan for followed artists.
 * Call from an IO dispatcher; the repository performs network requests.
 */
internal object ArtistDiscoveryRepository {
    fun scan(
        followedArtists: Set<String>,
        library: List<MusicTrack>,
        country: String
    ): List<ArtistDiscoveryResult> {
        val local = library.map { LocalTrackIdentity(it.title, it.artist, it.album) }
        return followedArtists.sortedWith(String.CASE_INSENSITIVE_ORDER).map { artist ->
            runCatching { ArtistReleaseRepository.search(artist, country) }
                .map { releases ->
                    val missing = MissingArtistTracks.find(
                        releases.map { CatalogTrackIdentity(it.title, it.artist, it.album) },
                        local
                    )
                    val byIdentity = releases.associateBy {
                        Triple(
                            MusicTextNormalizer.normalize(it.title),
                            MusicTextNormalizer.normalize(it.artist),
                            MusicTextNormalizer.normalize(it.album)
                        )
                    }
                    ArtistDiscoveryResult(
                        artist = artist,
                        missingTracks = missing.mapNotNull { candidate ->
                            byIdentity[Triple(
                                MusicTextNormalizer.normalize(candidate.title),
                                MusicTextNormalizer.normalize(candidate.artist),
                                MusicTextNormalizer.normalize(candidate.album)
                            )]
                        }
                    )
                }
                .getOrElse { failure ->
                    ArtistDiscoveryResult(
                        artist = artist,
                        missingTracks = emptyList(),
                        errorMessage = failure.message ?: "Catalog unavailable"
                    )
                }
        }
    }
}
