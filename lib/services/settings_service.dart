import 'dart:async';

import 'package:collection/collection.dart';
import 'package:drift/drift.dart';
import 'package:fast_immutable_collections/fast_immutable_collections.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../database/database.dart';
import '../http/client.dart';
import '../models/settings.dart';
import '../sources/subsonic/client.dart';
import '../log.dart';
import '../state/init.dart';
import 'audio_service.dart';
import 'download_service.dart';
import 'sync_service.dart';

part 'settings_service.g.dart';

@Riverpod(keepAlive: true)
class SettingsService extends _$SettingsService {
  SubtracksDatabase get _db => ref.read(databaseProvider);

  @override
  Settings build() {
    return const Settings();
  }

  Future<void> init() async {
    final sources = await _db.allSubsonicSources().get();
    final settings = await _db.getAppSettings().getSingleOrNull();

    state = Settings(
      sources: sources
          .sorted((a, b) => a.createdAt.compareTo(b.createdAt))
          .toIList(),
      activeSource: sources.singleWhereOrNull((e) => e.isActive == true),
      app: settings ?? const AppSettings(),
    );
  }

  Future<void> createSource(
    SourcesCompanion source,
    SubsonicSourcesCompanion subsonic,
  ) async {
    final client = SubsonicClient(
      SubsonicSettings(
        id: 1,
        name: source.name.value,
        address: source.address.value,
        features: IList(),
        username: subsonic.username.value,
        password: subsonic.password.value,
        useTokenAuth: subsonic.useTokenAuth.value,
        isActive: true,
        createdAt: DateTime.now(),
      ),
      ref.read(httpClientProvider),
    );

    await client.test();

    final features = IList([
      if (await client.testFeature(SubsonicFeature.emptyQuerySearch))
        SubsonicFeature.emptyQuerySearch,
    ]);

    await _db.createSource(
      source,
      subsonic.copyWith(features: Value(features)),
    );
    await init();
    _syncAfterLogin();
  }

  // 登录/切换账号成功后直接触发同步，不再只依赖 init 里的
  // activeSource 监听（监听注册在 init 的一串 await 之后，
  // 且失败被静默吞掉，实测首次登录仍空白）。后台跑不阻塞登录页返回，
  // syncAll 自带防并发，与 init 监听重复触发也只跑一轮。
  void _syncAfterLogin() {
    log.info(
      'login: activeSource=${state.activeSource?.id}, trigger sync',
    );
    unawaited(
      ref.read(syncServiceProvider.notifier).syncAll().catchError(
        (Object e, StackTrace st) {
          log.warning('sync after login failed', e, st);
        },
      ),
    );
  }

  Future<void> updateSource(SubsonicSettings source) async {
    final client = SubsonicClient(source, ref.read(httpClientProvider));

    await client.test();

    await _db.updateSource(source);
    await init();
  }

  Future<void> deleteSource(int sourceId) async {
    // 退出账号先停播清队列，否则 mediaItem 还在，设置页下方
    // 迷你播放条残留（且歌已被删，点了也播不了）。
    try {
      await ref.read(audioControlProvider).stopAndClearQueue();
    } catch (e, st) {
      log.warning('stop playback on logout failed', e, st);
    }
    await ref.read(downloadServiceProvider.notifier).deleteAll(sourceId);
    await _db.deleteSource(sourceId);
    await init();
  }

  Future<void> setActiveSource(int id) async {
    await _db.setActiveSource(id);
    await init();
    _syncAfterLogin();
  }

  Future<void> addTestSource(String prefix) async {
    final env = ref.read(envProvider).requireValue;

    await createSource(
      SourcesCompanion.insert(
        name: env['${prefix}_SERVER_NAME']!,
        address: Uri.parse(env['${prefix}_SERVER_URL']!),
      ),
      SubsonicSourcesCompanion.insert(
        features: IList(),
        username: env['${prefix}_SERVER_USERNAME']!,
        password: env['${prefix}_SERVER_PASSWORD']!,
        useTokenAuth: const Value(true),
      ),
    );

    await init();
  }

  Future<void> setMaxBitrateWifi(int bitrate) async {
    await _db.updateSettings(
      state.app.copyWith(maxBitrateWifi: bitrate).toCompanion(),
    );
    await init();
  }

  Future<void> setMaxBitrateMobile(int bitrate) async {
    await _db.updateSettings(
      state.app.copyWith(maxBitrateMobile: bitrate).toCompanion(),
    );
    await init();
  }

  Future<void> setStreamFormat(String? streamFormat) async {
    await _db.updateSettings(
      state.app.copyWith(streamFormat: streamFormat).toCompanion(),
    );
    await init();
  }
}

