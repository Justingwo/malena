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
  };

  /// 2. 核心清洗函数
  static String getLocalizationKey(String rawGenre) {
    final clean = rawGenre.trim().toLowerCase();
    return _genreMapping[clean] ?? 'genreUnknown';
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
      case 'genreCPop': return genreCPop;
      case 'genreJPop': return genreJPop;
      case 'genreKPop': return genreKPop;
      case 'genreRock': return genreRock;
      case 'genreMetal': return genreMetal;
      case 'genreAlternative': return genreAlternative;
      case 'genreElectronic': return genreElectronic;
      case 'genreDance': return genreDance;
      case 'genreHipHop': return genreHipHop;
      case 'genreRap': return genreRap;
      case 'genreRB': return genreRB;
      case 'genreSoul': return genreSoul;
      case 'genreJazz': return jazz; // 提示：如果多语言自带了标准库可以直接对齐，或者用你加的 genreJazz
      case 'genreBlues': return genreBlues;
      case 'genreClassical': return genreClassical;
      case 'genreSoundtrack': return genreSoundtrack;
      case 'genreAnime': return genreAnime;
      case 'genreACG': return genreACG;
      case 'genreGame': return genreGame;
      case 'genreNewAge': return genreNewAge;
      case 'genreFolk': return genreFolk;
      case 'genreIndie': return genreIndie;
      case 'genreVocaloid': return genreVocaloid;
      default:
        // 如果清洗后是 genreUnknown，但原始名字其实有值，为了不破坏用户的自定义体验，直接展示原始名字
        return rawGenre.trim().isNotEmpty ? rawGenre : genreUnknown;
    }
  }
}