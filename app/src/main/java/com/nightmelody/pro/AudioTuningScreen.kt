package com.nightmelody.pro

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AudioTuningScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("night_melody_audio_effects", android.content.Context.MODE_PRIVATE) }
    var preset by remember { mutableStateOf(prefs.getString("preset", "Flat") ?: "Flat") }
    var bass by remember { mutableFloatStateOf(prefs.getInt("bass", 0).toFloat()) }
    var spatial by remember { mutableFloatStateOf(prefs.getInt("spatial", 0).toFloat()) }
    var loudness by remember { mutableFloatStateOf(prefs.getInt("loudness", 0).toFloat()) }
    var menu by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().padding(vertical = 10.dp)) {
        Text("تنظیم صدای واقعی", color = Color.White, fontSize = 21.sp)
        Text("افکت‌ها روی Audio Session دستگاه اعمال می‌شوند؛ پشتیبانی به سخت‌افزار و نسخهٔ اندروید بستگی دارد.", color = Color.Gray, fontSize = 12.sp)
        Spacer(Modifier.height(18.dp))
        Text("پروفایل اکولایزر", color = Color(0xFFE6C47A))
        Box {
            OutlinedButton(onClick = { menu = true }) { Text(preset) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                listOf("Flat", "Bass", "Vocal", "Classical", "Jazz").forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = {
                        preset = option
                        prefs.edit().putString("preset", option).apply()
                        menu = false
                    })
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("تقویت بیس", color = Color.White)
        Slider(value = bass, onValueChange = {
            bass = it
            prefs.edit().putInt("bass", it.toInt()).apply()
        }, valueRange = 0f..1000f)
        Text(bass.toInt().toString() + " / 1000", color = Color.Gray, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
        Text("صدای فضایی", color = Color.White)
        Slider(value = spatial, onValueChange = {
            spatial = it
            prefs.edit().putInt("spatial", it.toInt()).apply()
        }, valueRange = 0f..1000f)
        Text(spatial.toInt().toString() + " / 1000", color = Color.Gray, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
        Text("متعادل‌سازی بلندی صدا", color = Color.White)
        Slider(value = loudness, onValueChange = {
            loudness = it
            prefs.edit().putInt("loudness", it.toInt()).apply()
        }, valueRange = 0f..1200f)
        Text(loudness.toInt().toString() + " mB", color = Color.Gray, fontSize = 11.sp)
        Spacer(Modifier.height(14.dp))
        OutlinedButton(onClick = {
            preset = "Flat"; bass = 0f; spatial = 0f; loudness = 0f
            prefs.edit().putString("preset", "Flat").putInt("bass", 0).putInt("spatial", 0).putInt("loudness", 0).apply()
        }) { Text("بازنشانی تنظیمات صدا") }
    }
}
