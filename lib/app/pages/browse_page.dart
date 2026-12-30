import 'dart:async';
import 'dart:math';
import 'package:auto_route/auto_route.dart';
import 'package:fast_immutable_collections/fast_immutable_collections.dart';
import 'package:flutter/material.dart';
import 'package:flutter_hooks/flutter_hooks.dart';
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
import '../now_playing_bar.dart';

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

// 「随心听」轮播数据：歌曲/专辑混合随机，各取几张。
// 手写 StreamProvider 避免改注解重新生成 .g.dart。
final _carouselSongsProvider = StreamProvider<List<Song>>((ref) {
  final db = ref.watch(databaseProvider);
  final sourceId = ref.watch(sourceIdProvider);
  return db
      .songsList(
        sourceId,
        const ListQuery(
          page: Pagination(limit: 4),
          sort: SortBy(column: 'RANDOM()'),
        ),
      )
      .watch();
});

// 首页「播放最多 / 最近播放 / 已收藏」单曲分区。
// 播放排名在专辑表，frequent/recent 经专辑排名关联取单曲；
// 已收藏直接按歌曲 starred 时间倒序。
final _songsCategoryProvider =
    StreamProvider.family<List<Song>, String>((ref, kind) {
  final db = ref.watch(databaseProvider);
  final sourceId = ref.watch(sourceIdProvider);
  return switch (kind) {
    'frequent' =>
      db.songsByAlbumRank(sourceId, rankColumn: 'frequent_rank'),
    'recent' => db.songsByAlbumRank(sourceId, rankColumn: 'recent_rank'),
    _ => db
        .songsList(
          sourceId,
          const ListQuery(
            page: Pagination(limit: 20),
            sort: SortBy(column: 'starred', dir: SortDirection.desc),
            filters: IListConst(
                [FilterWith.isNull(column: 'starred', invert: true)]),
          ),
        )
        .watch(),
  };
});

final _carouselAlbumsProvider = StreamProvider<List<Album>>((ref) {
  final db = ref.watch(databaseProvider);
  final sourceId = ref.watch(sourceIdProvider);
  return db
      .albumsList(
        sourceId,
        const ListQuery(
          page: Pagination(limit: 4),
          sort: SortBy(column: 'RANDOM()'),
        ),
      )
      .watch();
});


@RoutePage()
class BrowsePage extends HookConsumerWidget {
  const BrowsePage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);
    final frequentAsync = ref.watch(_songsCategoryProvider('frequent'));
    final recentAsync = ref.watch(_songsCategoryProvider('recent'));
    final starredAsync = ref.watch(_songsCategoryProvider('starred'));
    final carouselSongs = ref.watch(_carouselSongsProvider).valueOrNull ?? [];
    final carouselAlbums =
        ref.watch(_carouselAlbumsProvider).valueOrNull ?? [];
    final frequent = frequentAsync.valueOrNull ?? [];
    final recent = recentAsync.valueOrNull ?? [];
    final starred = starredAsync.valueOrNull ?? [];
    final allEmpty = frequent.isEmpty &&
        recent.isEmpty &&
        starred.isEmpty &&
        carouselSongs.isEmpty &&
        carouselAlbums.isEmpty;
    final loading = frequentAsync.isLoading ||
        recentAsync.isLoading ||
        starredAsync.isLoading;
    // watch 同步状态只为显示加载态；state 在同步开始/结束时更新。
    ref.watch(syncServiceProvider);
    final syncing = ref.read(syncServiceProvider.notifier).isSyncing;

    return Scaffold(
      appBar: AppBar(
        title: Text(l.navigationTabsHome),
      ),
      floatingActionButton: PlayBarAwareFab(
        child: RadioPlayFab(
        onPressed: () {
          ref.read(audioControlProvider).playRadio(
                context: QueueContextType.library,
                getSongs: (query) => ref.read(databaseProvider).songsList(ref.read(sourceIdProvider), query).get(),
              );
        },
        ),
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
              _ShuffleCarousel(
                songs: carouselSongs,
                albums: carouselAlbums,
              ),
              _SongCategory(
                title: l.resourcesSortByFrequentlyPlayed,
                icon: Icons.local_fire_department_rounded,
                contextId: 'home-frequent',
                items: frequent,
              ),
              _SongCategory(
                title: l.resourcesSortByRecentlyPlayed,
                icon: Icons.history_rounded,
                contextId: 'home-recent',
                items: recent,
              ),
              _SongCategory(
                title: l.resourcesFilterStarred,
                icon: Icons.favorite_rounded,
                contextId: 'home-starred',
                items: starred,
              ),
              const SliverToBoxAdapter(child: FabPadding()),
            ],
          ],
        ),
      ),
    );
  }
}

