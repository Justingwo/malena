package com.malena.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "malena_settings")

/** 服务器配置存取（第一阶段用 DataStore；后续阶段引入 Room 做媒体库缓存） */
class ServerRepository(private val context: Context) {

    private object Keys {
        val NAME = stringPreferencesKey("server_name")
        val ADDRESS = stringPreferencesKey("server_address")
        val USERNAME = stringPreferencesKey("server_username")
        val PASSWORD = stringPreferencesKey("server_password")
        val TOKEN_AUTH = stringPreferencesKey("server_token_auth")
    }

    val client = SubsonicClient()

    private val _configFlow = MutableStateFlow<ServerConfig?>(null)
    val configFlow: kotlinx.coroutines.flow.StateFlow<ServerConfig?> = _configFlow

    suspend fun load() {
        val prefs = context.dataStore.data.first()
        val addr = prefs[Keys.ADDRESS] ?: return
        val cfg = ServerConfig(
            name = prefs[Keys.NAME] ?: "Server",
            address = addr,
            username = prefs[Keys.USERNAME] ?: "",
            password = prefs[Keys.PASSWORD] ?: "",
            useTokenAuth = prefs[Keys.TOKEN_AUTH] != "false",
        )
        _configFlow.value = cfg
        client.config = cfg
    }

    suspend fun save(cfg: ServerConfig) {
        context.dataStore.edit { p ->
            p[Keys.NAME] = cfg.name
            p[Keys.ADDRESS] = cfg.address
            p[Keys.USERNAME] = cfg.username
            p[Keys.PASSWORD] = cfg.password
            p[Keys.TOKEN_AUTH] = cfg.useTokenAuth.toString()
        }
        _configFlow.value = cfg
        client.config = cfg
    }

    suspend fun clear() {
        context.dataStore.edit { it.clear() }
        _configFlow.value = null
        client.config = null
    }

    // ---------- Subsonic API 封装 ----------

    suspend fun ping(cfg: ServerConfig) {
        client.config = cfg
        try {
            client.ping()
        } finally {
            client.config = _configFlow.value
        }
    }

    suspend fun getArtists(): List<Artist> {
        val root = client.get("getArtists")
        val indexes = root.first("artists")?.all("index") ?: emptyList()
        return indexes.flatMap { idx ->
            idx.all("artist").map {
                Artist(
                    id = it.attrs["id"] ?: "",
                    name = it.attrs["name"] ?: "",
                    albumCount = it.attrs["albumCount"]?.toIntOrNull() ?: 0,
                )
            }
        }
    }

    suspend fun getAlbumList(
        type: String,
        size: Int = 40,
        offset: Int = 0,
        genre: String? = null,
    ): List<Album> {
        val root = client.get(
            "getAlbumList2",
            mapOf("type" to type, "size" to size.toString(), "offset" to offset.toString(), "genre" to genre),
        )
        return root.first("albumList2")?.all("album")?.map { it.toAlbum() } ?: emptyList()
    }

    /** 流派列表（媒体库筛选器用） */
    suspend fun getGenres(): List<Genre> {
        val root = client.get("getGenres")
        return root.first("genres")?.all("genre")?.map {
            Genre(
                name = it.attrs["value"] ?: it.attrs["name"] ?: "",
                albumCount = it.attrs["albumCount"]?.toIntOrNull() ?: 0,
                songCount = it.attrs["songCount"]?.toIntOrNull() ?: 0,
            )
        }?.filter { it.name.isNotEmpty() } ?: emptyList()
    }

    // ---------- 收藏 ----------

    /** 收藏（id 可重复传多个：歌曲/专辑/艺术家均可） */
    suspend fun star(ids: List<String>) {
        if (ids.isEmpty()) return
        client.get("star", extraList = ids.map { "id" to it })
    }

    suspend fun unstar(ids: List<String>) {
        if (ids.isEmpty()) return
        client.get("unstar", extraList = ids.map { "id" to it })
    }

    /** 收藏的歌曲/专辑/艺术家（getStarred2） */
    suspend fun getStarred(): StarredData {
        val root = client.get("getStarred2")
        val node = root.first("starred2")
        return StarredData(
            artists = node?.all("artist")?.map { Artist(it.attrs["id"] ?: "", it.attrs["name"] ?: "", it.attrs["albumCount"]?.toIntOrNull() ?: 0) } ?: emptyList(),
            albums = node?.all("album")?.map { it.toAlbum() } ?: emptyList(),
            songs = node?.all("song")?.map { it.toSong() } ?: emptyList(),
        )
    }

    /** 当前收藏的全部 id 集合（判断某首歌是否已收藏用） */
    suspend fun starredIds(): Set<String> {
        val s = getStarred()
        return buildSet {
            addAll(s.songs.map { it.id })
            addAll(s.albums.map { it.id })
            addAll(s.artists.map { it.id })
        }
    }

