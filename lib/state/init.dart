import 'dart:async';
import 'dart:io';

import 'package:flutter/services.dart';
import 'package:flutter_dotenv/flutter_dotenv.dart';
import 'package:package_info_plus/package_info_plus.dart';
import 'package:path_provider/path_provider.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../app/app.dart';
import '../database/database.dart';
import '../log.dart';
import '../models/query.dart';
import '../services/sync_service.dart';
import '../app/app_router.dart';
import '../app/pages/bottom_nav_page.dart';
import '../app/pages/library_page.dart';
import '../services/audio_service.dart';
import '../services/download_service.dart';
import '../services/settings_service.dart';
import 'audio.dart';
import 'settings.dart';

part 'init.g.dart';

@Riverpod(keepAlive: true)
FutureOr<Map<String, String>> env(EnvRef ref) async {
  try {
    await dotenv.load();
    return dotenv.env;
  } catch (_) {
    // .env is optional (absent in F-Droid builds); dotenv.env would
    // throw NotInitializedError here, so fall back to an empty map.
    return const {};
  }
}

@Riverpod(keepAlive: true)
AppRouter router(RouterRef ref) {
  return AppRouter();
}

@Riverpod(keepAlive: true)
FutureOr<Uri> placeholderImageUri(PlaceholderImageUriRef ref) async {
  final byteData = await rootBundle.load('assets/placeholder.png');
  final docsDir = await getApplicationDocumentsDirectory();

  return (await File('${docsDir.path}/placeholder.png').writeAsBytes(byteData
          .buffer
          .asUint8List(byteData.offsetInBytes, byteData.lengthInBytes)))
      .uri;
}

@Riverpod(keepAlive: true)
FutureOr<Uri> placeholderThumbImageUri(PlaceholderThumbImageUriRef ref) async {
  final byteData = await rootBundle.load('assets/placeholder_thumb.png');
  final docsDir = await getApplicationDocumentsDirectory();

  return (await File('${docsDir.path}/placeholder_thumb.png').writeAsBytes(
          byteData.buffer
              .asUint8List(byteData.offsetInBytes, byteData.lengthInBytes)))
      .uri;
}

@Riverpod(keepAlive: true)
FutureOr<PackageInfo> packageInfo(PackageInfoRef ref) async {
  return await PackageInfo.fromPlatform();
}

@Riverpod(keepAlive: true)
FutureOr<void> init(InitRef ref) async {
  ref.watch(routerProvider);
  await ref.watch(envProvider.future);
  await ref.read(packageInfoProvider.future);
  await ref.watch(placeholderImageUriProvider.future);
  await ref.watch(placeholderThumbImageUriProvider.future);

  await ref.read(networkModeProvider.future);
  await ref.read(maxBitrateProvider.future);
  await ref.watch(settingsServiceProvider.notifier).init();

  // 首次登录/切换账号后自动同步：此前 syncAll 只挂在下拉刷新上，
  // 登录完本地库是空的，列表一片空白，必须手动下拉才有内容。
  void syncInBackground() {
    unawaited(
      ref.read(syncServiceProvider.notifier).syncAll().catchError(
        (Object e, StackTrace st) {
          log.warning('auto sync failed', e, st);
        },
      ),
    );
  }

  ref.listen(
    settingsServiceProvider.select((value) => value.activeSource?.id),
    (prev, next) {
      if (next != null && next != prev) {
        syncInBackground();
      }
    },
  );

  // 上次登录后同步没跑完就退出的情况：启动时本地库为空也补一次同步。
  final activeSource =
      ref.read(settingsServiceProvider.select((value) => value.activeSource));
  if (activeSource != null) {
    final existing = await ref
        .read(databaseProvider)
        .songsList(
          activeSource.id,
          const ListQuery(page: Pagination(limit: 1)),
        )
        .get();
    if (existing.isEmpty) {
      syncInBackground();
    }
  }

  final audio = await ref.watch(audioControlInitProvider.future);
  await audio.init();
  ref.watch(lastAudioStateServiceProvider.notifier);

  await ref.watch(downloadServiceProvider.notifier).init();

  await ref.watch(lastPathProvider.notifier).init();
  ref.watch(lastBottomNavStateServiceProvider.notifier);
  ref.watch(lastLibraryStateServiceProvider.notifier);

  await ref.watch(libraryListsProvider.notifier).init();
}

