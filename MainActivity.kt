package com.nightmelody.pro

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

data class Song(val id: Long, val title: String, val artist: String, val album: String, val uri: Uri)

class MainActivity : ComponentActivity() {
    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = ExoPlayer.Builder(this).build()
        setContent {
            NightMelodyApp(
                loadSongs = { scanAudio() },
                onPlay = { songs, index ->
                    val p = player ?: return@NightMelodyApp
                    p.setMediaItems(songs.map { MediaItem.fromUri(it.uri) }, index, 0L)
                    p.prepare()
                    p.play()
                },
                onToggle = {
                    player?.let { if (it.isPlaying) it.pause() else it.play() }
                },
                isPlaying = { player?.isPlaying == true }
            )
        }
    }

    private fun scanAudio(): List<Song> {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sort = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        val result = mutableListOf<Song>()
        val cursor: Cursor? = contentResolver.query(collection, projection, selection, null, sort)
        cursor?.use {
            val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            while (it.moveToNext()) {
                val id = it.getLong(idCol)
                result += Song(
                    id,
                    it.getString(titleCol) ?: "Unknown title",
                    it.getString(artistCol) ?: "Unknown artist",
                    it.getString(albumCol) ?: "Unknown album",
                    ContentUris.withAppendedId(collection, id)
                )
            }
        }
        return result
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }
}

@Composable
private fun NightMelodyApp(
    loadSongs: () -> List<Song>,
    onPlay: (List<Song>, Int) -> Unit,
    onToggle: () -> Unit,
    isPlaying: () -> Boolean
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var songs by remember { mutableStateOf(emptyList<Song>()) }
    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf("Library") }
    var currentTitle by remember { mutableStateOf("Choose a song") }
    var currentArtist by remember { mutableStateOf("Your music, your night") }
    var playing by remember { mutableStateOf(false) }
    var permissionGranted by remember {
        mutableStateOf(hasAudioPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (granted) songs = loadSongs()
    }

    LaunchedEffect(permissionGranted) {
        if (permissionGranted) songs = loadSongs()
    }

    val filtered = songs.filter {
        it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFB7A1FF),
            secondary = Color(0xFF79E0D2),
            background = Color(0xFF090A12),
            surface = Color(0xFF151725)
        )
    ) {
        Column(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF17132B), Color(0xFF090A12), Color(0xFF090A12)))
            ).statusBarsPadding()
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("NIGHT MELODY", color = Color(0xFFB7A1FF), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text("Feel every frequency.", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.size(46.dp).background(Color(0xFF29233F), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.GraphicEq, null, tint = Color(0xFFB7A1FF), modifier = Modifier.size(26.dp))
                }
            }

            Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Search songs, artists, albums", color = Color.Gray) },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF8F79D8), unfocusedBorderColor = Color(0xFF343448),
                        cursorColor = Color(0xFFB7A1FF)
                    )
                )
            }

            Row(Modifier.padding(start = 20.dp, top = 18.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Library", "Songs", "Artists", "Albums").forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(tab) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF514276),
                            selectedLabelColor = Color.White,
                            labelColor = Color(0xFFB9B8C8)
                        )
                    )
                }
            }

            if (!permissionGranted) {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp).background(Color(0xFF191B2A), RoundedCornerShape(24.dp)).padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.LibraryMusic, null, tint = Color(0xFFB7A1FF), modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Your music, beautifully organized", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Allow audio access to scan music files on this device. Night Melody does not request photo or video access.", color = Color.LightGray)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = {
                        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
                        permissionLauncher.launch(permission)
                    }) { Text("Allow audio access") }
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (selectedTab == "Artists") "Your artists" else if (selectedTab == "Albums") "Your albums" else "Your collection", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("${filtered.size} tracks", color = Color(0xFFAAA8BC), fontSize = 12.sp)
                }
                when (selectedTab) {
                    "Artists" -> {
                        val artists = filtered.map { it.artist }.distinct()
                        LazyColumn(Modifier.weight(1f)) {
                            itemsIndexed(artists) { _, artist ->
                                Row(Modifier.fillMaxWidth().clickable { query = artist }.padding(horizontal = 22.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CoverTile(artist.take(1).uppercase())
                                    Spacer(Modifier.width(14.dp))
                                    Text(artist, color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    "Albums" -> {
                        val albums = filtered.map { it.album }.distinct()
                        LazyColumn(Modifier.weight(1f)) {
                            itemsIndexed(albums) { _, album ->
                                Row(Modifier.fillMaxWidth().clickable { query = album }.padding(horizontal = 22.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CoverTile("♫")
                                    Spacer(Modifier.width(14.dp))
                                    Text(album, color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    else -> {
                        if (filtered.isEmpty()) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text(if (songs.isEmpty()) "No audio tracks found yet." else "No matching tracks.", color = Color.LightGray)
                            }
                        } else {
                            LazyColumn(Modifier.weight(1f)) {
                                itemsIndexed(filtered) { _, song ->
                                    val originalIndex = songs.indexOf(song).coerceAtLeast(0)
                                    Row(
                                        Modifier.fillMaxWidth().clickable {
                                            currentTitle = song.title
                                            currentArtist = song.artist
                                            onPlay(songs, originalIndex)
                                            playing = true
                                        }.padding(horizontal = 20.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CoverTile(song.title.take(1).uppercase())
                                        Spacer(Modifier.width(13.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(song.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(song.artist, color = Color(0xFFAAA8BC), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Icon(Icons.Default.MoreHoriz, null, tint = Color(0xFFAAA8BC))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(Modifier.fillMaxWidth().background(Color(0xFF171827)).padding(horizontal = 18.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoverTile("♫")
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(currentTitle, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(currentArtist, color = Color(0xFFAAA8BC), fontSize = 12.sp, maxLines = 1)
                    }
                    IconButton(onClick = {
                        onToggle()
                        playing = !playing
                    }) {
                        Icon(if (playing) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled, null, tint = Color(0xFFB7A1FF), modifier = Modifier.size(38.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(3.dp).background(Color(0xFF3B3850), RoundedCornerShape(4.dp))) {
                    Box(Modifier.fillMaxWidth(0.18f).fillMaxHeight().background(Color(0xFFB7A1FF), RoundedCornerShape(4.dp)))
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("NIGHT MELODY • LOCAL LIBRARY", color = Color(0xFF77758B), fontSize = 9.sp, letterSpacing = 1.sp)
                    Text("PRO", color = Color(0xFFB7A1FF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CoverTile(letter: String) {
    Box(
        Modifier.size(48.dp).background(
            Brush.linearGradient(listOf(Color(0xFF65519A), Color(0xFF242D4C))),
            RoundedCornerShape(14.dp)
        ),
        contentAlignment = Alignment.Center
    ) {
        Text(letter, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
    }
}

private fun hasAudioPermission(context: android.content.Context): Boolean {
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
