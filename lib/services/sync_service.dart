import 'dart:async';

import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../database/database.dart';
import '../log.dart';
import '../services/settings_service.dart';
import '../sources/music_source.dart';
import '../state/settings.dart';
import '../app/pages/browse_page.dart';
import '../app/pages/library_page.dart';

part 'sync_service.g.dart';

@Riverpod(keepAlive: true)
class SyncService extends _$SyncService {
  @override
  DateTime build() {
    return DateTime.now();
  }

  Future<void>? _syncing;
  bool _retryScheduled = false;

  /// 是否正在同步。state 在同步开始/每类完成/结束时都会更新，
  /// UI watch syncServiceProvider 后读这个值即可显示加载态。
  bool get isSyncing => _syncing != null;

  Future<void> syncAll() {
    // 防并发：登录路径、init 监听、下拉刷新可能同时触发，
    // 后触发的直接等同一轮。标志在 finally 里释放，
    // 不依赖 whenComplete 的回调时序，避免卡死后永远不再同步。
    final existing = _syncing;
    if (existing != null) {
      log.info('syncAll: already syncing, joining current run');
      return existing;
    }
    final future = _syncAll();
    _syncing = future;
    return future;
  }

  /// musicSourceProvider 在无账号时 cast 空值抛错、maxBitrate
  /// 未就绪时 requireValue 也抛错。登录后立刻同步可能撞上后者，
  /// 此前每类 guard 把错误吞掉后整轮白跑且不再重试，表现为
  /// 登录后空白、下拉刷新（那时已就绪）才有。这里先等就绪。
  Future<MusicSource?> _readySource() async {
    for (var attempt = 0; attempt < 10; attempt++) {
      final active = ref.read(
        settingsServiceProvider.select((value) => value.activeSource),
      );
      if (active == null) {
        log.info('syncAll: no active source, skip');
        return null;
      }
      try {
        return ref.read(musicSourceProvider);
      } catch (e) {
        log.info('syncAll: source not ready (attempt $attempt): $e');
        await Future<void>.delayed(const Duration(milliseconds: 400));
      }
    }
    log.warning('syncAll: source never became ready');
    return null;
  }

  Future<void> _syncAll() async {
    var succeeded = 0;
    try {
      final source = await _readySource();
      if (source == null) return;
      final db = ref.read(databaseProvider);
      log.info('syncAll: start sourceId=${source.id}');
      // 同步开始先通知 UI 显示加载态，而不是一片空白。
      state = DateTime.now();

      Future<void> guard(
        String name,
        Future<int> Function() run,
      ) async {
        final sw = Stopwatch()..start();
        try {
          final count = await run();
          succeeded++;
          log.info(
            'sync $name done: $count items in ${sw.elapsedMilliseconds}ms',
          );
        } catch (e, st) {
          log.warning('sync $name failed', e, st);
        } finally {
          // 每类完成立刻通知列表刷新，不等整轮结束：
          // 此前四类被 DB 大事务串行化、又只在整轮结束才刷新，
          // 登录后长时间空白，看起来像没同步。
          state = DateTime.now();
        }
      }

      // 不再用 db.transaction 包住网络流：drift 事务串行执行，
      // 四类同步实际排队，且事务提交前 watch 流不发数据，
      // 首页/列表在整轮结束前什么都看不到。改为逐批落盘
      // （saveX 内部 batch 本身是事务），落一批 UI 亮一批，
      // 最后再删服务器上已不存在的条目。
      await Future.wait([
        guard('artists', () async {
          final ids = <String>{};
          await for (final artists in source.allArtists()) {
            ids.addAll(artists.map((e) => e.id.value));
            await db.saveArtists(artists);
          }
          await db.deleteArtistsNotIn(source.id, ids);
          _invalidateLibraryTab(3);
          return ids.length;
        }),
        guard('albums', () async {
          final ids = <String>{};
          await for (final albums in source.allAlbums()) {
            ids.addAll(albums.map((e) => e.id.value));
            await db.saveAlbums(albums);
          }
          await db.deleteAlbumsNotIn(source.id, ids);
          ref.invalidate(albumsCategoryListProvider);
          _invalidateLibraryTab(1);
          return ids.length;
        }),
        guard('playlists', () async {
          final ids = <String>{};
          await for (final playlists in source.allPlaylists()) {
            ids.addAll(playlists.map((e) => e.playist.id.value));
            await db.savePlaylists(playlists);
          }
          await db.deletePlaylistsNotIn(source.id, ids);
          _invalidateLibraryTab(2);
          return ids.length;
        }),
        guard('songs', () async {
          final ids = <String>{};
          await for (final songs in source.allSongs()) {
            ids.addAll(songs.map((e) => e.id.value));
            await db.saveSongs(songs);
          }
          await db.deleteSongsNotIn(source.id, ids);
          _invalidateLibraryTab(0);
          return ids.length;
        }),
      ]);

      log.info('syncAll: finished, $succeeded/4 categories ok');
    } finally {
      _syncing = null;
      state = DateTime.now();
      ref.invalidate(albumsCategoryListProvider);
      for (var i = 0; i < 4; i++) {
        _invalidateLibraryTab(i);
      }
      // 整轮全失败（如刚登录时源未就绪/网络未通）自动重试一次，
      // 不让用户靠下拉刷新救场。
      if (succeeded == 0 && !_retryScheduled) {
        final active = ref.read(
          settingsServiceProvider.select((value) => value.activeSource),
        );
        if (active != null) {
          _retryScheduled = true;
          log.info('syncAll: all categories failed, retry in 3s');
          unawaited(
            Future<void>.delayed(const Duration(seconds: 3)).then((_) {
              _retryScheduled = false;
              return syncAll();
            }),
          );
        }
      }
    }
  }

  void _invalidateLibraryTab(int tabIndex) {
    try {
      ref.invalidate(libraryListQueryProvider(tabIndex));
    } catch (_) {
      // 优雅防崩
    }
  }
}
