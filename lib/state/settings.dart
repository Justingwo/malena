import 'package:connectivity_plus/connectivity_plus.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../http/client.dart';
import '../models/settings.dart';
import '../services/settings_service.dart';
import '../sources/music_source.dart';
import '../sources/subsonic/source.dart';

part 'settings.g.dart';

@Riverpod(keepAlive: true)
MusicSource musicSource(MusicSourceRef ref) {
  final settings = ref.watch(settingsServiceProvider.select(
    (value) => value.activeSource,
  )) as SubsonicSettings;
  final streamFormat = ref.watch(settingsServiceProvider.select(
    (value) => value.app.streamFormat,
  ));
  final maxBitrate = ref.watch(maxBitrateProvider).requireValue;
  final http = ref.watch(httpClientProvider);

  return MusicSource(
    SubsonicSource(
      opt: settings,
      http: http,
      maxBitrate: maxBitrate,
      streamFormat: streamFormat,
    ),
  );
}

@Riverpod(keepAlive: true)
Stream<NetworkMode> networkMode(NetworkModeRef ref) async* {
  await for (var state in Connectivity().onConnectivityChanged) {
    switch (state) {
      case ConnectivityResult.wifi:
      case ConnectivityResult.ethernet:
        yield NetworkMode.wifi;
        break;
      default:
        yield NetworkMode.mobile;
        break;
    }
  }
}

@Riverpod(keepAlive: true)
Future<int> maxBitrate(MaxBitrateRef ref) async {
  final settings = ref.watch(settingsServiceProvider.select(
    (value) => value.app,
  ));
  final networkMode = ref.watch(networkModeProvider).requireValue;

  return networkMode == NetworkMode.wifi
      ? settings.maxBitrateWifi
      : settings.maxBitrateMobile;
}

@Riverpod(keepAlive: true)
int sourceId(SourceIdRef ref) {
  // 无账号时返回 -1 而不是经 musicSourceProvider 抛 cast 错误：
  // 底部导航 lazyLoad=false，首页/媒体库/搜索在未登录时就已构建，
  // 此前它们全部进入 provider 错误态；登录后错误态恢复时序不可靠，
  // 表现为登录后仍空白。-1 查询不到任何数据，登录后 id 变化
  // 自然触发各列表重新查询。
  return ref.watch(
    settingsServiceProvider.select((value) => value.activeSource?.id),
  ) ??
      -1;
}

