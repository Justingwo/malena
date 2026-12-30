import 'package:subtracks/l10n/app_localizations.dart';

class GenreUtils {
  /// 1. 静态别名映射表 (消除冗长的 if-else)
  static const Map<String, String> _genreMapping = {
    'pop': 'genrePop', '流行': 'genrePop',
    'c-pop': 'genreCPop', 'cpop': 'genreCPop', '华语流行': 'genreCPop',
    'j-pop': 'genreJPop', 'jpop': 'genreJPop', '日本流行': 'genreJPop',
    'k-pop': 'genreKPop', 'kpop': 'genreKPop', '韩国流行': 'genreKPop',
    'rock': 'genreRock', '摇滚': 'genreRock',
    'metal': 'genreMetal', '金属': 'genreMetal', 'heavy metal': 'genreMetal',
    'alternative': 'genreAlternative', '另类': 'genreAlternative',
    'electronic': 'genreElectronic', '电子': 'genreElectronic', 'electro': 'genreElectronic',
    'dance': 'genreDance', '舞曲': 'genreDance',
    'hip-hop': 'genreHipHop', 'hiphop': 'genreHipHop', '嘻哈': 'genreHipHop',
    'rap': 'genreRap', '说唱': 'genreRap',
    'r&b': 'genreRB', 'rnb': 'genreRB', '节奏布鲁斯': 'genreRB',
    'soul': 'genreSoul', '灵魂乐': 'genreSoul',
    'jazz': 'genreJazz', '爵士': 'genreJazz',
    'blues': 'genreBlues', '蓝调': 'genreBlues',
    'classical': 'genreClassical', '古典': 'genreClassical', 'classical music': 'genreClassical',
    'soundtrack': 'genreSoundtrack', '原声带': 'genreSoundtrack', 'ost': 'genreSoundtrack',
    'anime': 'genreAnime', '动漫': 'genreAnime',
    'acg': 'genreACG', '二次元': 'genreACG',
    'game': 'genreGame', 'game music': 'genreGame', '游戏音乐': 'genreGame',
    'new age': 'genreNewAge', 'newage': 'genreNewAge', '新世纪': 'genreNewAge',
    'folk': 'genreFolk', '民谣': 'genreFolk',
    'indie': 'genreIndie', '独立音乐': 'genreIndie',
    'vocaloid': 'genreVocaloid', '虚拟歌手': 'genreVocaloid',
    // 白名单流派的常见别名（匹配不论大小写/空格/连字符，见 _normalize）
    'rock music': 'genreRock', '摇滚乐': 'genreRock',
    'classic': 'genreClassical', '古典音乐': 'genreClassical', '古典乐': 'genreClassical',
    'pop music': 'genrePop', '流行音乐': 'genrePop', '流行乐': 'genrePop',
    'new age music': 'genreNewAge', '新世纪音乐': 'genreNewAge',
    'folk music': 'genreFolk', '民间音乐': 'genreFolk',
    'opera': 'genreOpera', 'operatic': 'genreOpera', '歌剧': 'genreOpera',
    'disco': 'genreDisco', '迪斯科': 'genreDisco', '的士高': 'genreDisco',
    'dance music': 'genreDance',
    'blues music': 'genreBlues', '布鲁斯': 'genreBlues',
    'soundtracks': 'genreSoundtrack', 'bgm': 'genreSoundtrack',
    'score': 'genreSoundtrack', '原声': 'genreSoundtrack',
    '原声音乐': 'genreSoundtrack', '配乐': 'genreSoundtrack',
    '背景音乐': 'genreSoundtrack', 'soundtrack (bgm)': 'genreSoundtrack',
    'anime music': 'genreAnime', '动画': 'genreAnime',
    'film': 'genreFilm', 'film music': 'genreFilm', 'movie': 'genreFilm',
    'movie music': 'genreFilm', 'cinema': 'genreFilm',
    '电影': 'genreFilm', '电影音乐': 'genreFilm', '影视': 'genreFilm',
  };

  /// 搜索页流派白名单（按此顺序显示）：摇滚、古典、流行、新世纪、
  /// 民谣、歌剧、迪斯科、舞曲、蓝调、原声带、动漫、电影。
  /// 其余流派不予显示。华语/日本/韩国流行并入流行，ACG/二次元并入动漫。
  static const List<String> whitelistKeys = [
    'genreRock',
    'genreClassical',
    'genrePop',
    'genreNewAge',
    'genreFolk',
    'genreOpera',
    'genreDisco',
    'genreDance',
    'genreBlues',
    'genreSoundtrack',
    'genreAnime',
    'genreFilm',
  ];

  static const Map<String, String> _whitelistAliases = {
    'genreCPop': 'genrePop',
    'genreJPop': 'genrePop',
    'genreKPop': 'genrePop',
    'genreACG': 'genreAnime',
  };

  /// 不论大小写，并忽略空格/连字符/下划线/括号等分隔符：
  /// Rock / rock / ROCK / New-Age / new_age / Soundtrack (BGM) 都能匹配。
  static String _normalize(String raw) => raw
      .trim()
      .toLowerCase()
      .replaceAll(RegExp(r'[\s\-_/·.()（）\[\]]+'), '');

