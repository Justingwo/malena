import 'package:auto_route/auto_route.dart';
import 'package:auto_route/auto_route.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_hooks/flutter_hooks.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';
import 'package:subtracks/l10n/app_localizations.dart';

import '../../database/database.dart';
import '../../services/settings_service.dart';
import '../../state/settings.dart';
import '../app_router.dart';
import '../now_playing_bar.dart';

part 'bottom_nav_page.g.dart';

@Riverpod(keepAlive: true)
TabObserver bottomTabObserver(BottomTabObserverRef ref) {
  return TabObserver();
}

@Riverpod(keepAlive: true)
Stream<String> bottomTabPath(BottomTabPathRef ref) async* {
  final observer = ref.watch(bottomTabObserverProvider);
  await for (var tab in observer.path) {
    yield tab;
  }
}

@Riverpod(keepAlive: true)
class LastBottomNavStateService extends _$LastBottomNavStateService {
  @override
  Future<void> build() async {
    final db = ref.watch(databaseProvider);
    final tab = ref.watch(bottomTabPathProvider).valueOrNull;
    if (tab == null || tab == 'settings' || tab == 'search') {
      return;
    }

    await db.saveLastBottomNavState(LastBottomNavStateData(id: 1, tab: tab));
  }
}

@RoutePage()
class BottomNavTabsPage extends HookConsumerWidget {
  const BottomNavTabsPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final observer = ref.watch(bottomTabObserverProvider);
    const navElevation = 3.0;
    final theme = Theme.of(context); // ✨ 提取当前主题

    return AutoTabsRouter(
      lazyLoad: false,
      inheritNavigatorObservers: false,
      navigatorObservers: () => [observer],
      routes: const [
        BrowseRouter(),  
        LibraryRouter(),
        SearchRouter(),
        SettingsRouter(),
      ],
      builder: (context, child) {
        return AnnotatedRegion<SystemUiOverlayStyle>(
          // ✨ 将 .light 改为根据当前主题动态判断，防止亮色模式下状态栏和三键图标看不清
          value: (theme.brightness == Brightness.light 
              ? SystemUiOverlayStyle.dark 
              : SystemUiOverlayStyle.light).copyWith(
            statusBarColor: Colors.transparent, // 状态栏保持透明
            
            // ✨ 核心修改：打碎实体背景，强制将底部系统三键导航栏设为完全透明
            systemNavigationBarColor: Colors.transparent,
            systemNavigationBarDividerColor: Colors.transparent,
            
            // ✨ 自动适配：亮色主题（如 Apple）用深色三键图标，暗色主题（如 Spotify）用白色三键图标
            systemNavigationBarIconBrightness: theme.brightness == Brightness.light 
                ? Brightness.dark 
                : Brightness.light,
          ),
          child: Scaffold(
            body: Stack(
              alignment: AlignmentDirectional.bottomStart,
              children: [
                child,
                const OfflineIndicator(),
              ],
            ),
            bottomNavigationBar: const _BottomNavBar(
              navElevation: navElevation,
            ),
          ),
        );
      },
    );
  }
}

class OfflineIndicator extends HookConsumerWidget {
  const OfflineIndicator({
    super.key,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final offline = ref.watch(offlineModeProvider);
    final testing = useState(false);

    if (!offline) {
      return Container();
    }

    return Padding(
      padding: const EdgeInsetsDirectional.only(
        start: 20,
        bottom: 20,
      ),
      child: FilledButton.tonal(
        style: const ButtonStyle(
          padding: MaterialStatePropertyAll<EdgeInsetsGeometry>(
            EdgeInsets.zero,
          ),
          fixedSize: MaterialStatePropertyAll<Size>(
            Size(42, 42),
          ),
          minimumSize: MaterialStatePropertyAll<Size>(
            Size(42, 42),
          ),
        ),
        onPressed: () async {
          testing.value = true;
          await ref.read(offlineModeProvider.notifier).setMode(false);
          testing.value = false;
        },
        child: testing.value
            ? const SizedBox(
                height: 16,
                width: 16,
                child: CircularProgressIndicator(strokeWidth: 2.5),
              )
            : const Padding(
                padding: EdgeInsets.only(left: 2, bottom: 2),
                child: Icon(
                  Icons.cloud_off_rounded,
                  // color: Theme.of(context).colorScheme.secondary,
                  size: 20,
                ),
              ),
      ),
    );
  }
}

class _BottomNavBar extends HookConsumerWidget {
  final double navElevation;

