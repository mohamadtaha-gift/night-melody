package com.nightmelody.pro

import androidx.annotation.StringRes

enum class AppDestination(
    @StringRes val titleRes: Int,
    @StringRes val headingRes: Int
) {
    HOME(R.string.nav_home, R.string.heading_home),
    TRACKS(R.string.nav_tracks, R.string.heading_tracks),
    ALBUMS(R.string.nav_albums, R.string.heading_albums),
    ARTISTS(R.string.nav_artists, R.string.heading_artists),
    FOLDERS(R.string.nav_folders, R.string.heading_folders),
    HISTORY(R.string.nav_history, R.string.heading_history),
    PLAYLISTS(R.string.nav_playlists, R.string.heading_playlists),
    LYRICS(R.string.nav_lyrics, R.string.heading_lyrics),
    BROWSER(R.string.nav_browser, R.string.heading_browser),
    SETTINGS(R.string.nav_settings, R.string.heading_settings)
}
