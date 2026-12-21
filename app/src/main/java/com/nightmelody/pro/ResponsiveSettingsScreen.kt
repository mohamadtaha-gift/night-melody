package com.nightmelody.pro

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

private enum class SettingsPage {
    DIRECTORY, PLAYBACK, AUDIO, LANGUAGE, APPEARANCE, BACKUP
}

@Composable
internal fun ResponsiveSettingsScreen(
    selectedThemeId: String,
    onThemeSelected: (String) -> Unit,
    selectedWallpaperId: String,
    glassEffectEnabled: Boolean = true,
    onGlassEffectChanged: (Boolean) -> Unit = {},
    onWallpaperSelected: (String) -> Unit,
    onSetSleepTimer: () -> Unit,
    modifier: Modifier = Modifier,
    onPickWallpaperPhoto: () -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    backupStatus: String? = null,
    artistDiscoveryEnabled: Boolean = false,
    onArtistDiscoveryEnabledChange: (Boolean) -> Unit = {}
) {
    var page by remember { mutableStateOf(SettingsPage.DIRECTORY) }
    BackHandler(enabled = page != SettingsPage.DIRECTORY) { page = SettingsPage.DIRECTORY }

    Column(modifier.fillMaxSize()) {
        if (page != SettingsPage.DIRECTORY) {
            TextButton(onClick = { page = SettingsPage.DIRECTORY }) {
                Text("‹  " + stringResource(R.string.back))
            }
        }
        Column(
            Modifier.fillMaxSize()
                .then(if (page == SettingsPage.AUDIO) Modifier else Modifier.verticalScroll(rememberScrollState()))
                .padding(horizontal = 2.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (page) {
                SettingsPage.DIRECTORY -> {
                    SettingsPanel {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(R.string.artist_discovery_title), color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.artist_discovery_description), color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(checked = artistDiscoveryEnabled, onCheckedChange = onArtistDiscoveryEnabledChange)
                        }
                    }
                    SettingsCategoryRow(
                        stringResource(R.string.sleep_timer),
                        stringResource(R.string.sleep_timer_description)
                    ) { page = SettingsPage.PLAYBACK }
                    SettingsCategoryRow(
                        stringResource(R.string.audio_section),
                        stringResource(R.string.audio_processing_note)
                    ) { page = SettingsPage.AUDIO }
                    SettingsCategoryRow(
                        stringResource(R.string.appearance_section),
                        stringResource(R.string.choose_wallpaper_photo)
                    ) { page = SettingsPage.APPEARANCE }
                    SettingsCategoryRow(
                        stringResource(R.string.language_title),
                        stringResource(R.string.language_title)
                    ) { page = SettingsPage.LANGUAGE }
                    SettingsCategoryRow(
                        stringResource(R.string.library_backup_title),
                        stringResource(R.string.library_backup_description)
                    ) { page = SettingsPage.BACKUP }
                }
                SettingsPage.PLAYBACK -> {
                    SettingsPanel {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.sleep_timer), color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.sleep_timer_description),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Button(onClick = onSetSleepTimer) { Text(stringResource(R.string.set_sleep_timer)) }
                        }
                    }
                    SettingsPanel { ReplayGainSettingsPanel() }
                }
                SettingsPage.AUDIO -> AudioTuningScreen(Modifier.fillMaxWidth())
                SettingsPage.LANGUAGE -> SettingsPanel { LanguageSelector() }
                SettingsPage.APPEARANCE -> {
                    SettingsPanel {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(stringResource(R.string.glass_effect_title), color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.glass_effect_description), color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(checked = glassEffectEnabled, onCheckedChange = onGlassEffectChanged)
                        }
                    }
                    SettingsPanel { PaletteSelector(selectedId = selectedThemeId, onSelect = onThemeSelected) }
                    SettingsPanel {
                        WallpaperSelector(selectedId = selectedWallpaperId, onSelect = onWallpaperSelected)
                        Button(onClick = onPickWallpaperPhoto) {
                            Text(stringResource(R.string.choose_wallpaper_photo))
                        }
                    }
                }
                SettingsPage.BACKUP -> SettingsPanel {
                    Text(stringResource(R.string.library_backup_title), color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.library_backup_description),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onExportBackup, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.export_backup))
                        }
                        Button(onClick = onImportBackup, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.import_backup))
                        }
                    }
                    backupStatus?.let {
                        Text(it, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SettingsCategoryRow(title: String, description: String, onClick: () -> Unit) {
    SettingsPanel {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
                Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            }
            Text("›", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun SettingsPanel(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            Brush.horizontalGradient(
                listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                )
            )
        )
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}