  const _BottomNavBar({
    required this.navElevation,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final tabsRouter = AutoTabsRouter.of(context);
    final l = AppLocalizations.of(context);
    // ✨ 1. 获取当前页面的主题上下文
    final theme = Theme.of(context);

    useListenableSelector(tabsRouter, () => tabsRouter.activeIndex);

    return Column(
      mainAxisSize: MainAxisSize.min,
      mainAxisAlignment: MainAxisAlignment.end,
      children: [
        const NowPlayingBar(),
        // ✨ 2. 使用 NavigationBarTheme 包裹，精确控制各个状态的颜色
        NavigationBarTheme(
          data: NavigationBarThemeData(
            // 控制图标颜色
            iconTheme: MaterialStateProperty.resolveWith((states) {
              if (states.contains(MaterialState.selected)) {
                // 选中状态：使用当前主题的主强调色 (primary)
                return IconThemeData(color: theme.colorScheme.primary); 
              }
              // 未选中状态：使用主题的次要灰色
              return IconThemeData(color: theme.colorScheme.onSurfaceVariant); 
            }),
            // 控制文字颜色和样式
            labelTextStyle: MaterialStateProperty.resolveWith((states) {
              if (states.contains(MaterialState.selected)) {
                // 选中状态：使用主题色，并稍微加粗
                return TextStyle(
                  color: theme.colorScheme.primary, 
                  fontSize: 12, 
                  fontWeight: FontWeight.w600,
                );
              }
              // 未选中状态：常规灰色
              return TextStyle(
                color: theme.colorScheme.onSurfaceVariant, 
                fontSize: 12,
              );
            }),
          ),
          child: NavigationBar(
            elevation: navElevation,
            height: 65,
            indicatorColor: Colors.transparent, // 保持你的原设置，隐藏默认的药丸背景
            labelBehavior: NavigationDestinationLabelBehavior.alwaysShow,
            selectedIndex: tabsRouter.activeIndex,
            onDestinationSelected: (index) {
              final hasActiveSource = ref.read(settingsServiceProvider.select(
                (value) => value.activeSource != null,
              ));

              if (!hasActiveSource) {
                tabsRouter.setActiveIndex(3);
              } else {
                tabsRouter.setActiveIndex(index);
              }
            },
            destinations: [
              NavigationDestination(
                icon: const ImageIcon(AssetImage('assets/home.png')),
                selectedIcon: const ImageIcon(AssetImage('assets/home-fill.png')),
                label: l.navigationTabsHome, 
              ),
              NavigationDestination(
                icon: const ImageIcon(AssetImage('assets/library.png')),
                selectedIcon: const ImageIcon(AssetImage('assets/library-fill.png')),
                label: l.navigationTabsLibrary, 
              ),
              NavigationDestination(
                icon: const ImageIcon(AssetImage('assets/search.png')),
                selectedIcon: const ImageIcon(AssetImage('assets/search-fill.png')),
                label: l.navigationTabsSearch, 
              ),
              NavigationDestination(
                icon: const ImageIcon(AssetImage('assets/settings.png')),
                selectedIcon: const ImageIcon(AssetImage('assets/settings-fill.png')),
                label: l.navigationTabsSettings, 
              ),
            ],
          ),
        ),
      ],
    );
  }
}

