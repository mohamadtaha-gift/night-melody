package com.nightmelody.pro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PlaylistsScreen(
    tracks: List<MusicTrack>,
    collections: LibraryCollections,
    onPlay: (MusicTrack) -> Unit
) {
    var names by remember { mutableStateOf(collections.playlists()) }
    var selected by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var showAddTracks by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }

    val favoriteIds = collections.favorites()
    val visibleTracks = remember(tracks, selected, favoriteIds, refresh) {
        when (selected) {
            null -> emptyList()
            "♥ علاقه‌مندی‌ها" -> tracks.filter { it.id in favoriteIds }
            else -> tracks.filter { it.id in collections.playlistTrackIds(selected.orEmpty()) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (selected == null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("مجموعه‌های من", color = Color.White, fontSize = 20.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { showCreate = true }) { Icon(Icons.Default.Add, "ساخت پلی‌لیست", tint = Color(0xFFE6C47A)) }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(
                        Modifier.fillMaxWidth().background(Color(0xFF24172F), RoundedCornerShape(14.dp))
                            .clickable { selected = "♥ علاقه‌مندی‌ها" }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Favorite, null, tint = Color(0xFFE6C47A))
                        Spacer(Modifier.width(12.dp))
                        Text("علاقه‌مندی‌ها", color = Color.White, modifier = Modifier.weight(1f))
                        Text(favoriteIds.size.toString(), color = Color.Gray)
                    }
                }
                items(names, key = { it }) { playlist ->
                    Row(
                        Modifier.fillMaxWidth().background(Color(0xFF171126), RoundedCornerShape(14.dp))
                            .clickable { selected = playlist }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.QueueMusic, null, tint = Color(0xFF9A67FF))
                        Spacer(Modifier.width(12.dp))
                        Text(playlist, color = Color.White, modifier = Modifier.weight(1f))
                        Text(collections.playlistTrackIds(playlist).size.toString(), color = Color.Gray)
                        IconButton(onClick = {
                            collections.deletePlaylist(playlist)
                            names = collections.playlists()
                        }) { Icon(Icons.Default.Delete, "حذف پلی‌لیست", tint = Color.Gray) }
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selected = null }) { Icon(Icons.Default.ArrowBack, "بازگشت", tint = Color.White) }
                Text(selected.orEmpty(), color = Color.White, fontSize = 19.sp, modifier = Modifier.weight(1f))
                if (selected != "♥ علاقه‌مندی‌ها") {
                    IconButton(onClick = { showAddTracks = true }) { Icon(Icons.Default.Add, "افزودن آهنگ", tint = Color(0xFFE6C47A)) }
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(visibleTracks, key = { it.id }) { track ->
                    Row(
                        Modifier.fillMaxWidth().background(Color(0xFF171126), RoundedCornerShape(13.dp))
                            .clickable { onPlay(track) }.padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.MusicNote, null, tint = Color(0xFFE6C47A))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = Color.White, maxLines = 1)
                            Text(track.artist, color = Color.Gray, fontSize = 11.sp, maxLines = 1)
                        }
                        if (selected != "♥ علاقه‌مندی‌ها") {
                            IconButton(onClick = {
                                collections.removeFromPlaylist(selected.orEmpty(), track.id)
                                refresh++
                            }) { Icon(Icons.Default.Delete, "حذف از پلی‌لیست", tint = Color.Gray) }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("پلی‌لیست تازه") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (collections.createPlaylist(name)) names = collections.playlists()
                    name = ""
                    showCreate = false
                }) { Text("ساخت") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("انصراف") } }
        )
    }

    if (showAddTracks && selected != null) {
        AlertDialog(
            onDismissRequest = { showAddTracks = false },
            title = { Text("افزودن آهنگ") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(tracks, key = { it.id }) { track ->
                        val alreadyAdded = track.id in collections.playlistTrackIds(selected.orEmpty())
                        Row(Modifier.fillMaxWidth().clickable {
                            collections.addToPlaylist(selected.orEmpty(), track.id)
                            refresh++
                        }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(track.title, maxLines = 1)
                                Text(track.artist, color = Color.Gray, fontSize = 11.sp)
                            }
                            Text(if (alreadyAdded) "افزوده شد" else "+ افزودن", color = if (alreadyAdded) Color.Gray else Color(0xFF9A67FF))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddTracks = false }) { Text("پایان") } }
        )
    }
}
