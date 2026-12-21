package com.nightmelody.pro

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LyricsScreen(trackId: Long, positionMs: Long, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("night_melody_lyrics", android.content.Context.MODE_PRIVATE) }
    var source by remember(trackId) { mutableStateOf(if (trackId > 0L) prefs.getString("lrc_$trackId", "").orEmpty() else "") }
    var lines by remember(trackId) { mutableStateOf(LrcLyrics.parse(source)) }
    val active = remember(lines, positionMs) { LrcLyrics.activeLineIndex(lines, positionMs) }
    val listState = rememberLazyListState()
    var importMessage by remember(trackId) { mutableStateOf<String?>(null) }
    LaunchedEffect(active, lines.size) {
        if (active >= 0 && active < lines.size) {
            listState.animateScrollToItem(active)
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && trackId > 0L) {
            val imported = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (imported.isNullOrBlank()) {
                importMessage = context.getString(R.string.lyrics_import_failed)
            } else {
                val parsed = LrcLyrics.parse(imported)
                if (parsed.isEmpty()) {
                    importMessage = context.getString(R.string.lyrics_no_timestamps)
                } else {
                    source = imported
                    lines = parsed
                    importMessage = context.getString(R.string.lyrics_import_success)
                    prefs.edit().putString("lrc_$trackId", imported).apply()
                }
            }
        }
    }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.synchronized_lyrics), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(if (lines.isEmpty()) stringResource(R.string.import_lrc_for_track) else androidx.compose.ui.res.pluralStringResource(R.plurals.lyric_line_count, lines.size, lines.size), color = Color.Gray, fontSize = 12.sp)
            }
            Button(onClick = { importMessage = null; picker.launch(arrayOf("text/plain", "application/octet-stream")) }, enabled = trackId > 0L) {
                Icon(Icons.Default.Description, null)
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.import_lrc))
            }
        }
        importMessage?.let { message ->
            Text(message, color = if (lines.isNotEmpty()) Color(0xFFE6C47A) else Color(0xFFFF9EAA), fontSize = 11.sp)
        }
        if (lines.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.lyrics_no_fake), color = Color.Gray)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                itemsIndexed(lines) { index, line ->
                    Text(
                        line.text.ifBlank { "♪" },
                        modifier = Modifier.fillMaxWidth().background(
                            if (index == active) Color(0xFF302044) else Color.Transparent,
                            RoundedCornerShape(12.dp)
                        ).padding(horizontal = 14.dp, vertical = 10.dp),
                        color = if (index == active) Color(0xFFE6C47A) else Color.LightGray,
                        fontSize = if (index == active) 19.sp else 16.sp,
                        fontWeight = if (index == active) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}
