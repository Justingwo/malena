import 'dart:math';
import 'package:auto_route/auto_route.dart';
import 'package:fast_immutable_collections/fast_immutable_collections.dart';
import 'package:auto_route/auto_route.dart';
import 'package:flutter/material.dart';
import 'package:subtracks/l10n/app_localizations.dart';
import 'package:flutter_hooks/flutter_hooks.dart';
import 'package:flutter_keyboard_visibility/flutter_keyboard_visibility.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../../database/database.dart';
import '../../models/music.dart';
import '../../models/query.dart';
import '../../models/support.dart';
import '../../services/audio_service.dart';
import '../../state/music.dart';
import '../../state/settings.dart';
import '../app_router.dart';
import '../images.dart';
import '../items.dart';
import 'songs_page.dart';
import '../../utils/genre_utils.dart';

part 'search_page.g.dart';

@riverpod
class SearchQuery extends _$SearchQuery {
  @override
  String? build() {
    return null;
  }

  void setQuery(String query) {
    state = query;
  }
}

@riverpod
FutureOr<SearchResults> searchResult(SearchResultRef ref) async {
  final query = ref.watch(searchQueryProvider);
  final db = ref.watch(databaseProvider);
  final sourceId = ref.watch(sourceIdProvider);

  final ftsQuery = '(source_id : $sourceId) AND (- source_id : "$query"*)';

  final songRowIds = await db.searchSongs(ftsQuery, 5, 0).get();
  final songs = await db.songsInRowIds(songRowIds).get();
  final albumRowIds = await db.searchAlbums(ftsQuery, 5, 0).get();
  final albums = await db.albumsInRowIds(albumRowIds).get();
  final artistRowIds = await db.searchArtists(ftsQuery, 5, 0).get();
  final artists = await db.artistsInRowIds(artistRowIds).get();

  return SearchResults(
    songs: songs.lock,
    albums: albums.lock,
    artists: artists.lock,
  );
}

@RoutePage()
class SearchPage extends HookConsumerWidget {
  const SearchPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final results = ref.watch(searchResultProvider).valueOrNull;
    final genres = ref.watch(albumGenresProvider(const Pagination(limit: 200))).valueOrNull;
    final query = ref.watch(searchQueryProvider);
    final isSearching = query != null && query.isNotEmpty;
    final l = AppLocalizations.of(context);

