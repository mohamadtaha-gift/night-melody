package com.nightmelody.pro

import java.net.URI

/**
 * Pure validation and identity rules shared by discovery persistence and notifications.
 * Catalog entries are metadata only; only absolute HTTPS store links are accepted.
 */
internal object ArtistDiscoveryPolicy {
    private const val MAX_STORED_TRACKS = 500

    fun fingerprint(release: ArtistRelease): String = listOf(
        MusicTextNormalizer.normalize(release.artist),
        MusicTextNormalizer.normalize(release.title),
        MusicTextNormalizer.normalize(release.album)
    ).joinToString("\u001f")

    fun newlyDiscoveredFingerprints(current: Set<String>, previouslyNotified: Set<String>): Set<String> =
        current - previouslyNotified

    fun isSafeStoreUrl(value: String): Boolean = runCatching {
        val uri = URI(value.trim())
        uri.isAbsolute &&
            uri.scheme.equals("https", ignoreCase = true) &&
            !uri.host.isNullOrBlank() &&
            uri.userInfo == null
    }.getOrDefault(false)

    fun sanitize(releases: List<ArtistRelease>): List<ArtistRelease> =
        releases.asSequence()
            .map { it.copy(title = it.title.trim(), artist = it.artist.trim(), storeUrl = it.storeUrl.trim()) }
            .filter { it.title.isNotBlank() && it.artist.isNotBlank() && isSafeStoreUrl(it.storeUrl) }
            .distinctBy(::fingerprint)
            .take(MAX_STORED_TRACKS)
            .toList()
}
