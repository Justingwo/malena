// GENERATED CODE - DO NOT MODIFY BY HAND

// **************************************************************************
// AutoRouterGenerator
// **************************************************************************

// ignore_for_file: type=lint
// coverage:ignore-file

part of 'app_router.dart';

abstract class _$AppRouter extends RootStackRouter {
  // ignore: unused_element
  _$AppRouter({super.navigatorKey});

  @override
  final Map<String, PageFactory> pagesMap = {
    AlbumSongsRoute.name: (routeData) {
      final pathParams = routeData.inheritedPathParams;
      final args = routeData.argsAs<AlbumSongsRouteArgs>(
          orElse: () => AlbumSongsRouteArgs(id: pathParams.getString('id')));
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: AlbumSongsPage(
          key: args.key,
          id: args.id,
        ),
      );
    },
    ArtistRoute.name: (routeData) {
      final pathParams = routeData.inheritedPathParams;
      final args = routeData.argsAs<ArtistRouteArgs>(
          orElse: () => ArtistRouteArgs(id: pathParams.getString('id')));
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: ArtistPage(
          key: args.key,
          id: args.id,
        ),
      );
    },
    BottomNavTabsRoute.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const BottomNavTabsPage(),
      );
    },
    BrowseRoute.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const BrowsePage(),
      );
    },
    BrowseRouter.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const BrowseRouterPage(),
      );
    },
    GenreSongsRoute.name: (routeData) {
      final pathParams = routeData.inheritedPathParams;
      final args = routeData.argsAs<GenreSongsRouteArgs>(
          orElse: () =>
              GenreSongsRouteArgs(genre: pathParams.getString('genre')));
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: GenreSongsPage(
          key: args.key,
          genre: args.genre,
        ),
      );
    },
    LibraryAlbumsRoute.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const LibraryAlbumsPage(),
      );
    },
    LibraryArtistsRoute.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const LibraryArtistsPage(),
      );
    },
    LibraryPlaylistsRoute.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const LibraryPlaylistsPage(),
      );
    },
    LibraryRouter.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const LibraryRouterPage(),
      );
    },
    LibrarySongsRoute.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const LibrarySongsPage(),
      );
    },
    LibraryTabsRoute.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const LibraryTabsPage(),
      );
    },
    NowPlayingRoute.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const NowPlayingPage(),
      );
    },
    PlaylistSongsRoute.name: (routeData) {
      final pathParams = routeData.inheritedPathParams;
      final args = routeData.argsAs<PlaylistSongsRouteArgs>(
          orElse: () => PlaylistSongsRouteArgs(id: pathParams.getString('id')));
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: PlaylistSongsPage(
          key: args.key,
          id: args.id,
        ),
      );
    },
    RootRouter.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const RootRouterPage(),
      );
    },
    SearchRoute.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const SearchPage(),
      );
    },
    SearchRouter.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const SearchRouterPage(),
      );
    },
    SettingsRoute.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const SettingsPage(),
      );
    },
    SettingsRouter.name: (routeData) {
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: const SettingsRouterPage(),
      );
    },
    SourceRoute.name: (routeData) {
      final pathParams = routeData.inheritedPathParams;
      final args = routeData.argsAs<SourceRouteArgs>(
          orElse: () => SourceRouteArgs(id: pathParams.optInt('id')));
      return AutoRoutePage<dynamic>(
        routeData: routeData,
        child: SourcePage(
          key: args.key,
          id: args.id,
        ),
      );
    },
  };
}

/// generated route for
/// [AlbumSongsPage]
class AlbumSongsRoute extends PageRouteInfo<AlbumSongsRouteArgs> {
  AlbumSongsRoute({
    Key? key,
    required String id,
    List<PageRouteInfo>? children,
  }) : super(
          AlbumSongsRoute.name,
          args: AlbumSongsRouteArgs(
            key: key,
            id: id,
          ),
          rawPathParams: {'id': id},
          initialChildren: children,
        );

  static const String name = 'AlbumSongsRoute';

  static const PageInfo<AlbumSongsRouteArgs> page =
      PageInfo<AlbumSongsRouteArgs>(name);
}

