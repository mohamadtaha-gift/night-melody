package com.nightmelody.pro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
    modifier: Modifier = Modifier,
    onPickWallpaperPhoto: () -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    backupStatus: String? = null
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
                    onSetSleepTimer, onPickWallpaperPhoto, onExportBackup, onImportBackup, backupStatus,
                    Modifier.weight(0.95f).fillMaxHeight()
                )
                AudioTuningScreen(Modifier.weight(1.05f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                SettingsOptions(
                    selectedThemeId, onThemeSelected,
                    selectedWallpaperId, onWallpaperSelected,
                    onSetSleepTimer, onPickWallpaperPhoto, onExportBackup, onImportBackup, backupStatus,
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
    onPickWallpaperPhoto: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    backupStatus: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsPanel {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.sleep_timer), color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.sleep_timer_description),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = onSetSleepTimer) {
                    Text(stringResource(R.string.set_sleep_timer))
                }
            }
        }
        SettingsPanel { ReplayGainSettingsPanel() }
        SettingsPanel { LanguageSelector() }
        Text(stringResource(R.string.appearance_section), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleSmall)
        SettingsPanel { PaletteSelector(selectedId = selectedThemeId, onSelect = onThemeSelected) }
        SettingsPanel {
            WallpaperSelector(selectedId = selectedWallpaperId, onSelect = onWallpaperSelected)
            Button(onClick = onPickWallpaperPhoto) { Text(stringResource(R.string.choose_wallpaper_photo)) }
        }
        SettingsPanel {
            Text(stringResource(R.string.library_backup_title), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.library_backup_description), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onExportBackup, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.export_backup))
                }
                Button(onClick = onImportBackup, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.import_backup))
                }
            }
            backupStatus?.let { Text(it, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

 
@Composable
private fun SettingsPanel(content: @Composable ColumnScope.() -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
        )
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}
