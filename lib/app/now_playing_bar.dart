import 'package:audio_service/audio_service.dart';
import 'package:auto_route/auto_route.dart';
import 'package:flutter/material.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';

import '../cache/image_cache.dart';
import '../models/support.dart';
import '../services/audio_service.dart';
import '../services/settings_service.dart';
import '../state/audio.dart';
import '../state/theme.dart';
import 'app_router.dart';
import 'bottom_inset.dart';
import 'images.dart';
import 'pages/now_playing_page.dart';

class NowPlayingBar extends HookConsumerWidget {
  const NowPlayingBar({
    super.key,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    // ❌ 彻底清空 mediaItemThemeProvider 取色雷达
    final noItem = ref.watch(mediaItemProvider).valueOrNull == null;
    // 无账号（已退出）时不显示，哪怕 mediaItem 还没清干净。
    final hasSource = ref.watch(settingsServiceProvider.select(
      (value) => value.activeSource != null,
    ));
    final theme = Theme.of(context); // ✨ 1. 接入全局动态主题

    final widget = GestureDetector(
      onTap: () {
        context.navigateTo(const NowPlayingRoute());
      },
      child: Padding(
        padding: const EdgeInsets.fromLTRB(12, 0, 12, kPlayBarBottomMargin),
        child: Material(
          elevation: 2,
          shadowColor: theme.colorScheme.shadow.withOpacity(0.18),
          surfaceTintColor: Colors.transparent,
          color: theme.colorScheme.surfaceContainerHigh,
          borderRadius: BorderRadius.circular(20),
          clipBehavior: Clip.antiAlias,
          child: Column(
          children: [
            SizedBox(
              height: kPlayBarContentHeight,
              child: Row(
                mainAxisSize: MainAxisSize.max,
                children: const [
                  Padding(
                    padding: EdgeInsets.all(10),
                    child: _ArtImage(),
                  ),
                  Expanded(
                    child: Padding(
                      padding: EdgeInsets.only(right: 4),
                      child: _TrackInfo(),
                    ),
                  ),
                  Padding(
                    padding: EdgeInsets.only(right: 16, top: 2),
                    child: PlayPauseButton(size: 48),
                  ),
                ],
              ),
            ),
            const _ProgressBar(),
          ],
        ),
        ),
      ),
    );

    if (noItem || !hasSource) {
      return Container();
    }

    return widget;
  }
}

class _ArtImage extends HookConsumerWidget {
  const _ArtImage();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final imageCache = ref.watch(imageCacheProvider);
    final uri =
        ref.watch(mediaItemProvider.select((e) => e.valueOrNull?.artUri));
    final cacheKey = ref.watch(mediaItemDataProvider.select(
      (value) => value?.artCache?.thumbnailArtCacheKey,
    ));

    UriCacheInfo? cache;
    if (uri != null && cacheKey != null) {
      cache = UriCacheInfo(
        uri: uri,
        cacheKey: cacheKey,
        cacheManager: imageCache,
      );
    }

    return AnimatedSwitcher(
      duration: const Duration(milliseconds: 150),
      child: CardClip(
        key: ValueKey(cacheKey ?? 'default'),
        child: cache == null
            ? const PlaceholderImage()
            : UriCacheInfoImage(
                cache: cache,
              ),
      ),
    );
  }
}

class _TrackInfo extends HookConsumerWidget {
  const _TrackInfo();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final item = ref.watch(mediaItemProvider);

    return Column(
      mainAxisAlignment: MainAxisAlignment.center,
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        ...item.when(
          data: (data) => [
            ScrollableText(
              data?.title ?? 'Nothing!!!',
              style: Theme.of(context).textTheme.labelLarge?.copyWith(
                fontWeight: FontWeight.bold, // 让小字条标题稍微加粗更精致
              ),
            ),
            const SizedBox(height: 2),
            Text(
              data?.artist ?? 'Nothing!!!',
              maxLines: 1,
              softWrap: false,
              overflow: TextOverflow.fade,
              style: Theme.of(context).textTheme.labelMedium?.copyWith(
                color: Theme.of(context).colorScheme.onSurfaceVariant, // 适配前景色颜色深度
              ),
            ),
          ],
          error: (_, __) => const [Text('Error!')],
          loading: () => const [Text('loading.....')],
        ),
      ],
    );
  }
}

class PlayPauseButton extends HookConsumerWidget {
  final double size;

  const PlayPauseButton({
    super.key,
    required this.size,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final playing = ref.watch(playingProvider);
    final state = ref.watch(processingStateProvider);
    final theme = Theme.of(context);

    Widget icon;
    if (state == AudioProcessingState.loading ||
        state == AudioProcessingState.buffering) {
      icon = Stack(
        alignment: Alignment.center,
        children: [
          Icon(Icons.circle, color: theme.colorScheme.primaryContainer),
          SizedBox(
            height: size / 3,
            width: size / 3,
            child: CircularProgressIndicator(
              strokeWidth: size / 16,
              color: theme.colorScheme.onPrimaryContainer,
            ),
          ),
        ],
      );
    } else if (playing) {
      icon = Icon(Icons.pause_rounded, color: theme.colorScheme.onPrimaryContainer);
    } else {
      icon = Icon(Icons.play_arrow_rounded, color: theme.colorScheme.onPrimaryContainer);
    }

    return IconButton(
      iconSize: size * 0.58,
      padding: EdgeInsets.zero,
      style: IconButton.styleFrom(
        backgroundColor: theme.colorScheme.primaryContainer,
        fixedSize: Size(size, size),
        shape: const CircleBorder(),
      ),
      onPressed: () {
        if (playing) {
          ref.read(audioControlProvider).pause();
        } else {
          ref.read(audioControlProvider).play();
        }
      },
      icon: icon,
    );
  }
}

class _ProgressBar extends HookConsumerWidget {
  const _ProgressBar();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final position = ref.watch(positionProvider);
    final duration = ref.watch(durationProvider);
    final theme = Theme.of(context); // ✨ 完全使用全局主题渲染底部条进度高光

    return Container(
      height: kPlayBarProgressHeight, // 稍微收紧，让长条显得更灵动
      color: theme.colorScheme.surfaceContainerHighest,
      child: Row(
        children: [
          Flexible(
            flex: position,
            child: Container(color: theme.colorScheme.primary), // 走过的进度呈现标准系统主色
          ),
          Flexible(flex: duration - position, child: Container()),
        ],
      ),
    );
  }
}
/// 内层页面 Scaffold 的 FAB 默认贴屏幕底边，会被外层悬浮层
/// （播放条+导航栏+系统安全区）盖住（首页随机播放、媒体库
/// 排序按钮“不见了”即此因）。上一版写死 153/72 漏算了
/// NavigationBar 内部 SafeArea 的系统底部安全区，按钮仍被
/// 压在播放条下面；现按 bottomOverlayHeight 实际值抬升，
/// Scaffold 自带的 16 边距即按钮与悬浮层之间的间距。
class PlayBarAwareFab extends HookConsumerWidget {
  final Widget child;

  const PlayBarAwareFab({super.key, required this.child});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    // 监听 mediaItem/账号状态：无播放条时只抬导航栏+安全区，
    // 点击播放、播放条出现后自动再抬一个播放条高度，动画与
    // 播放条本身、列表留白同步，不跳变。
    return AnimatedPadding(
      duration: kBottomOverlayAnimDuration,
      curve: kBottomOverlayAnimCurve,
      padding: EdgeInsets.only(
        bottom: bottomOverlayHeight(context, hasBar: playBarVisible(ref)),
      ),
      child: child,
    );
  }
}
