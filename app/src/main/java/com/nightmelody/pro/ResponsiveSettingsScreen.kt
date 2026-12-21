package com.nightmelody.pro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun ResponsiveSettingsScreen(
    selectedThemeId: String,
    onThemeSelected: (String) -> Unit,
    selectedWallpaperId: String,
    onWallpaperSelected: (String) -> Unit,
    onSetSleepTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxSize()) {
        val wideLayout = maxWidth >= 720.dp
        if (wideLayout) {
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.Top
            ) {
                SettingsOptions(
                    selectedThemeId, onThemeSelected,
                    selectedWallpaperId, onWallpaperSelected,
                    onSetSleepTimer,
                    Modifier.weight(0.95f).fillMaxHeight()
                )
                AudioTuningScreen(Modifier.weight(1.05f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                SettingsOptions(
                    selectedThemeId, onThemeSelected,
                    selectedWallpaperId, onWallpaperSelected,
                    onSetSleepTimer,
                    Modifier.weight(1f).verticalScroll(rememberScrollState())
                )
                Spacer(Modifier.height(12.dp))
                AudioTuningScreen(Modifier.weight(1.15f).fillMaxSize())
            }
        }
    }
}

@Composable
private fun SettingsOptions(
    selectedThemeId: String,
    onThemeSelected: (String) -> Unit,
    selectedWallpaperId: String,
    onWallpaperSelected: (String) -> Unit,
    onSetSleepTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            Modifier.padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.sleep_timer), color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.sleep_timer_description),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = onSetSleepTimer) {
                Text(stringResource(R.string.set_sleep_timer))
            }
        }
        LanguageSelector()
        PaletteSelector(selectedId = selectedThemeId, onSelect = onThemeSelected)
        WallpaperSelector(selectedId = selectedWallpaperId, onSelect = onWallpaperSelected)
    }
}
