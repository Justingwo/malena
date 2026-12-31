package com.malena.app.data

/** Subsonic 数据模型（第一阶段：艺术家 / 专辑 / 歌曲 / 播放列表） */

data class Artist(
    val id: String,
    val name: String,
    val albumCount: Int,
)

data class Album(
    val id: String,
    val name: String,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val year: Int? = null,
    val songCount: Int = 0,
    val duration: Int = 0,
)

data class Song(
    val id: String,
    val title: String,
    val artist: String? = null,
    val artistId: String? = null,
    val albumId: String? = null,
    val album: String? = null,
    val duration: Int = 0,
    val track: Int = 0,
    val coverArt: String? = null,
    val genre: String? = null,
    val suffix: String? = null,
    val bitRate: Int? = null,
)

data class Playlist(
    val id: String,
    val name: String,
    val songCount: Int,
    val coverArt: String? = null,
)

data class Genre(
    val name: String,
    val albumCount: Int,
    val songCount: Int,
)

/** 收藏数据（getStarred2 返回） */
data class StarredData(
    val artists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val songs: List<Song> = emptyList(),
)

data class ServerConfig(
    val name: String,
    val address: String,
    val username: String,
    val password: String,
    val useTokenAuth: Boolean = true,
)
