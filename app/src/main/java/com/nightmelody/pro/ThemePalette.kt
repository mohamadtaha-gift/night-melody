package com.nightmelody.pro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(stringResource(R.string.appearance_theme), color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.appearance_theme_description), color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NightPalettes.forEach { palette ->
                val shape = RoundedCornerShape(17.dp)
                Column(
                    Modifier.width(116.dp)
                        .shadow(if (selectedId == palette.id) 12.dp else 4.dp, shape)
                        .clip(shape)
                        .background(Brush.linearGradient(listOf(palette.surface, palette.background)))
                        .border(
                            if (selectedId == palette.id) 2.dp else 1.dp,
                            if (selectedId == palette.id) palette.secondary else Color.White.copy(alpha = 0.12f),
                            shape
                        )
                        .clickable { onSelect(palette.id) }
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.size(12.dp).background(palette.primary, CircleShape))
                        Spacer(Modifier.width(5.dp))
                        Spacer(Modifier.size(12.dp).background(palette.secondary, CircleShape))
                        Spacer(Modifier.weight(1f))
                        if (selectedId == palette.id) {
                            Text("✓", color = palette.secondary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Text(
                        stringResource(palette.titleRes),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                    Box(
                        Modifier.fillMaxSize().height(5.dp)
                            .background(Brush.horizontalGradient(listOf(palette.primary, palette.secondary)), RoundedCornerShape(8.dp))
                    )
                }
            }
        }
    }
}

@Composable
internal fun WallpaperSelector(selectedId: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(stringResource(R.string.theme_wallpaper), color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.theme_wallpaper_description), color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThemeWallpapers.forEach { wallpaper ->
                val shape = RoundedCornerShape(17.dp)
                Box(
                    Modifier.width(142.dp).height(76.dp)
                        .shadow(if (selectedId == wallpaper.id) 12.dp else 4.dp, shape)
                        .clip(shape)
                        .background(Brush.linearGradient(listOf(wallpaper.glow, wallpaper.top, wallpaper.bottom)))
                        .border(
                            if (selectedId == wallpaper.id) 2.dp else 1.dp,
                            if (selectedId == wallpaper.id) Color.White else Color.White.copy(alpha = 0.18f),
                            shape
                        )
                        .clickable { onSelect(wallpaper.id) }
                        .padding(11.dp)
                ) {
                    Box(
                        Modifier.align(Alignment.TopEnd).size(42.dp)
                            .background(Color.White.copy(alpha = 0.08f), CircleShape)
                    )
                    Column(Modifier.align(Alignment.BottomStart)) {
                        Text(
                            stringResource(wallpaper.titleRes),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            if (selectedId == wallpaper.id) "SELECTED" else "WALLPAPER",
                            color = Color.White.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }
    }
}