    return KeyboardDismissOnTap(
      dismissOnCapturedTaps: true,
      child: Scaffold(
        appBar: AppBar(
          title: Text(l.navigationTabsSearch),
        ),
        body: Column(
          children: [
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 8),
              child: _SearchBar(),
            ),
            Expanded(
              child: CustomScrollView(
                slivers: [
                  if (!isSearching && genres != null && genres.isNotEmpty)
                    SliverToBoxAdapter(child: _GenresSection(genres: genres.toList())),
                  if (results != null && results.songs.isNotEmpty)
                    _SongsSection(songs: results.songs),
                  if (results != null && results.albums.isNotEmpty)
                    _AlbumsSection(albums: results.albums),
                  if (results != null && results.artists.isNotEmpty)
                    _ArtistsSection(artists: results.artists),
                  // 底部留白把最后一排流派/结果顶到悬浮播放条+导航栏
                  // 之上完整可见可点（此前流派区被挡且滑不上去）。
                  const SliverToBoxAdapter(child: FabPadding())
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _SearchBar extends HookConsumerWidget {
  const _SearchBar();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final controller = useTextEditingController(text: '');
    final theme = Theme.of(context);
    final l = AppLocalizations.of(context);

    return SizedBox(
      height: 48,
      child: TextFormField(
        controller: controller,
        style: theme.textTheme.bodyMedium, 
        decoration: InputDecoration(
          hintText: l.searchInputPlaceholder,
          hintStyle: theme.textTheme.bodyMedium?.copyWith(
            color: theme.colorScheme.onSurfaceVariant,
          ),
          filled: true,
          fillColor: theme.colorScheme.surfaceContainerHigh,
          contentPadding: const EdgeInsets.symmetric(horizontal: 16),
          border: OutlineInputBorder(
            borderRadius: BorderRadius.circular(24),
            borderSide: BorderSide.none,
          ),
          enabledBorder: OutlineInputBorder(
            borderRadius: BorderRadius.circular(24),
            borderSide: BorderSide.none,
          ),
          focusedBorder: OutlineInputBorder(
            borderRadius: BorderRadius.circular(24),
            borderSide: BorderSide.none,
          ),
        ),
        onChanged: (value) {
          ref.read(searchQueryProvider.notifier).setQuery(value);
        },
      ),
    );
  }
}

class _SectionHeader extends HookConsumerWidget {
  final String title;

  const _SectionHeader({required this.title});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final theme = Theme.of(context).textTheme;

    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
      child: Text(title, style: theme.headlineMedium),
    );
  }
}

class _Section extends HookConsumerWidget {
  final String title;
  final Iterable<Widget> children;

  const _Section({
    required this.title,
    required this.children,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return SliverList(
      // 由于取消了反向滚动，这里需要把 Title 放在 children 的前面，并去掉 .reversed
      delegate: SliverChildListDelegate([
        _SectionHeader(title: title),
        ...children,
        const SizedBox(height: 16),
      ]),
    );
  }
}

class _SongsSection extends HookConsumerWidget {
  final IList<Song>? songs;

  const _SongsSection({required this.songs});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);

    return _Section(
      title: l.resourcesSongName(100),
      children: (songs ?? <Song>[]).map(
        (song) => QueueContext(
          type: QueueContextType.album,
          id: song.albumId!,
          child: SongListTile(
            song: song,
            image: true,
            onTap: () async {
              const query = ListQuery(
                sort: SortBy(column: 'disc, track'),
              );
              final albumSongs = await ref.read(
                albumSongsListProvider(song.albumId!, query).future,
              );

              ref.read(audioControlProvider).playSongs(
                    context: QueueContextType.album,
                    contextId: song.albumId!,
                    shuffle: true,
                    startIndex: albumSongs.indexOf(song),
                    query: query,
                    getSongs: (query) => ref.read(
                        albumSongsListProvider(song.albumId!, query).future),
                  );
            },
          ),
        ),
      ),
    );
  }
}

class _AlbumsSection extends HookConsumerWidget {
  final IList<Album>? albums;

  const _AlbumsSection({required this.albums});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);

    final list = (albums ?? <Album>[]).toList();
    return _Section(
      title: l.resourcesAlbumName(100),
      children: [
        if (list.isNotEmpty)
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: GridView.builder(
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              gridDelegate:
                  const SliverGridDelegateWithMaxCrossAxisExtent(
                maxCrossAxisExtent: 200,
                mainAxisSpacing: 12,
                crossAxisSpacing: 12,
                childAspectRatio: 0.76,
              ),
              itemCount: list.length,
              itemBuilder: (context, i) => AlbumCard(
                album: list[i],
                onTap: () =>
                    context.pushRoute(AlbumSongsRoute(id: list[i].id)),
              ),
            ),
          ),
      ],
    );
  }
}

class _ArtistsSection extends HookConsumerWidget {
  final IList<Artist>? artists;

  const _ArtistsSection({required this.artists});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);

    return _Section(
      title: l.resourcesArtistName(100),
      children: (artists ?? <Artist>[]).map(
        (artist) => ArtistListTile(
          artist: artist,
          onTap: () => context.pushRoute(ArtistRoute(id: artist.id)),
        ),
      ),
    );
  }
}

class _GenresSection extends HookConsumerWidget {
  final List<String> genres;

