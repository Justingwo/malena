package com.malena.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.ExperimentalTextApi
import com.malena.app.R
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


// Material 主题原生动态取色（跟随壁纸，API 31+）；低版本回退种子色硬编码方案
@Composable
private fun materialColors(dark: Boolean) =
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) DarkColors else LightColors

// 统一形状尺度：标签 8 / 封面与卡片 14 / 容器 20 / 弹窗 28（对齐原版）
private val MalenaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

// 字体对齐 Flutter：GoogleSansFlex 可变字体（theme.dart fontFamily），字重走 wght 轴
@OptIn(ExperimentalTextApi::class)
private fun flexFont(weight: FontWeight) = Font(
    R.font.google_sans_flex, weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)
private val GoogleSansFlex = FontFamily(
    flexFont(FontWeight.Normal), flexFont(FontWeight.Medium),
    flexFont(FontWeight.SemiBold), flexFont(FontWeight.Bold),
)

private fun style(size: Int, weight: FontWeight, ls: Float, lh: Int) = TextStyle(
    fontFamily = GoogleSansFlex, fontSize = size.sp, fontWeight = weight,
    letterSpacing = ls.sp, lineHeight = lh.sp,
)

// 逐项对齐 Flutter Material3 TextTheme 默认值 + theme.dart 覆盖
// （headline/title/label 加粗 w600、bodyMedium 行高 1.45；titleLarge 为 22，
//  AppBar 的 24 由各页标题单独 copy，不进全局）
private val MalenaTypography = Typography(
    displayLarge = style(57, FontWeight.Normal, -0.25f, 64),
    displayMedium = style(45, FontWeight.Normal, 0f, 52),
    displaySmall = style(36, FontWeight.Normal, 0f, 44),
    headlineLarge = style(32, FontWeight.Normal, 0f, 40),
    headlineMedium = style(28, FontWeight.W600, -0.5f, 36),
    headlineSmall = style(24, FontWeight.W600, -0.3f, 32),
    titleLarge = style(22, FontWeight.W600, -0.2f, 28),
    titleMedium = style(16, FontWeight.W600, 0.1f, 24),
    titleSmall = style(14, FontWeight.Medium, 0.1f, 20),
    bodyLarge = style(16, FontWeight.Normal, 0.5f, 24),
    bodyMedium = TextStyle(fontFamily = GoogleSansFlex, fontSize = 14.sp, letterSpacing = 0.25.sp, lineHeight = 20.3.sp),
    bodySmall = style(12, FontWeight.Normal, 0.4f, 16),
    labelLarge = style(14, FontWeight.W600, 0.1f, 20),
    labelMedium = style(12, FontWeight.Medium, 0.5f, 16),
    labelSmall = style(11, FontWeight.Medium, 0.5f, 16),
)

@Composable
fun MalenaTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = materialColors(dark),
        shapes = MalenaShapes,
        typography = MalenaTypography,
        content = content,
    )
}

// Apple / Spotify 主题（对齐 Flutter：Apple 系统灰底白卡红、Spotify #161616 底绿）
private val AppleLight = lightColorScheme(
    // 对齐 Flutter theme.dart apple scheme：选中导航图标 onSecondaryContainer=Apple 红
    primary = Color(0xFFFF3B30), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5E3), onPrimaryContainer = Color(0xFF8F1D16),
    secondary = Color(0xFFFF3B30), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE5E3), onSecondaryContainer = Color(0xFFFF3B30),
    background = Color(0xFFF2F2F7), surface = Color(0xFFF2F2F7),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFE5E5EA),
    surfaceContainerHighest = Color(0xFFD1D1D6),
    onSurface = Color.Black, onSurfaceVariant = Color(0xFF8E8E93),
    outline = Color(0xFFC6C6C8), outlineVariant = Color(0xFFE5E5EA),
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
    // 对齐 Flutter theme.dart spotify scheme：选中导航图标 onSecondaryContainer=Spotify 亮绿
    primary = Color(0xFF1DB954), onPrimary = Color.Black,
    primaryContainer = Color(0xFF14532D), onPrimaryContainer = Color(0xFF1ED760),
    secondary = Color(0xFF1DB954), onSecondary = Color.Black,
    secondaryContainer = Color(0xFF2A2A2A), onSecondaryContainer = Color(0xFF1ED760),
    background = Color(0xFF161616), surface = Color(0xFF161616),
    surfaceContainerLowest = Color(0xFF121212), surfaceContainerLow = Color(0xFF1F1F1F),
    surfaceContainer = Color(0xFF1F1F1F), surfaceContainerHigh = Color(0xFF2A2A2A),
    surfaceContainerHighest = Color(0xFF353535),
    onSurface = Color.White, onSurfaceVariant = Color(0xFFB3B3B3),
    outline = Color(0xFF535353), outlineVariant = Color(0xFF2A2A2A),
)

@Composable
fun MalenaTheme(mode: String, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = when (mode) {
        "apple" -> AppleLight
        "spotify" -> SpotifyColors
        else -> materialColors(dark)
    }
    // 系统栏适配（对齐 Flutter systemOverlay）：状态栏透明、图标明暗跟随主题；
    // 系统导航键背景 = app 导航栏容器色 surfaceContainer，图标明暗跟随主题。
    // Spotify 恒为深色，其余跟随系统深浅。
    val effectiveDark = when (mode) { "spotify" -> true; "apple" -> false; else -> dark }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as android.app.Activity).window
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = colors.surfaceContainer.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !effectiveDark
                isAppearanceLightNavigationBars = !effectiveDark
            }
        }
    }
    MaterialTheme(colorScheme = colors, shapes = MalenaShapes, typography = MalenaTypography, content = content)
}
