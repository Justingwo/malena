import 'dart:math';
import 'package:auto_route/auto_route.dart';
import 'package:fast_immutable_collections/fast_immutable_collections.dart';
import 'package:auto_route/auto_route.dart';
import 'package:flutter/material.dart';
import 'package:subtracks/l10n/app_localizations.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';
import 'package:sliver_tools/sliver_tools.dart';

import '../../database/database.dart';
import '../../models/music.dart';
import '../../models/query.dart';
import '../../models/support.dart';
import '../../services/audio_service.dart';
import '../../services/cache_service.dart';
import '../../state/music.dart';
import '../../state/settings.dart';
import '../../services/sync_service.dart';
import '../app_router.dart';
import '../buttons.dart';
import '../images.dart';
import '../items.dart';

part 'browse_page.g.dart';

@riverpod
Stream<List<Album>> albumsCategoryList(
  AlbumsCategoryListRef ref,
  ListQuery opt,
) {
  final db = ref.watch(databaseProvider);
  final sourceId = ref.watch(sourceIdProvider);

  // ✨ 核心机制：主动监听后台音乐元数据的同步状态
  // 假定你的 syncServiceProvider 内部管理着同步状态（例如布尔值 isSyncing，或者某种状态枚举）
  // 只要同步一结束，状态发生跳变，就会自动引爆这个 watch，从而迫使下面的数据库重新全量查询！
  try {
    final syncState = ref.watch(syncServiceProvider);
    // 💡 提示：如果你的 syncServiceProvider 返回的是 AsyncValue，可以 select 它的内部属性
    // 例如：ref.watch(syncServiceProvider.select((s) => s.isSyncing));
  } catch (_) {
    // 容错处理：防止部分老旧测试分支里找不到 syncServiceProvider 导致页面崩溃
  }

  return db.albumsList(sourceId, opt).watch();
}

@RoutePage()
class BrowsePage extends HookConsumerWidget {
  const BrowsePage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);
    final frequent = ref.watch(albumsCategoryListProvider(const ListQuery(
      page: Pagination(limit: 20),
      sort: SortBy(column: 'frequent_rank'),
      filters: IListConst([FilterWith.isNull(column: 'frequent_rank', invert: true)]),
    ))).valueOrNull;
    final recent = ref.watch(albumsCategoryListProvider(const ListQuery(
      page: Pagination(limit: 20),
      sort: SortBy(column: 'recent_rank'),
      filters: IListConst([FilterWith.isNull(column: 'recent_rank', invert: true)]),
    ))).valueOrNull;
    final starred = ref.watch(albumsCategoryListProvider(const ListQuery(
      page: Pagination(limit: 20),
      sort: SortBy(column: 'starred'),
      filters: IListConst([FilterWith.isNull(column: 'starred', invert: true)]),
    ))).valueOrNull;
    final random = ref.watch(albumsCategoryListProvider(const ListQuery(
      page: Pagination(limit: 20),
      sort: SortBy(column: 'RANDOM()'),
    ))).valueOrNull;

    return Scaffold(
      appBar: AppBar(
        title: Text(l.navigationTabsHome),
        forceMaterialTransparency: true,
      ),
      floatingActionButton: RadioPlayFab(
        onPressed: () {
          ref.read(audioControlProvider).playRadio(
                context: QueueContextType.library,
                getSongs: (query) => ref.read(databaseProvider).songsList(ref.read(sourceIdProvider), query).get(),
              );
        },
      ),
      body: CustomScrollView(
        slivers: [
          _AlbumCategory(title: l.resourcesSortByFrequentlyPlayed, items: frequent ?? []),
          _AlbumCategory(title: l.resourcesSortByRecentlyPlayed, items: recent ?? []),
          _AlbumCategory(title: l.resourcesFilterStarred, items: starred ?? []),
          _AlbumCategory(title: l.resourcesSortByRandom, items: random ?? []),
          const SliverToBoxAdapter(child: FabPadding()),
        ],
      ),
    );
  }
}

class _AlbumCategory extends HookConsumerWidget {
  final String title;
  final List<Album> items;

  const _AlbumCategory({
    required this.title,
    required this.items,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return _Category(
      title: title,
      height: 190,
      itemWidth: 140,
      items: items
          .map(
            (album) => AlbumCard(
              album: album,
              onTap: () => context.navigateTo(
                AlbumSongsRoute(
                  id: album.id,
                ),
              ),
            ),
          )
          .toList(),
    );
  }
}

class _Category extends HookConsumerWidget {
  final String title;
  final List<Widget> items;
  final double height;
  final double itemWidth;

  const _Category({
    required this.title,
    required this.items,
    required this.height,
    required this.itemWidth,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return MultiSliver(
      children: [
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 16),
            child: Text(
              title,
              style: Theme.of(context).textTheme.headlineMedium,
            ),
          ),
        ),
        SliverToBoxAdapter(
          child: SizedBox(
            height: height,
            child: ListView.separated(
              padding: const EdgeInsets.symmetric(horizontal: 16),
              scrollDirection: Axis.horizontal,
              itemCount: items.length,
              itemBuilder: (context, index) => SizedBox(
                width: itemWidth,
                child: items[index],
              ),
              separatorBuilder: (context, index) => const SizedBox(width: 8),
            ),
          ),
        ),
      ],
    );
  }
}
