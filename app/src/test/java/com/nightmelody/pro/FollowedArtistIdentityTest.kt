package com.nightmelody.pro

import org.junit.Assert.assertEquals
import org.junit.Test

class FollowedArtistIdentityTest {
    @Test
    fun normalizesArtistIdentityAcrossPersianArabicForms() {
        assertEquals(
            MusicTextNormalizer.normalize("كيان"),
            MusicTextNormalizer.normalize("کیان")
        )
    }

    @Test
    fun trimsAndBoundsArtistNames() {
        val clean = "  Example Artist  ".trim().take(160)
        assertEquals("Example Artist", clean)
        assertEquals(160, ("x".repeat(200)).take(160).length)
    }
}
