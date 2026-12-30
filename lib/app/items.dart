import 'package:collection/collection.dart';
import 'package:flutter/material.dart';
import 'package:subtracks/l10n/app_localizations.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';

import '../models/music.dart';
import '../services/cache_service.dart';
import '../services/download_service.dart';
import '../state/audio.dart';
import '../state/music.dart';
import '../state/theme.dart';
import 'context_menus.dart';
import 'images.dart';
import 'pages/songs_page.dart';
import '../services/star_service.dart';
import 'snackbars.dart';

enum CardStyle {
  imageOnly,
  withText,
}

enum AlbumSubtitle {
  artist,
  year,
}

class AlbumCard extends HookConsumerWidget {
  final Album album;
  final void Function()? onTap;
  final CardStyle style;
  final AlbumSubtitle subtitle;

  const AlbumCard({
    super.key,
    required this.album,
    this.onTap,
    this.style = CardStyle.withText,
    this.subtitle = AlbumSubtitle.artist,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    // generate the palette used in other views ahead of time
    ref.watch(albumArtPaletteProvider(album.id));
    final cache = ref.watch(cacheServiceProvider);
    final info = cache.albumArt(album);

    final image = CardClip(child: UriCacheInfoImage(cache: info));
    Widget content;
    if (style == CardStyle.imageOnly) {
      content = image;
    } else {
      content = Column(
        children: [
          image,
          _AlbumCardText(album: album, subtitle: subtitle),
        ],
      );
    }

    return ImageCard(
      onTap: onTap,
      onLongPress: () {
        showContextMenu(
          context: context,
          ref: ref,
          builder: (context) => BottomSheetMenu(
            child: AlbumContextMenu(album: album),
          ),
        );
      },
      child: content,
    );
  }
}

class ImageCard extends StatelessWidget {
  final Widget child;
  final void Function()? onTap;
  final void Function()? onLongPress;

  const ImageCard({
    super.key,
    required this.child,
    this.onTap,
    this.onLongPress,
  });

