package com.malena.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.ui.res.painterResource
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.data.Album
import com.malena.app.data.Artist
import com.malena.app.data.DownloadStatus
import com.malena.app.data.Playlist
import com.malena.app.data.Song
import com.malena.app.player.PlayerConnection
import kotlinx.coroutines.launch

/**
 * 长按底部菜单（对齐 Flutter BottomSheetMenu + Song/Album/Artist/PlaylistContextMenu）：
 * 顶部封面头（封面 + 标题 + 副标题），下方操作列表。
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MenuSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(bottom = 24.dp),
            content = content,
        )
    }
}

@Composable
private fun MenuHeader(coverUrl: String?, title: String, subtitle: String?) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            placeholder = painterResource(R.drawable.placeholder_thumb),
            error = painterResource(R.drawable.placeholder_thumb),
            model = coverUrl,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(56.dp).coverShadow(14.dp, 6.dp).clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    HorizontalDivider(
        Modifier.padding(vertical = 8.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
    )
}

@Composable
private fun MenuItem(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    tint: androidx.compose.ui.graphics.Color? = null,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = {
            Text(label, color = tint ?: MaterialTheme.colorScheme.onSurface)
        },
        leadingContent = {
            Icon(icon, null, tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant)
        },
        modifier = Modifier.clickable(enabled = enabled) { onClick() },
    )
}

/** 收藏状态：打开菜单时拉一次，点按乐观更新 */
@Composable
private fun rememberStarred(app: MalenaApp, id: String): Pair<Boolean, () -> Unit> {
    val repo = app.serverRepository
    val scope = rememberCoroutineScope()
    var starred by remember(id) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(id) {
        try { starred = repo.starredIds().contains(id) } catch (_: Exception) { starred = false }
    }
    val toggle: () -> Unit = {
        val was = starred == true
        starred = !was
        scope.launch {
            try {
                if (was) repo.unstar(listOf(id)) else repo.star(listOf(id))
            } catch (_: Exception) {
                starred = was
            }
        }
    }
    return (starred == true) to toggle
}

@Composable
private fun StarMenuItem(app: MalenaApp, id: String) {
    val (starred, toggle) = rememberStarred(app, id)
    MenuItem(
        icon = if (starred) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        label = stringResource(if (starred) R.string.unstar else R.string.star),
        tint = if (starred) androidx.compose.ui.graphics.Color(0xFFE53935) else null,
    ) { toggle() }
}

/** 歌曲长按菜单：收藏 / 电台 / 下载(取消/删除) / 加歌单 / 查看歌手 / 查看专辑 */
@Composable
fun SongContextSheet(
    app: MalenaApp,
    song: Song,
    onDismiss: () -> Unit,
    onOpenArtist: ((String) -> Unit)? = null,
    onOpenAlbum: ((String) -> Unit)? = null,
    extraItems: @Composable ColumnScope.() -> Unit = {},
) {
    val repo = app.serverRepository
    val dm = app.downloadManager
    val entries by dm.entries.collectAsState()
    val tasks by dm.tasks.collectAsState()
    var addToPlaylist by remember { mutableStateOf(false) }

    val downloaded = entries.any { it.song.id == song.id }
    val task = tasks.firstOrNull { it.song.id == song.id }

    MenuSheet(onDismiss) {
        MenuHeader(
            coverUrl = repo.client.coverUri(song.coverArt, 200),
            title = song.title,
            subtitle = listOfNotNull(song.artist, song.album).joinToString(" · "),
        )
        StarMenuItem(app, song.id)
        MenuItem(Icons.Rounded.Radio, stringResource(R.string.radio_play)) {
            PlayerConnection.playRadio(song, repo)
            onDismiss()
        }
        when {
            task != null && task.status != DownloadStatus.FAILED -> MenuItem(
                Icons.Rounded.Close,
                stringResource(R.string.cancel_download) +
                    if (task.status == DownloadStatus.DOWNLOADING && task.progress >= 0)
                        " (${(task.progress * 100).toInt()}%)" else "",
            ) {
                dm.cancel(song.id)
                onDismiss()
            }
            downloaded -> MenuItem(Icons.Rounded.Delete, stringResource(R.string.delete_download)) {
                dm.delete(song.id)
                onDismiss()
            }
            else -> MenuItem(Icons.Rounded.Download, stringResource(R.string.action_download)) {
                dm.enqueue(song, repo.client)
                onDismiss()
            }
        }
        MenuItem(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.add_to_playlist)) {
            addToPlaylist = true
        }
        if (song.artistId != null && onOpenArtist != null) {
            MenuItem(Icons.Rounded.Person, stringResource(R.string.view_artist)) {
                onDismiss()
                onOpenArtist(song.artistId)
            }
        }
        if (song.albumId != null && onOpenAlbum != null) {
            MenuItem(Icons.Rounded.Album, stringResource(R.string.view_album)) {
                onDismiss()
                onOpenAlbum(song.albumId)
            }
        }
        extraItems()
    }

    if (addToPlaylist) {
        AddToPlaylistDialog(
            app = app,
            songs = listOf(song),
            onDismiss = { addToPlaylist = false; onDismiss() },
        )
    }
}