  static final Map<String, String> _normalizedMapping = {
    for (final e in _genreMapping.entries) _normalize(e.key): e.value,
  };

  /// 包含式匹配：服务器上的原始写法千奇百怪（Electric Blues、
  /// Chicago Blues、Blues/Rock、Hard Rock、Indie Pop 等），精确别名
  /// 表匹配不到就漏显示。规范化后包含关键词即归入对应流派。
  /// 顺序即优先级：具体流派在前，rock/pop 这种易被其他词包含的在后；
  /// 短词（pop/ost/bgm/acg）用单词边界，避免误归（如 popular）。
  static String? _containsKey(String rawGenre) {
    final n = _normalize(rawGenre);
    final lower = rawGenre.trim().toLowerCase();
    bool word(String w) => RegExp('\b$w\b').hasMatch(lower);

    // 节奏布鲁斯是 R&B，不是蓝调，先排除。
    if (n.contains('节奏布鲁斯') ||
        n.contains('r&b') ||
        n.contains('rnb') ||
        n.contains('rhythmandblues')) {
      return 'genreRB';
    }
    if (n.contains('blues') || n.contains('蓝调') || n.contains('布鲁斯')) {
      return 'genreBlues';
    }
    // classic 单独出现才算古典，Classic Rock 归摇滚（见下方 rock）。
    if (n.contains('classical') ||
        n.contains('古典') ||
        (n.contains('classic') && !n.contains('rock'))) {
      return 'genreClassical';
    }
    if (n.contains('newage') || n.contains('新世纪')) return 'genreNewAge';
    if (n.contains('soundtrack') ||
        n.contains('原声') ||
        n.contains('配乐') ||
        n.contains('bgm') ||
        word('ost')) {
      return 'genreSoundtrack';
    }
    if (n.contains('anime') ||
        n.contains('动漫') ||
        n.contains('动画') ||
        n.contains('二次元') ||
        word('acg')) {
      return 'genreAnime';
    }
    if (n.contains('opera') || n.contains('歌剧')) return 'genreOpera';
    if (n.contains('disco') || n.contains('迪斯科') || n.contains('的士高')) {
      return 'genreDisco';
    }
    if (n.contains('folk') || n.contains('民谣') || n.contains('民间')) {
      return 'genreFolk';
    }
    if (n.contains('dance') || n.contains('舞曲')) return 'genreDance';
    if (n.contains('film') ||
        n.contains('movie') ||
        n.contains('cinema') ||
        n.contains('电影') ||
        n.contains('影视')) {
      return 'genreFilm';
    }
    if (n.contains('rock') || n.contains('摇滚')) return 'genreRock';
    if (n.contains('流行') || word('pop') || n.endsWith('pop')) {
      return 'genrePop';
    }
    return null;
  }

  /// 原始流派名对应的白名单 key；不在白名单返回 null。
  /// 先精确别名，再包含式匹配。
  static String? whitelistKey(String rawGenre) {
    final key =
        _normalizedMapping[_normalize(rawGenre)] ?? _containsKey(rawGenre);
    if (key == null) return null;
    final canonical = _whitelistAliases[key] ?? key;
    return whitelistKeys.contains(canonical) ? canonical : null;
  }

  /// 2. 核心清洗函数
  static String getLocalizationKey(String rawGenre) {
    return _normalizedMapping[_normalize(rawGenre)] ??
        _containsKey(rawGenre) ??
        'genreUnknown';
  }
}

/// 3. 用 Extension 为 AppLocalizations 注入灵魂扩展
extension GenreTranslationExtension on AppLocalizations {
  /// 传入原始流派名，全自动清洗并输出翻译后的文本
  String translateGenre(String rawGenre) {
    final key = GenreUtils.getLocalizationKey(rawGenre);

    // 静态映射反射机制
    switch (key) {
      case 'genrePop': return genrePop;
      case 'genreCPop': return genrePop;
      case 'genreJPop': return genrePop;
      case 'genreKPop': return genrePop;
      case 'genreRock': return genreRock;
      case 'genreMetal': return genreMetal;
      case 'genreAlternative': return genreAlternative;
      case 'genreElectronic': return genreElectronic;
      case 'genreDance': return genreDance;
      case 'genreHipHop': return genreHipHop;
      case 'genreRap': return genreRap;
      case 'genreRB': return genreRB;
      case 'genreSoul': return genreSoul;
      case 'genreJazz': return genreJazz;
      case 'genreBlues': return genreBlues;
      case 'genreClassical': return genreClassical;
      case 'genreSoundtrack': return genreSoundtrack;
      case 'genreAnime': return genreAnime;
      case 'genreACG': return genreAnime;
      case 'genreGame': return genreGame;
      case 'genreNewAge': return genreNewAge;
      case 'genreFolk': return genreFolk;
      case 'genreIndie': return genreIndie;
      case 'genreVocaloid': return genreVocaloid;
      case 'genreOpera': return genreOpera;
      case 'genreDisco': return genreDisco;
      case 'genreFilm': return genreFilm;
      default:
        // 如果清洗后是 genreUnknown，但原始名字其实有值，为了不破坏用户的自定义体验，直接展示原始名字
        return rawGenre.trim().isNotEmpty ? rawGenre : genreUnknown;
    }
  }
}