import 'dart:convert';
import 'dart:io';

import 'package:hooks_riverpod/hooks_riverpod.dart';
import 'package:path_provider/path_provider.dart';
import 'package:xml/xml.dart';

import '../http/client.dart';
import '../log.dart';
import '../models/music.dart';
import '../models/settings.dart';
import '../sources/subsonic/client.dart';
import '../state/audio.dart';
import 'settings_service.dart';

/// 歌词源：服务器（Subsonic/Navidrome，失败回退 LRCLIB）、
/// LRCLIB、关闭。
enum LyricsSource {
  server('服务器'),
  lrclib('LRCLIB'),
  off('关闭');

  const LyricsSource(this.label);
  final String label;
}

/// 手写 provider（不走 riverpod 注解，避免无 SDK 时改生成文件）。
/// 持久化用 documents 下小文件，不动 drift 表结构。
class LyricsSourceNotifier extends StateNotifier<LyricsSource> {
  LyricsSourceNotifier() : super(LyricsSource.server) {
    _load();
  }

  Future<File> _file() async {
    final dir = await getApplicationDocumentsDirectory();
    return File('${dir.path}/lyrics_source.txt');
  }

  Future<void> _load() async {
    try {
      final f = await _file();
      if (await f.exists()) {
        final name = (await f.readAsString()).trim();
        state = LyricsSource.values.firstWhere(
          (e) => e.name == name,
          orElse: () => LyricsSource.server,
        );
      }
    } catch (e, st) {
      log.warning('load lyrics source failed', e, st);
    }
  }

  Future<void> setSource(LyricsSource source) async {
    state = source;
    try {
      await (await _file()).writeAsString(source.name);
    } catch (e, st) {
      log.warning('save lyrics source failed', e, st);
    }
  }
}

final lyricsSourceProvider =
    StateNotifierProvider<LyricsSourceNotifier, LyricsSource>(
  (ref) => LyricsSourceNotifier(),
);

class LyricLine {
  final Duration? time;
  final String text;
  const LyricLine(this.time, this.text);
}

class Lyrics {
  final List<LyricLine> lines;
  const Lyrics(this.lines);
  bool get synced => lines.any((l) => l.time != null);
}

/// 当前歌曲歌词；切歌（mediaItemSong 变化）或改歌词源自动重取。
final lyricsProvider = FutureProvider.autoDispose<Lyrics?>((ref) async {
  final source = ref.watch(lyricsSourceProvider);
  if (source == LyricsSource.off) return null;
  final song = ref.watch(mediaItemSongProvider).valueOrNull;
  if (song == null) return null;

  if (source == LyricsSource.lrclib) {
    return _fromLrclib(ref, song);
  }
  // 服务器优先，拿不到自动回退 LRCLIB。
  return await _fromServer(ref, song) ?? await _fromLrclib(ref, song);
});

Future<Lyrics?> _fromServer(Ref ref, Song song) async {
  final active = ref.read(settingsServiceProvider).activeSource;
  if (active is! SubsonicSettings) return null;
  final client = SubsonicClient(active, ref.read(httpClientProvider));

  // Navidrome/OpenSubsonic: getLyricsBySongId，结构化带时间轴。
  try {
    final res = await client.get('getLyricsBySongId', {'id': song.id});
    final lines = <LyricLine>[];
    for (final line in res.xml.findAllElements('line')) {
      final start = int.tryParse(line.getAttribute('start') ?? '');
      final text = line.innerText.trim();
      if (text.isEmpty) continue;
      lines.add(LyricLine(
        start == null ? null : Duration(milliseconds: start),
        text,
      ));
    }
    if (lines.isNotEmpty) return Lyrics(lines);
  } catch (e) {
    log.info('getLyricsBySongId failed, try getLyrics: $e');
  }

  // 经典 Subsonic: getLyrics(artist, title)，纯文本或 LRC。
  try {
    final res = await client.get('getLyrics', {
      'artist': song.artist ?? '',
      'title': song.title,
    });
    final text = res.xml.findAllElements('lyrics').firstOrNull?.innerText;
    if (text != null && text.trim().isNotEmpty) return _parseLrc(text);
  } catch (e) {
    log.info('getLyrics failed: $e');
  }
  return null;
}

Future<Lyrics?> _fromLrclib(Ref ref, Song song) async {
  try {
    final uri = Uri.https('lrclib.net', '/api/get', {
      'artist_name': song.artist ?? '',
      'track_name': song.title,
      if (song.album != null) 'album_name': song.album!,
      if (song.duration != null)
        'duration': song.duration!.inSeconds.toString(),
    });
    final res = await ref.read(httpClientProvider).get(uri);
    if (res.statusCode != 200) return null;
    final json = jsonDecode(utf8.decode(res.bodyBytes)) as Map;
    final synced = json['syncedLyrics'] as String?;
    if (synced != null && synced.trim().isNotEmpty) return _parseLrc(synced);
    final plain = json['plainLyrics'] as String?;
    if (plain != null && plain.trim().isNotEmpty) return _parseLrc(plain);
  } catch (e) {
    log.info('lrclib failed: $e');
  }
  return null;
}

/// 解析 LRC 时间轴；无时间轴的行按纯文本保留。
Lyrics _parseLrc(String text) {
  final tag = RegExp(r'\[(\d+):(\d+(?:\.\d+)?)\]');
  final lines = <LyricLine>[];
  for (final raw in text.split('\n')) {
    final matches = tag.allMatches(raw).toList();
    final content = raw.replaceAll(tag, '').trim();
    if (content.isEmpty) continue;
    // 跳过 [ti:] [ar:] 等元信息行（无时间标签且形如 [xx:...]）。
    if (matches.isEmpty && RegExp(r'^\[[a-zA-Z]+:').hasMatch(raw.trim())) {
      continue;
    }
    if (matches.isEmpty) {
      lines.add(LyricLine(null, content));
    } else {
      for (final m in matches) {
        final min = int.parse(m.group(1)!);
        final sec = double.parse(m.group(2)!);
        lines.add(LyricLine(
          Duration(milliseconds: (min * 60 + sec) * 1000 ~/ 1),
          content,
        ));
      }
    }
  }
  lines.sort((a, b) {
    if (a.time == null || b.time == null) return 0;
    return a.time!.compareTo(b.time!);
  });
  return Lyrics(lines);
}

extension<T> on Iterable<T> {
  T? get firstOrNull => isEmpty ? null : first;
}
