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

  try {
    ref.watch(syncServiceProvider);
  } catch (_) {}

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
          // ✨ 1. 移除了 iconColor 属性，只保留纯粹的 Icon 样式
          _AlbumCategory(
            title: l.resourcesSortByFrequentlyPlayed, 
            icon: Icons.local_fire_department_rounded, 
            items: frequent ?? [],
          ),
          _AlbumCategory(
            title: l.resourcesSortByRecentlyPlayed, 
            icon: Icons.history_rounded, 
            items: recent ?? [],
          ),
          _AlbumCategory(
            title: l.resourcesFilterStarred, 
            icon: Icons.star_rounded, 
            items: starred ?? [],
          ),
          _AlbumCategory(
            title: l.resourcesSortByRandom, 
            icon: Icons.casino_rounded, 
            items: random ?? [],
          ),
          const SliverToBoxAdapter(child: FabPadding()),
        ],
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
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.center,
              children: [
                Icon(
                  icon,
                  size: 22,
                  color: theme.colorScheme.onSurfaceVariant, 
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: Text(
                    title,
                    style: theme.textTheme.titleLarge?.copyWith(
                          fontWeight: FontWeight.bold,
                          letterSpacing: 0.3,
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
              separatorBuilder: (context, index) => const SizedBox(width: 8),
            ),
          ),
        ),
      ],
    );
  }
}