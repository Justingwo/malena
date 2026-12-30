import 'dart:async';
import 'dart:typed_data';
import 'dart:ui' as ui;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:palette_generator/palette_generator.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';
import 'package:worker_manager/worker_manager.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';

import '../cache/image_cache.dart';
import '../models/support.dart';
import '../services/cache_service.dart';
import 'audio.dart';
import 'music.dart';

part 'theme.g.dart';

final themeModeProvider = StateProvider<AppThemeMode>((ref) => AppThemeMode.material3);

enum AppThemeMode { material3, apple, spotify }

class AppThemes {
  // 克制中性：低饱和深青种子色，让专辑封面成为画面里最鲜艳的元素。
  static const _material3Seed = Color(0xFF46665E);

  static ThemeData get material3 => material3Light;

  static ThemeData get material3Light => _material3(Brightness.light);

  static ThemeData get material3Dark => _material3(Brightness.dark);

  static ThemeData _material3(Brightness brightness) {
    final scheme = ColorScheme.fromSeed(
      seedColor: _material3Seed,
      brightness: brightness,
    );
    final base = ThemeData(
      useMaterial3: true,
      fontFamily: 'GoogleSansFlex',
      brightness: brightness,
      colorScheme: scheme,
    );

    // 统一形状尺度：标签 8 / 封面与卡片 14 / 容器 20 / 弹窗 28。
    final cardShape = RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(14),
    );

