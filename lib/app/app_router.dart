// ignore_for_file: use_key_in_widget_constructors

import 'dart:async';

import 'package:auto_route/auto_route.dart';
import 'package:flutter/material.dart';

import 'pages/artist_page.dart';
import 'pages/bottom_nav_page.dart';
import 'pages/browse_page.dart';
import 'pages/library_albums_page.dart';
import 'pages/library_artists_page.dart';
import 'pages/library_page.dart';
import 'pages/library_playlists_page.dart';
import 'pages/library_songs_page.dart';
import 'pages/now_playing_page.dart';
import 'pages/search_page.dart';
import 'pages/settings_page.dart';
import 'pages/songs_page.dart';
import 'pages/source_page.dart';

part 'app_router.gr.dart';

const kCustomTransitionBuilder = TransitionsBuilders.slideRightWithFade;
const kCustomTransitionDuration = 160;

final itemRoutes = [
  CustomRoute(
    path: 'album/:id',
    page: AlbumSongsRoute.page,
    transitionsBuilder: kCustomTransitionBuilder,
    durationInMilliseconds: kCustomTransitionDuration,
    reverseDurationInMilliseconds: kCustomTransitionDuration,
  ),
  CustomRoute(
    path: 'artist/:id',
    page: ArtistRoute.page,
    transitionsBuilder: kCustomTransitionBuilder,
    durationInMilliseconds: kCustomTransitionDuration,
    reverseDurationInMilliseconds: kCustomTransitionDuration,
  ),
  CustomRoute(
    path: 'playlist/:id',
    page: PlaylistSongsRoute.page,
    transitionsBuilder: kCustomTransitionBuilder,
    durationInMilliseconds: kCustomTransitionDuration,
    reverseDurationInMilliseconds: kCustomTransitionDuration,
  ),
  CustomRoute(
    path: 'genre/:genre',
    page: GenreSongsRoute.page,
    transitionsBuilder: kCustomTransitionBuilder,
    durationInMilliseconds: kCustomTransitionDuration,
    reverseDurationInMilliseconds: kCustomTransitionDuration,
  ),
];

abstract class EmptyRouterPage extends AutoRouter {
  const EmptyRouterPage({super.key});
}

@AutoRouterConfig(replaceInRouteName: 'Page,Route')
class AppRouter extends _$AppRouter {
  @override
  List<AutoRoute> get routes => [
        AutoRoute(
          path: '/',
          page: RootRouter.page,
          children: [
            AutoRoute(
              path: '',
              page: BottomNavTabsRoute.page,
              children: [
                AutoRoute(
                  path: 'library',
                  page: LibraryRouter.page,
                  children: [
                    AutoRoute(
                      path: '',
                      page: LibraryTabsRoute.page,
                      children: [
                        AutoRoute(path: 'albums', page: LibraryAlbumsRoute.page),
                        AutoRoute(path: 'artists', page: LibraryArtistsRoute.page),
                        AutoRoute(path: 'playlists', page: LibraryPlaylistsRoute.page),
                        AutoRoute(path: 'songs', page: LibrarySongsRoute.page),
                      ],
                    ),
                    ...itemRoutes,
                  ],
                ),
                AutoRoute(
                  path: 'browse',
                  page: BrowseRouter.page,
                  children: [
                    AutoRoute(path: '', page: BrowseRoute.page),
                    ...itemRoutes,
                  ],
                ),
                AutoRoute(
                  path: 'search',
                  page: SearchRouter.page,
                  children: [
                    AutoRoute(path: '', page: SearchRoute.page),
                    ...itemRoutes,
                  ],
                ),
                AutoRoute(
                  path: 'settings',
                  page: SettingsRouter.page,
                  children: [
                    AutoRoute(path: '', page: SettingsRoute.page),
                    CustomRoute(
                      path: 'source/:id',
                      page: SourceRoute.page,
                      transitionsBuilder: kCustomTransitionBuilder,
                      durationInMilliseconds: kCustomTransitionDuration,
                      reverseDurationInMilliseconds: kCustomTransitionDuration,
                    ),
                  ],
                ),
              ],
            ),
          ],
        ),
        CustomRoute(
          path: '/now-playing',
          page: NowPlayingRoute.page,
          transitionsBuilder: TransitionsBuilders.slideBottom,
          durationInMilliseconds: 200,
          reverseDurationInMilliseconds: 160,
        ),
      ];
}

@RoutePage(name: 'RootRouter')
class RootRouterPage extends EmptyRouterPage {
  const RootRouterPage({super.key});
}

@RoutePage(name: 'LibraryRouter')
class LibraryRouterPage extends EmptyRouterPage {
  const LibraryRouterPage({super.key});
}

@RoutePage(name: 'BrowseRouter')
class BrowseRouterPage extends EmptyRouterPage {
  const BrowseRouterPage({super.key});
}

@RoutePage(name: 'SearchRouter')
class SearchRouterPage extends EmptyRouterPage {
  const SearchRouterPage({super.key});
}

@RoutePage(name: 'SettingsRouter')
class SettingsRouterPage extends EmptyRouterPage {
  const SettingsRouterPage({super.key});
}

class TabObserver extends AutoRouterObserver {
  final StreamController<String> _controller = StreamController.broadcast();
  Stream<String> get path => _controller.stream;

  @override
  void didInitTabRoute(TabPageRoute route, TabPageRoute? previousRoute) {
    _controller.add(route.path);
  }

  @override
  void didChangeTabRoute(TabPageRoute route, TabPageRoute previousRoute) {
    _controller.add(route.path);
  }
}

