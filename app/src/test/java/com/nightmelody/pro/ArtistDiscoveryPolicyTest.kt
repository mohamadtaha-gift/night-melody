package com.nightmelody.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistDiscoveryPolicyTest {
    private fun release(
        title: String = "Night Drive",
        artist: String = "Example Artist",
        album: String = "After Dark",
        url: String = "https://music.example/track/1"
    ) = ArtistRelease(title, artist, album, "2026-01-01", url)

    @Test
    fun doesNotReplayOldDiscoveriesAfterNotificationPermissionChanges() {
        val current = setOf("old", "new")
        val previouslyNotified = setOf("old")
        assertEquals(setOf("new"), ArtistDiscoveryPolicy.newlyDiscoveredFingerprints(current, previouslyNotified))
    }

    @Test
    fun acceptsOnlyAbsoluteHttpsLinksWithAHostAndWithoutUserInfo() {
        assertTrue(ArtistDiscoveryPolicy.isSafeStoreUrl("https://music.example/song?id=1"))
        assertFalse(ArtistDiscoveryPolicy.isSafeStoreUrl("http://music.example/song"))
        assertFalse(ArtistDiscoveryPolicy.isSafeStoreUrl("javascript:alert(1)"))
        assertFalse(ArtistDiscoveryPolicy.isSafeStoreUrl("//music.example/song"))
        assertFalse(ArtistDiscoveryPolicy.isSafeStoreUrl("https:///missing-host"))
        assertFalse(ArtistDiscoveryPolicy.isSafeStoreUrl("https://user:pass@music.example/song"))
    }

    @Test
    fun sanitizesBlankMetadataAndDeduplicatesNormalizedIdentities() {
        val clean = ArtistDiscoveryPolicy.sanitize(
            listOf(
                release(title = "  Night Drive  "),
                release(title = "night drive", artist = "EXAMPLE ARTIST"),
                release(title = " "),
                release(artist = ""),
                release(url = "http://music.example/song")
            )
        )

        assertEquals(listOf(release(title = "Night Drive")), clean)
    }

    @Test
    fun fingerprintNormalizesPersianArabicVariants() {
        assertEquals(
            ArtistDiscoveryPolicy.fingerprint(release(title = "كيان", artist = "كريم")),
            ArtistDiscoveryPolicy.fingerprint(release(title = "کیان", artist = "کریم"))
        )
    }

    @Test
    fun storagePolicyCapsResultsAtFiveHundred() {
        val entries = (1..510).map { release(title = "Track $it") }
        assertEquals(500, ArtistDiscoveryPolicy.sanitize(entries).size)
    }
}
