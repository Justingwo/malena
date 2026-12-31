package com.malena.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.data.Album
import com.malena.app.data.ArtistInfo
import com.malena.app.data.DownloadStatus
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
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        loading = true
        try { playlists = repo.getPlaylists(); error = null } catch (e: Exception) { error = e.message }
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
                    LoadingState(Modifier.height(120.dp))
                } else if (error != null && playlists.isEmpty()) {
                    ErrorState(error, onRetry = { reload++ }, modifier = Modifier.height(200.dp))
                } else {
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        if (playlists.isEmpty()) {
                            item { EmptyState(stringResource(R.string.no_playlists), fill = false) }
                        }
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

/** 详情页操作排：播放全部 / 随机 / 电台 / 下载整组（下载中可取消、已下载显示完成） */
@Composable
fun DetailActionRow(
    app: MalenaApp,
    songs: List<Song>,
    onPlayAll: () -> Unit,
) {
    val repo = app.serverRepository
    val dm = app.downloadManager
    val entries by dm.entries.collectAsState()
    val tasks by dm.tasks.collectAsState()
    val ids = songs.map { it.id }.toSet()
    val downloadedCount = entries.count { it.song.id in ids }
    val activeCount = tasks.count { it.song.id in ids && it.status != DownloadStatus.FAILED }
    val allDownloaded = songs.isNotEmpty() && downloadedCount >= songs.size

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onPlayAll,
            enabled = songs.isNotEmpty(),
            shape = RoundedCornerShape(50),
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.play_all))
        }
        FilledTonalIconButton(
            onClick = {
                if (songs.isNotEmpty()) {
                    PlayerConnection.playSongs(songs.shuffled(), 0, repo.client)
                }
            },
            enabled = songs.isNotEmpty(),
        ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = stringResource(R.string.shuffle_play))
        }
        FilledTonalIconButton(
            onClick = { songs.firstOrNull()?.let { PlayerConnection.playRadio(it, repo) } },
            enabled = songs.isNotEmpty(),
        ) {
            Icon(Icons.Rounded.Radio, contentDescription = stringResource(R.string.radio_play))
        }
        Spacer(Modifier.weight(1f))
        when {
            activeCount > 0 -> FilledTonalIconButton(onClick = { dm.cancelAll(ids) }) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel_download))
            }
            allDownloaded -> Icon(
                Icons.Rounded.DownloadDone,
                contentDescription = stringResource(R.string.action_downloaded),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            else -> FilledTonalIconButton(
                onClick = { dm.enqueueAll(songs, repo.client) },
                enabled = songs.isNotEmpty(),
            ) {
                Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.download_all))
            }
        }
        if (songs.isNotEmpty() && downloadedCount > 0 && !allDownloaded) {
            Text(
                stringResource(R.string.downloaded_count, downloadedCount, songs.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 专辑详情：封面 + 操作排（播放/随机/电台/下载整张）+ 曲目列表，长按底部菜单 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumDetailScreen(app: MalenaApp, albumId: String, onBack: () -> Unit, onOpenArtist: (String) -> Unit) {
    val repo = app.serverRepository
    val dm = app.downloadManager
    val downloads by dm.entries.collectAsState()
    val downloading by dm.downloading.collectAsState()
    var album by remember { mutableStateOf<Album?>(null) }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<Song?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    suspend fun loadAlbum() {
        try {
            val (a, s) = repo.getAlbum(albumId)
            album = a
            songs = s
            error = null
        } catch (e: Exception) {
            error = e.message
        }
        loading = false
    }

    LaunchedEffect(albumId) { loadAlbum() }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(album?.name ?: stringResource(R.string.tab_albums), onBack)
        album?.let { a ->
            Row(Modifier.padding(horizontal = 16.dp)) {
                AsyncImage(
                    placeholder = painterResource(R.drawable.placeholder_thumb),
                    error = painterResource(R.drawable.placeholder_thumb),
                    model = repo.client.coverUri(a.coverArt),
                    contentDescription = a.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(140.dp).coverShadow(14.dp, 6.dp).clip(RoundedCornerShape(14.dp))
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
        DetailActionRow(app, songs) {
            PlayerConnection.playSongs(songs, 0, repo.client)
        }
        if (loading && songs.isEmpty()) {
            LoadingState(Modifier.weight(1f))
            return@Column
        }
        if (error != null && songs.isEmpty()) {
            ErrorState(error, onRetry = { scope.launch { loading = true; loadAlbum() } }, modifier = Modifier.weight(1f))
            return@Column
        }
        error?.let { ErrorBanner(it, onRetry = { scope.launch { loadAlbum() } }) }
        MalenaPullRefresh(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    loadAlbum()
                    refreshing = false
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (songs.isEmpty()) {
                item { EmptyState(stringResource(R.string.state_empty_songs), fill = false) }
            }
            items(songs, key = { it.id }) { song ->
                val idx = songs.indexOf(song) + 1
                val downloaded = downloads.any { it.song.id == song.id }
                val inProgress = downloading.contains(song.id)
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
            }
        }
        }
    }

    menuFor?.let { song ->
        SongContextSheet(
            app = app,
            song = song,
            onDismiss = { menuFor = null },
            onOpenArtist = onOpenArtist,
        )
    }
}

/** 艺术家详情：图片/简介/相似歌手（getArtistInfo2）+ 操作排 + 专辑列表（长按底部菜单），下拉刷新 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArtistDetailScreen(
    app: MalenaApp,
    artistId: String,
    onBack: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit = {},
) {
    val repo = app.serverRepository
    val scope = rememberCoroutineScope()
    var artist by remember { mutableStateOf<com.malena.app.data.Artist?>(null) }
    var info by remember { mutableStateOf<ArtistInfo?>(null) }
    var albums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var allSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<Album?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var bioExpanded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }

    suspend fun loadArtist() {
        try {
            val (a, als) = repo.getArtist(artistId)
            artist = a
            albums = als
            error = null
            // 歌手信息失败（服务器无 Last.fm 数据等）不影响专辑列表
            info = try { repo.getArtistInfo(artistId) } catch (_: Exception) { null }
            // 下载全部/播放全部需要全部歌曲：后台逐张专辑取
            allSongs = als.flatMap { album ->
                try { repo.getAlbum(album.id).second } catch (_: Exception) { emptyList() }
            }
        } catch (e: Exception) {
            error = e.message
        }
        loading = false
    }

    LaunchedEffect(artistId) { loadArtist() }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(artist?.name ?: stringResource(R.string.tab_artists), onBack)
        DetailActionRow(app, allSongs) {
            PlayerConnection.playSongs(allSongs, 0, repo.client)
        }
        if (loading && albums.isEmpty()) {
            LoadingState(Modifier.weight(1f))
            return@Column
        }
        if (error != null && albums.isEmpty()) {
            ErrorState(error, onRetry = { scope.launch { loading = true; loadArtist() } }, modifier = Modifier.weight(1f))
            return@Column
        }
        error?.let { ErrorBanner(it, onRetry = { scope.launch { loadArtist() } }) }
        MalenaPullRefresh(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    loadArtist()
                    refreshing = false
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomOverlay.current + 12.dp)) {
            info?.imageUrl?.let { url ->
                item {
                    AsyncImage(
                        placeholder = painterResource(R.drawable.placeholder_thumb),
                        error = painterResource(R.drawable.placeholder_thumb),
                        model = url,
                        contentDescription = artist?.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(240.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
            }
            info?.biography?.let { bio ->
                item {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            stringResource(R.string.artist_biography),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (bioExpanded) Int.MAX_VALUE else 5,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { bioExpanded = !bioExpanded },
                        )
                        TextButton(onClick = { bioExpanded = !bioExpanded }) {
                            Text(stringResource(if (bioExpanded) R.string.action_collapse else R.string.action_expand))
                        }
                    }
                }
            }
            val similar = info?.similarArtists.orEmpty()
            if (similar.isNotEmpty()) {
                item {
                    Column(Modifier.padding(top = 4.dp, bottom = 8.dp)) {
                        Text(
                            stringResource(R.string.artist_similar),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(similar, key = { it.id }) { sim ->
                                Column(
                                    Modifier.width(110.dp).clickable { onOpenArtist(sim.id) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    AsyncImage(
                                        placeholder = painterResource(R.drawable.placeholder_thumb),
                                        error = painterResource(R.drawable.placeholder_thumb),
                                        model = repo.client.coverUri(sim.coverArt, 200),
                                        contentDescription = sim.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(88.dp)
                                            .clip(androidx.compose.foundation.shape.CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        sim.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    )
                                    if (sim.albumCount > 0) {
                                        Text(
                                            stringResource(R.string.album_count, sim.albumCount),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (albums.isEmpty()) {
                item { EmptyState(stringResource(R.string.state_empty_albums), fill = false) }
            }
            items(albums, key = { it.id }) { album ->
                Row(
                    Modifier.fillMaxWidth()
                        .combinedClickable(
                            onClick = { onOpenAlbum(album.id) },
                            onLongClick = { menuFor = album },
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        placeholder = painterResource(R.drawable.placeholder_thumb),
                        error = painterResource(R.drawable.placeholder_thumb),
                        model = repo.client.coverUri(album.coverArt, 200),
                        contentDescription = album.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).coverShadow(14.dp, 6.dp).clip(RoundedCornerShape(14.dp))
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

    menuFor?.let { album ->
        AlbumContextSheet(
            app = app,
            album = album,
            onDismiss = { menuFor = null },
            onOpenAlbum = onOpenAlbum,
        )
    }
}

/** 播放列表详情：操作排（播放/随机/电台/下载整单）+ 曲目列表，长按底部菜单（含移除单曲） */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlaylistDetailScreen(
    app: MalenaApp,
    playlistId: String,
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit = {},
    onOpenAlbum: (String) -> Unit = {},
) {
    val repo = app.serverRepository
    val dm = app.downloadManager
    val downloads by dm.entries.collectAsState()
    val downloading by dm.downloading.collectAsState()
    val scope = rememberCoroutineScope()
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<Pair<Int, Song>?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(playlistId, reload) {
        try { songs = repo.getPlaylistSongs(playlistId); error = null } catch (e: Exception) { error = e.message }
        loading = false
        refreshing = false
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
        DetailActionRow(app, songs) {
            PlayerConnection.playSongs(songs, 0, repo.client)
        }
        if (loading && songs.isEmpty()) {
            LoadingState(Modifier.weight(1f))
            return@Column
        }
        if (error != null && songs.isEmpty()) {
            ErrorState(error, onRetry = { loading = true; reload++ }, modifier = Modifier.weight(1f))
            return@Column
        }
        error?.let { ErrorBanner(it, onRetry = { reload++ }) }
        MalenaPullRefresh(
            isRefreshing = refreshing,
            onRefresh = { refreshing = true; reload++ },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (songs.isEmpty()) {
                item { EmptyState(stringResource(R.string.state_empty_songs), fill = false) }
            }
            itemsIndexed(songs, key = { i, s -> "${s.id}_$i" }) { index, song ->
                val downloaded = downloads.any { it.song.id == song.id }
                val inProgress = downloading.contains(song.id)
                ListItem(
                    headlineContent = { Text(song.title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(song.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = {
                        AsyncImage(
                            placeholder = painterResource(R.drawable.placeholder_thumb),
                            error = painterResource(R.drawable.placeholder_thumb),
                            model = repo.client.coverUri(song.coverArt, 100),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).coverShadow(14.dp, 5.dp).clip(RoundedCornerShape(14.dp))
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
                        onLongClick = { menuFor = index to song },
                    ),
                )
            }
        }
        }
    }

    menuFor?.let { (index, song) ->
        SongContextSheet(
            app = app,
            song = song,
            onDismiss = { menuFor = null },
            onOpenArtist = onOpenArtist,
            onOpenAlbum = onOpenAlbum,
            extraItems = {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.remove_from_playlist)) },
                    leadingContent = {
                        Icon(Icons.Rounded.DeleteForever, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    modifier = Modifier.clickable {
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
            },
        )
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