class AlbumSongsRouteArgs {
  const AlbumSongsRouteArgs({
    this.key,
    required this.id,
  });

  final Key? key;

  final String id;

  @override
  String toString() {
    return 'AlbumSongsRouteArgs{key: $key, id: $id}';
  }
}

/// generated route for
/// [ArtistPage]
class ArtistRoute extends PageRouteInfo<ArtistRouteArgs> {
  ArtistRoute({
    Key? key,
    required String id,
    List<PageRouteInfo>? children,
  }) : super(
          ArtistRoute.name,
          args: ArtistRouteArgs(
            key: key,
            id: id,
          ),
          rawPathParams: {'id': id},
          initialChildren: children,
        );

  static const String name = 'ArtistRoute';

  static const PageInfo<ArtistRouteArgs> page = PageInfo<ArtistRouteArgs>(name);
}

class ArtistRouteArgs {
  const ArtistRouteArgs({
    this.key,
    required this.id,
  });

  final Key? key;

  final String id;

  @override
  String toString() {
    return 'ArtistRouteArgs{key: $key, id: $id}';
  }
}

/// generated route for
/// [BottomNavTabsPage]
class BottomNavTabsRoute extends PageRouteInfo<void> {
  const BottomNavTabsRoute({List<PageRouteInfo>? children})
      : super(
          BottomNavTabsRoute.name,
          initialChildren: children,
        );

  static const String name = 'BottomNavTabsRoute';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [BrowsePage]
class BrowseRoute extends PageRouteInfo<void> {
  const BrowseRoute({List<PageRouteInfo>? children})
      : super(
          BrowseRoute.name,
          initialChildren: children,
        );

  static const String name = 'BrowseRoute';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [BrowseRouterPage]
class BrowseRouter extends PageRouteInfo<void> {
  const BrowseRouter({List<PageRouteInfo>? children})
      : super(
          BrowseRouter.name,
          initialChildren: children,
        );

  static const String name = 'BrowseRouter';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [GenreSongsPage]
class GenreSongsRoute extends PageRouteInfo<GenreSongsRouteArgs> {
  GenreSongsRoute({
    Key? key,
    required String genre,
    List<PageRouteInfo>? children,
  }) : super(
          GenreSongsRoute.name,
          args: GenreSongsRouteArgs(
            key: key,
            genre: genre,
          ),
          rawPathParams: {'genre': genre},
          initialChildren: children,
        );

  static const String name = 'GenreSongsRoute';

  static const PageInfo<GenreSongsRouteArgs> page =
      PageInfo<GenreSongsRouteArgs>(name);
}

class GenreSongsRouteArgs {
  const GenreSongsRouteArgs({
    this.key,
    required this.genre,
  });

  final Key? key;

  final String genre;

  @override
  String toString() {
    return 'GenreSongsRouteArgs{key: $key, genre: $genre}';
  }
}

/// generated route for
/// [LibraryAlbumsPage]
class LibraryAlbumsRoute extends PageRouteInfo<void> {
  const LibraryAlbumsRoute({List<PageRouteInfo>? children})
      : super(
          LibraryAlbumsRoute.name,
          initialChildren: children,
        );

  static const String name = 'LibraryAlbumsRoute';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [LibraryArtistsPage]
class LibraryArtistsRoute extends PageRouteInfo<void> {
  const LibraryArtistsRoute({List<PageRouteInfo>? children})
      : super(
          LibraryArtistsRoute.name,
          initialChildren: children,
        );

  static const String name = 'LibraryArtistsRoute';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [LibraryPlaylistsPage]
class LibraryPlaylistsRoute extends PageRouteInfo<void> {
  const LibraryPlaylistsRoute({List<PageRouteInfo>? children})
      : super(
          LibraryPlaylistsRoute.name,
          initialChildren: children,
        );

  static const String name = 'LibraryPlaylistsRoute';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [LibraryRouterPage]
class LibraryRouter extends PageRouteInfo<void> {
  const LibraryRouter({List<PageRouteInfo>? children})
      : super(
          LibraryRouter.name,
          initialChildren: children,
        );

