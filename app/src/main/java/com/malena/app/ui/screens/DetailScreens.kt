package com.malena.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import androidx.compose.ui.res.stringResource
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.data.Album
import com.malena.app.data.Playlist
import com.malena.app.data.Song
import com.malena.app.player.PlayerConnection
import kotlinx.coroutines.launch

@Composable
fun DetailTopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(4.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
        }
        Text(
            title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

/** 「添加到播放列表」选择弹窗（支持新建） */
@Composable
fun AddToPlaylistDialog(app: MalenaApp, songs: List<Song>, onDismiss: () -> Unit) {
    val repo = app.serverRepository
    val scope = rememberCoroutineScope()
    var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try { playlists = repo.getPlaylists() } catch (e: Exception) { error = e.message }
        loading = false
    }

    fun addTo(pl: Playlist) {
        scope.launch {
            try {
                repo.addToPlaylist(pl.id, songs.map { it.id })
                onDismiss()
            } catch (e: Exception) {
                error = app.getString(R.string.add_failed, e.message)
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(16.dp).fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.add_to_playlist_count, songs.size), style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(12.dp))
                if (loading) {
                    Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(playlists, key = { it.id }) { pl ->
                            ListItem(
                                headlineContent = { Text(pl.name, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(stringResource(R.string.song_count_short, pl.songCount)) },
                                modifier = Modifier.clickable { addTo(pl) },
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showCreate = !showCreate }) { Text(stringResource(R.string.new_playlist)) }
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                }
                if (showCreate) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text(stringResource(R.string.playlist_name_hint)) },
                            singleLine = true,
                        )
                        Button(
                            enabled = newName.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    try {
                                        val id = repo.createPlaylist(newName.trim())
                                        if (id.isNotEmpty()) {
                                            repo.addToPlaylist(id, songs.map { it.id })
                                            onDismiss()
                                        } else {
                                            error = app.getString(R.string.create_failed)
                                        }
                                    } catch (e: Exception) {
                                        error = app.getString(R.string.create_failed_detail, e.message)
                                    }
                                }
                            },
                        ) { Text(stringResource(R.string.action_create)) }
                    }
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** 歌曲操作菜单：下载 / 加入播放列表 / 收藏 */
@Composable
fun SongActionMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    downloaded: Boolean,
    starred: Boolean,
    onDownload: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleStar: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(if (downloaded) stringResource(R.string.action_downloaded) else stringResource(R.string.action_download)) },
            leadingIcon = { Icon(if (downloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download, null) },
            onClick = { if (!downloaded) onDownload(); onDismiss() },
            enabled = !downloaded,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.add_to_playlist)) },
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
            onClick = { onAddToPlaylist(); onDismiss() },
        )
        DropdownMenuItem(
            text = { Text(if (starred) stringResource(R.string.unstar) else stringResource(R.string.star)) },
            leadingIcon = { Icon(if (starred) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null) },
            onClick = { onToggleStar(); onDismiss() },
        )
    }
}

