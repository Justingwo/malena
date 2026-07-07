import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../database/database.dart';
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

  Future<void> syncAll() async {
    // 彻底解耦全局大事务，允许四大分类各自在其独立的局部事务中快速落盘
    await Future.wait([
      _syncAllArtists(),
      _syncAllAlbums(),
      _syncAllPlaylists(),
      _syncAllSongs(),
    ]);

    state = DateTime.now();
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