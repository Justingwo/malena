package com.malena.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable

// 参考原版 Malena 的深色现代播放器风格
private val Green = Color(0xFF1DB954)
private val DarkBackground = Color(0xFF121212)
private val DarkSurface = Color(0xFF1E1E1E)

private val DarkColors = darkColorScheme(
    primary = Green,
    onPrimary = Color.Black,
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = Color(0xFF2A2A2A),
    onBackground = Color(0xFFEAEAEA),
    onSurface = Color(0xFFEAEAEA),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B8A44),
    onPrimary = Color.White,
)

@Composable
fun MalenaTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content,
    )
}
