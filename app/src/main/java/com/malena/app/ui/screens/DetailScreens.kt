package com.malena.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.malena.app.MalenaApp
import com.malena.app.data.Album
import com.malena.app.data.Song
import com.malena.app.player.PlayerConnection

@Composable
fun DetailTopBar(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(4.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
        }
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
    }
}

/** 专辑详情：封面 + 曲目列表，点歌即播 */
@Composable
fun AlbumDetailScreen(app: MalenaApp, albumId: String, onBack: () -> Unit, onOpenArtist: (String) -> Unit) {
    val repo = app.serverRepository
    var album by remember { mutableStateOf<Album?>(null) }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(albumId) {
        try {
            val (a, s) = repo.getAlbum(albumId)
            album = a
            songs = s
        } catch (e: Exception) {
            error = e.message
        }
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(album?.name ?: "专辑", onBack)
        album?.let { a ->
            Row(Modifier.padding(horizontal = 16.dp)) {
                AsyncImage(
                    model = repo.client.coverUri(a.coverArt),
                    contentDescription = a.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(140.dp).clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.align(Alignment.CenterVertically)) {
                    Text(a.artist ?: "未知艺术家", style = MaterialTheme.typography.titleMedium,
                        modifier = if (a.artistId != null) Modifier.clickable { onOpenArtist(a.artistId) } else Modifier)
                    if (a.year != null) Text("${a.year} 年", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                    Text("${a.songCount} 首 · ${a.duration / 60} 分钟", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (error != null) {
            Text("加载失败: $error", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(songs, key = { it.id }) { song ->
                val idx = songs.indexOf(song) + 1
                ListItem(
                    headlineContent = { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(song.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = { Text("$idx", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f), fontSize = 14.sp) },
                    trailingContent = { Text(formatDuration(song.duration), fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)) },
                    modifier = Modifier.clickable {
                        PlayerConnection.playSongs(songs, songs.indexOf(song), repo.client)
                    },
                )
            }
        }
    }
}

/** 艺术家详情：专辑列表 */
@Composable
fun ArtistDetailScreen(app: MalenaApp, artistId: String, onBack: () -> Unit, onOpenAlbum: (String) -> Unit) {
    val repo = app.serverRepository
    var name by remember { mutableStateOf("艺术家") }
    var albums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(artistId) {
        try {
            val (a, als) = repo.getArtist(artistId)
            name = a.name
            albums = als
        } catch (e: Exception) {
            error = e.message
        }
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(name, onBack)
        if (error != null) Text("加载失败: $error", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp)) {
            items(albums, key = { it.id }) { album ->
                Row(Modifier.fillMaxWidth().clickable { onOpenAlbum(album.id) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = repo.client.coverUri(album.coverArt, 200),
                        contentDescription = album.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(album.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (album.year != null) Text("${album.year}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }
}

/** 播放列表详情：曲目列表，点歌即播 */
@Composable
fun PlaylistDetailScreen(app: MalenaApp, playlistId: String, onBack: () -> Unit) {
    val repo = app.serverRepository
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(playlistId) {
        try { songs = repo.getPlaylistSongs(playlistId) } catch (e: Exception) { error = e.message }
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar("播放列表", onBack)
        if (error != null) Text("加载失败: $error", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
        LazyColumn(Modifier.fillMaxSize()) {
            items(songs, key = { it.id }) { song ->
                ListItem(
                    headlineContent = { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(song.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = {
                        AsyncImage(
                            model = repo.client.coverUri(song.coverArt, 100),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                    },
                    modifier = Modifier.clickable {
                        PlayerConnection.playSongs(songs, songs.indexOf(song), repo.client)
                    },
                )
            }
        }
    }
}

fun formatDuration(seconds: Int): String {
    if (seconds <= 0) return "--:--"
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
