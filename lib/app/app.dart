import 'package:auto_route/auto_route.dart';
import 'package:fast_immutable_collections/fast_immutable_collections.dart';
import 'package:flutter/material.dart';
import 'package:subtracks/l10n/app_localizations.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../database/database.dart';
import '../services/settings_service.dart';
import '../state/init.dart';
import '../state/theme.dart';

part 'app.g.dart';

class MyApp extends HookConsumerWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final init = ref.watch(initProvider);
    return init.when(
      data: (_) => const App(),
      error: (e, s) => Directionality(
        textDirection: TextDirection.ltr,
        child: Container(
          color: Colors.red[900],
          child: Column(children: [
            const SizedBox(height: 100),
            Text(e.toString()),
            Text(s.toString()),
          ]),
        ),
      ),
      loading: () => const CircularProgressIndicator(),
    );
  }
}

@Riverpod(keepAlive: true)
class LastPath extends _$LastPath {
  @override
  String build() {
    return '/settings';
  }

  Future<void> init() async {
    final db = ref.read(databaseProvider);
    final lastBottomNav = await db.getLastBottomNavState().getSingleOrNull();
    final lastLibrary = await db.getLastLibraryState().getSingleOrNull();

    if (lastBottomNav == null || lastLibrary == null) return;

    // TODO: replace this with a proper first-time setup flow
    final hasActiveSource = ref.read(settingsServiceProvider.select(
      (value) => value.activeSource != null,
    ));
    if (!hasActiveSource) return;

    state = lastBottomNav.tab == 'library'
        ? '/library/${lastLibrary.tab}'
        : '/${lastBottomNav.tab}';
  }
}

class App extends HookConsumerWidget {
  const App({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final appRouter = ref.watch(routerProvider);
    final lastPath = ref.watch(lastPathProvider);
    
    // ✨ 1. 监听全局主题状态
    final currentThemeMode = ref.watch(themeModeProvider);

    return MaterialApp.router(
      // ✨ 2. 动态应用浅色主题 (Apple 风格强制浅色，否则用 Material 3)
      theme: currentThemeMode == AppThemeMode.apple 
          ? AppThemes.apple 
          : AppThemes.material3,
          
      // ✨ 3. 动态应用深色主题 (Spotify 风格强制深色，否则用 Material 3)
      darkTheme: currentThemeMode == AppThemeMode.spotify 
          ? AppThemes.spotify 
          : AppThemes.material3, 
          
      // ✨ 4. 精确控制当前的主题模式
      themeMode: currentThemeMode == AppThemeMode.spotify 
          ? ThemeMode.dark 
          : currentThemeMode == AppThemeMode.apple 
              ? ThemeMode.light 
              : ThemeMode.system,
              
      debugShowCheckedModeBanner: false,
      routerConfig: appRouter.config(
        deepLinkBuilder: (deepLink) {
          if (deepLink.path == '/') {
            return DeepLink.path(lastPath);
          }
          return deepLink;
        },
      ),
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      supportedLocales: [...AppLocalizations.supportedLocales]
        ..moveToTheFront(const Locale('en')),
    );
  }
}