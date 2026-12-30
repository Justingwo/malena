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
import '../../state/theme.dart';
import '../app_router.dart';
import '../bottom_inset.dart';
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
    final theme = Theme.of(context); // 直接继承全局主题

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
          value: AppThemes.systemOverlay(theme),
          child: Scaffold(
            // body 延伸到悬浮播放条后面，播放条四周透出页面内容，
            // 只剩圆角卡片+阴影；导航栏自带背景不受影响，
            // 各页 FAB 仍自动位于 bottomNavigationBar 之上。
            extendBody: true,
            body: child,
            bottomNavigationBar: const _BottomNavBar(),
          ),
        );
      },
    );
  }
}

class _BottomNavBar extends HookConsumerWidget {
  const _BottomNavBar();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final tabsRouter = AutoTabsRouter.of(context);
    final l = AppLocalizations.of(context);
    // ✨ 1. 获取当前页面的主题上下文
    final theme = Theme.of(context);

    useListenableSelector(tabsRouter, () => tabsRouter.activeIndex);

    // 不垫任何背景色：extendBody 后播放条四周透出页面内容，
    // 真悬浮。导航栏本身有 surfaceContainer 背景。
    // BottomOverlayMeasurer 实测整栏实际高度，供各页 FAB
    // 与列表留白按真实值抬升，不再靠常量估算。
    return BottomOverlayMeasurer(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        mainAxisAlignment: MainAxisAlignment.end,
        children: [
          // 播放条点击播放后才出现：高度动画展开/收起，与各页
          // FAB 抬升和列表留白共用时长曲线，同步平滑。
          const AnimatedSize(
            duration: kBottomOverlayAnimDuration,
            curve: kBottomOverlayAnimCurve,
            alignment: Alignment.bottomCenter,
            child: NowPlayingBar(),
          ),
          // ✨ 2. 使用 NavigationBarTheme 包裹，精确控制各个状态的颜色
          NavigationBarTheme(
            data: NavigationBarThemeData(
              // 控制图标颜色
              iconTheme: MaterialStateProperty.resolveWith((states) {
                if (states.contains(MaterialState.selected)) {
                  // 选中状态：使用当前主题的主强调色 (primary)
                  return IconThemeData(color: theme.colorScheme.onSecondaryContainer);
                }
                // 未选中状态：使用主题的次要灰色
                return IconThemeData(color: theme.colorScheme.onSurfaceVariant);
              }),
              // 控制文字颜色和样式
              labelTextStyle: MaterialStateProperty.resolveWith((states) {
                if (states.contains(MaterialState.selected)) {
                  // 选中状态：使用主题色，并稍微加粗
                  return TextStyle(
                    color: theme.colorScheme.onSurface,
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
              elevation: 0,
              height: kBottomNavBarHeight,
              backgroundColor: theme.colorScheme.surfaceContainer,
              surfaceTintColor: Colors.transparent,
              indicatorColor: theme.colorScheme.secondaryContainer,
              labelBehavior: NavigationDestinationLabelBehavior.alwaysShow,
              selectedIndex: tabsRouter.activeIndex,
              onDestinationSelected: (index) {
                final hasActiveSource = ref.read(settingsServiceProvider.select(
                  (value) => value.activeSource != null,
                ));
                if (!hasActiveSource) {
                  tabsRouter.setActiveIndex(3);
                } else {
                  if (tabsRouter.activeIndex == index) {
                    final innerRouter =
                        tabsRouter.innerRouterOf(tabsRouter.current.name);
                    if (innerRouter is StackRouter) {
                      innerRouter.popUntilRoot();
                    }
                  } else {
                    tabsRouter.setActiveIndex(index);
                  }
                }
              },
              destinations: [
                NavigationDestination(
                  icon: const ImageIcon(AssetImage('assets/home.png')),
                  selectedIcon:
                      const ImageIcon(AssetImage('assets/home-fill.png')),
                  label: l.navigationTabsHome,
                ),
                NavigationDestination(
                  icon: const ImageIcon(AssetImage('assets/library.png')),
                  selectedIcon:
                      const ImageIcon(AssetImage('assets/library-fill.png')),
                  label: l.navigationTabsLibrary,
                ),
                NavigationDestination(
                  icon: const ImageIcon(AssetImage('assets/search.png')),
                  selectedIcon:
                      const ImageIcon(AssetImage('assets/search-fill.png')),
                  label: l.navigationTabsSearch,
                ),
                NavigationDestination(
                  icon: const ImageIcon(AssetImage('assets/settings.png')),
                  selectedIcon:
                      const ImageIcon(AssetImage('assets/settings-fill.png')),
                  label: l.navigationTabsSettings,
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