/** 专辑详情：封面 + 曲目列表，点歌即播，长按弹出操作菜单 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumDetailScreen(app: MalenaApp, albumId: String, onBack: () -> Unit, onOpenArtist: (String) -> Unit) {
    val repo = app.serverRepository
    val dm = app.downloadManager
    val downloads by dm.entries.collectAsState()
    val downloading by dm.downloading.collectAsState()
    val scope = rememberCoroutineScope()
    var album by remember { mutableStateOf<Album?>(null) }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<Song?>(null) }
    var addToPlFor by remember { mutableStateOf<List<Song>?>(null) }
    var starredIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(albumId) {
        try {
            val (a, s) = repo.getAlbum(albumId)
            album = a
            songs = s
        } catch (e: Exception) {
            error = e.message
        }
        try { starredIds = repo.starredIds() } catch (_: Exception) { }
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(album?.name ?: stringResource(R.string.tab_albums), onBack)
        album?.let { a ->
            Row(Modifier.padding(horizontal = 16.dp)) {
                AsyncImage(
                    model = repo.client.coverUri(a.coverArt),
                    contentDescription = a.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(140.dp).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.align(Alignment.CenterVertically)) {
                    Text(a.artist ?: stringResource(R.string.unknown_artist), style = MaterialTheme.typography.titleLarge,
                        modifier = if (a.artistId != null) Modifier.clickable { onOpenArtist(a.artistId) } else Modifier)
                    if (a.year != null) Text(stringResource(R.string.year_label, a.year), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                    Text(stringResource(R.string.album_meta, a.songCount, a.duration / 60), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (error != null) {
            Text(stringResource(R.string.load_failed, error.orEmpty()), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(songs, key = { it.id }) { song ->
                val idx = songs.indexOf(song) + 1
                val downloaded = downloads.any { it.song.id == song.id }
                val inProgress = downloading.contains(song.id)
                Box {
                    ListItem(
                        headlineContent = { Text(song.title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(song.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = { Text("$idx", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f), fontSize = 14.sp) },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (inProgress) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else if (downloaded) {
                                    Icon(Icons.Rounded.DownloadDone, contentDescription = stringResource(R.string.action_downloaded), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(formatDuration(song.duration), fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                            }
                        },
                        modifier = Modifier.combinedClickable(
                            onClick = { PlayerConnection.playSongs(songs, songs.indexOf(song), repo.client) },
                            onLongClick = { menuFor = song },
                        ),
                    )
                    SongActionMenu(
                        expanded = menuFor == song,
                        onDismiss = { menuFor = null },
                        downloaded = downloaded,
                        starred = starredIds.contains(song.id),
                        onDownload = {
                            scope.launch { dm.download(song, repo.client) }
                        },
                        onAddToPlaylist = { addToPlFor = listOf(song) },
                        onToggleStar = {
                            val wasStarred = starredIds.contains(song.id)
                            starredIds = if (wasStarred) starredIds - song.id else starredIds + song.id
                            scope.launch {
                                try {
                                    if (wasStarred) repo.unstar(listOf(song.id)) else repo.star(listOf(song.id))
                                } catch (_: Exception) { }
                            }
                        },
                    )
                }
            }
        }
    }

    addToPlFor?.let { target ->
        AddToPlaylistDialog(app = app, songs = target, onDismiss = { addToPlFor = null })
    }
}

/** 艺术家详情：专辑列表 */
@Composable
fun ArtistDetailScreen(app: MalenaApp, artistId: String, onBack: () -> Unit, onOpenAlbum: (String) -> Unit) {
    val repo = app.serverRepository
    var name by remember { mutableStateOf(app.getString(R.string.tab_artists)) }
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
        if (error != null) Text(stringResource(R.string.load_failed, error.orEmpty()), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp)) {
            items(albums, key = { it.id }) { album ->
                Row(Modifier.fillMaxWidth().clickable { onOpenAlbum(album.id) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = repo.client.coverUri(album.coverArt, 200),
                        contentDescription = album.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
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

/** 播放列表详情：曲目列表，支持删除列表、移除单曲、下载 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlaylistDetailScreen(app: MalenaApp, playlistId: String, onBack: () -> Unit) {
    val repo = app.serverRepository
    val dm = app.downloadManager
    val downloads by dm.entries.collectAsState()
    val downloading by dm.downloading.collectAsState()
    val scope = rememberCoroutineScope()
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<Song?>(null) }
    var addToPlFor by remember { mutableStateOf<List<Song>?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(playlistId, reload) {
        try { songs = repo.getPlaylistSongs(playlistId) } catch (e: Exception) { error = e.message }
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(
            stringResource(R.string.tab_playlists),
            onBack,
            actions = {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = stringResource(R.string.delete_playlist), tint = MaterialTheme.colorScheme.error)
                }
            },
        )
        if (error != null) Text(stringResource(R.string.load_failed, error.orEmpty()), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(songs, key = { i, s -> "${s.id}_$i" }) { index, song ->
                val downloaded = downloads.any { it.song.id == song.id }
                val inProgress = downloading.contains(song.id)
                Box {
                    ListItem(
                        headlineContent = { Text(song.title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(song.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = {
                            AsyncImage(
                                model = repo.client.coverUri(song.coverArt, 100),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            )
                        },
                        trailingContent = {
                            if (inProgress) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else if (downloaded) {
                                Icon(Icons.Rounded.DownloadDone, contentDescription = stringResource(R.string.action_downloaded), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        },
                        modifier = Modifier.combinedClickable(
                            onClick = { PlayerConnection.playSongs(songs, index, repo.client) },
                            onLongClick = { menuFor = song },
                        ),
                    )
                    DropdownMenu(expanded = menuFor == song, onDismissRequest = { menuFor = null }) {
                        DropdownMenuItem(
                            text = { Text(if (downloaded) stringResource(R.string.action_downloaded) else stringResource(R.string.action_download)) },
                            onClick = {
                                menuFor = null
                                if (!downloaded) scope.launch { dm.download(song, repo.client) }
                            },
                            enabled = !downloaded,
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.add_to_playlist)) },
                            onClick = {
                                menuFor = null
                                addToPlFor = listOf(song)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.remove_from_playlist)) },
                            onClick = {
                                menuFor = null
                                scope.launch {
                                    try {
                                        repo.removeFromPlaylist(playlistId, index)
                                        reload++
                                    } catch (e: Exception) {
                                        error = e.message
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    addToPlFor?.let { target ->
        AddToPlaylistDialog(app = app, songs = target, onDismiss = { addToPlFor = null })
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_playlist)) },
            text = { Text(stringResource(R.string.delete_playlist_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        try {
                            repo.deletePlaylist(playlistId)
                            onBack()
                        } catch (e: Exception) {
                            error = e.message
                        }
                    }
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

fun formatDuration(seconds: Int): String {
    if (seconds <= 0) return "--:--"
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