    // ---------- Scrobbling ----------

    /** 上报播放记录（submission=false 表示正在播放，true 表示播放完成） */
    suspend fun scrobble(songId: String, submission: Boolean = true) {
        try {
            client.get("scrobble", mapOf("id" to songId, "submission" to submission.toString()))
        } catch (_: Exception) {
            // 上报失败不影响播放
        }
    }

    suspend fun getAlbum(id: String): Pair<Album, List<Song>> {
        val root = client.get("getAlbum", mapOf("id" to id))
        val albumNode = root.first("album") ?: throw SubsonicException(-1, "专辑不存在")
        return albumNode.toAlbum() to albumNode.all("song").map { it.toSong() }
    }

    suspend fun getArtist(id: String): Pair<Artist, List<Album>> {
        val root = client.get("getArtist", mapOf("id" to id))
        val artistNode = root.first("artist") ?: throw SubsonicException(-1, "艺术家不存在")
        val artist = Artist(
            id = artistNode.attrs["id"] ?: id,
            name = artistNode.attrs["name"] ?: "",
            albumCount = artistNode.attrs["albumCount"]?.toIntOrNull() ?: 0,
        )
        return artist to artistNode.all("album").map { it.toAlbum() }
    }

    suspend fun getPlaylists(): List<Playlist> {
        val root = client.get("getPlaylists")
        return root.first("playlists")?.all("playlist")?.map {
            Playlist(
                id = it.attrs["id"] ?: "",
                name = it.attrs["name"] ?: "",
                songCount = it.attrs["songCount"]?.toIntOrNull() ?: 0,
                coverArt = it.attrs["coverArt"],
            )
        } ?: emptyList()
    }

    suspend fun getPlaylistSongs(id: String): List<Song> {
        val root = client.get("getPlaylist", mapOf("id" to id))
        return root.first("playlist")?.all("entry")?.map { it.toSong() } ?: emptyList()
    }

    /** 新建播放列表，返回新列表 id */
    suspend fun createPlaylist(name: String): String {
        val root = client.get("createPlaylist", mapOf("name" to name))
        return root.first("playlist")?.attrs?.get("id") ?: ""
    }

    suspend fun deletePlaylist(id: String) {
        client.get("deletePlaylist", mapOf("id" to id))
    }

    /** 向播放列表追加歌曲（先取现有曲目再 updatePlaylist） */
    suspend fun addToPlaylist(playlistId: String, songIds: List<String>) {
        if (songIds.isEmpty()) return
        val existing = getPlaylistSongs(playlistId)
        val extraList = buildList {
            add("playlistId" to playlistId)
            existing.forEach { add("songIdToAdd" to it.id) }
            songIds.forEach { add("songIdToAdd" to it) }
        }
        client.get("updatePlaylist", extraList = extraList)
    }

    /** 从播放列表移除指定位置的曲目（songIndex 为 getPlaylistSongs 中的下标） */
    suspend fun removeFromPlaylist(playlistId: String, songIndex: Int) {
        client.get(
            "updatePlaylist",
            extraList = listOf("playlistId" to playlistId, "songIndexToRemove" to songIndex.toString()),
        )
    }

    suspend fun search(query: String): Triple<List<Artist>, List<Album>, List<Song>> {
        val root = client.get("search3", mapOf("query" to query, "artistCount" to "10", "albumCount" to "20", "songCount" to "30"))
        val res = root.first("searchResult3")
        val artists = res?.all("artist")?.map { Artist(it.attrs["id"] ?: "", it.attrs["name"] ?: "", it.attrs["albumCount"]?.toIntOrNull() ?: 0) } ?: emptyList()
        val albums = res?.all("album")?.map { it.toAlbum() } ?: emptyList()
        val songs = res?.all("song")?.map { it.toSong() } ?: emptyList()
        return Triple(artists, albums, songs)
    }

    private fun XmlNode.toAlbum() = Album(
        id = attrs["id"] ?: "",
        name = attrs["name"] ?: attrs["title"] ?: "",
        artist = attrs["artist"],
        artistId = attrs["artistId"],
        coverArt = attrs["coverArt"],
        year = attrs["year"]?.toIntOrNull(),
        songCount = attrs["songCount"]?.toIntOrNull() ?: 0,
        duration = attrs["duration"]?.toIntOrNull() ?: 0,
    )

    private fun XmlNode.toSong() = Song(
        id = attrs["id"] ?: "",
        title = attrs["title"] ?: "",
        artist = attrs["artist"],
        artistId = attrs["artistId"],
        albumId = attrs["albumId"],
        album = attrs["album"],
        duration = attrs["duration"]?.toIntOrNull() ?: 0,
        track = attrs["track"]?.toIntOrNull() ?: 0,
        coverArt = attrs["coverArt"],
    )
}
