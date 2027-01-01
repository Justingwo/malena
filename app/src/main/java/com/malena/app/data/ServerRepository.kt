package com.malena.app.data

import android.content.Context
import com.malena.app.R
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
        val MODE = stringPreferencesKey("server_mode")
        val PUBLIC_ADDRESS = stringPreferencesKey("server_public_address")
        val LAN_ADDRESS = stringPreferencesKey("server_lan_address")
        val THEME = stringPreferencesKey("theme_mode")
        val LYRICS_SOURCE = stringPreferencesKey("lyrics_source")
        val STREAM_FORMAT = stringPreferencesKey("stream_format")
        val MAX_BITRATE = stringPreferencesKey("max_bitrate") // 旧版单档，迁移用
        val MAX_BITRATE_WIFI = stringPreferencesKey("max_bitrate_wifi")
        val MAX_BITRATE_MOBILE = stringPreferencesKey("max_bitrate_mobile")
    }

    val client = SubsonicClient(context)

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
            mode = runCatching { ServerMode.valueOf(prefs[Keys.MODE] ?: "PUBLIC") }.getOrDefault(ServerMode.PUBLIC),
            publicAddress = prefs[Keys.PUBLIC_ADDRESS] ?: addr,
            lanAddress = prefs[Keys.LAN_ADDRESS] ?: "",
        )
        _configFlow.value = cfg
        client.applyConfig(cfg)
        // 混合模式启动选路：先探局域网，不通切公网
        if (cfg.mode == ServerMode.HYBRID) {
            for (cand in cfg.candidates()) if (client.probe(cand)) { client.activeAddress = cand; break }
        }
    }

    suspend fun save(cfg: ServerConfig) {
        context.dataStore.edit { p ->
            p[Keys.NAME] = cfg.name
            p[Keys.ADDRESS] = cfg.address
            p[Keys.USERNAME] = cfg.username
            p[Keys.PASSWORD] = cfg.password
            p[Keys.TOKEN_AUTH] = cfg.useTokenAuth.toString()
            p[Keys.MODE] = cfg.mode.name
            p[Keys.PUBLIC_ADDRESS] = cfg.publicAddress
            p[Keys.LAN_ADDRESS] = cfg.lanAddress
        }
        _configFlow.value = cfg
        client.applyConfig(cfg)
    }

    // 个性化/网络偏好（对齐 Flutter 设置页）
    private val _themeFlow = MutableStateFlow("material3")
    val themeFlow: kotlinx.coroutines.flow.StateFlow<String> = _themeFlow
    private val _lyricsFlow = MutableStateFlow("server")
    val lyricsFlow: kotlinx.coroutines.flow.StateFlow<String> = _lyricsFlow
    private val _formatFlow = MutableStateFlow("mp3")
    val formatFlow: kotlinx.coroutines.flow.StateFlow<String> = _formatFlow
    private val _bitrateWifiFlow = MutableStateFlow(0)
    val bitrateWifiFlow: kotlinx.coroutines.flow.StateFlow<Int> = _bitrateWifiFlow
    private val _bitrateMobileFlow = MutableStateFlow(0)
    val bitrateMobileFlow: kotlinx.coroutines.flow.StateFlow<Int> = _bitrateMobileFlow

    suspend fun loadPrefs() {
        val prefs = context.dataStore.data.first()
        _themeFlow.value = prefs[Keys.THEME] ?: "material3"
        _lyricsFlow.value = prefs[Keys.LYRICS_SOURCE] ?: "server"
        _formatFlow.value = prefs[Keys.STREAM_FORMAT] ?: "mp3"
        // 旧版单档值作为两档的初始值迁移
        val legacy = prefs[Keys.MAX_BITRATE]?.toIntOrNull() ?: 0
        _bitrateWifiFlow.value = prefs[Keys.MAX_BITRATE_WIFI]?.toIntOrNull() ?: legacy
        _bitrateMobileFlow.value = prefs[Keys.MAX_BITRATE_MOBILE]?.toIntOrNull() ?: legacy
        client.streamFormat = _formatFlow.value
        client.maxBitRateWifi = _bitrateWifiFlow.value
        client.maxBitRateMobile = _bitrateMobileFlow.value
    }
    suspend fun setTheme(v: String) { _themeFlow.value = v; context.dataStore.edit { it[Keys.THEME] = v } }
    suspend fun setLyricsSource(v: String) { _lyricsFlow.value = v; context.dataStore.edit { it[Keys.LYRICS_SOURCE] = v } }
    suspend fun setStreamFormat(v: String) { _formatFlow.value = v; client.streamFormat = v; context.dataStore.edit { it[Keys.STREAM_FORMAT] = v } }
    suspend fun setMaxBitRateWifi(v: Int) { _bitrateWifiFlow.value = v; client.maxBitRateWifi = v; context.dataStore.edit { it[Keys.MAX_BITRATE_WIFI] = v.toString() } }
    suspend fun setMaxBitRateMobile(v: Int) { _bitrateMobileFlow.value = v; client.maxBitRateMobile = v; context.dataStore.edit { it[Keys.MAX_BITRATE_MOBILE] = v.toString() } }

    suspend fun clear() {
        context.dataStore.edit { p -> p.remove(Keys.NAME); p.remove(Keys.ADDRESS); p.remove(Keys.USERNAME); p.remove(Keys.PASSWORD); p.remove(Keys.TOKEN_AUTH); p.remove(Keys.MODE); p.remove(Keys.PUBLIC_ADDRESS); p.remove(Keys.LAN_ADDRESS) }
        _configFlow.value = null
        client.applyConfig(null)
    }

    // ---------- Subsonic API 封装 ----------

    /** 登录验证：按候选顺序探测，任一通即成功并锁定为生效地址；全不通抛最后一个错误 */
    suspend fun ping(cfg: ServerConfig): String {
        val prev = client.config
        client.applyConfig(cfg)
        var last: Exception? = null
        try {
            for (cand in cfg.candidates()) {
                client.activeAddress = cand
                try { client.ping(); return cand } catch (e: Exception) { last = e }
            }
            throw last ?: Exception("no address")
        } finally {
            if (last != null && client.activeAddress !in cfg.candidates()) client.applyConfig(prev)
        }
    }

    /** 服务器信息（ping 返回：类型/服务器版本/API 版本/OpenSubsonic），设置页地址后展示 */
    suspend fun serverInfo(): String? = try {
        val a = client.ping().attrs
        val parts = mutableListOf<String>()
        a["type"]?.takeIf { it.isNotBlank() }?.let { t ->
            parts += t.replaceFirstChar { it.uppercase() } + (a["serverVersion"]?.let { " $it" } ?: "")
        } ?: a["serverVersion"]?.let { parts += it }
        a["version"]?.let { parts += "API $it" }
        if (a["openSubsonic"] == "true") parts += "OpenSubsonic"
        parts.joinToString(" · ").ifEmpty { null }
    } catch (_: Exception) { null }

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
                name = it.text.trim().ifEmpty { it.attrs["value"] ?: it.attrs["name"] ?: "" },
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
        val albumNode = root.first("album") ?: throw SubsonicException(-1, context.getString(R.string.error_album_missing))
        return albumNode.toAlbum() to albumNode.all("song").map { it.toSong() }
    }

    suspend fun getArtist(id: String): Pair<Artist, List<Album>> {
        val root = client.get("getArtist", mapOf("id" to id))
        val artistNode = root.first("artist") ?: throw SubsonicException(-1, context.getString(R.string.error_artist_missing))
        val artist = Artist(
            id = artistNode.attrs["id"] ?: id,
            name = artistNode.attrs["name"] ?: "",
            albumCount = artistNode.attrs["albumCount"]?.toIntOrNull() ?: 0,
        )
        return artist to artistNode.all("album").map { it.toAlbum() }
    }

    /** 歌手信息（getArtistInfo2）：简介/图片/相似歌手；服务器无数据时返回空信息 */
    suspend fun getArtistInfo(id: String): ArtistInfo {
        val root = client.get("getArtistInfo2", mapOf("id" to id, "count" to "20"))
        val node = root.first("artistInfo2") ?: return ArtistInfo()
        fun textOf(name: String) = node.first(name)?.text?.trim()?.ifEmpty { null }
        val bio = textOf("biography")?.let { raw ->
            // 简介常带 Last.fm 的 HTML 链接，转纯文本
            android.text.Html.fromHtml(raw, android.text.Html.FROM_HTML_MODE_LEGACY)
                .toString().trim().ifEmpty { null }
        }
        return ArtistInfo(
            biography = bio,
            imageUrl = textOf("largeImageUrl") ?: textOf("mediumImageUrl") ?: textOf("smallImageUrl"),
            similarArtists = node.all("similarArtist").map {
                Artist(
                    id = it.attrs["id"] ?: "",
                    name = it.attrs["name"] ?: "",
                    albumCount = it.attrs["albumCount"]?.toIntOrNull() ?: 0,
                    coverArt = it.attrs["coverArt"],
                )
            }.filter { it.id.isNotEmpty() && it.id != id },
        )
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

    /** 搜索（search3 分页：每类独立 count/offset，「查看更多」只翻该类，其余 count 传 0） */
    suspend fun search(
        query: String,
        artistCount: Int = 10, artistOffset: Int = 0,
        albumCount: Int = 20, albumOffset: Int = 0,
        songCount: Int = 30, songOffset: Int = 0,
    ): Triple<List<Artist>, List<Album>, List<Song>> {
        val root = client.get(
            "search3",
            mapOf(
                "query" to query,
                "artistCount" to artistCount.toString(), "artistOffset" to artistOffset.toString(),
                "albumCount" to albumCount.toString(), "albumOffset" to albumOffset.toString(),
                "songCount" to songCount.toString(), "songOffset" to songOffset.toString(),
            ),
        )
        val res = root.first("searchResult3")
        val artists = res?.all("artist")?.map { Artist(it.attrs["id"] ?: "", it.attrs["name"] ?: "", it.attrs["albumCount"]?.toIntOrNull() ?: 0) } ?: emptyList()
        val albums = res?.all("album")?.map { it.toAlbum() } ?: emptyList()
        val songs = res?.all("song")?.map { it.toSong() } ?: emptyList()
        // 匹配相关性重排：服务器 search3 全文匹配会把只沾边（歌手名/专辑名命中）的
        // 结果排在前面。按标题命中程度打分：完全相等 > 前缀 > 包含 > 歌手/专辑包含，
        // 归一化忽略大小写、空格与标点，中文按子串匹配。
        fun norm(s: String?) = s.orEmpty().lowercase().filter { it.isLetterOrDigit() }
        val q = norm(query)
        fun score(title: String?, vararg others: String?): Int {
            if (q.isEmpty()) return 0
            val ti = norm(title)
            return when {
                ti == q -> 100
                ti.startsWith(q) -> 80
                ti.contains(q) -> 60
                others.any { norm(it).contains(q) } -> 30
                else -> 0
            }
        }
        return Triple(
            artists.sortedByDescending { score(it.name) },
            albums.sortedByDescending { score(it.name, it.artist) },
            songs.sortedByDescending { score(it.title, it.artist, it.album) },
        )
    }

    suspend fun getRandomSongs(size: Int = 50): List<Song> {
        val root = client.get("getRandomSongs", mapOf("size" to size.toString()))
        return root.first("randomSongs")?.all("song")?.map { it.toSong() } ?: emptyList()
    }

    /** 相似歌曲（getSimilarSongs2，依赖服务器的相似度数据，可能为空） */
    suspend fun getSimilarSongs(id: String, count: Int = 50): List<Song> {
        val root = client.get("getSimilarSongs2", mapOf("id" to id, "count" to count.toString()))
        return root.first("similarSongs2")?.all("song")?.map { it.toSong() } ?: emptyList()
    }

    /** 歌手热门歌曲（getTopSongs，按歌手名） */
    suspend fun getTopSongs(artist: String, count: Int = 50): List<Song> {
        if (artist.isBlank()) return emptyList()
        val root = client.get("getTopSongs", mapOf("artist" to artist, "count" to count.toString()))
        return root.first("topSongs")?.all("song")?.map { it.toSong() } ?: emptyList()
    }

    /**
     * 电台续播取歌：相似歌曲优先，不足用歌手热门补，再不足用随机歌曲兜底。
     * excludeIds 为队列中已有歌曲，避免重复。
     */
    suspend fun radioSongs(
        seedId: String,
        artist: String?,
        excludeIds: Set<String>,
        count: Int = 20,
    ): List<Song> {
        val picked = mutableListOf<Song>()
        val seen = excludeIds.toMutableSet()
        fun take(songs: List<Song>) {
            for (song in songs) {
                if (picked.size >= count) return
                if (seen.add(song.id)) picked.add(song)
            }
        }
        try { take(getSimilarSongs(seedId, 50)) } catch (_: Exception) { }
        if (picked.size < count && !artist.isNullOrBlank()) {
            try { take(getTopSongs(artist, 50).shuffled()) } catch (_: Exception) { }
        }
        if (picked.size < count) {
            try { take(getRandomSongs(50)) } catch (_: Exception) { }
        }
        return picked
    }

    /**
     * 全量歌曲分页（对齐 Flutter 同步：search3 空查询 '""' + songOffset）。
     * 服务器不支持空查询时返回空，调用方改走专辑枚举兜底。
     */
    suspend fun getSongsPage(offset: Int, size: Int = 500): List<Song> {
        val root = client.get(
            "search3",
            mapOf(
                "query" to "\"\"",
                "songCount" to size.toString(),
                "songOffset" to offset.toString(),
                "artistCount" to "0",
                "albumCount" to "0",
            ),
        )
        return root.first("searchResult3")?.all("song")?.map { it.toSong() } ?: emptyList()
    }

    suspend fun getSongsByGenre(genre: String, count: Int = 100): List<Song> {
        val root = client.get("getSongsByGenre", mapOf("genre" to genre, "count" to count.toString()))
        return root.first("songsByGenre")?.all("song")?.map { it.toSong() } ?: emptyList()
    }

    /** 歌词：服务器 getLyricsBySongId -> getLyrics -> LRCLIB（按歌词源设置） */
    suspend fun getLyrics(song: Song): String? {
        when (_lyricsFlow.value) {
            "off" -> return null
            "lrclib" -> return lrclibLyrics(song)
        }
        try {
            val root = client.get("getLyricsBySongId", mapOf("id" to song.id))
            val candidates = root.first("lyricsList")?.all("structuredLyrics").orEmpty()
            // 优先同步歌词；line 的 start 属性是毫秒时间戳，必须保留，
            // 只取文字会让歌词页拿到无时间行、永远不高亮不滚动
            val structured = candidates.firstOrNull { it.attrs["synced"] == "true" }
                ?: candidates.firstOrNull { it.all("line").isNotEmpty() }
            val offsetMs = structured?.attrs?.get("offset")?.toLongOrNull() ?: 0L
            val lines = structured?.all("line")?.mapNotNull { line ->
                val text = line.text.trim()
                if (text.isEmpty()) return@mapNotNull null
                val startMs = line.attrs["start"]?.toLongOrNull()?.plus(offsetMs)?.coerceAtLeast(0L)
                if (startMs == null) text else {
                    val mm = startMs / 60_000
                    val ss = (startMs % 60_000) / 1000
                    val ms = startMs % 1000
                    "[%02d:%02d.%03d]%s".format(mm, ss, ms, text)
                }
            }
            if (!lines.isNullOrEmpty()) return lines.joinToString("\n")
        } catch (_: Exception) { }
        try {
            val root = client.get("getLyrics", mapOf("artist" to (song.artist ?: ""), "title" to song.title))
            val text = root.first("lyrics")?.text?.trim()
            if (!text.isNullOrEmpty()) return text
        } catch (_: Exception) { }
        return lrclibLyrics(song)
    }

    private suspend fun lrclibLyrics(song: Song): String? {
        val enc = { v: String -> java.net.URLEncoder.encode(v, "UTF-8") }
        val url = "https://lrclib.net/api/get?artist_name=" + enc(song.artist ?: "") +
            "&track_name=" + enc(song.title) + "&album_name=" + enc(song.album ?: "") +
            if (song.duration > 0) "&duration=" + song.duration else ""
        val body = client.getText(url) ?: return null
        return try {
            val obj = org.json.JSONObject(body)
            obj.optString("syncedLyrics").ifEmpty { obj.optString("plainLyrics") }.ifEmpty { null }
        } catch (_: Exception) { null }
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
        genre = attrs["genre"],
        suffix = attrs["suffix"],
        bitRate = attrs["bitRate"]?.toIntOrNull(),
    )
}
