import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../database/database.dart';
import '../log.dart';
import '../state/settings.dart';
// ✨ 1. 精准引入主页与媒体库的状态库，从而能够获取它们的刷新锚点
import '../app/pages/browse_page.dart'; 
import '../app/pages/library_page.dart';
// 💡 提示：如果你的路径不是这个，请改成你实际的相对路径，例如 import '../app/pages/library_page.dart';

part 'sync_service.g.dart';

@Riverpod(keepAlive: true)
class SyncService extends _$SyncService {
  @override
  DateTime build() {
    return DateTime.now();
  }

  Future<void>? _syncing;

  Future<void> syncAll() {
    // 防并发：登录路径、init 监听、下拉刷新可能同时触发，
    // 并发跑两轮同步会互相删数据/抢事务，后触发的直接等同一轮。
    return _syncing ??= _syncAll().whenComplete(() => _syncing = null);
  }

  Future<void> _syncAll() async {
    // 彻底解耦全局大事务，允许四大分类各自在其独立的局部事务中快速落盘。
    // 单个分类失败（如歌单接口报错）不能拖垮整轮：此前 Future.wait
    // 任一失败就抛错，state 永远不更新，列表不刷新，已落盘的数据
    // 也显示不出来，表现为登录后空白、下拉刷新才有。
    Future<void> guard(String name, Future<void> Function() run) async {
      try {
        await run();
      } catch (e, st) {
        log.warning('sync $name failed', e, st);
      }
    }

    try {
      await Future.wait([
        guard('artists', _syncAllArtists),
        guard('albums', _syncAllAlbums),
        guard('playlists', _syncAllPlaylists),
        guard('songs', _syncAllSongs),
      ]);
    } finally {
      // 无论成败都通知列表刷新已落盘的部分。
      state = DateTime.now();
      ref.invalidate(albumsCategoryListProvider);
      for (var i = 0; i < 4; i++) {
        _invalidateLibraryTab(i);
      }
    }
  }

  Future<void> _syncAllArtists() async {
    final source = ref.read(musicSourceProvider);
    final db = ref.read(databaseProvider);

    final ids = <String>{};
    await db.transaction(() async {
      await for (var artists in source.allArtists()) {
        ids.addAll(artists.map((e) => e.id.value));
        await db.saveArtists(artists);
      }
      await db.deleteArtistsNotIn(source.id, ids);
    });

    // ✨ 艺术家列表同步落盘成功，直接失效媒体库中第 3 项 (Artists)
    _invalidateLibraryTab(3);
  }

  Future<void> _syncAllAlbums() async {
    final source = ref.read(musicSourceProvider);
    final db = ref.read(databaseProvider);

    final ids = <String>{};
    await db.transaction(() async {
      await for (var albums in source.allAlbums()) {
        ids.addAll(albums.map((e) => e.id.value));
        await db.saveAlbums(albums);
      }
      await db.deleteAlbumsNotIn(source.id, ids);
    });

    // 💥 轰炸主页：让主页所有的频繁、最近、随机、收藏专辑全自动秒刷
    ref.invalidate(albumsCategoryListProvider);
    
    // ✨ 专辑列表同步落盘成功，直接失效媒体库中第 1 项 (Albums)
    _invalidateLibraryTab(1);
  }

  Future<void> _syncAllPlaylists() async {
    final source = ref.read(musicSourceProvider);
    final db = ref.read(databaseProvider);

    final ids = <String>{};
    await db.transaction(() async {
      await for (var playlists in source.allPlaylists()) {
        ids.addAll(playlists.map((e) => e.playist.id.value));
        await db.savePlaylists(playlists);
      }
      await db.deletePlaylistsNotIn(source.id, ids);
    });

    // ✨ 播放列表同步落盘成功，直接失效媒体库中第 2 项 (Playlists)
    _invalidateLibraryTab(2);
  }

  Future<void> _syncAllSongs() async {
    final source = ref.read(musicSourceProvider);
    final db = ref.read(databaseProvider);

    final ids = <String>{};
    await db.transaction(() async {
      await for (var songs in source.allSongs()) {
        ids.addAll(songs.map((e) => e.id.value));
        await db.saveSongs(songs);
      }
      await db.deleteSongsNotIn(source.id, ids);
    });

    // ✨ 歌曲列表同步落盘成功，直接失效媒体库中第 0 项 (Songs)
    _invalidateLibraryTab(0);
  }

  // 🛠️ 核心辅助炸弹：一键失效媒体库指定的 Tab 索引状态
  void _invalidateLibraryTab(int tabIndex) {
    try {
      // 通过对特定 Tab 索引对应的 libraryListQueryProvider 进行局部刷新，
      // 会直接强行打断前台 useLibraryPagingController 的静态挂起状态，
      // 逼迫对应的 PagingController 全自动、无感地重跑 getItems 回调拉取最新数据！
      ref.invalidate(libraryListQueryProvider(tabIndex));
    } catch (_) {
      // 优雅防崩
    }
  }
}