/** 一组歌曲的下载菜单项：下载全部 / 取消下载 / 删除已下载（整张专辑、歌单、歌手共用） */
@Composable
private fun DownloadAllMenuItems(app: MalenaApp, songs: List<Song>, onDone: () -> Unit) {
    val repo = app.serverRepository
    val dm = app.downloadManager
    val entries by dm.entries.collectAsState()
    val tasks by dm.tasks.collectAsState()
    if (songs.isEmpty()) return
    val ids = songs.map { it.id }.toSet()
    val downloadedCount = entries.count { it.song.id in ids }
    val activeCount = tasks.count { it.song.id in ids && it.status != DownloadStatus.FAILED }

    if (activeCount > 0) {
        MenuItem(Icons.Rounded.Close, stringResource(R.string.cancel_download)) {
            dm.cancelAll(ids)
            onDone()
        }
    }
    if (downloadedCount < songs.size) {
        MenuItem(
            Icons.Rounded.Download,
            stringResource(R.string.download_all) +
                if (downloadedCount > 0)
                    " · " + stringResource(R.string.downloaded_count, downloadedCount, songs.size)
                else "",
        ) {
            dm.enqueueAll(songs, repo.client)
            onDone()
        }
    } else {
        MenuItem(Icons.Rounded.DownloadDone, stringResource(R.string.action_downloaded), enabled = false) { }
    }
    if (downloadedCount > 0) {
        MenuItem(Icons.Rounded.Delete, stringResource(R.string.delete_download)) {
            dm.deleteAll(ids)
            onDone()
        }
    }
}

/** 专辑长按菜单：播放 / 电台 / 收藏 / 下载整张 / 查看歌手 / 加歌单 */
@Composable
fun AlbumContextSheet(
    app: MalenaApp,
    album: Album,
    onDismiss: () -> Unit,
    onOpenAlbum: ((String) -> Unit)? = null,
    onOpenArtist: ((String) -> Unit)? = null,
) {
    val repo = app.serverRepository
    var songs by remember(album.id) { mutableStateOf<List<Song>>(emptyList()) }
    var addToPlaylist by remember { mutableStateOf(false) }
    var error by remember(album.id) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }

    LaunchedEffect(album.id, retry) {
        try { songs = repo.getAlbum(album.id).second; error = null } catch (e: Exception) { error = e.message }
    }

    MenuSheet(onDismiss) {
        MenuHeader(
            coverUrl = repo.client.coverUri(album.coverArt, 200),
            title = album.name,
            subtitle = (album.artist ?: stringResource(R.string.unknown_artist)) +
                " · " + stringResource(R.string.song_count, album.songCount),
        )
        error?.let { ErrorBanner(it, onRetry = { retry++ }) }
        MenuItem(Icons.Rounded.PlayArrow, stringResource(R.string.play_all), enabled = songs.isNotEmpty()) {
            PlayerConnection.playSongs(songs, 0, repo.client)
            onDismiss()
        }
        MenuItem(Icons.Rounded.Radio, stringResource(R.string.radio_play), enabled = songs.isNotEmpty()) {
            songs.firstOrNull()?.let { PlayerConnection.playRadio(it, repo) }
            onDismiss()
        }
        StarMenuItem(app, album.id)
        DownloadAllMenuItems(app, songs, onDismiss)
        MenuItem(
            Icons.AutoMirrored.Rounded.PlaylistAdd,
            stringResource(R.string.add_to_playlist),
            enabled = songs.isNotEmpty(),
        ) { addToPlaylist = true }
        if (album.artistId != null && onOpenArtist != null) {
            MenuItem(Icons.Rounded.Person, stringResource(R.string.view_artist)) {
                onDismiss()
                onOpenArtist(album.artistId)
            }
        }
        if (onOpenAlbum != null) {
            MenuItem(Icons.Rounded.Album, stringResource(R.string.view_album)) {
                onDismiss()
                onOpenAlbum(album.id)
            }
        }
    }

    if (addToPlaylist) {
        AddToPlaylistDialog(
            app = app,
            songs = songs,
            onDismiss = { addToPlaylist = false; onDismiss() },
        )
    }
}