    return base.copyWith(
      scaffoldBackgroundColor: scheme.surface,
      cardTheme: CardThemeData(
        clipBehavior: Clip.antiAlias,
        elevation: 0,
        color: scheme.surfaceContainerLow,
        shape: cardShape,
      ),
      appBarTheme: AppBarTheme(
        backgroundColor: scheme.surface,
        foregroundColor: scheme.onSurface,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: false,
        titleTextStyle: base.textTheme.titleLarge?.copyWith(
          color: scheme.onSurface,
          fontSize: 24,
          fontWeight: FontWeight.w600,
          letterSpacing: -0.2,
        ),
      ),
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: scheme.surfaceContainer,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        height: 72,
        indicatorColor: scheme.secondaryContainer,
        iconTheme: WidgetStateProperty.resolveWith(
          (states) => IconThemeData(
            color: states.contains(WidgetState.selected)
                ? scheme.onSecondaryContainer
                : scheme.onSurfaceVariant,
          ),
        ),
        labelTextStyle: WidgetStateProperty.resolveWith(
          (states) => TextStyle(
            fontSize: 12,
            fontWeight: states.contains(WidgetState.selected)
                ? FontWeight.w600
                : FontWeight.w500,
            color: states.contains(WidgetState.selected)
                ? scheme.onSurface
                : scheme.onSurfaceVariant,
          ),
        ),
      ),
      tabBarTheme: TabBarThemeData(
        labelColor: scheme.onSurface,
        unselectedLabelColor: scheme.onSurfaceVariant,
        indicatorColor: scheme.primary,
        dividerColor: scheme.outlineVariant,
        labelStyle: const TextStyle(fontWeight: FontWeight.w600),
      ),
      chipTheme: ChipThemeData(
        backgroundColor: scheme.surfaceContainerLow,
        selectedColor: scheme.secondaryContainer,
        checkmarkColor: scheme.onSecondaryContainer,
        side: BorderSide(color: scheme.outlineVariant),
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(8),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: scheme.surfaceContainerHigh,
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(28),
          borderSide: BorderSide.none,
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(28),
          borderSide: BorderSide.none,
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(28),
          borderSide: BorderSide(color: scheme.primary, width: 1.5),
        ),
      ),
      sliderTheme: SliderThemeData(
        trackHeight: 4,
        activeTrackColor: scheme.primary,
        inactiveTrackColor: scheme.surfaceContainerHighest,
        thumbColor: scheme.primary,
        overlayColor: scheme.primary.withOpacity(0.12),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          shape: const StadiumBorder(),
          padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 14),
          textStyle: const TextStyle(fontWeight: FontWeight.w600),
        ),
      ),
      floatingActionButtonTheme: FloatingActionButtonThemeData(
        backgroundColor: scheme.primaryContainer,
        foregroundColor: scheme.onPrimaryContainer,
        elevation: 2,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(16),
        ),
      ),
      listTileTheme: ListTileThemeData(
        iconColor: scheme.onSurfaceVariant,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(12),
        ),
      ),
      dividerTheme: DividerThemeData(
        color: scheme.outlineVariant,
        thickness: 1,
        space: 1,
      ),
      bottomSheetTheme: BottomSheetThemeData(
        backgroundColor: scheme.surfaceContainerLow,
        surfaceTintColor: Colors.transparent,
        showDragHandle: true,
        shape: const RoundedRectangleBorder(
          borderRadius: BorderRadius.vertical(top: Radius.circular(28)),
        ),
      ),
      dialogTheme: DialogThemeData(
        backgroundColor: scheme.surfaceContainerHigh,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(28),
        ),
      ),
      textTheme: base.textTheme.copyWith(
        headlineMedium: base.textTheme.headlineMedium?.copyWith(
          fontWeight: FontWeight.w600,
          letterSpacing: -0.5,
        ),
        headlineSmall: base.textTheme.headlineSmall?.copyWith(
          fontWeight: FontWeight.w600,
          letterSpacing: -0.3,
        ),
        titleLarge: base.textTheme.titleLarge?.copyWith(
          fontWeight: FontWeight.w600,
          letterSpacing: -0.2,
        ),
        titleMedium: base.textTheme.titleMedium?.copyWith(
          fontWeight: FontWeight.w600,
          letterSpacing: 0.1,
        ),
        bodyMedium: base.textTheme.bodyMedium?.copyWith(height: 1.45),
        labelLarge: base.textTheme.labelLarge?.copyWith(
          fontWeight: FontWeight.w600,
        ),
      ),
    );
  }

  // 顶部状态栏与底部系统导航键跟随主题：图标明暗与底色一起适配。
  static SystemUiOverlayStyle systemOverlay(ThemeData theme) {
    final isLight = theme.brightness == Brightness.light;
    return SystemUiOverlayStyle(
      statusBarColor: Colors.transparent,
      statusBarIconBrightness: isLight ? Brightness.dark : Brightness.light,
      statusBarBrightness: isLight ? Brightness.light : Brightness.dark,
      systemNavigationBarColor: theme.colorScheme.surfaceContainer,
      systemNavigationBarIconBrightness:
          isLight ? Brightness.dark : Brightness.light,
      systemNavigationBarDividerColor: Colors.transparent,
    );
  }

  // Apple / Spotify 共用的组件样式：与 Material 3 同一套形状尺度，
  // 只换配色，让卡片、导航、搜索框、滑杆等在两个主题下都完整。
  static ThemeData _styled({
    required Brightness brightness,
    required Color scaffold,
    required ColorScheme scheme,
  }) {
    final base = ThemeData(
      useMaterial3: true,
      fontFamily: 'GoogleSansFlex',
      brightness: brightness,
      colorScheme: scheme,
    );
    return base.copyWith(
      scaffoldBackgroundColor: scaffold,
      cardTheme: CardThemeData(
        clipBehavior: Clip.antiAlias,
        elevation: 0,
        color: scheme.surfaceContainerLow,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(14),
        ),
      ),
      appBarTheme: AppBarTheme(
        backgroundColor: scaffold,
        foregroundColor: scheme.onSurface,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: false,
        systemOverlayStyle: systemOverlay(base),
        titleTextStyle: base.textTheme.titleLarge?.copyWith(
          color: scheme.onSurface,
          fontSize: 24,
          fontWeight: FontWeight.w600,
          letterSpacing: -0.2,
        ),
      ),
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: scheme.surfaceContainer,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        height: 72,
        indicatorColor: scheme.secondaryContainer,
        iconTheme: WidgetStateProperty.resolveWith(
          (states) => IconThemeData(
            color: states.contains(WidgetState.selected)
                ? scheme.onSecondaryContainer
                : scheme.onSurfaceVariant,
          ),
        ),
        labelTextStyle: WidgetStateProperty.resolveWith(
          (states) => TextStyle(
            fontSize: 12,
            fontWeight: states.contains(WidgetState.selected)
                ? FontWeight.w600
                : FontWeight.w500,
            color: states.contains(WidgetState.selected)
                ? scheme.primary
                : scheme.onSurfaceVariant,
          ),
        ),
      ),
      tabBarTheme: TabBarThemeData(
        labelColor: scheme.onSurface,
        unselectedLabelColor: scheme.onSurfaceVariant,
        indicatorColor: scheme.primary,
        dividerColor: scheme.outlineVariant,
        labelStyle: const TextStyle(fontWeight: FontWeight.w600),
      ),
      chipTheme: ChipThemeData(
        backgroundColor: scheme.surfaceContainerLow,
        selectedColor: scheme.secondaryContainer,
        checkmarkColor: scheme.onSecondaryContainer,
        side: BorderSide(color: scheme.outlineVariant),
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(8),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: scheme.surfaceContainerHigh,
        hintStyle: TextStyle(color: scheme.onSurfaceVariant),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(28),
          borderSide: BorderSide.none,
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(28),
          borderSide: BorderSide.none,
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(28),
          borderSide: BorderSide(color: scheme.primary, width: 1.5),
        ),
      ),
      sliderTheme: SliderThemeData(
        trackHeight: 4,
        activeTrackColor: scheme.primary,
        inactiveTrackColor: scheme.surfaceContainerHighest,
        thumbColor: scheme.primary,
        overlayColor: scheme.primary.withValues(alpha: 0.12),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: scheme.primary,
          foregroundColor: scheme.onPrimary,
          shape: const StadiumBorder(),
          padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 14),
          textStyle: const TextStyle(fontWeight: FontWeight.w600),
        ),
      ),
      floatingActionButtonTheme: FloatingActionButtonThemeData(
        backgroundColor: scheme.primary,
        foregroundColor: scheme.onPrimary,
        elevation: 2,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(16),
        ),
      ),
      listTileTheme: ListTileThemeData(
        iconColor: scheme.onSurfaceVariant,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(12),
        ),
      ),
      dividerTheme: DividerThemeData(
        color: scheme.outlineVariant,
        thickness: 1,
        space: 1,
      ),
      bottomSheetTheme: BottomSheetThemeData(
        backgroundColor: scheme.surfaceContainerLow,
        surfaceTintColor: Colors.transparent,
        showDragHandle: true,
        shape: const RoundedRectangleBorder(
          borderRadius: BorderRadius.vertical(top: Radius.circular(28)),
        ),
      ),
      dialogTheme: DialogThemeData(
        backgroundColor: scheme.surfaceContainerHigh,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(28),
        ),
      ),
      textTheme: base.textTheme.copyWith(
        headlineMedium: base.textTheme.headlineMedium?.copyWith(
          fontWeight: FontWeight.w600,
          letterSpacing: -0.5,
        ),
        titleLarge: base.textTheme.titleLarge?.copyWith(
          fontWeight: FontWeight.w600,
          letterSpacing: -0.2,
        ),
        titleMedium: base.textTheme.titleMedium?.copyWith(
          fontWeight: FontWeight.w600,
        ),
        bodyMedium: base.textTheme.bodyMedium?.copyWith(height: 1.45),
      ),
    );
  }

  // Apple Music 风格：系统灰底、白卡片、Apple 红强调。
  static ThemeData get apple => _styled(
        brightness: Brightness.light,
        scaffold: const Color(0xFFF2F2F7),
        scheme: const ColorScheme.light(
          primary: Color(0xFFFF3B30),
          onPrimary: Colors.white,
          primaryContainer: Color(0xFFFFE5E3),
          onPrimaryContainer: Color(0xFF8F1D16),
          secondary: Color(0xFFFF3B30),
          onSecondary: Colors.white,
          secondaryContainer: Color(0xFFFFE5E3),
          onSecondaryContainer: Color(0xFFFF3B30),
          surface: Color(0xFFF2F2F7),
          onSurface: Colors.black,
          surfaceContainerLowest: Colors.white,
          surfaceContainerLow: Colors.white,
          surfaceContainer: Colors.white,
          surfaceContainerHigh: Color(0xFFE5E5EA),
          surfaceContainerHighest: Color(0xFFD1D1D6),
          onSurfaceVariant: Color(0xFF8E8E93),
          outline: Color(0xFFC6C6C8),
          outlineVariant: Color(0xFFE5E5EA),
        ),
      );

  // Spotify 风格：深灰底（不用纯黑）、Spotify 绿强调。
  static ThemeData get spotify => _styled(
        brightness: Brightness.dark,
        scaffold: const Color(0xFF161616),
        scheme: const ColorScheme.dark(
          primary: Color(0xFF1DB954),
          onPrimary: Colors.black,
          primaryContainer: Color(0xFF14532D),
          onPrimaryContainer: Color(0xFF1ED760),
          secondary: Color(0xFF1DB954),
          onSecondary: Colors.black,
          secondaryContainer: Color(0xFF2A2A2A),
          onSecondaryContainer: Color(0xFF1ED760),
          surface: Color(0xFF161616),
          onSurface: Colors.white,
          surfaceContainerLowest: Color(0xFF121212),
          surfaceContainerLow: Color(0xFF1F1F1F),
          surfaceContainer: Color(0xFF1F1F1F),
          surfaceContainerHigh: Color(0xFF2A2A2A),
          surfaceContainerHighest: Color(0xFF353535),
          onSurfaceVariant: Color(0xFFB3B3B3),
          outline: Color(0xFF535353),
          outlineVariant: Color(0xFF2A2A2A),
        ),
      );
}

