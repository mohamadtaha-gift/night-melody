package com.nightmelody.pro

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

/**
 * Converts a library model into the canonical Media3 queue representation.
 *
 * Keeping this mapping outside Compose ensures every playback entry point
 * supplies the same stable media ID and metadata to the playback service.
 */
internal fun MusicTrack.toMediaItem(): MediaItem =
    MediaItem.Builder()
        .setUri(uri)
        .setMediaId(id.toString())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(albumArtUri)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .build()
        )
        .build()

internal fun List<MusicTrack>.toMediaItems(): List<MediaItem> =
    map(MusicTrack::toMediaItem)
