package com.nightmelody.pro

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal const val FAVORITES_PLAYLIST_KEY = "__night_melody_favorites__"

internal fun isFavoritesPlaylist(key: String?): Boolean = key == FAVORITES_PLAYLIST_KEY

internal fun normalizePlaylistName(name: String): String = name.trim().take(48)

@Composable
fun PlaylistsScreen(
    tracks: List<MusicTrack>,
    collections: LibraryCollections,
    onPlay: (MusicTrack) -> Unit,
    onDetailChanged: (Boolean) -> Unit = {}
) {
    var names by remember { mutableStateOf(collections.playlists()) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val playlistListState = rememberLazyListState()
    val playlistDetailListState = rememberLazyListState()
    var showCreate by remember { mutableStateOf(false) }
    var showAddTracks by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var artworkTarget by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val artworkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val target = artworkTarget
        if (uri != null && target != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            collections.setPlaylistArtwork(target, uri)
            refresh++
        }
        artworkTarget = null
    }
    LaunchedEffect(selected) {
        if (selected != null) playlistDetailListState.scrollToItem(0)
        onDetailChanged(selected != null)
    }
    BackHandler(enabled = selected != null) { selected = null }

    val favoriteIds = collections.favorites()
    val visibleTracks = remember(tracks, selected, favoriteIds, refresh) {
        when (selected) {
            null -> emptyList()
            FAVORITES_PLAYLIST_KEY -> tracks.filter { it.id in favoriteIds }
            else -> tracks.filter { it.id in collections.playlistTrackIds(selected.orEmpty()) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (selected == null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.my_collections), color = Color.White, fontSize = 20.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { showCreate = true }) { Icon(Icons.Default.Add, stringResource(R.string.create_playlist), tint = Color(0xFFE6C47A)) }
            }
            LazyColumn(state = playlistListState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(
                        Modifier.fillMaxWidth().background(Color(0xFF24172F), RoundedCornerShape(14.dp))
                            .clickable { selected = FAVORITES_PLAYLIST_KEY }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Favorite, null, tint = Color(0xFFE6C47A))
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.favorites), color = Color.White, modifier = Modifier.weight(1f))
                        Text(favoriteIds.size.toString(), color = Color.Gray)
                    }
                }
                items(names, key = { it }) { playlist ->
                    val trackCount = collections.playlistTrackIds(playlist).size
                    Row(
                        Modifier.fillMaxWidth().background(Color(0xFF171126), RoundedCornerShape(14.dp))
                            .clickable { selected = playlist }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtwork(collections.playlistArtwork(playlist), Modifier.size(50.dp), RoundedCornerShape(12.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(playlist, color = Color.White, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(androidx.compose.ui.res.pluralStringResource(R.plurals.playlist_track_count, trackCount, trackCount), color = Color.Gray, fontSize = 11.sp)
                        }
                        IconButton(onClick = { artworkTarget = playlist; artworkPicker.launch(arrayOf("image/*")) }) {
                            Icon(Icons.Default.Image, stringResource(R.string.playlist_artwork), tint = Color(0xFFE6C47A))
                        }
                        IconButton(onClick = { renameTarget = playlist; renameValue = playlist }) {
                            Icon(Icons.Default.Edit, stringResource(R.string.rename_playlist), tint = Color.Gray)
                        }
                        IconButton(onClick = {
                            collections.deletePlaylist(playlist)
                            names = collections.playlists()
                        }) { Icon(Icons.Default.Delete, stringResource(R.string.delete_playlist), tint = Color.Gray) }
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selected = null }) { Icon(Icons.Default.ArrowBack, stringResource(R.string.back), tint = Color.White) }
                if (!isFavoritesPlaylist(selected)) {
                    TrackArtwork(collections.playlistArtwork(selected.orEmpty()), Modifier.size(44.dp), RoundedCornerShape(10.dp))
                    Spacer(Modifier.width(9.dp))
                }
                Text(if (isFavoritesPlaylist(selected)) stringResource(R.string.favorites) else selected.orEmpty(), color = Color.White, fontSize = 19.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (!isFavoritesPlaylist(selected)) {
                    IconButton(onClick = { showAddTracks = true }) { Icon(Icons.Default.Add, stringResource(R.string.add_track), tint = Color(0xFFE6C47A)) }
                }
            }
            LazyColumn(state = playlistDetailListState, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(visibleTracks, key = { it.id }) { track ->
                    Row(
                        Modifier.fillMaxWidth().background(Color(0xFF171126), RoundedCornerShape(13.dp))
                            .clickable { onPlay(track) }.padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.MusicNote, null, tint = Color(0xFFE6C47A))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = Color.White, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(track.artist, color = Color.Gray, fontSize = 11.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        if (!isFavoritesPlaylist(selected)) {
                            IconButton(onClick = {
                                collections.removeFromPlaylist(selected.orEmpty(), track.id)
                                refresh++
                            }) { Icon(Icons.Default.Delete, stringResource(R.string.remove_from_playlist), tint = Color.Gray) }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(stringResource(R.string.new_playlist)) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (collections.createPlaylist(name)) names = collections.playlists()
                    name = ""
                    showCreate = false
                }) { Text(stringResource(R.string.create)) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.rename_playlist)) },
            text = { OutlinedTextField(value = renameValue, onValueChange = { renameValue = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val old = renameTarget
                    if (old != null && collections.renamePlaylist(old, renameValue)) {
                        names = collections.playlists()
                        if (selected == old) selected = normalizePlaylistName(renameValue)
                    }
                    renameTarget = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (showAddTracks && selected != null) {
        AlertDialog(
            onDismissRequest = { showAddTracks = false },
            title = { Text(stringResource(R.string.add_track)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(tracks, key = { it.id }) { track ->
                        val alreadyAdded = track.id in collections.playlistTrackIds(selected.orEmpty())
                        Row(Modifier.fillMaxWidth().clickable {
                            collections.addToPlaylist(selected.orEmpty(), track.id)
                            refresh++
                        }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(track.title, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Text(track.artist, color = Color.Gray, fontSize = 11.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                            Text(if (alreadyAdded) stringResource(R.string.added) else "+ " + stringResource(R.string.add), color = if (alreadyAdded) Color.Gray else Color(0xFF9A67FF))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddTracks = false }) { Text(stringResource(R.string.done)) } }
        )
    }
}