  @override
  Widget build(BuildContext context) {
    return Card(
      elevation: 0,
      color: Colors.transparent,
      surfaceTintColor: Colors.transparent,
      margin: const EdgeInsets.all(0),
      child: Stack(
        fit: StackFit.passthrough,
        alignment: Alignment.bottomCenter,
        children: [
          child,
          Positioned.fill(
            child: Material(
              color: Colors.transparent,
              child: InkWell(
                onTap: onTap,
                onLongPress: onLongPress,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _AlbumCardText extends StatelessWidget {
  final Album album;
  final AlbumSubtitle subtitle;

  const _AlbumCardText({
    required this.album,
    required this.subtitle,
  });

  @override
  Widget build(BuildContext context) {
    final textTheme = Theme.of(context).textTheme;

    return Container(
      padding: const EdgeInsets.only(top: 4, bottom: 8),
      width: double.infinity,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          SizedBox(
            width: double.infinity,
            child: Text(
              album.name,
              maxLines: 1,
              softWrap: false,
              overflow: TextOverflow.fade,
              textAlign: TextAlign.start,
              style: textTheme.bodyMedium!.copyWith(
                fontWeight: FontWeight.bold,
              ),
            ),
          ),
          Text(
            [
              if (subtitle == AlbumSubtitle.artist)
                album.albumArtist
              else
                album.year?.toString(),
              AppLocalizations.of(context)
                  .resourcesSongCount(album.songCount),
            ].whereType<String>().where((e) => e.isNotEmpty).join(' · '),
            maxLines: 1,
            softWrap: false,
            overflow: TextOverflow.fade,
            textAlign: TextAlign.start,
            style: textTheme.bodySmall,
          ),
        ],
      ),
    );
  }
}

/// 单曲卡片：封面 + 歌名加粗 + 歌手，首页分区用。
class SongCard extends HookConsumerWidget {
  final Song song;
  final void Function()? onTap;

  const SongCard({
    super.key,
    required this.song,
    this.onTap,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final textTheme = Theme.of(context).textTheme;
    return ImageCard(
      onTap: onTap,
      onLongPress: () {
        showContextMenu(
          context: context,
          ref: ref,
          builder: (context) => BottomSheetMenu(
            child: SongContextMenu(song: song),
          ),
        );
      },
      child: Column(
        children: [
          song.albumId != null
              ? SongAlbumArt(song: song)
              : const CardClip(child: PlaceholderImage()),
          Container(
            padding: const EdgeInsets.only(top: 4, bottom: 8),
            width: double.infinity,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  song.title,
                  maxLines: 1,
                  softWrap: false,
                  overflow: TextOverflow.fade,
                  style: textTheme.bodyMedium!.copyWith(
                    fontWeight: FontWeight.bold,
                  ),
                ),
                Text(
                  song.artist ?? song.album ?? '',
                  maxLines: 1,
                  softWrap: false,
                  overflow: TextOverflow.fade,
                  style: textTheme.bodySmall,
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// 歌单卡片：与 AlbumCard 同规格（封面 + 名称加粗 + 歌曲数），
/// 媒体库播放列表网格用。
class PlaylistCard extends HookConsumerWidget {
  final Playlist playlist;
  final void Function()? onTap;

  const PlaylistCard({
    super.key,
    required this.playlist,
    this.onTap,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    ref.watch(playlistArtPaletteProvider(playlist.id));
    final cache = ref.watch(cacheServiceProvider).playlistArt(playlist);
    final textTheme = Theme.of(context).textTheme;
    return ImageCard(
      onTap: onTap,
      onLongPress: () {
        showContextMenu(
          context: context,
          ref: ref,
          builder: (context) => BottomSheetMenu(
            child: PlaylistContextMenu(playlist: playlist),
          ),
        );
      },
      child: Column(
        children: [
          CardClip(child: UriCacheInfoImage(cache: cache)),
          Container(
            padding: const EdgeInsets.only(top: 4, bottom: 8),
            width: double.infinity,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  playlist.name,
                  maxLines: 1,
                  softWrap: false,
                  overflow: TextOverflow.fade,
                  style: textTheme.bodyMedium!.copyWith(
                    fontWeight: FontWeight.bold,
                  ),
                ),
                Text(
                  AppLocalizations.of(context)
                      .resourcesSongCount(playlist.songCount),
                  maxLines: 1,
                  softWrap: false,
                  overflow: TextOverflow.fade,
                  style: textTheme.bodySmall,
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class AlbumListTile extends HookConsumerWidget {
  final Album album;
  final void Function()? onTap;

  const AlbumListTile({
    super.key,
    required this.album,
    this.onTap,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final artist = ref.watch(albumProvider(album.artistId!)).valueOrNull;

    return ListTile(
      leading: AlbumArt(album: album),
      title: Text(album.name, style: const TextStyle(fontWeight: FontWeight.bold)),
      subtitle: Text(
        [
          album.albumArtist ?? artist?.name,
          AppLocalizations.of(context).resourcesSongCount(album.songCount),
        ].whereType<String>().where((e) => e.isNotEmpty).join(' · '),
      ),
      onTap: onTap,
      onLongPress: () {
        showContextMenu(
          context: context,
          ref: ref,
          builder: (context) => BottomSheetMenu(
            size: MenuSize.small,
            child: AlbumContextMenu(album: album),
          ),
        );
      },
    );
  }
}

class ArtistListTile extends HookConsumerWidget {
  final Artist artist;
  final void Function()? onTap;

  const ArtistListTile({
    super.key,
    required this.artist,
    this.onTap,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return ListTile(
      leading: CircleClip(
        child: ArtistArtImage(artistId: artist.id),
      ),
      title: Text(artist.name, style: const TextStyle(fontWeight: FontWeight.bold)),
      subtitle: Text(AppLocalizations.of(context).resourcesAlbumCount(
        artist.albumCount,
      )),
      onTap: onTap,
      onLongPress: () {
        showContextMenu(
          context: context,
          ref: ref,
          builder: (context) => BottomSheetMenu(
            size: MenuSize.small,
            child: ArtistContextMenu(artist: artist),
          ),
        );
      },
    );
  }
}

class PlaylistListTile extends HookConsumerWidget {
  final Playlist playlist;
  final void Function()? onTap;

  const PlaylistListTile({
    super.key,
    required this.playlist,
    this.onTap,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    // generate the palette used in other views ahead of time
    ref.watch(playlistArtPaletteProvider(playlist.id));
    final cache = ref.watch(cacheServiceProvider).playlistArt(playlist);

    return ListTile(
      leading: CardClip(
        child: UriCacheInfoImage(cache: cache),
      ),
      title: Text(playlist.name, style: const TextStyle(fontWeight: FontWeight.bold)),
      subtitle: Text(AppLocalizations.of(context).resourcesSongCount(
        playlist.songCount,
      )),
      onTap: onTap,
      onLongPress: () {
        showContextMenu(
          context: context,
          ref: ref,
          builder: (context) => BottomSheetMenu(
            size: MenuSize.small,
            child: PlaylistContextMenu(playlist: playlist),
          ),
        );
      },
    );
  }
}

class SongListTile extends HookConsumerWidget {
  final Song song;
  final void Function()? onTap;
  final bool image;

  const SongListTile({
    super.key,
    required this.song,
    this.onTap,
    this.image = false,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    // 收藏状态以数据库为准：列表 item 是分页快照，不订阅 DB 流的话
    // 一处收藏后这里图标不变、再点还是按旧状态 toggle，看起来像点不动。
    // 注意区分「流未就绪」与「已加载且未收藏」：后者 starred 本就是 null，
    // 不能再退回快照，否则别处取消收藏后这里清不掉。
    final liveSong = ref.watch(songProvider(song.id).select(
      (value) => value.valueOrNull,
    ));
    final starredAt = liveSong != null ? liveSong.starred : song.starred;
    return Material(
      type: MaterialType.transparency,
      child: ListTile(
        title: _SongTitle(song: song),
        subtitle: _SongSubtitle(song: song),
        leading: image ? SongAlbumArt(song: song) : null,
        trailing: IconButton(
          tooltip: starredAt != null
              ? AppLocalizations.of(context).actionsUnstar
              : AppLocalizations.of(context).actionsStar,
          icon: Icon(
            starredAt != null
                ? Icons.favorite_rounded
                : Icons.favorite_border_rounded,
            size: 28,
            color: starredAt != null
                ? const Color(0xFFE53935)
                : null,
          ),
          onPressed: () async {
            try {
              await ref.read(starServiceProvider).toggle(
                    type: StarrableType.song,
                    id: song.id,
                    isStarred: starredAt != null,
                    starredAt: starredAt,
                  );
            } catch (e) {
              if (context.mounted) {
                showErrorSnackbar(context, e.toString());
              }
            }
          },
        ),
        onTap: onTap,
        onLongPress: () {
          showContextMenu(
            context: context,
            ref: ref,
            builder: (context) => BottomSheetMenu(
              child: SongContextMenu(song: song),
            ),
          );
        },
      ),
    );
  }
}

class _SongSubtitle extends HookConsumerWidget {
  final Song song;

  const _SongSubtitle({
    required this.song,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final downloadTaskId = ref.watch(songProvider(song.id).select(
      (value) => value.valueOrNull?.downloadTaskId,
    ));
    final downloadFilePath = ref.watch(songProvider(song.id).select(
      (value) => value.valueOrNull?.downloadFilePath,
    ));
    final download = ref.watch(downloadServiceProvider.select(
      (value) => value.downloads.firstWhereOrNull(
        (e) => e.taskId == downloadTaskId,
      ),
    ));

    final inheritedStyle = DefaultTextStyle.of(context).style;

    Widget? downloadIndicator;
    if (downloadFilePath != null) {
      downloadIndicator = const Padding(
        padding: EdgeInsetsDirectional.only(end: 3),
        child: Icon(
          Icons.download_done_rounded,
          size: 20,
        ),
      );
    } else if (downloadTaskId != null || download != null) {
      downloadIndicator = Padding(
        padding: const EdgeInsetsDirectional.only(start: 4, end: 9),
        child: SizedBox(
          height: 10,
          width: 10,
          child: CircularProgressIndicator(
            strokeWidth: 2,
            value: download != null && download.progress > 0
                ? download.progress / 100
                : null,
          ),
        ),
      );
    }

    return Row(
      // 确保图标、标签和文字能在同一水平线上垂直居中对齐
      crossAxisAlignment: CrossAxisAlignment.center,
      children: [
        if (downloadIndicator != null) downloadIndicator,
        
        // 动态判断：只有当这首歌真的有 format 信息时，才显示音质标签
        if (song.format != null && song.format!.isNotEmpty)
          AudioQualityBadge(
            format: song.format!, 
            bitrate: song.bitRate, 
          ),
        
        Expanded(
          child: Text(
            song.artist ?? song.album ?? '',
            maxLines: 1,
            softWrap: false,
            overflow: TextOverflow.fade,
            style: TextStyle(
              color: inheritedStyle.color,
            ),
          ),
        ),
      ],
    );
  }
}

class _SongTitle extends HookConsumerWidget {
  final Song song;

  const _SongTitle({
    required this.song,
  });

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final mediaItem = ref.watch(mediaItemProvider).valueOrNull;
    final mediaItemData = ref.watch(mediaItemDataProvider);
    final inheritedStyle = DefaultTextStyle.of(context).style;
    final theme = Theme.of(context);
    final queueContext = QueueContext.maybeOf(context);

    final playing = mediaItem != null &&
        mediaItemData != null &&
        mediaItem.id == song.id &&
        mediaItemData.contextId == queueContext?.id &&
        mediaItemData.contextType == queueContext?.type;

    return Row(
      children: [
        if (playing)
          Padding(
            padding: const EdgeInsetsDirectional.only(end: 2),
            child: Icon(
              Icons.play_arrow_rounded,
              size: 18,
              color: theme.colorScheme.primary,
            ),
          ),
        Expanded(
          child: Text(
            song.title,
            maxLines: 1,
            softWrap: false,
            overflow: TextOverflow.fade,
            style: TextStyle(
              color: playing ? theme.colorScheme.primary : inheritedStyle.color,
              fontWeight: FontWeight.bold,
            ),
          ),
        ),
      ],
    );
  }
}

class FabPadding extends HookConsumerWidget {
  const FabPadding({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    // extendBody 后列表延伸到悬浮播放条+导航栏后面，
    // 末尾留白需把最后一项顶到播放条/FAB 之上。
    final hasBar = ref.watch(mediaItemProvider).valueOrNull != null;
    return SizedBox(height: hasBar ? 168 : 86);
  }
}

class AudioQualityBadge extends StatelessWidget {
  final String format; // 例如 'MP3', 'FLAC'
  final int? bitrate;  // 例如 320, 1000

  const AudioQualityBadge({
    super.key,
    required this.format,
    this.bitrate,
  });

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    // 自动拼接格式和质量
    final upperFormat = format.toUpperCase();
    final qualityText =
        bitrate != null ? '$upperFormat ${bitrate}K' : upperFormat;

    return Container(
      // 如果你放在艺术家前面，右侧留出间距；如果放在歌名后面，改为 left: 6
      margin: const EdgeInsets.only(right: 6, top: 1), 
      padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 1),
      decoration: BoxDecoration(
        // ✨ 精致的边框设计 (Border)
        border: Border.all(
          color: theme.colorScheme.primary.withOpacity(0.6),
          width: 0.8,
        ),
        // 微微的圆角显得不那么生硬
        borderRadius: BorderRadius.circular(4), 
      ),
      child: Text(
        qualityText,
        style: TextStyle(
          fontSize: 9, // 字体要小，保持标签的精致感
          color: theme.colorScheme.primary,
          fontWeight: FontWeight.bold,
          height: 1.1, // 收紧行高，使边框更贴合文字
        ),
      ),
    );
  }
}
