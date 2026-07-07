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
import '../items.dart';
import 'songs_page.dart';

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
    final genres = ref
        .watch(albumGenresProvider(const Pagination(
          limit: 20,
        )))
        .valueOrNull;
    
    // ✨ 监听搜索框的内容，判断当前是否正在搜索
    final query = ref.watch(searchQueryProvider);
    final isSearching = query != null && query.isNotEmpty;
    
    // ✨ 获取真实状态栏高度，用于处理沉浸式效果
    final topPadding = MediaQuery.paddingOf(context).top;

    return KeyboardDismissOnTap(
      dismissOnCapturedTaps: true,
      child: Scaffold(
        // ✨ 使用 ShaderMask 实现状态栏区域的内容渐隐效果
        body: ShaderMask(
          shaderCallback: (bounds) => LinearGradient(
            begin: Alignment.topCenter,
            end: Alignment.bottomCenter,
            colors: const [Colors.transparent, Colors.white],
            // 渐变范围：从 0 到 状态栏高度+16，实现平滑消融
            stops: [0.0, (topPadding + 16) / max(bounds.height, 1)],
          ).createShader(bounds),
          blendMode: BlendMode.dstIn,
          child: CustomScrollView(
            slivers: [
              // ✨ 添加 Padding 给搜索框留出状态栏顶部空间
              SliverPadding(padding: EdgeInsets.only(top: topPadding)),
              const SliverToBoxAdapter(child: _SearchBar()),
              
              // ✨ 2. 如果没有搜索内容，则显示流派网格
              if (!isSearching && genres != null && genres.isNotEmpty)
                SliverToBoxAdapter(child: _GenresSection(genres: genres.toList())),
              
              if (results != null && results.songs.isNotEmpty)
                _SongsSection(songs: results.songs),
              
              if (results != null && results.albums.isNotEmpty)
                _AlbumsSection(albums: results.albums),
              
              if (results != null && results.artists.isNotEmpty)
                _ArtistsSection(artists: results.artists),
              
              if (results != null)
                // 将原有的顶部 Padding 改为底部 Padding 以留出导航栏空间
                const SliverPadding(padding: EdgeInsets.only(bottom: 96)) 
            ],
          ),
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

    return Container(
      color: ElevationOverlay.applySurfaceTint(
        theme.colorScheme.surface,
        theme.colorScheme.surfaceTint,
        1,
      ),
      child: Padding(
        padding: const EdgeInsets.only(
          right: 24,
          left: 24,
          bottom: 16, // 调整底部间距
          top: 16,    // 增加顶部间距，看起来更协调
        ),
        child: IgnoreKeyboardDismiss(
          child: TextFormField(
            controller: controller,
            decoration: InputDecoration(
              hintText: l.searchInputPlaceholder,
              contentPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
              // 设置边框为方框，并将圆角设为 0 (直角)
              border: const OutlineInputBorder(
                borderRadius: BorderRadius.zero,
              ),
              enabledBorder: OutlineInputBorder(
                borderRadius: BorderRadius.zero,
                borderSide: BorderSide(color: theme.colorScheme.outline),
              ),
              focusedBorder: OutlineInputBorder(
                borderRadius: BorderRadius.zero,
                borderSide: BorderSide(color: theme.colorScheme.primary, width: 2),
              ),
            ),
            onChanged: (value) {
              ref.read(searchQueryProvider.notifier).setQuery(value);
            },
          ),
        ),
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

    return _Section(
      title: l.resourcesAlbumName(100),
      children: (albums ?? <Album>[]).map(
        (album) => AlbumListTile(
          album: album,
          onTap: () => context.navigateTo(AlbumSongsRoute(id: album.id)),
        ),
      ),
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
          onTap: () => context.navigateTo(ArtistRoute(id: artist.id)),
        ),
      ),
    );
  }
}

class _GenresSection extends HookConsumerWidget {
  final List<String> genres;

  const _GenresSection({required this.genres});

  Color _getGenreColor(String genre) {
    final hue = (genre.hashCode % 360).toDouble();
    return HSLColor.fromAHSL(1.0, hue, 0.7, 0.4).toColor();
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final l = AppLocalizations.of(context);
    final theme = Theme.of(context);

    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 8),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(l.resourcesFilterGenre, style: theme.textTheme.titleMedium),
          const SizedBox(height: 12),
          // ✨ 使用 GridView.builder 恢复完美对齐的双列多行布局
          GridView.builder(
            padding: EdgeInsets.zero,
            shrinkWrap: true, // 必须为 true，以适应外部的 CustomScrollView
            physics: const NeverScrollableScrollPhysics(), // 禁用内部滚动，让外部 ScrollView 接管
            gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
              crossAxisCount: 2, // 固定为 2 列
              mainAxisSpacing: 12, // 上下间距
              crossAxisSpacing: 12, // 左右间距
              mainAxisExtent: 64, // 卡片的高度
            ),
            itemCount: genres.length,
            itemBuilder: (context, index) {
              final genre = genres[index];
              return InkWell(
                onTap: () {
                  context.navigateTo(GenreSongsRoute(genre: genre));
                },
                child: Container(
                  padding: const EdgeInsets.symmetric(horizontal: 16),
                  alignment: Alignment.centerLeft, // 文字居左并且垂直居中
                  decoration: BoxDecoration(
                    color: _getGenreColor(genre),
                    // ✨ 核心要求：去除圆角
                    borderRadius: BorderRadius.zero, 
                  ),
                  child: Text(
                    genre,
                    style: theme.textTheme.titleMedium?.copyWith(
                      color: Colors.white,
                      fontWeight: FontWeight.bold,
                    ),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                ),
              );
            },
          ),
        ],
      ),
    );
  }
}