  static const String name = 'LibraryRouter';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [LibrarySongsPage]
class LibrarySongsRoute extends PageRouteInfo<void> {
  const LibrarySongsRoute({List<PageRouteInfo>? children})
      : super(
          LibrarySongsRoute.name,
          initialChildren: children,
        );

  static const String name = 'LibrarySongsRoute';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [LibraryTabsPage]
class LibraryTabsRoute extends PageRouteInfo<void> {
  const LibraryTabsRoute({List<PageRouteInfo>? children})
      : super(
          LibraryTabsRoute.name,
          initialChildren: children,
        );

  static const String name = 'LibraryTabsRoute';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [NowPlayingPage]
class NowPlayingRoute extends PageRouteInfo<void> {
  const NowPlayingRoute({List<PageRouteInfo>? children})
      : super(
          NowPlayingRoute.name,
          initialChildren: children,
        );

  static const String name = 'NowPlayingRoute';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [PlaylistSongsPage]
class PlaylistSongsRoute extends PageRouteInfo<PlaylistSongsRouteArgs> {
  PlaylistSongsRoute({
    Key? key,
    required String id,
    List<PageRouteInfo>? children,
  }) : super(
          PlaylistSongsRoute.name,
          args: PlaylistSongsRouteArgs(
            key: key,
            id: id,
          ),
          rawPathParams: {'id': id},
          initialChildren: children,
        );

  static const String name = 'PlaylistSongsRoute';

  static const PageInfo<PlaylistSongsRouteArgs> page =
      PageInfo<PlaylistSongsRouteArgs>(name);
}

class PlaylistSongsRouteArgs {
  const PlaylistSongsRouteArgs({
    this.key,
    required this.id,
  });

  final Key? key;

  final String id;

  @override
  String toString() {
    return 'PlaylistSongsRouteArgs{key: $key, id: $id}';
  }
}

/// generated route for
/// [RootRouterPage]
class RootRouter extends PageRouteInfo<void> {
  const RootRouter({List<PageRouteInfo>? children})
      : super(
          RootRouter.name,
          initialChildren: children,
        );

  static const String name = 'RootRouter';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [SearchPage]
class SearchRoute extends PageRouteInfo<void> {
  const SearchRoute({List<PageRouteInfo>? children})
      : super(
          SearchRoute.name,
          initialChildren: children,
        );

  static const String name = 'SearchRoute';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [SearchRouterPage]
class SearchRouter extends PageRouteInfo<void> {
  const SearchRouter({List<PageRouteInfo>? children})
      : super(
          SearchRouter.name,
          initialChildren: children,
        );

  static const String name = 'SearchRouter';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [SettingsPage]
class SettingsRoute extends PageRouteInfo<void> {
  const SettingsRoute({List<PageRouteInfo>? children})
      : super(
          SettingsRoute.name,
          initialChildren: children,
        );

  static const String name = 'SettingsRoute';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [SettingsRouterPage]
class SettingsRouter extends PageRouteInfo<void> {
  const SettingsRouter({List<PageRouteInfo>? children})
      : super(
          SettingsRouter.name,
          initialChildren: children,
        );

  static const String name = 'SettingsRouter';

  static const PageInfo<void> page = PageInfo<void>(name);
}

/// generated route for
/// [SourcePage]
class SourceRoute extends PageRouteInfo<SourceRouteArgs> {
  SourceRoute({
    Key? key,
    int? id,
    List<PageRouteInfo>? children,
  }) : super(
          SourceRoute.name,
          args: SourceRouteArgs(
            key: key,
            id: id,
          ),
          rawPathParams: {'id': id},
          initialChildren: children,
        );

  static const String name = 'SourceRoute';

  static const PageInfo<SourceRouteArgs> page = PageInfo<SourceRouteArgs>(name);
}

class SourceRouteArgs {
  const SourceRouteArgs({
    this.key,
    this.id,
  });

  final Key? key;

  final int? id;

  @override
  String toString() {
    return 'SourceRouteArgs{key: $key, id: $id}';
  }
}

