import 'package:flutter/material.dart';
import 'package:flutter_hooks/flutter_hooks.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';

import '../../services/lyrics_service.dart';
import '../../state/audio.dart';

/// 全屏歌词：同步歌词当前行高亮并自动滚动到屏幕中部；
/// 纯文本歌词静态展示；无歌词占位。切歌自动换词。
class LyricsPage extends HookConsumerWidget {
  const LyricsPage({super.key});

  static const _itemHeight = 60.0;
  static const _spacer = 280.0;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final theme = Theme.of(context);
    final song = ref.watch(mediaItemSongProvider).valueOrNull;
    final lyricsAsync = ref.watch(lyricsProvider);
    final position = ref.watch(positionProvider);
    final scrollController = useScrollController();

    final lyrics = lyricsAsync.valueOrNull;
    var currentIndex = -1;
    if (lyrics != null && lyrics.synced) {
      for (var i = 0; i < lyrics.lines.length; i++) {
        final t = lyrics.lines[i].time;
        if (t != null && t.inSeconds <= position) currentIndex = i;
      }
    }

    useEffect(() {
      if (currentIndex < 0 || !scrollController.hasClients) return null;
      final viewport = scrollController.position.viewportDimension;
      // 顶部留白 _spacer，当前行滚到视口中部。
      final target =
          _spacer + currentIndex * _itemHeight + _itemHeight / 2 - viewport / 2;
      scrollController.animateTo(
        target.clamp(0, scrollController.position.maxScrollExtent),
        duration: const Duration(milliseconds: 450),
        curve: Curves.easeOutCubic,
      );
      return null;
    }, [currentIndex]);

    return Scaffold(
      appBar: AppBar(
        title: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(song?.title ?? '歌词',
                maxLines: 1, overflow: TextOverflow.ellipsis),
            if (song?.artist != null)
              Text(
                song!.artist!,
                style: theme.textTheme.labelMedium?.copyWith(
                  color: theme.colorScheme.onSurfaceVariant,
                ),
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
              ),
          ],
        ),
      ),
      body: lyricsAsync.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (_, __) => const _Empty(),
        data: (lyrics) {
          if (lyrics == null || lyrics.lines.isEmpty) return const _Empty();
          return ListView.builder(
            controller: scrollController,
            padding: const EdgeInsets.symmetric(
                horizontal: 28, vertical: _spacer),
            itemExtent: _itemHeight,
            itemCount: lyrics.lines.length,
            itemBuilder: (context, i) {
              final current = i == currentIndex;
              return Center(
                child: Text(
                  lyrics.lines[i].text,
                  textAlign: TextAlign.center,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: theme.textTheme.titleLarge?.copyWith(
                    fontSize: current ? 24 : 20,
                    fontWeight: current ? FontWeight.bold : FontWeight.w500,
                    color: current
                        ? theme.colorScheme.onSurface
                        : theme.colorScheme.onSurfaceVariant
                            .withOpacity(0.55),
                    height: 1.3,
                  ),
                ),
              );
            },
          );
        },
      ),
    );
  }
}

class _Empty extends StatelessWidget {
  const _Empty();

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(Icons.mic_none_rounded,
              size: 56, color: theme.colorScheme.onSurfaceVariant),
          const SizedBox(height: 12),
          Text('暂无歌词',
              style: theme.textTheme.titleMedium?.copyWith(
                color: theme.colorScheme.onSurfaceVariant,
              )),
          const SizedBox(height: 4),
          Text('可在设置里切换歌词源',
              style: theme.textTheme.bodySmall?.copyWith(
                color: theme.colorScheme.onSurfaceVariant,
              )),
        ],
      ),
    );
  }
}