// ==========================================
// 核心重构：动态色彩主题融合
// ==========================================

const kDarkBackgroundValue = 0.28;
const kDarkerBackgroundLightness = 0.13;
const kOnDarkerBackgroundLightness = 0.6;

PaletteColor? _rankedByLuminance(
  List<PaletteColor?> colors, [
  double minLuminance = 0.0,
  double maxLuminance = 1.0,
]) {
  for (var color in colors) {
    if (color == null) continue;
    final luminance = color.color.computeLuminance();
    if (luminance >= minLuminance && luminance <= maxLuminance) return color;
  }
  return null;
}

PaletteColor? _rankedWithValue(double value, List<PaletteColor?> colors) {
  for (var color in colors) {
    if (color == null) continue;
    final hsv = HSVColor.fromColor(color.color);
    if (hsv.value > value) return PaletteColor(hsv.withValue(value).toColor(), 0);
  }
  return null;
}

@riverpod
ColorTheme _colorTheme(_ColorThemeRef ref, Palette palette) {
  final base = ref.watch(baseThemeProvider);

  final primary = _rankedByLuminance([
    palette.dominantColor,
    palette.vibrantColor,
    palette.mutedColor,
    palette.darkVibrantColor,
  ], 0.2);
  
  final vibrant = _rankedByLuminance([
    palette.vibrantColor,
    palette.darkVibrantColor,
    palette.dominantColor,
  ], 0.05);
  
  final secondary = _rankedByLuminance([
    palette.lightMutedColor,
    palette.mutedColor,
    palette.darkMutedColor,
  ]);

  final background = _rankedWithValue(0.5, [
    palette.vibrantColor,
    palette.darkVibrantColor,
    palette.darkMutedColor,
    palette.dominantColor,
    palette.mutedColor,
    palette.lightVibrantColor,
    palette.lightMutedColor,
  ]);

  //  1. 核心改良：不要让封面色污染基础底座的全局背景和字体亮度
  final isDark = base.theme.brightness == Brightness.dark;

  final colorScheme = ColorScheme.fromSeed(
    brightness: base.theme.brightness, 
    seedColor: background?.color ?? base.theme.colorScheme.primary,
    // 优雅平替：保留全局主题的背景底色与文字前景色，防止白底黑字变成黑底黑字死锁
    surface: base.theme.colorScheme.surface,
    onSurface: base.theme.colorScheme.onSurface,
    primaryContainer: primary?.color ?? base.theme.colorScheme.primaryContainer,
    onPrimaryContainer: primary?.bodyTextColor ?? base.theme.colorScheme.onPrimaryContainer,
    secondaryContainer: secondary?.color ?? base.theme.colorScheme.secondaryContainer,
    onSecondaryContainer: secondary?.bodyTextColor ?? base.theme.colorScheme.onSecondaryContainer,
    surfaceTint: vibrant?.color,
  );

  // 用封面色浸润渐变层，而不是硬砸在底色上
  final gradientTarget = background?.color ?? colorScheme.surface;
  final hsv = HSVColor.fromColor(gradientTarget);
  final hsl = HSLColor.fromColor(gradientTarget);

  return base.copyWith(
    theme: base.theme.copyWith(
      colorScheme: colorScheme,
    ),
    // 渐变高位使用浸润后的颜色，低位沉淀回基础底座的纯深纯浅
    gradientHigh: isDark ? gradientTarget.withOpacity(0.35) : gradientTarget.withOpacity(0.15),
    gradientLow: base.theme.scaffoldBackgroundColor,
    darkBackground: isDark ? hsv.withValue(kDarkBackgroundValue).toColor() : const Color(0xFFF2F2F7),
    darkerBackground: isDark ? hsl.withLightness(kDarkerBackgroundLightness).toColor() : const Color(0xFFE5E5EA),
    onDarkerBackground: isDark ? hsl.withLightness(kOnDarkerBackgroundLightness).toColor() : const Color(0xFF8E8E93),
  );
}

