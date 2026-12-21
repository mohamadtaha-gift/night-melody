package com.nightmelody.pro

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

internal data class ArtistRelease(
    val title: String,
    val artist: String,
    val album: String,
    val releaseDate: String,
    val storeUrl: String
)

/**
 * Reads public catalog metadata from Apple's documented iTunes Search API.
 * No audio is downloaded; every result links back to the licensed store listing.
 */
internal object ArtistReleaseRepository {
    fun search(artist: String, country: String): List<ArtistRelease> {
        require(artist.isNotBlank()) { "Artist name is required" }
        val safeCountry = country.takeIf { it.matches(Regex("[A-Za-z]{2}")) }
            ?.uppercase(Locale.ROOT) ?: "US"
        val query = URLEncoder.encode(artist, "UTF-8")
        val connection = (URL(
            "https://itunes.apple.com/search?term=$query&entity=song&limit=50&country=$safeCountry&explicit=no"
        ).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "NightMelodyPro/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("Music catalog returned HTTP ${connection.responseCode}")
            }
            val payload = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val results = JSONObject(payload).optJSONArray("results") ?: return emptyList()
            val normalizedArtist = MusicTextNormalizer.normalize(artist)
            return (0 until results.length()).mapNotNull { index ->
                val item = results.optJSONObject(index) ?: return@mapNotNull null
                val resultArtist = item.optString("artistName").trim()
                val title = item.optString("trackName").trim()
                val storeUrl = item.optString("trackViewUrl").trim()
                if (
                    title.isBlank() ||
                    !storeUrl.startsWith("https://") ||
                    MusicTextNormalizer.normalize(resultArtist) != normalizedArtist ||
                    item.optString("trackExplicitness") == "explicit"
                ) return@mapNotNull null
                ArtistRelease(
                    title = title,
                    artist = resultArtist,
                    album = item.optString("collectionName").trim(),
                    releaseDate = item.optString("releaseDate").substringBefore('T'),
                    storeUrl = storeUrl
                )
            }.distinctBy { Triple(it.title, it.album, it.releaseDate) }
                .sortedByDescending { it.releaseDate }
                .take(12)
        } finally {
            connection.disconnect()
        }
    }
}
