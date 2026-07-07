import 'dart:async';
import 'dart:typed_data';
import 'dart:ui' as ui;

import 'package:flutter/material.dart';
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

// ✨ 1. 合并进来的主题枚举
enum AppThemeMode { material3, apple, spotify }

// ✨ 2. 合并进来的主题管理类
class AppThemes {
  // 从原 theme.dart 中提炼出的默认主题 (紫黑风格)
  static ThemeData get material3 => ThemeData(
        useMaterial3: true,
        colorSchemeSeed: Colors.blue,
        brightness: Brightness.light,
        cardTheme: CardThemeData(
          clipBehavior: Clip.antiAlias,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(2),
          ),
        ),
      );

  // 类 Apple (白底，黑字，红点缀)
  static ThemeData get apple => ThemeData(
        useMaterial3: true,
        brightness: Brightness.light,
        scaffoldBackgroundColor: const Color(0xFFF2F2F7), // 苹果经典的浅灰背景色
        colorScheme: const ColorScheme.light(
          primary: Color(0xFFFF3B30), // 苹果红
          secondary: Color(0xFFFF3B30),
          surface: Colors.white, // 纯白卡片/顶部背景
          onSurface: Colors.black, // 纯黑字体
          surfaceVariant: Colors.white,
          onSurfaceVariant: Color(0xFF8E8E93), // 次要灰色文字
          outlineVariant: Color(0xFFC6C6C8), // 苹果风格的浅色分割线
        ),
        appBarTheme: const AppBarTheme(
          backgroundColor: Colors.white,
          foregroundColor: Colors.black,
          elevation: 0,
        ),
      );

  // 类 Spotify (黑底，白字，绿点缀)
  static ThemeData get spotify => ThemeData(
        useMaterial3: true,
        brightness: Brightness.dark,
        scaffoldBackgroundColor: Colors.black, // Spotify 纯黑背景
        colorScheme: const ColorScheme.dark(
          primary: Color(0xFF1DB954), // Spotify 绿
          secondary: Color(0xFF1DB954),
          surface: Color(0xFF121212), // Spotify 略微发灰的表面色
          onSurface: Colors.white, // 纯白文字
          surfaceVariant: Color(0xFF282828), // 选中或悬浮时的颜色
          onSurfaceVariant: Color(0xFFB3B3B3), // 次要灰色文字
          outlineVariant: Color(0xFF282828), // 深色分割线
        ),
        appBarTheme: const AppBarTheme(
          backgroundColor: Colors.black,
          foregroundColor: Colors.white,
          elevation: 0,
        ),
      );
}

// ==========================================
// 以下为原 theme.dart 的动态调色板与 Riverpod 逻辑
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
    if (color == null) {
      continue;
    }

    final luminance = color.color.computeLuminance();
    if (luminance >= minLuminance && luminance <= maxLuminance) {
      return color;
    }
  }

  return null;
}

PaletteColor? _rankedWithValue(double value, List<PaletteColor?> colors) {
  for (var color in colors) {
    if (color == null) {
      continue;
    }

    final hsv = HSVColor.fromColor(color.color);
    if (hsv.value > value) {
      return PaletteColor(hsv.withValue(value).toColor(), 0);
    }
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

  final colorScheme = ColorScheme.fromSeed(
    // ✨ 1. 不要写死暗色，让它跟随当前的基础主题明暗模式
    brightness: base.theme.brightness, 
    
    // ✨ 2. 完美适配：如果封面没提取到颜色，直接使用当前主题的主题色兜底！
    // 这样如果你在 Apple 模式下，没封面的歌就会泛红；Spotify 模式下就会泛绿；默认模式泛蓝。
    seedColor: background?.color ?? base.theme.colorScheme.primary,
    
    surface: background?.color,
    primaryContainer: primary?.color,
    onPrimaryContainer: primary?.bodyTextColor,
    secondaryContainer: secondary?.color,
    onSecondaryContainer: secondary?.bodyTextColor,
    surfaceTint: vibrant?.color,
  );

  final hsv = HSVColor.fromColor(colorScheme.surface);
  final hsl = HSLColor.fromColor(colorScheme.surface);

  return base.copyWith(
    theme: ThemeData(
      colorScheme: colorScheme,
      useMaterial3: base.theme.useMaterial3,
      brightness: base.theme.brightness,
      cardTheme: base.theme.cardTheme,
    ),
    gradientHigh: colorScheme.surface,
    darkBackground: hsv.withValue(kDarkBackgroundValue).toColor(),
    darkerBackground: hsl.withLightness(kDarkerBackgroundLightness).toColor(),
    onDarkerBackground:
        hsl.withLightness(kOnDarkerBackgroundLightness).toColor(),
  );
}

@riverpod
ColorTheme baseTheme(BaseThemeRef ref) {
  // ✨ 3. 核心修改：直接调用刚刚在顶部提炼出来的 material3 默认主题
  final theme = AppThemes.material3;

  final hsv = HSVColor.fromColor(theme.colorScheme.surface);
  final hsl = HSLColor.fromColor(theme.colorScheme.surface);

  return ColorTheme(
    theme: theme,
    gradientHigh: theme.colorScheme.surface,
    gradientLow: HSLColor.fromColor(theme.colorScheme.surface)
        .withLightness(0.06)
        .toColor(),
    darkBackground: hsv.withValue(kDarkBackgroundValue).toColor(),
    darkerBackground: hsl.withLightness(kDarkerBackgroundLightness).toColor(),
    onDarkerBackground:
        hsl.withLightness(kOnDarkerBackgroundLightness).toColor(),
  );
}

@riverpod
FutureOr<Palette> albumArtPalette(
  AlbumArtPaletteRef ref,
  String id,
) async {
  final album = await ref.watch(albumProvider(id).future);
  final cache = ref.watch(cacheServiceProvider);
  final info = cache.albumArt(album, thumbnail: true);

  return Palette.fromPaletteGenerator(await _generateFromCache(info));
}

Future<PaletteGenerator> _generateFromCache(
  UriCacheInfo cacheInfo,
) async {
  var file = await cacheInfo.cacheManager.getSingleFile(
    cacheInfo.uri.toString(),
    key: cacheInfo.cacheKey,
  );

  final memoryImage = ResizeImage(
    MemoryImage(await file.readAsBytes()),
    height: 32,
    width: 32,
  );
  final stream = memoryImage.resolve(const ImageConfiguration(
    devicePixelRatio: 1.0,
  ));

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

Future<PaletteGenerator> _computePalette(
  ByteData byteData,
  int height,
  int width,
  TypeSendPort port,
) async {
  return await PaletteGenerator.fromByteData(
    EncodedImage(byteData, height: height, width: width),
  );
}

@riverpod
FutureOr<Palette> playlistArtPalette(
  PlaylistArtPaletteRef ref,
  String id,
) async {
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
FutureOr<ColorTheme> playlistArtTheme(
  PlaylistArtThemeRef ref,
  String id,
) async {
  final palette = await ref.watch(playlistArtPaletteProvider(id).future);
  return ref.watch(_colorThemeProvider(palette));
}