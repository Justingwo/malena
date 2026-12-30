import 'dart:math';
import 'package:auto_route/auto_route.dart';
import 'package:fast_immutable_collections/fast_immutable_collections.dart';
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

  // 不 watch syncServiceProvider：drift watch 流在专辑表
  // 写入时自会发新数据；此前 watch 同步状态会让 RANDOM()
  // 分区在每次同步通知时整排洗牌，首页看起来很跳。
  return db.albumsList(sourceId, opt).watch();
}

@RoutePage()
class BrowsePage extends HookConsumerWidget {
  const BrowsePage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);
    final frequentAsync = ref.watch(albumsCategoryListProvider(const ListQuery(
      page: Pagination(limit: 20),
      sort: SortBy(column: 'frequent_rank'),
      filters: IListConst([FilterWith.isNull(column: 'frequent_rank', invert: true)]),
    )));
    final recentAsync = ref.watch(albumsCategoryListProvider(const ListQuery(
      page: Pagination(limit: 20),
      sort: SortBy(column: 'recent_rank'),
      filters: IListConst([FilterWith.isNull(column: 'recent_rank', invert: true)]),
    )));
    final starredAsync = ref.watch(albumsCategoryListProvider(const ListQuery(
      page: Pagination(limit: 20),
      sort: SortBy(column: 'starred'),
      filters: IListConst([FilterWith.isNull(column: 'starred', invert: true)]),
    )));
    final randomAsync = ref.watch(albumsCategoryListProvider(const ListQuery(
      page: Pagination(limit: 20),
      sort: SortBy(column: 'RANDOM()'),
    )));
    final frequent = frequentAsync.valueOrNull ?? [];
    final recent = recentAsync.valueOrNull ?? [];
    final starred = starredAsync.valueOrNull ?? [];
    final random = randomAsync.valueOrNull ?? [];
    final allEmpty =
        frequent.isEmpty && recent.isEmpty && starred.isEmpty && random.isEmpty;
    final loading = frequentAsync.isLoading ||
        recentAsync.isLoading ||
        starredAsync.isLoading ||
        randomAsync.isLoading;
    // watch 同步状态只为显示加载态；state 在同步开始/结束时更新。
    ref.watch(syncServiceProvider);
    final syncing = ref.read(syncServiceProvider.notifier).isSyncing;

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
      // 首页此前没有下拉刷新、没有加载/空状态：首次登录同步中
      // 四个分区全空被隐藏，整页一片空白，用户只能去别页下拉。
      body: RefreshIndicator(
        onRefresh: () =>
            ref.read(syncServiceProvider.notifier).syncAll(),
        child: CustomScrollView(
          physics: const AlwaysScrollableScrollPhysics(),
          slivers: [
            if (allEmpty)
              SliverFillRemaining(
                hasScrollBody: false,
                child: Center(
                  child: (loading || syncing)
                      ? const CircularProgressIndicator()
                      : Icon(
                          Icons.library_music_outlined,
                          size: 48,
                          color: Theme.of(context)
                              .colorScheme
                              .onSurfaceVariant,
                        ),
                ),
              )
            else ...[
              _AlbumCategory(
                title: l.resourcesSortByFrequentlyPlayed,
                icon: Icons.local_fire_department_rounded,
                items: frequent,
              ),
              _AlbumCategory(
                title: l.resourcesSortByRecentlyPlayed,
                icon: Icons.history_rounded,
                items: recent,
              ),
              _AlbumCategory(
                title: l.resourcesFilterStarred,
                icon: Icons.favorite_rounded,
                items: starred,
              ),
              _AlbumCategory(
                title: l.resourcesSortByRandom,
                icon: Icons.casino_rounded,
                items: random,
              ),
              const SliverToBoxAdapter(child: FabPadding()),
            ],
          ],
        ),
      ),
    );
  }
}

class _AlbumCategory extends HookConsumerWidget {
  final String title;
  final IconData icon;
  final List<Album> items;

  const _AlbumCategory({
    required this.title,
    required this.icon,
    required this.items,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return _Category(
      title: title,
      icon: icon,
      height: 198,
      itemWidth: 140,
      items: items
          .map(
            (album) => AlbumCard(
              album: album,
              onTap: () => context.pushRoute(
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
  final IconData icon;
  final List<Widget> items;
  final double height;
  final double itemWidth;

  const _Category({
    required this.title,
    required this.icon,
    required this.items,
    required this.height,
    required this.itemWidth,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    if (items.isEmpty) return const SliverToBoxAdapter();
    final theme = Theme.of(context);

    return MultiSliver(
      children: [
        SliverToBoxAdapter(
          child: Padding(
            // 标题与卡片左缘对齐（同为 16），上方留白大于下方，
            // 分区之间呼吸感一致；此前上下各 12、标题 22 号字，
            // 标题比内容还抢眼且分区粘连。
            padding: const EdgeInsets.fromLTRB(16, 20, 16, 10),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.center,
              children: [
                Icon(
                  icon,
                  size: 20,
                  color: theme.colorScheme.onSurfaceVariant,
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: Text(
                    title,
                    style: theme.textTheme.titleMedium?.copyWith(
                      fontWeight: FontWeight.bold,
                    ),
                  ),
                ),
              ],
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
              separatorBuilder: (context, index) => const SizedBox(width: 12),
            ),
          ),
        ),
      ],
    );
  }
}