/** 歌手长按菜单：电台（热门种子）/ 收藏 / 下载全部 / 查看歌手 */
@Composable
fun ArtistContextSheet(
    app: MalenaApp,
    artist: Artist,
    onDismiss: () -> Unit,
    onOpenArtist: ((String) -> Unit)? = null,
) {
    val repo = app.serverRepository
    val scope = rememberCoroutineScope()
    var songs by remember(artist.id) { mutableStateOf<List<Song>?>(null) }
    var error by remember(artist.id) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }

    // 下载全部需要歌手全部歌曲：专辑逐张取（菜单打开后后台加载，加载完菜单项才出现）
    LaunchedEffect(artist.id, retry) {
        try {
            songs = repo.getArtist(artist.id).second.flatMap { album ->
                try { repo.getAlbum(album.id).second } catch (e: Exception) { error = e.message; emptyList() }
            }
            if (songs?.isNotEmpty() == true) error = null
        } catch (e: Exception) {
            error = e.message
            songs = emptyList()
        }
    }

    MenuSheet(onDismiss) {
        MenuHeader(
            coverUrl = null,
            title = artist.name,
            subtitle = stringResource(R.string.album_count, artist.albumCount),
        )
        error?.let { ErrorBanner(it, onRetry = { retry++ }) }
        MenuItem(Icons.Rounded.Radio, stringResource(R.string.radio_play)) {
            scope.launch {
                val seed = try {
                    repo.getTopSongs(artist.name, 1).firstOrNull()
                        ?: songs?.firstOrNull()
                } catch (_: Exception) {
                    songs?.firstOrNull()
                }
                seed?.let { PlayerConnection.playRadio(it, repo) }
            }
            onDismiss()
        }
        StarMenuItem(app, artist.id)
        songs?.let { DownloadAllMenuItems(app, it, onDismiss) }
        if (onOpenArtist != null) {
            MenuItem(Icons.Rounded.Person, stringResource(R.string.view_artist)) {
                onDismiss()
                onOpenArtist(artist.id)
            }
        }
    }
}

/** 歌单长按菜单：播放 / 电台 / 下载整单 / 打开 / 删除歌单 */
@Composable
fun PlaylistContextSheet(
    app: MalenaApp,
    playlist: Playlist,
    onDismiss: () -> Unit,
    onOpenPlaylist: ((String) -> Unit)? = null,
    onDeleted: () -> Unit = {},
) {
    val repo = app.serverRepository
    val scope = rememberCoroutineScope()
    var songs by remember(playlist.id) { mutableStateOf<List<Song>>(emptyList()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember(playlist.id) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }

    LaunchedEffect(playlist.id, retry) {
        try { songs = repo.getPlaylistSongs(playlist.id); error = null } catch (e: Exception) { error = e.message }
    }

    MenuSheet(onDismiss) {
        MenuHeader(
            coverUrl = repo.client.coverUri(playlist.coverArt, 200),
            title = playlist.name,
            subtitle = stringResource(R.string.song_count, playlist.songCount),
        )
        error?.let { ErrorBanner(it, onRetry = { retry++ }) }
        MenuItem(Icons.Rounded.PlayArrow, stringResource(R.string.play_all), enabled = songs.isNotEmpty()) {
            PlayerConnection.playSongs(songs, 0, repo.client)
            onDismiss()
        }
        MenuItem(Icons.Rounded.Radio, stringResource(R.string.radio_play), enabled = songs.isNotEmpty()) {
            songs.firstOrNull()?.let { PlayerConnection.playRadio(it, repo) }
            onDismiss()
        }
        DownloadAllMenuItems(app, songs, onDismiss)
        if (onOpenPlaylist != null) {
            MenuItem(Icons.Rounded.Album, stringResource(R.string.action_open)) {
                onDismiss()
                onOpenPlaylist(playlist.id)
            }
        }
        MenuItem(
            Icons.Rounded.Delete,
            stringResource(R.string.delete_playlist),
            tint = MaterialTheme.colorScheme.error,
        ) { confirmDelete = true }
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
                            repo.deletePlaylist(playlist.id)
                            onDeleted()
                            onDismiss()
                        } catch (e: Exception) {
                            error = e.message
                        }
                    }
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