@riverpod
ColorTheme baseTheme(BaseThemeRef ref) {
  //  2. 核心大招：让基础底座响应式 watch 用户的皮肤设定
  final mode = ref.watch(themeModeProvider);
  
  ThemeData theme;
  switch (mode) {
    case AppThemeMode.apple:
      theme = AppThemes.apple;
      break;
    case AppThemeMode.spotify:
      theme = AppThemes.spotify;
      break;
    case AppThemeMode.material3:
    default:
      theme = WidgetsBinding.instance.platformDispatcher.platformBrightness ==
              Brightness.dark
          ? AppThemes.material3Dark
          : AppThemes.material3Light;
      break;
  }

  final hsv = HSVColor.fromColor(theme.colorScheme.surface);
  final hsl = HSLColor.fromColor(theme.colorScheme.surface);

  return ColorTheme(
    theme: theme,
    gradientHigh: theme.colorScheme.surface,
    gradientLow: theme.scaffoldBackgroundColor,
    darkBackground: hsv.withValue(kDarkBackgroundValue).toColor(),
    darkerBackground: hsl.withLightness(kDarkerBackgroundLightness).toColor(),
    onDarkerBackground: hsl.withLightness(kOnDarkerBackgroundLightness).toColor(),
  );
}

// ==========================================
// 缓存与隔离执行调色板逻辑 (保持完美一致)
// ==========================================

