package com.nightmelody.pro

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.content.Intent
import android.net.Uri
import java.util.Locale

private const val ALBUM_GROUP_SEPARATOR = "\u001F"

private fun folderDisplayName(path: String): String =
    path.trimEnd('/').substringAfterLast('/').ifBlank { path }

private fun groupDisplayName(destination: AppDestination, key: String): String =
    if (destination == AppDestination.ALBUMS) key.substringBefore(ALBUM_GROUP_SEPARATOR) else
        if (destination == AppDestination.FOLDERS) folderDisplayName(key) else key

@Composable
fun LibraryGroupsScreen(
    destination: AppDestination,
    tracks: List<MusicTrack>,
    onPlay: (MusicTrack, List<MusicTrack>) -> Unit,
    modifier: Modifier = Modifier,
    collections: LibraryCollections? = null,
    artworkRevision: Int = 0,
    onChooseAlbumArtwork: (String, String) -> Unit = { _, _ -> },
    onDetailChanged: (Boolean) -> Unit = {},
    followedArtists: Set<String> = emptySet(),
    onToggleFollowArtist: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDiscovery by remember { mutableStateOf(false) }
    var discoveryLoading by remember { mutableStateOf(false) }
    var discoveryResults by remember { mutableStateOf<List<ArtistRelease>>(emptyList()) }
    var discoveryError by remember { mutableStateOf<String?>(null) }
    var sortByCount by rememberSaveable(destination) { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val unknown = when (destination) {
        AppDestination.ALBUMS -> stringResource(R.string.unknown_album)
        AppDestination.ARTISTS -> stringResource(R.string.unknown_artist)
        else -> stringResource(R.string.unknown_folder)
    }
    val grouped = remember(tracks, destination, unknown) {
        tracks.groupBy { track ->
            when (destination) {
                AppDestination.ALBUMS -> {
                    val album = track.album.takeIf { it.isNotBlank() } ?: unknown
                    val artist = track.artist.takeIf { it.isNotBlank() } ?: unknown
                    "$album$ALBUM_GROUP_SEPARATOR$artist"
                }
                AppDestination.ARTISTS -> track.artist.takeIf { it.isNotBlank() } ?: unknown
                else -> track.folderPath?.trimEnd('/')?.takeIf { it.isNotBlank() } ?: unknown
            }
        }.toSortedMap(Comparator { first, second ->
            val insensitive = first.compareTo(second, ignoreCase = true)
            if (insensitive != 0) insensitive else first.compareTo(second)
        })
    }
    val groupEntries = remember(grouped, sortByCount) {
        if (sortByCount) grouped.entries.sortedWith(
            compareByDescending<Map.Entry<String, List<MusicTrack>>> { it.value.size }
                .thenBy { it.key.lowercase(Locale.ROOT) }
        ) else grouped.entries.toList()
    }
    var selectedGroup by rememberSaveable(destination) { mutableStateOf<String?>(null) }
    val groupListState = rememberLazyListState()
    val detailListState = rememberLazyListState()
    val selectedTracks = selectedGroup?.let { grouped[it].orEmpty() }.orEmpty()
    LaunchedEffect(selectedGroup) {
        if (selectedGroup != null) detailListState.scrollToItem(0)
        onDetailChanged(selectedGroup != null)
    }
    BackHandler(enabled = selectedGroup != null) { selectedGroup = null }
    val heading = when (destination) {
        AppDestination.ALBUMS -> stringResource(R.string.heading_albums)
        AppDestination.ARTISTS -> stringResource(R.string.heading_artists)
        else -> stringResource(R.string.heading_folders)
    }

    Column(modifier.fillMaxSize()) {
        if (selectedGroup != null) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedGroup = null }) {
                    Icon(Icons.Default.ArrowBack, stringResource(R.string.back), tint = Color(0xFFE6C47A))
                }
                Column(Modifier.weight(1f)) {
                    Text(groupDisplayName(destination, selectedGroup.orEmpty()), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (destination == AppDestination.ALBUMS) {
                        Text(selectedTracks.firstOrNull()?.artist.orEmpty(), color = Color(0xFFE6C47A), fontSize = 11.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(androidx.compose.ui.res.pluralStringResource(R.plurals.group_track_count, selectedTracks.size, selectedTracks.size), color = Color(0xFFB9A9D0), fontSize = 11.sp)
                }
                if (destination == AppDestination.ALBUMS) {
                    IconButton(onClick = {
                        val first = selectedTracks.firstOrNull()
                        if (first != null) onChooseAlbumArtwork(first.album, first.artist)
                    }) { Icon(Icons.Default.Image, stringResource(R.string.choose_album_artwork), tint = Color(0xFFE6C47A)) }
                }
            }
            if (destination == AppDestination.ALBUMS || destination == AppDestination.ARTISTS) {
                val heroTrack = selectedTracks.firstOrNull()
                if (heroTrack != null) {
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF342447), Color(0xFF171120))),
                                RoundedCornerShape(20.dp)
                            )
                            .border(
                                1.dp,
                                Brush.linearGradient(listOf(Color(0xFF9A75C5), Color(0xFFB99758), Color(0xFF514067))),
                                RoundedCornerShape(20.dp)
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtwork(
                            if (destination == AppDestination.ALBUMS) {
                                collections?.albumArtwork(heroTrack.album, heroTrack.artist) ?: heroTrack.albumArtUri
                            } else heroTrack.albumArtUri,
                            Modifier.size(84.dp),
                            RoundedCornerShape(16.dp)
                        )
                        Spacer(Modifier.size(14.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                groupDisplayName(destination, selectedGroup.orEmpty()),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (destination == AppDestination.ALBUMS) heroTrack.artist else heroTrack.title,
                                color = Color(0xFFE6C47A),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                androidx.compose.ui.res.pluralStringResource(R.plurals.group_track_count, selectedTracks.size, selectedTracks.size),
                                color = Color(0xFFB9A9D0),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
            if (destination == AppDestination.ARTISTS) {
                val artistName = selectedGroup.orEmpty()
                val isFollowed = followedArtists.any {
                    MusicTextNormalizer.normalize(it) == MusicTextNormalizer.normalize(artistName)
                }
                Button(
                    onClick = { onToggleFollowArtist(artistName) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(if (isFollowed) R.string.unfollow_artist else R.string.follow_artist))
                }
                if (isFollowed) {
                    Button(
                        onClick = {
                            showDiscovery = true
                            discoveryLoading = true
                            discoveryError = null
                            discoveryResults = emptyList()
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        ArtistReleaseRepository.search(artistName, Locale.getDefault().country)
                                    }
                                }
                                discoveryLoading = false
                                result.onSuccess { releases ->
                                    val missing = MissingArtistTracks.find(
                                        releases.map { CatalogTrackIdentity(it.title, it.artist, it.album) },
                                        tracks.map { LocalTrackIdentity(it.title, it.artist, it.album) }
                                    )
                                    val keys = missing.map {
                                        Triple(
                                            MusicTextNormalizer.normalize(it.title),
                                            MusicTextNormalizer.normalize(it.artist),
                                            MusicTextNormalizer.normalize(it.album)
                                        )
                                    }.toSet()
                                    discoveryResults = releases.filter {
                                        Triple(
                                            MusicTextNormalizer.normalize(it.title),
                                            MusicTextNormalizer.normalize(it.artist),
                                            MusicTextNormalizer.normalize(it.album)
                                        ) in keys
                                    }
                                }.onFailure { failure ->
                                    discoveryError = failure.message ?: context.getString(R.string.artist_catalog_error)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.find_missing_tracks))
                    }
                }
            }
            if (showDiscovery) {
                AlertDialog(
                    onDismissRequest = { if (!discoveryLoading) showDiscovery = false },
                    title = { Text(stringResource(R.string.missing_artist_tracks_title)) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            when {
                                discoveryLoading -> {
                                    CircularProgressIndicator()
                                    Text(stringResource(R.string.artist_catalog_loading))
                                }
                                discoveryError != null -> Text(stringResource(R.string.artist_catalog_error))
                                discoveryResults.isEmpty() -> Text(stringResource(R.string.no_missing_artist_tracks))
                                else -> LazyColumn {
                                    items(discoveryResults, key = { it.storeUrl }) { release ->
                                        Column(
                                            Modifier.fillMaxWidth().clickable {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.storeUrl)))
                                                }
                                            }.padding(vertical = 6.dp)
                                        ) {
                                            Text(release.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                listOf(release.artist, release.album).filter(String::isNotBlank).joinToString(" • "),
                                                color = Color(0xFFB9A9D0),
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showDiscovery = false }, enabled = !discoveryLoading) {
                            Text(stringResource(R.string.close))
                        }
                    }
                )
            }
            LazyColumn(state = detailListState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(selectedTracks, key = { it.id }) { track ->
                    Row(
                        Modifier.fillMaxWidth()
                            .background(Brush.linearGradient(listOf(Color(0xFF211831), Color(0xFF151021))), RoundedCornerShape(15.dp))
                            .border(1.dp, Color(0xFF3E3155), RoundedCornerShape(15.dp))
                            .clickable { onPlay(track, selectedTracks) }
                            .padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtwork(if (destination == AppDestination.ALBUMS) collections?.albumArtwork(track.album, track.artist) ?: track.albumArtUri else track.albumArtUri, Modifier.size(46.dp))
                        Spacer(Modifier.size(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = Color(0xFF9E91B0), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text(formatTime(track.durationMs), color = Color(0xFFE6C47A), fontSize = 11.sp)
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(heading, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(androidx.compose.ui.res.pluralStringResource(R.plurals.group_collection_count, grouped.size, grouped.size), color = Color(0xFFB9A9D0), fontSize = 11.sp)
                }
                Box {
                    IconButton(onClick = { sortMenuExpanded = true }) {
                        Icon(Icons.Default.Sort, stringResource(if (sortByCount) R.string.sort_most_tracks else R.string.sort_alphabetical), tint = Color(0xFFE6C47A))
                    }
                    DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.sort_alphabetical)) }, onClick = {
                            sortByCount = false
                            sortMenuExpanded = false
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.sort_most_tracks)) }, onClick = {
                            sortByCount = true
                            sortMenuExpanded = false
                        })
                    }
                }
                Icon(Icons.Default.MusicNote, null, tint = Color(0xFFE6C47A), modifier = Modifier.size(25.dp))
            }
            if (grouped.isEmpty()) {
                Text(stringResource(R.string.no_tracks), color = Color(0xFFB9A9D0), modifier = Modifier.padding(16.dp))
            } else {
                LazyColumn(state = groupListState, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(groupEntries, key = { it.key }) { entry ->
                        val firstTrack = entry.value.first()
                        Row(
                            Modifier.fillMaxWidth()
                                .background(Brush.linearGradient(listOf(Color(0xFF2A1C3B), Color(0xFF151021))), RoundedCornerShape(18.dp))
                                .border(1.dp, Color(0xFF514067), RoundedCornerShape(18.dp))
                                .clickable { selectedGroup = entry.key }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtwork(if (destination == AppDestination.ALBUMS) collections?.albumArtwork(firstTrack.album, firstTrack.artist) ?: firstTrack.albumArtUri else firstTrack.albumArtUri, Modifier.size(58.dp), RoundedCornerShape(13.dp))
                            Spacer(Modifier.size(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(groupDisplayName(destination, entry.key), color = Color.White, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (destination == AppDestination.FOLDERS && entry.key.contains('/')) {
                                    Text(entry.key, color = Color(0xFF9E91B0), fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Text(androidx.compose.ui.res.pluralStringResource(R.plurals.group_track_count, entry.value.size, entry.value.size), color = Color(0xFFB9A9D0), fontSize = 11.sp)
                                if (destination == AppDestination.ALBUMS) {
                                    Text(entry.value.first().artist, color = Color(0xFFE6C47A), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Text("›", color = Color(0xFFE6C47A), fontSize = 26.sp)
                        }
                    }
                }
            }
        }
    }
}
