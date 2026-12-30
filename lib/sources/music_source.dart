import 'package:rxdart/rxdart.dart';

import '../database/database.dart';
import '../models/music.dart';
import '../log.dart';

abstract class BaseMusicSource {
  int get id;

  Future<void> ping();

  Future<void> setStarred({
    required StarrableType type,
    required String id,
    required bool starred,
  });

  Stream<Iterable<AlbumsCompanion>> allAlbums();
  Stream<Iterable<ArtistsCompanion>> allArtists();
  Stream<Iterable<PlaylistWithSongsCompanion>> allPlaylists();
  Stream<Iterable<SongsCompanion>> allSongs();

  Uri streamUri(String songId);
  Uri downloadUri(String songId);

  Uri coverArtUri(String coverArtId, {bool thumbnail = true});
  Future<Uri?> artistArtUri(String artistId, {bool thumbnail = true});
}

class MusicSource implements BaseMusicSource {
  final BaseMusicSource _source;

  const MusicSource(this._source);

  @override
  Stream<Iterable<AlbumsCompanion>> allAlbums() {
    return _source
        .allAlbums()
        .doOnError((e, st) => log.severe('allAlbums', e, st));
  }

  @override
  Stream<Iterable<ArtistsCompanion>> allArtists() {
    return _source
        .allArtists()
        .doOnError((e, st) => log.severe('allArtists', e, st));
  }

  @override
  Stream<Iterable<PlaylistWithSongsCompanion>> allPlaylists() {
    return _source
        .allPlaylists()
        .doOnError((e, st) => log.severe('allPlaylists', e, st));
  }

  @override
  Stream<Iterable<SongsCompanion>> allSongs() {
    return _source
        .allSongs()
        .doOnError((e, st) => log.severe('allSongs', e, st));
  }

  @override
  Future<Uri?> artistArtUri(String artistId, {bool thumbnail = true}) {
    return _source.artistArtUri(artistId, thumbnail: thumbnail);
  }

  @override
  Uri coverArtUri(String coverArtId, {bool thumbnail = true}) =>
      _source.coverArtUri(coverArtId, thumbnail: thumbnail);

  @override
  Uri downloadUri(String songId) => _source.downloadUri(songId);

  @override
  int get id => _source.id;

  @override
  Future<void> ping() => _source.ping();

  @override
  Future<void> setStarred({
    required StarrableType type,
    required String id,
    required bool starred,
  }) {
    return _source.setStarred(type: type, id: id, starred: starred);
  }

  @override
  Uri streamUri(String songId) => _source.streamUri(songId);
}