  const _GenresSection({required this.genres});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);
    final theme = Theme.of(context);

    // 只显示白名单流派（摇滚/古典/流行/新世纪/民谣/歌剧/迪斯科/
    // 舞曲/蓝调/原声带/动漫/电影），其余不予显示；同义写法
    // （如 Soundtrack 与 BGM、Classical 与 古典）合并为一张卡，
    // 匹配不论大小写。按白名单顺序排列。
    final grouped = <String, List<String>>{};
    for (final genre in genres) {
      final key = GenreUtils.whitelistKey(genre);
      if (key != null) grouped.putIfAbsent(key, () => []).add(genre);
    }
    final uniqueGenres = [
      for (final key in GenreUtils.whitelistKeys)
        if (grouped.containsKey(key)) grouped[key]!,
    ];

    if (uniqueGenres.isEmpty) return const SizedBox.shrink();

    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 8),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(l.resourcesFilterGenre, style: theme.textTheme.titleMedium),
          const SizedBox(height: 12),
          GridView.builder(
            padding: EdgeInsets.zero,
            shrinkWrap: true,
            physics: const NeverScrollableScrollPhysics(),
            gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
              crossAxisCount: 2,
              mainAxisSpacing: 12,
              crossAxisSpacing: 12,
              mainAxisExtent: 92,
            ),
            itemCount: uniqueGenres.length,
            itemBuilder: (context, index) =>
                _GenreCard(genres: uniqueGenres[index]),
          ),
        ],
      ),
    );
  }
}

class _GenreCard extends HookConsumerWidget {
  /// 同一白名单流派的全部原始写法（如 [Soundtrack, BGM]）。
  final List<String> genres;

  const _GenreCard({required this.genres});

  String get genre => genres.first;

  Color get _color {
    final hue = (genre.hashCode % 360).abs().toDouble();
    // 低饱和、偏暗的底色，与克制中性主题协调
    return HSLColor.fromAHSL(1.0, hue, 0.35, 0.36).toColor();
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);
    final theme = Theme.of(context);
    // 合并计数与封面：各原始写法的歌曲数相加，封面取第一个有的。
    var count = 0;
    Album? coverAlbum;
    for (final g in genres) {
      count += ref.watch(songsByGenreCountProvider(g)).valueOrNull ?? 0;
      final albums = ref
          .watch(albumsByGenreProvider(g, const Pagination(limit: 1)))
          .valueOrNull;
      if (coverAlbum == null && albums != null && albums.isNotEmpty) {
        coverAlbum = albums.first;
      }
    }

    return Material(
      color: _color,
      borderRadius: BorderRadius.circular(16),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: () {
          // 合并后的全部原始写法以 | 连接传给下级页做 IN 查询
          context.pushRoute(GenreSongsRoute(genre: genres.join('|')));
        },
        child: Stack(
          children: [
            if (coverAlbum != null)
              Positioned(
                right: -14,
                bottom: -18,
                width: 72,
                height: 72,
                child: Transform.rotate(
                  angle: 0.32,
                  child: DecoratedBox(
                    decoration: BoxDecoration(
                      borderRadius: BorderRadius.circular(10),
                      boxShadow: [
                        BoxShadow(
                          color: Colors.black.withValues(alpha: 0.35),
                          blurRadius: 10,
                          offset: const Offset(0, 4),
                        ),
                      ],
                    ),
                    child: ClipRRect(
                      borderRadius: BorderRadius.circular(10),
                      child: AlbumArt(album: coverAlbum),
                    ),
                  ),
                ),
              ),
            Padding(
              padding: const EdgeInsets.fromLTRB(16, 14, 64, 12),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    l.translateGenre(genre),
                    style: theme.textTheme.titleMedium?.copyWith(
                      color: Colors.white,
                      fontWeight: FontWeight.bold,
                    ),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                  const SizedBox(height: 4),
                  Text(
                    l.resourcesSongCount(count),
                    style: theme.textTheme.bodySmall?.copyWith(
                      color: Colors.white.withValues(alpha: 0.75),
                    ),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}
