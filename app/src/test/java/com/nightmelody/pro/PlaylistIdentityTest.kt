package com.nightmelody.pro

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistIdentityTest {
    @Test
    fun favoritesPlaylistUsesStableInternalIdentity() {
        assertTrue(isFavoritesPlaylist(FAVORITES_PLAYLIST_KEY))
    }

    @Test
    fun ordinaryPlaylistNamesAreNotTreatedAsFavorites() {
        assertFalse(isFavoritesPlaylist("Road trip"))
        assertFalse(isFavoritesPlaylist("علاقه‌مندی‌ها"))
        assertFalse(isFavoritesPlaylist(null))
    }
}
