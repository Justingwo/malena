package com.malena.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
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
import com.malena.app.data.Artist
import com.malena.app.data.Song
import com.malena.app.player.PlayerConnection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 搜索页：歌曲 / 专辑 / 艺术家（Subsonic search3），输入防抖后自动搜索 */
@Composable
fun SearchScreen(
    app: MalenaApp,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val repo = app.serverRepository
    var query by remember { mutableStateOf("") }
    var artists by remember { mutableStateOf<List<Artist>>(emptyList()) }
    var albums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(query) {
        if (query.isBlank()) {
            artists = emptyList(); albums = emptyList(); songs = emptyList()
            searched = false
            return@LaunchedEffect
        }
        delay(350) // 输入防抖
        searching = true
        scope.launch {
            try {
                val (a, al, s) = repo.search(query.trim())
                artists = a; albums = al; songs = s
            } catch (_: Exception) {
            }
            searching = false
            searched = true
        }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            placeholder = { Text("搜索歌曲、专辑、艺术家") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
        )
        if (searching) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        if (!searched) return@Column

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (artists.isNotEmpty()) {
                item { SectionHeader("艺术家") }
                items(artists, key = { "a_${it.id}" }) { artist ->
                    ListItem(
                        headlineContent = { Text(artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text("${artist.albumCount} 张专辑") },
                        leadingContent = { Icon(Icons.Filled.Person, null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.clickable { onOpenArtist(artist.id) },
                    )
                }
            }
            if (albums.isNotEmpty()) {
                item { SectionHeader("专辑") }
                items(albums, key = { "al_${it.id}" }) { album ->
                    ListItem(
                        headlineContent = { Text(album.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(album.artist ?: "未知艺术家", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = {
                            AsyncImage(
                                model = repo.client.coverUri(album.coverArt, 200),
                                contentDescription = album.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            )
                        },
                        modifier = Modifier.clickable { onOpenAlbum(album.id) },
                    )
                }
            }
            if (songs.isNotEmpty()) {
                item { SectionHeader("歌曲") }
                items(songs, key = { "s_${it.id}" }) { song ->
                    ListItem(
                        headlineContent = { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(song.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = { Text(formatDuration(song.duration), fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)) },
                        modifier = Modifier.clickable {
                            PlayerConnection.playSongs(songs, songs.indexOf(song), repo.client)
                        },
                    )
                }
            }
            if (artists.isEmpty() && albums.isEmpty() && songs.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("没有找到相关内容", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}
