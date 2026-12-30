import 'package:flutter/material.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';

import '../services/settings_service.dart';
import '../state/audio.dart';

/// 底部悬浮层（播放条 + 导航栏）的实际占用高度，单一数据源。
///
/// 外层 Scaffold extendBody 后，内层各页延伸到悬浮层后面，
/// FAB 与列表末尾留白都必须按这里的实际值抬升/留白。
/// 此前各处写死 153/168，漏算了 NavigationBar 内部 SafeArea
/// 的系统底部安全区（手势条/三键导航），所以按钮和列表末尾
/// 仍被压在播放条下面一截。

/// 底部导航栏高度（不含系统安全区，见 [bottomOverlayHeight]）。
const double kBottomNavBarHeight = 72;

/// 播放条内容行高度。
const double kPlayBarContentHeight = 70;

/// 播放条底部进度条高度。
const double kPlayBarProgressHeight = 3;

/// 播放条与导航栏之间的下边距。
const double kPlayBarBottomMargin = 8;

/// 播放条总占用高度：70 + 3 + 8 = 81。
const double kPlayBarHeight =
    kPlayBarContentHeight + kPlayBarProgressHeight + kPlayBarBottomMargin;

/// 播放条当前是否显示（与 NowPlayingBar 的显示条件一致）。
bool playBarVisible(WidgetRef ref) {
  final hasItem = ref.watch(mediaItemProvider).valueOrNull != null;
  final hasSource = ref.watch(settingsServiceProvider.select(
    (value) => value.activeSource != null,
  ));
  return hasItem && hasSource;
}

/// 底部悬浮层总高度：导航栏 + 系统底部安全区 +（播放条）。
///
/// 安全区用 viewPadding 而非 padding：Scaffold 的 removePadding
/// 只改 padding，viewPadding 始终是系统原始值，内层页面里也准。
double bottomOverlayHeight(BuildContext context, {required bool hasBar}) {
  return kBottomNavBarHeight +
      MediaQuery.viewPaddingOf(context).bottom +
      (hasBar ? kPlayBarHeight : 0);
}

/// 播放条出现/消失时，悬浮层高度变化的动画时长与曲线。
/// 播放条本身、FAB 抬升、列表留白共用，保证三者同步平滑，
/// 不会一个跳、一个滞后。播放条只在点击播放后才出现，
/// 所以无播放条时只算导航栏+安全区，出现后才加上播放条。
const Duration kBottomOverlayAnimDuration = Duration(milliseconds: 250);
const Curve kBottomOverlayAnimCurve = Curves.easeOutCubic;

/// 列表末尾留白：刚好把最后一项顶到悬浮层之上，再加一点小间距。
/// 监听 mediaItem/账号状态（playBarVisible），播放条出现/消失时
/// 高度随之动画变化，四页与详情页统一走这里。
class BottomOverlaySpacer extends HookConsumerWidget {
  /// 悬浮层之上的额外间距。
  final double extra;

  const BottomOverlaySpacer({super.key, this.extra = 12});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final height =
        bottomOverlayHeight(context, hasBar: playBarVisible(ref)) + extra;
    return TweenAnimationBuilder<double>(
      tween: Tween<double>(end: height),
      duration: kBottomOverlayAnimDuration,
      curve: kBottomOverlayAnimCurve,
      builder: (context, value, child) => SizedBox(height: value),
    );
  }
}
