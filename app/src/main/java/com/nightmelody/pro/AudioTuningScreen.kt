package com.nightmelody.pro

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val bandNameRes = listOf(R.string.band_sub_bass, R.string.band_bass, R.string.band_mid, R.string.band_clarity, R.string.band_air)

private fun presetNameRes(preset: String): Int = when (preset) {
    "Bass" -> R.string.preset_bass
    "Vocal" -> R.string.preset_vocal
    "Classical" -> R.string.preset_classical
    "Jazz" -> R.string.preset_jazz
    else -> R.string.preset_flat
}

private val equalizerPresetCurves = mapOf(
    "Flat" to listOf(0, 0, 0, 0, 0),
    "Bass" to listOf(6, 4, 1, -1, -2),
    "Vocal" to listOf(-2, 0, 4, 3, 0),
    "Classical" to listOf(4, 2, 0, 2, 4),
    "Jazz" to listOf(3, 1, -1, 2, 4)
)

@Composable
private fun EqualizerBand(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 13.sp)
            Text("%+.1f dB".format(value / 100f), color = Color(0xFFE6C47A), fontSize = 12.sp)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = -1500f..1500f,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFFE6C47A),
                activeTrackColor = Color(0xFF9A67FF),
                inactiveTrackColor = Color.DarkGray
            )
        )
    }
}

@Composable
fun AudioTuningScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("night_melody_audio_effects", android.content.Context.MODE_PRIVATE)
    }
    var preset by remember { mutableStateOf(prefs.getString("preset", "Flat") ?: "Flat") }
    var bass by remember { mutableFloatStateOf(prefs.getInt("bass", 0).toFloat()) }
    var spatial by remember { mutableFloatStateOf(prefs.getInt("spatial", 0).toFloat()) }
    var loudness by remember { mutableFloatStateOf(prefs.getInt("loudness", 0).toFloat()) }
    var customBands by remember { mutableStateOf(prefs.getBoolean("custom_bands_enabled", false)) }
    val bands = remember {
        mutableStateListOf<Float>().apply {
            val saved = (0..4).map { prefs.getInt("band_$it", 0).toFloat() }
            val activePreset = equalizerPresetCurves[preset] ?: equalizerPresetCurves.getValue("Flat")
            addAll(if (customBands) saved else activePreset.map { (it * 100).toFloat() })
        }
    }
    var menu by remember { mutableStateOf(false) }

    Column(modifier.verticalScroll(rememberScrollState()).padding(vertical = 10.dp)) {
        Text(stringResource(R.string.audio_processing), color = Color.White, fontSize = 21.sp)
        Text(
            stringResource(R.string.audio_processing_note),
            color = Color.Gray, fontSize = 12.sp
        )
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.equalizer_profile), color = Color(0xFFE6C47A))
        Box {
            OutlinedButton(onClick = { menu = true }) { Text(stringResource(presetNameRes(preset))) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                listOf("Flat", "Bass", "Vocal", "Classical", "Jazz").forEach { option ->
                    DropdownMenuItem(text = { Text(stringResource(presetNameRes(option))) }, onClick = {
                        preset = option
                        customBands = false
                        val curve = equalizerPresetCurves.getValue(option)
                        curve.forEachIndexed { index, level -> bands[index] = (level * 100).toFloat() }
                        prefs.edit().putString("preset", option)
                            .putBoolean("custom_bands_enabled", false)
                            .apply {
                                curve.forEachIndexed { index, level -> putInt("band_$index", level * 100) }
                            }.apply()
                        menu = false
                    })
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.equalizer_bands), color = Color.White, fontSize = 15.sp)
            Switch(checked = customBands, onCheckedChange = {
                customBands = it
                prefs.edit().putBoolean("custom_bands_enabled", it).apply()
            })
        }
        Text(
            stringResource(R.string.equalizer_bands_note),
            color = Color.Gray, fontSize = 11.sp
        )
        bandNameRes.forEachIndexed { index, _ ->
            EqualizerBand(stringResource(bandNameRes[index]), bands[index]) { value ->
                bands[index] = value
                customBands = true
                prefs.edit().putBoolean("custom_bands_enabled", true)
                    .putInt("band_$index", value.toInt()).apply()
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.bass_boost), color = Color.White)
        Slider(value = bass, onValueChange = {
            bass = it
            prefs.edit().putInt("bass", it.toInt()).apply()
        }, valueRange = 0f..1000f)
        Text("${bass.toInt()} / 1000", color = Color.Gray, fontSize = 11.sp)

        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.spatial_audio), color = Color.White)
        Slider(value = spatial, onValueChange = {
            spatial = it
            prefs.edit().putInt("spatial", it.toInt()).apply()
        }, valueRange = 0f..1000f)
        Text("${spatial.toInt()} / 1000", color = Color.Gray, fontSize = 11.sp)

        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.loudness_boost), color = Color.White)
        Slider(value = loudness, onValueChange = {
            loudness = it
            prefs.edit().putInt("loudness", it.toInt()).apply()
        }, valueRange = 0f..1200f)
        Text("${loudness.toInt()} mB", color = Color.Gray, fontSize = 11.sp)

        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = {
            preset = "Flat"
            bass = 0f
            spatial = 0f
            loudness = 0f
            customBands = false
            for (index in bands.indices) bands[index] = 0f
            prefs.edit().putString("preset", "Flat")
                .putBoolean("custom_bands_enabled", false)
                .putInt("bass", 0).putInt("spatial", 0).putInt("loudness", 0)
                .apply {
                    for (index in 0..4) putInt("band_$index", 0)
                }.apply()
        }) { Text(stringResource(R.string.reset_audio)) }
    }
}
