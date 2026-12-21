package com.nightmelody.pro

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

internal data class NightPalette(
    val id: String,
    val titleRes: Int,
    val background: Color,
    val surface: Color,
    val primary: Color,
    val secondary: Color
)

internal val NightPalettes = listOf(
    NightPalette("violet", R.string.theme_violet, Color(0xFF090611), Color(0xFF171126), Color(0xFF9A67FF), Color(0xFFE6C47A)),
    NightPalette("ocean", R.string.theme_ocean, Color(0xFF061117), Color(0xFF10232B), Color(0xFF35C5D8), Color(0xFFFFC66D)),
    NightPalette("ruby", R.string.theme_ruby, Color(0xFF16080F), Color(0xFF28111D), Color(0xFFFF5B83), Color(0xFFFFC078)),
    NightPalette("blue", R.string.theme_blue, Color(0xFF080D1B), Color(0xFF151F36), Color(0xFF6D9EFF), Color(0xFF8FE3D0)),
    NightPalette("amber", R.string.theme_amber, Color(0xFF171006), Color(0xFF2A1D0D), Color(0xFFE5A83C), Color(0xFFFFD98A))
)

internal data class ThemeWallpaper(
    val id: String,
    val titleRes: Int,
    val top: Color,
    val bottom: Color,
    val glow: Color
)

internal val ThemeWallpapers = listOf(
    ThemeWallpaper("aurora", R.string.wallpaper_aurora, Color(0xFF10132B), Color(0xFF080611), Color(0xFF8064D8)),
    ThemeWallpaper("deep_ocean", R.string.wallpaper_deep_ocean, Color(0xFF08232C), Color(0xFF050D14), Color(0xFF26A6B8)),
    ThemeWallpaper("ember", R.string.wallpaper_ember, Color(0xFF2A101A), Color(0xFF0D080F), Color(0xFFB64E61)),
    ThemeWallpaper("midnight", R.string.wallpaper_midnight, Color(0xFF101C36), Color(0xFF070A14), Color(0xFF527BC8)),
    ThemeWallpaper("golden_hour", R.string.wallpaper_golden_hour, Color(0xFF2A1C0A), Color(0xFF0D0905), Color(0xFFB98537))
)

@Composable
internal fun PaletteSelector(selectedId: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.appearance_theme), color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.appearance_theme_description), color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NightPalettes.forEach { palette ->
                FilterChip(
                    selected = selectedId == palette.id,
                    onClick = { onSelect(palette.id) },
                    label = { Text(stringResource(palette.titleRes)) },
                    leadingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.size(13.dp).background(palette.primary, CircleShape))
                            Spacer(Modifier.width(3.dp))
                            Spacer(Modifier.size(13.dp).background(palette.secondary, CircleShape))
                        }
                    },
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    }
}

@Composable
internal fun WallpaperSelector(selectedId: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.theme_wallpaper), color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.theme_wallpaper_description), color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThemeWallpapers.forEach { wallpaper ->
                FilterChip(
                    selected = selectedId == wallpaper.id,
                    onClick = { onSelect(wallpaper.id) },
                    label = { Text(stringResource(wallpaper.titleRes)) },
                    leadingIcon = {
                        Spacer(
                            Modifier.size(width = 28.dp, height = 18.dp)
                                .background(
                                    Brush.verticalGradient(listOf(wallpaper.glow, wallpaper.top, wallpaper.bottom)),
                                    RoundedCornerShape(6.dp)
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(6.dp))
                        )
                    },
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    }
}