@riverpod
FutureOr<Palette> albumArtPalette(AlbumArtPaletteRef ref, String id) async {
  final album = await ref.watch(albumProvider(id).future);
  final cache = ref.watch(cacheServiceProvider);
  final info = cache.albumArt(album, thumbnail: true);
  return Palette.fromPaletteGenerator(await _generateFromCache(info));
}

Future<PaletteGenerator> _generateFromCache(UriCacheInfo cacheInfo) async {
  var file = await cacheInfo.cacheManager.getSingleFile(
    cacheInfo.uri.toString(),
    key: cacheInfo.cacheKey,
  );

  final memoryImage = ResizeImage(
    MemoryImage(await file.readAsBytes()),
    height: 32,
    width: 32,
  );
  final stream = memoryImage.resolve(const ImageConfiguration(devicePixelRatio: 1.0));

  Completer<ui.Image> imageCompleter = Completer<ui.Image>();
  late ImageStreamListener listener;
  listener = ImageStreamListener((ImageInfo info, bool synchronousCall) {
    stream.removeListener(listener);
    imageCompleter.complete(info.image);
  });

  stream.addListener(listener);
  final image = await imageCompleter.future;
  final byteData = (await image.toByteData())!;
  final height = image.height;
  final width = image.width;

  return await Executor().execute(
    arg1: byteData,
    arg2: height,
    arg3: width,
    fun3: _computePalette,
  );
}

Future<PaletteGenerator> _computePalette(ByteData byteData, int height, int width, TypeSendPort port) async {
  return await PaletteGenerator.fromByteData(EncodedImage(byteData, height: height, width: width));
}

@riverpod
FutureOr<Palette> playlistArtPalette(PlaylistArtPaletteRef ref, String id) async {
  final playlist = await ref.watch(playlistProvider(id).future);
  final cache = ref.watch(cacheServiceProvider);
  final info = cache.playlistArt(playlist, thumbnail: true);
  return Palette.fromPaletteGenerator(await _generateFromCache(info));
}

@riverpod
FutureOr<Palette> mediaItemPalette(MediaItemPaletteRef ref) async {
  final item = ref.watch(mediaItemProvider).valueOrNull;
  final itemData = ref.watch(mediaItemDataProvider);
  final imageCache = ref.watch(imageCacheProvider);

  if (item == null || item.artUri == null || itemData == null) {
    return const Palette();
  }

  return Palette.fromPaletteGenerator(await _generateFromCache(
    UriCacheInfo(
      uri: item.artUri!,
      cacheKey: itemData.artCache!.thumbnailArtCacheKey,
      cacheManager: imageCache,
    ),
  ));
}

@riverpod
FutureOr<ColorTheme> mediaItemTheme(MediaItemThemeRef ref) async {
  final palette = await ref.watch(mediaItemPaletteProvider.future);
  return ref.watch(_colorThemeProvider(palette));
}

@riverpod
FutureOr<ColorTheme> albumArtTheme(AlbumArtThemeRef ref, String id) async {
  final palette = await ref.watch(albumArtPaletteProvider(id).future);
  return ref.watch(_colorThemeProvider(palette));
}

@riverpod
FutureOr<ColorTheme> playlistArtTheme(PlaylistArtThemeRef ref, String id) async {
  final palette = await ref.watch(playlistArtPaletteProvider(id).future);
  return ref.watch(_colorThemeProvider(palette));
}