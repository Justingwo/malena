import 'package:flutter/material.dart';

enum AppThemeMode { material3, apple, spotify }

class AppThemes {
  // 1. Material 3 (跟随系统/默认)
  // 注意：如果你使用了 dynamic_color 插件，这里的 seedColor 会被系统色替代
  static ThemeData get material3 => ThemeData(
        useMaterial3: true,
        colorSchemeSeed: Colors.blue, // 默认种子色
        brightness: Brightness.light, // 或者根据系统自动切换
      );

  // 2. 类 Apple (白底，黑字，红点缀)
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

  // 3. 类 Spotify (黑底，白字，绿点缀)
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