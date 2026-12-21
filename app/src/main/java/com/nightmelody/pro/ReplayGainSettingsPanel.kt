package com.nightmelody.pro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun ReplayGainSettingsPanel() {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("night_melody_replay_gain", android.content.Context.MODE_PRIVATE)
    }
    var mode by remember { mutableStateOf(prefs.getString("mode", "OFF") ?: "OFF") }
    var preamp by remember { mutableFloatStateOf(prefs.getFloat("preamp_db", 0f).coerceIn(-12f, 12f)) }
    var preventClipping by remember { mutableStateOf(prefs.getBoolean("prevent_clipping", true)) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.replaygain_title), color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.replaygain_description),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "OFF" to R.string.replaygain_off,
                "TRACK" to R.string.replaygain_track,
                "ALBUM" to R.string.replaygain_album
            ).forEach { (value, label) ->
                Button(
                    onClick = {
                        mode = value
                        prefs.edit().putString("mode", value).apply()
                    },
                    modifier = Modifier.weight(1f),
                    enabled = mode != value
                ) { Text(stringResource(label)) }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.replaygain_preamp), color = MaterialTheme.colorScheme.onSurface)
                Text(String.format(java.util.Locale.ROOT, "%.1f dB", preamp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        Slider(
            value = preamp,
            onValueChange = {
                preamp = it
                prefs.edit().putFloat("preamp_db", it).apply()
            },
            valueRange = -12f..12f
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.replaygain_prevent_clipping),
                modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
            Switch(
                checked = preventClipping,
                onCheckedChange = {
                    preventClipping = it
                    prefs.edit().putBoolean("prevent_clipping", it).apply()
                }
            )
        }
    }
}
