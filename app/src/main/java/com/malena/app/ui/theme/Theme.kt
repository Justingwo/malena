package com.malena.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// 对齐原版 Malena：Material 3，低饱和深青种子色 0xFF46665E，让专辑封面成为画面里最鲜艳的元素
private val Seed = Color(0xFF46665E)

// 浅色方案（由种子色推导的 M3 色调）
private val LightColors = lightColorScheme(
    primary = Color(0xFF3E6159),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC2DBD2),
    onPrimaryContainer = Color(0xFF01140F),
    secondary = Color(0xFF4A635C),
    secondaryContainer = Color(0xFFCCE8DE),
    onSecondaryContainer = Color(0xFF07201A),
    background = Color(0xFFF5FAF6),
    onBackground = Color(0xFF171D1B),
    surface = Color(0xFFF5FAF6),
    onSurface = Color(0xFF171D1B),
    surfaceVariant = Color(0xFFDBE4E0),
    onSurfaceVariant = Color(0xFF3F4946),
    surfaceContainerLow = Color(0xFFEFF5F1),
    surfaceContainer = Color(0xFFE9EFEB),
    surfaceContainerHigh = Color(0xFFE3E9E5),
    outlineVariant = Color(0xFFBFC8C4),
)

// 深色方案
private val DarkColors = darkColorScheme(
    primary = Color(0xFFA6D0C5),
    onPrimary = Color(0xFF06352D),
    primaryContainer = Color(0xFF224C44),
    onPrimaryContainer = Color(0xFFC2DBD2),
    secondary = Color(0xFFB0CCC2),
    secondaryContainer = Color(0xFF365049),
    onSecondaryContainer = Color(0xFFCCE8DE),
    background = Color(0xFF0C1311),
    onBackground = Color(0xFFE0E5E1),
    surface = Color(0xFF0C1311),
    onSurface = Color(0xFFE0E5E1),
    surfaceVariant = Color(0xFF3D4946),
    onSurfaceVariant = Color(0xFFBFC8C4),
    surfaceContainerLow = Color(0xFF141A18),
    surfaceContainer = Color(0xFF181E1C),
    surfaceContainerHigh = Color(0xFF222826),
    outlineVariant = Color(0xFF3D4946),
)

// 统一形状尺度：标签 8 / 封面与卡片 14 / 容器 20 / 弹窗 28（对齐原版）
private val MalenaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val MalenaTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.W600, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.W600, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.W600, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.W600, letterSpacing = 0.1.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.W600),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.W500),
)

@Composable
fun MalenaTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        shapes = MalenaShapes,
        typography = MalenaTypography,
        content = content,
    )
}

// Apple / Spotify 主题（对齐 Flutter：Apple 系统灰底白卡红、Spotify #161616 底绿）
private val AppleLight = lightColorScheme(
    primary = Color(0xFFFF3B30), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6), onPrimaryContainer = Color(0xFF410001),
    secondaryContainer = Color(0xFFE3E3E8), onSecondaryContainer = Color(0xFF1A1A1E),
    background = Color(0xFFF2F2F7), surface = Color(0xFFF2F2F7),
    surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFEDEDF2),
    surfaceContainerHigh = Color(0xFFE3E3E8), onSurface = Color(0xFF1A1A1E),
    onSurfaceVariant = Color(0xFF5A5A60), outlineVariant = Color(0xFFC6C6C8),
)
private val AppleDark = darkColorScheme(
    primary = Color(0xFFFF453A), onPrimary = Color.White,
    primaryContainer = Color(0xFF93000A), onPrimaryContainer = Color(0xFFFFDAD6),
    secondaryContainer = Color(0xFF3A3A3C), onSecondaryContainer = Color(0xFFE5E5EA),
    background = Color(0xFF000000), surface = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF1C1C1E), surfaceContainer = Color(0xFF2C2C2E),
    surfaceContainerHigh = Color(0xFF3A3A3C), onSurface = Color(0xFFF2F2F7),
    onSurfaceVariant = Color(0xFFAEAEB2), outlineVariant = Color(0xFF38383A),
)
private val SpotifyColors = darkColorScheme(
    primary = Color(0xFF1DB954), onPrimary = Color.Black,
    primaryContainer = Color(0xFF14532D), onPrimaryContainer = Color(0xFFB7F4CC),
    secondaryContainer = Color(0xFF353535), onSecondaryContainer = Color.White,
    background = Color(0xFF161616), surface = Color(0xFF161616),
    surfaceContainerLow = Color(0xFF1F1F1F), surfaceContainer = Color(0xFF2A2A2A),
    surfaceContainerHigh = Color(0xFF353535), onSurface = Color.White,
    onSurfaceVariant = Color(0xFFB3B3B3), outlineVariant = Color(0xFF404040),
)

@Composable
fun MalenaTheme(mode: String, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = when (mode) {
        "apple" -> if (dark) AppleDark else AppleLight
        "spotify" -> SpotifyColors
        else -> if (dark) DarkColors else LightColors
    }
    MaterialTheme(colorScheme = colors, shapes = MalenaShapes, typography = MalenaTypography, content = content)
}