class _SongCategory extends HookConsumerWidget {
  final String title;
  final IconData icon;
  final String contextId;
  final List<Song> items;

  const _SongCategory({
    required this.title,
    required this.icon,
    required this.contextId,
    required this.items,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return _Category(
      title: title,
      icon: icon,
      height: 198,
      itemWidth: 140,
      items: [
        for (var i = 0; i < items.length; i++)
          SongCard(
            song: items[i],
            // 以本分区列表为队列上下文，从点击的单曲开始播放。
            onTap: () => ref.read(audioControlProvider).playSongs(
                  context: QueueContextType.library,
                  contextId: contextId,
                  query: const ListQuery(),
                  getSongs: (_) async => items,
                  startIndex: i,
                ),
          ),
      ],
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
class _CarouselItem {
  final Song? song;
  final Album? album;

  const _CarouselItem.song(this.song) : album = null;
  const _CarouselItem.album(this.album) : song = null;

  String get title => song?.title ?? album?.name ?? '';
  String get subtitle =>
      song?.artist ?? album?.albumArtist ?? '';
}

/// 首页顶部「随心听」轮播：歌曲/专辑混合随机大图，
/// 自动轮播、可手动滑动、带指示点，点击播放歌曲或进详情。
class _ShuffleCarousel extends HookConsumerWidget {
  final List<Song> songs;
  final List<Album> albums;

  const _ShuffleCarousel({
    required this.songs,
    required this.albums,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final theme = Theme.of(context);
    final sourceId = ref.watch(sourceIdProvider);

    // RANDOM() 的 watch 流在同步写库时会反复发新结果，
    // 直接用会让轮播在同步期间不停换图。冻结首批非空结果，
    // 换账号（sourceId 变）才重新取；重启应用自然换一批。
    final frozen = useRef<List<_CarouselItem>>([]);
    final frozenSource = useRef<int?>(null);
    final incoming = <_CarouselItem>[
      ...songs.map(_CarouselItem.song),
      ...albums.map(_CarouselItem.album),
    ];
    if (incoming.isNotEmpty &&
        (frozen.value.isEmpty || frozenSource.value != sourceId)) {
      frozen.value = incoming..shuffle(Random());
      frozenSource.value = sourceId;
    }
    final items = frozen.value;

    final controller = usePageController();
    final page = useState(0);

    // 自动轮播：7 秒一张，手动滑动后 onPageChanged 更新 page，
    // effect 以 page 为依赖重启计时，不会刚滑完就被自动翻走。
    useEffect(
      () {
        if (items.length < 2) return null;
        final timer = Timer(const Duration(seconds: 7), () {
          if (!controller.hasClients) return;
          final next = (page.value + 1) % items.length;
          controller.animateToPage(
            next,
            duration: const Duration(milliseconds: 450),
            curve: Curves.easeInOut,
          );
        });
        return timer.cancel;
      },
      [page.value, items.length],
    );

    if (items.isEmpty) return const SliverToBoxAdapter();

    return MultiSliver(
      children: [
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsets.fromLTRB(16, 20, 16, 10),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.center,
              children: [
                Icon(
                  Icons.casino_rounded,
                  size: 20,
                  color: theme.colorScheme.onSurfaceVariant,
                ),
                const SizedBox(width: 8),
                Text(
                  '随心听',
                  style: theme.textTheme.titleMedium?.copyWith(
                    fontWeight: FontWeight.bold,
                  ),
                ),
              ],
            ),
          ),
        ),
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: ClipRRect(
              borderRadius: BorderRadius.circular(20),
              child: SizedBox(
                height: 200,
                child: PageView.builder(
                  controller: controller,
                  itemCount: items.length,
                  onPageChanged: (index) => page.value = index,
                  itemBuilder: (context, index) =>
                      _CarouselCard(item: items[index]),
                ),
              ),
            ),
          ),
        ),
        if (items.length > 1)
          SliverToBoxAdapter(
            child: Padding(
              padding: const EdgeInsets.only(top: 10),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  for (var i = 0; i < items.length; i++)
                    AnimatedContainer(
                      duration: const Duration(milliseconds: 250),
                      margin: const EdgeInsets.symmetric(horizontal: 3),
                      width: i == page.value ? 18 : 6,
                      height: 6,
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(3),
                        color: i == page.value
                            ? theme.colorScheme.primary
                            : theme.colorScheme.onSurfaceVariant
                                .withValues(alpha: 0.35),
                      ),
                    ),
                ],
              ),
            ),
          ),
      ],
    );
  }
}

