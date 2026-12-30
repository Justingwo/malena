// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'app_localizations.dart';

// ignore_for_file: type=lint

/// The translations for Chinese (`zh`).
class AppLocalizationsZh extends AppLocalizations {
  AppLocalizationsZh([String locale = 'zh']) : super(locale);

  @override
  String get actionsCancel => '取消';

  @override
  String get actionsDelete => '删除';

  @override
  String get actionsDownload => '下载';

  @override
  String get actionsDownloadCancel => '取消下载';

  @override
  String get actionsDownloadDelete => '删除已下载';

  @override
  String get actionsOk => '确定';

  @override
  String get actionsStar => '收藏';

  @override
  String get actionsUnstar => '移除收藏';

  @override
  String get controlsShuffle => '随机播放';

  @override
  String get messagesNothingHere => '什么都没有…';

  @override
  String get navigationTabsHome => '首页';

  @override
  String get navigationTabsLibrary => '所有';

  @override
  String get navigationTabsSearch => '搜索';

  @override
  String get navigationTabsSettings => '设置';

  @override
  String get resourcesAlbumActionsPlay => '播放专辑';

  @override
  String get resourcesAlbumActionsView => '查看专辑';

  @override
  String resourcesAlbumCount(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '$count 张专辑',
    );
    return '$_temp0';
  }

  @override
  String get resourcesAlbumListsSort => '专辑排序';

  @override
  String resourcesAlbumName(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '专辑',
    );
    return '$_temp0';
  }

  @override
  String get resourcesArtistActionsView => '查看歌手';

  @override
  String resourcesArtistCount(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '$count 位歌手',
    );
    return '$_temp0';
  }

  @override
  String get resourcesArtistListsSort => '歌手排序';

  @override
  String resourcesArtistName(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '歌手',
    );
    return '$_temp0';
  }

  @override
  String get resourcesFilterAlbum => '专辑';

  @override
  String get resourcesFilterArtist => '歌手';

  @override
  String get resourcesFilterGenre => '流派';

  @override
  String get resourcesFilterOwner => '所有者';

  @override
  String get resourcesFilterStarred => '已收藏';

  @override
  String get resourcesFilterYear => '年份';

  @override
  String get resourcesPlaylistActionsPlay => '全部播放';

  @override
  String resourcesPlaylistCount(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '$count 个歌单',
    );
    return '$_temp0';
  }

  @override
  String resourcesPlaylistName(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '播放列表',
    );
    return '$_temp0';
  }

  @override
  String resourcesQueueName(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '队列',
    );
    return '$_temp0';
  }

  @override
  String resourcesSongCount(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '$count 首歌曲',
    );
    return '$_temp0';
  }

  @override
  String get resourcesSongListDeleteAllContent => '该操作会删除所有已下载的歌曲文件。';

  @override
  String get resourcesSongListDeleteAllTitle => '删除下载？';

  @override
  String get resourcesSongListsArtistTopSongs => '热门歌曲';

  @override
  String resourcesSongName(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '歌曲',
    );
    return '$_temp0';
  }

  @override
  String get resourcesSortByAdded => '最近添加';

  @override
  String get resourcesSortByAlbum => '专辑';

  @override
  String get resourcesSortByAlbumCount => '专辑数量';

  @override
  String get resourcesSortByArtist => '根据歌手';

  @override
  String get resourcesSortByFrequentlyPlayed => '播放最多';

  @override
  String get resourcesSortByName => '根据名称';

  @override
  String get resourcesSortByRandom => '随机';

  @override
  String get resourcesSortByRecentlyPlayed => '最近播放';

  @override
  String get resourcesSortByTitle => '标题';

  @override
  String get resourcesSortByUpdated => '最近添加';

  @override
  String get resourcesSortByYear => '根据年份';

  @override
  String searchHeaderTitle(String query) {
    return '搜索： $query';
  }

  @override
  String get searchInputPlaceholder => '搜索';

  @override
  String get searchMoreResults => '更多…';

  @override
  String get searchNowPlayingContext => '搜索结果';

  @override
  String get settingsAboutActionsLicenses => '许可';

  @override
  String get settingsAboutActionsProjectHomepage => '项目地址';

  @override
  String get settingsAboutActionsSupport => '支持开发者';

  @override
  String get settingsAboutName => '关于';

  @override
  String get settingsAboutShareLogs => '分享日志';

  @override
  String get settingsAboutChooseLog => '选择一个日志文件';

  @override
  String settingsAboutVersion(String version) {
    return '版本 $version';
  }

  @override
  String get settingsMusicName => '音乐';

  @override
  String get settingsMusicOptionsScrobbleDescriptionOff => '不记录scrobble历史';

  @override
  String get settingsMusicOptionsScrobbleDescriptionOn => 'Scrobble播放历史';

  @override
  String get settingsMusicOptionsScrobbleTitle => 'Scrobble模式';

  @override
  String get settingsNetworkName => '网络';

  @override
  String get settingsNetworkOptionsMaxBitrateMobileTitle => '最大比特率 (3G/4G/5G)';

  @override
  String get settingsNetworkOptionsMaxBitrateWifiTitle => '最大比特率 (Wi-Fi)';

  @override
  String get settingsNetworkOptionsMaxBufferTitle => '最大缓冲时间';

  @override
  String get settingsNetworkOptionsMinBufferTitle => '最小缓冲时间';

  @override
  String get settingsNetworkOptionsOfflineMode => '离线模式';

  @override
  String get settingsNetworkOptionsOfflineModeOff => '利用网络同步音乐';

  @override
  String get settingsNetworkOptionsOfflineModeOn => '不利用网络同步或播放音乐';

  @override
  String get settingsNetworkOptionsStreamFormat => '首选流媒体格式';

  @override
  String get settingsNetworkOptionsStreamFormatServerDefault => '默认';

  @override
  String settingsNetworkValuesKbps(String value) {
    return '${value}kbps';
  }

  @override
  String settingsNetworkValuesSeconds(String value) {
    return '$value 秒';
  }

  @override
  String get settingsNetworkValuesUnlimitedKbps => '不限制';

  @override
  String get settingsResetActionsClearImageCache => '清除图片缓存';

  @override
  String get settingsResetName => '重置';

  @override
  String get settingsServersActionsAdd => '添加服务器';

  @override
  String get settingsServersActionsDelete => '删除';

  @override
  String get settingsServersActionsEdit => '编辑服务器';

  @override
  String get settingsServersActionsSave => '保存';

  @override
  String get settingsServersActionsTestConnection => '测试连接';

  @override
  String get settingsServersFieldsAddress => '地址';

  @override
  String get settingsServersFieldsName => '服务名称';

  @override
  String get settingsServersFieldsPassword => '密码';

  @override
  String get settingsServersFieldsUsername => '用户名';

  @override
  String settingsServersMessagesConnectionFailed(String address) {
    return '连接到 $address 失败，检查设置或服务器';
  }

  @override
  String settingsServersMessagesConnectionOk(String address) {
    return '连接到 $address 正常！';
  }

  @override
  String get settingsServersName => '服务器';

  @override
  String get settingsServersOptionsForcePlaintextPasswordDescriptionOff =>
      '密码以 token + salt 加密发送';

  @override
  String get settingsServersOptionsForcePlaintextPasswordDescriptionOn =>
      '密码以明文发送（不推荐，注意链接安全！）';

  @override
  String get settingsServersOptionsForcePlaintextPasswordTitle => '强制使用明文密码';

  @override
  String get settingsPersonalizationName => '个性化';

  @override
  String get settingsThemeTitle => '应用主题';

  @override
  String get settingsThemeDialogTitle => '选择应用主题';

  @override
  String get settingsThemeMaterial3 => 'Material 3';

  @override
  String get settingsThemeApple => 'Apple 风格';

  @override
  String get settingsThemeSpotify => 'Spotify 风格';

  @override
  String get settingsThemeUnknown => '未知主题';

  @override
  String get settingsServersActionsLogout => '退出当前账户';

  @override
  String get settingsServersDialogDisconnectConfirm => '确定要断开与当前服务器的连接吗？';

  @override
  String get dialogActionsCancel => '取消';

  @override
  String get dialogActionsConfirm => '确定';

  @override
  String get genrePop => '流行';

  @override
  String get genreCPop => '华语流行';

  @override
  String get genreJPop => '日本流行';

  @override
  String get genreKPop => '韩国流行';

  @override
  String get genreRock => '摇滚';

  @override
  String get genreMetal => '金属';

  @override
  String get genreAlternative => '另类';

  @override
  String get genreElectronic => '电子';

  @override
  String get genreDance => '舞曲';

  @override
  String get genreHipHop => '嘻哈';

  @override
  String get genreRap => '说唱';

  @override
  String get genreRB => '节奏布鲁斯';

  @override
  String get genreSoul => '灵魂乐';

  @override
  String get genreJazz => '爵士';

  @override
  String get genreBlues => '蓝调';

  @override
  String get genreClassical => '古典';

  @override
  String get genreSoundtrack => '原声带';

  @override
  String get genreAnime => '动漫';

  @override
  String get genreACG => '二次元';

  @override
  String get genreGame => '游戏音乐';

  @override
  String get genreNewAge => '新世纪';

  @override
  String get genreFolk => '民谣';

  @override
  String get genreOpera => '歌剧';

  @override
  String get genreDisco => '迪斯科';

  @override
  String get genreFilm => '电影';

  @override
  String get genreIndie => '独立音乐';

  @override
  String get genreVocaloid => '虚拟歌手';

  @override
  String get genreUnknown => '未知流派';

  @override
  String get sourcePageConnectionModeTitle => '连接模式';

  @override
  String get sourcePageConnectionModePublic => '公网';

  @override
  String get sourcePageConnectionModeLan => '局域网';

  @override
  String get sourcePageConnectionModeHybrid => '公网+局域网';

  @override
  String get sourcePageServerConfigTitle => '服务器配置';

  @override
  String get sourcePageFieldLanAddress => '局域网地址';

  @override
  String get sourcePageFieldPort => '端口';

  @override
  String get sourcePageFieldPortHint => 'Navidrome 默认: 4533';

  @override
  String get sourcePageFieldLanAddressHint => '例如: 192.168.1.100';

  @override
  String get serverInfoTitle => '服务器信息';

  @override
  String get serverInfoConnectionMode => '连接模式';

  @override
  String get serverInfoAddress => '公网地址';

  @override
  String get serverInfoLanAddress => '局域网地址';

  @override
  String get serverInfoUsername => '用户名';

  @override
  String get serverInfoModeLan => '局域网';

  @override
  String get serverInfoModePublic => '公网';

  @override
  String get serverInfoModeHybrid => '公网 + 局域网';
}
