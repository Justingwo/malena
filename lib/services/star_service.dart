import 'package:hooks_riverpod/hooks_riverpod.dart';

import '../database/database.dart';
import '../log.dart';
import '../models/music.dart';
import '../state/settings.dart';

final starServiceProvider = Provider<StarService>((ref) => StarService(ref));

/// 收藏星标的端到端逻辑：先乐观更新本地 DB 让 UI 立刻响应，
/// 再调服务器 star/unstar；失败则回滚本地状态并把异常抛给 UI 提示。
class StarService {
  final Ref _ref;

  const StarService(this._ref);

  Future<void> toggle({
    required StarrableType type,
    required String id,
    required bool isStarred,
    DateTime? starredAt,
  }) async {
    final source = _ref.read(musicSourceProvider);
    final db = _ref.read(databaseProvider);
    final target = !isStarred;

    await db.setStarred(
      sourceId: source.id,
      type: type,
      id: id,
      starredAt: target ? DateTime.now().toUtc() : null,
    );
    try {
      await source.setStarred(type: type, id: id, starred: target);
    } catch (e, st) {
      log.warning('setStarred failed, rolling back', e, st);
      await db.setStarred(
        sourceId: source.id,
        type: type,
        id: id,
        starredAt: isStarred ? (starredAt ?? DateTime.now().toUtc()) : null,
      );
      rethrow;
    }
  }
}