class _CarouselCard extends HookConsumerWidget {
  final _CarouselItem item;

  const _CarouselCard({required this.item});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);
    final cache = ref.watch(cacheServiceProvider);

    final String typeLabel;
    final IconData typeIcon;
    Widget image;
    if (item.song != null) {
      typeLabel = l.resourcesSongName(1);
      typeIcon = Icons.music_note_rounded;
      final albumId = item.song!.albumId;
      final album = albumId == null
          ? null
          : ref.watch(albumProvider(albumId)).valueOrNull;
      image = album != null
          ? UriCacheInfoImage(
              cache: cache.albumArt(album, thumbnail: false),
              fit: BoxFit.cover,
              width: double.infinity,
              height: double.infinity,
            )
          : const PlaceholderImage(
              fit: BoxFit.cover,
              width: double.infinity,
              height: double.infinity,
            );
    } else {
      typeLabel = l.resourcesAlbumName(1);
      typeIcon = Icons.album_rounded;
      image = UriCacheInfoImage(
        cache: cache.albumArt(item.album!, thumbnail: false),
        fit: BoxFit.cover,
        width: double.infinity,
        height: double.infinity,
      );
    }

    return GestureDetector(
      onTap: () {
        if (item.song != null) {
          final song = item.song!;
          ref.read(audioControlProvider).playSongs(
                context: QueueContextType.song,
                contextId: song.id,
                query: const ListQuery(),
                getSongs: (_) async => [song],
                startIndex: 0,
              );
        } else if (item.album != null) {
          context.pushRoute(AlbumSongsRoute(id: item.album!.id));
        }
      },
      child: Stack(
        fit: StackFit.expand,
        children: [
          image,
          const DecoratedBox(
            decoration: BoxDecoration(
              gradient: LinearGradient(
                begin: Alignment.topCenter,
                end: Alignment.bottomCenter,
                colors: [Colors.transparent, Colors.black54],
                stops: [0.45, 1.0],
              ),
            ),
          ),
          Positioned(
            left: 16,
            right: 16,
            bottom: 14,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                Row(
                  children: [
                    Icon(typeIcon, size: 14, color: Colors.white70),
                    const SizedBox(width: 4),
                    Text(
                      typeLabel,
                      style: const TextStyle(
                        color: Colors.white70,
                        fontSize: 12,
                        fontWeight: FontWeight.w600,
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 2),
                Text(
                  item.title,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    color: Colors.white,
                    fontSize: 20,
                    fontWeight: FontWeight.bold,
                  ),
                ),
                if (item.subtitle.isNotEmpty)
                  Text(
                    item.subtitle,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                      color: Colors.white70,
                      fontSize: 13,
                    ),
                  ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
