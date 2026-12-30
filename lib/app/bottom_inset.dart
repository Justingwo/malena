import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter/scheduler.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';

import '../services/settings_service.dart';
import '../state/audio.dart';

/// 底部悬浮层（播放条 + 导航栏）高度：实测，不估算。
///
/// 外层 Scaffold extendBody 后，内层各页延伸到悬浮层后面，
/// FAB 与列表末尾留白必须按悬浮层真实高度抬升/留白。
/// 此前用常量估算（导航栏 72 + 播放条 81 + 系统安全区），
/// 与实机不符（NavigationBar 内部 SafeArea、字体缩放、
/// 手势条/三键导航等都会让真实高度偏离估算），按钮和
/// 内容仍被压住。现改为给外层底部栏挂测量 RenderObject，
/// 每次布局后把实际高度写入 [measuredBottomOverlayHeightProvider]，
/// PlayBarAwareFab 与 BottomOverlaySpacer 监听实测值。
/// 播放条出现/消失时 AnimatedSize 逐帧改变底部栏高度，
/// 测量逐帧上报，FAB 与留白自然平滑跟随，无需再叠加动画。

/// 底部导航栏高度（组件自身尺寸，实测高度以布局结果为准）。
const double kBottomNavBarHeight = 72;

/// 播放条内容行高度。
const double kPlayBarContentHeight = 70;

/// 播放条底部进度条高度。
const double kPlayBarProgressHeight = 3;

/// 播放条与导航栏之间的下边距。
const double kPlayBarBottomMargin = 8;

/// 播放条总占用高度：70 + 3 + 8 = 81（仅首帧回退估算用）。
const double kPlayBarHeight =
    kPlayBarContentHeight + kPlayBarProgressHeight + kPlayBarBottomMargin;

/// 播放条出现/消失时 AnimatedSize 的动画时长与曲线。
/// FAB 与留白跟随实测高度逐帧变化，与播放条天然同步。
const Duration kBottomOverlayAnimDuration = Duration(milliseconds: 250);
const Curve kBottomOverlayAnimCurve = Curves.easeOutCubic;

/// 底部悬浮层实测高度。首帧测量完成前为 null，
/// 消费者用 [bottomOverlayFallbackHeight] 估算回退，
/// 测量一到（首帧布局后）即切换为真实值。
final measuredBottomOverlayHeightProvider =
    StateProvider<double?>((ref) => null);

/// 播放条当前是否显示（与 NowPlayingBar 的显示条件一致）。
/// 仅供首帧回退估算判断要不要算播放条高度。
bool playBarVisible(WidgetRef ref) {
  final hasItem = ref.watch(mediaItemProvider).valueOrNull != null;
  final hasSource = ref.watch(settingsServiceProvider.select(
    (value) => value.activeSource != null,
  ));
  return hasItem && hasSource;
}

/// 首帧未测量时的回退估算：导航栏 + 系统安全区 +（播放条）。
/// 只在实测值到达前短暂使用，之后全部以实测为准。
double bottomOverlayFallbackHeight(BuildContext context,
    {required bool hasBar}) {
  return kBottomNavBarHeight +
      MediaQuery.viewPaddingOf(context).bottom +
      (hasBar ? kPlayBarHeight : 0);
}

/// 当前应使用的底部悬浮层高度：优先实测，首帧回退估算。
double bottomOverlayHeight(BuildContext context, WidgetRef ref) {
  final measured = ref.watch(measuredBottomOverlayHeightProvider);
  if (measured != null) return measured;
  return bottomOverlayFallbackHeight(context, hasBar: playBarVisible(ref));
}

/// 包住外层底部栏（播放条 + 导航栏 Column），布局后实测
/// 其 RenderBox 高度并写入 provider。AnimatedSize 动画期间
/// 每帧布局都会上报，高度逐帧跟随。
class BottomOverlayMeasurer extends HookConsumerWidget {
  final Widget child;

  const BottomOverlayMeasurer({super.key, required this.child});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return _MeasureSize(
      onChange: (size) {
        final notifier =
            ref.read(measuredBottomOverlayHeightProvider.notifier);
        final current = notifier.state;
        if (current == null || (current - size.height).abs() > 0.5) {
          notifier.state = size.height;
        }
      },
      child: child,
    );
  }
}

class _MeasureSize extends SingleChildRenderObjectWidget {
  final ValueChanged<Size> onChange;

  const _MeasureSize({required this.onChange, required super.child});

  @override
  RenderObject createRenderObject(BuildContext context) =>
      _RenderMeasureSize(onChange);

  @override
  void updateRenderObject(
      BuildContext context, _RenderMeasureSize renderObject) {
    renderObject.onChange = onChange;
  }
}

class _RenderMeasureSize extends RenderProxyBox {
  ValueChanged<Size> onChange;
  Size? _lastSize;
  bool _reportScheduled = false;

  _RenderMeasureSize(this.onChange);

  @override
  void performLayout() {
    super.performLayout();
    if (_lastSize == size) return;
    _lastSize = size;
    if (_reportScheduled) return;
    _reportScheduled = true;
    // 布局期间不能改 provider 状态，推迟到帧后上报；
    // 动画逐帧布局时每帧都会排一次，高度逐帧跟随。
    SchedulerBinding.instance.addPostFrameCallback((_) {
      _reportScheduled = false;
      final reported = _lastSize;
      if (reported != null) onChange(reported);
    });
  }
}

/// 列表末尾留白：刚好把最后一项顶到悬浮层之上，再加一点小间距。
/// 高度取实测值，播放条出现/消失时随 AnimatedSize 逐帧跟随。
class BottomOverlaySpacer extends HookConsumerWidget {
  /// 悬浮层之上的额外间距。
  final double extra;

  const BottomOverlaySpacer({super.key, this.extra = 12});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return SizedBox(height: bottomOverlayHeight(context, ref) + extra);
  }
}
