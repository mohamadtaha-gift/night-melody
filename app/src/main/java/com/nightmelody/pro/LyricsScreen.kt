package com.nightmelody.pro

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && trackId > 0L) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { text ->
                source = text
                lines = LrcLyrics.parse(text)
                prefs.edit().putString("lrc_$trackId", text).apply()
            }
        }
    }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("متن هماهنگ آهنگ", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(if (lines.isEmpty()) "فایل LRC را برای این آهنگ وارد کن" else lines.size.toString() + " خط متن", color = Color.Gray, fontSize = 12.sp)
            }
            Button(onClick = { picker.launch(arrayOf("text/plain", "application/octet-stream")) }, enabled = trackId > 0L) {
                Icon(Icons.Default.Description, null)
                Spacer(Modifier.width(5.dp))
                Text("واردکردن LRC")
            }
        }
        if (lines.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("متن ساختگی نمایش داده نمی‌شود؛ فایل LRC واقعی را وارد کن.", color = Color.Gray)
            }
        } else {
            LazyColumn(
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
