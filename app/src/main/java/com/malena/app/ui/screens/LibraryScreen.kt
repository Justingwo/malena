package com.malena.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.res.stringResource
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.data.Album
import com.malena.app.data.Artist
import com.malena.app.data.Playlist
import com.malena.app.data.Song
import com.malena.app.player.PlayerConnection
import kotlinx.coroutines.launch

/** 主界面四页（对齐 Flutter）：首页 / 媒体库 / 搜索 / 设置，播放条悬浮在导航栏上方 */
@Composable
fun LibraryScreen(
    app: MalenaApp,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onLogout: () -> Unit,
    onOpenNowPlaying: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    // 底部导航图标对齐 Flutter：自制 PNG（assets/home.png 等），选中用填充版，24dp
    val tabs = listOf(
        Triple(stringResource(R.string.nav_home), com.malena.app.R.drawable.nav_home, com.malena.app.R.drawable.nav_home_fill),
        Triple(stringResource(R.string.nav_library), com.malena.app.R.drawable.nav_library, com.malena.app.R.drawable.nav_library_fill),
        Triple(stringResource(R.string.nav_search), com.malena.app.R.drawable.nav_search, com.malena.app.R.drawable.nav_search_fill),
        Triple(stringResource(R.string.nav_settings), com.malena.app.R.drawable.nav_settings, com.malena.app.R.drawable.nav_settings_fill),
    )
    Scaffold(
        bottomBar = {
            // 对齐 Flutter 底部实测：播放条悬浮在导航栏上方（81dp），
            // 导航栏 72dp，系统安全区垫在最下方，三者纵向排布不重叠；
            // Scaffold 自动把总高度计入 content padding，内容不被挡。
            // playbar 背后不垫任何背景：整列透明，悬浮条直接透出页面内容；
            // 只有导航栏与其下方系统导航键区域用 surfaceContainer（与系统导航键背景一致）
            Column {
                NowPlayingBar(app = app, onOpen = onOpenNowPlaying)
                NavigationBar(
                    modifier = Modifier.height(72.dp),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    tabs.forEachIndexed { i, (label, icon, iconFill) ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = {
                                Icon(
                                    androidx.compose.ui.res.painterResource(if (tab == i) iconFill else icon),
                                    contentDescription = label,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            label = { Text(label, fontSize = 12.sp, fontWeight = if (tab == i) FontWeight.W600 else FontWeight.W500) },
                        )
                    }
                }
                Box(
                    Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .navigationBarsPadding(),
                )
            }
        },
    ) { padding ->
        // 内容只避开顶部与导航栏(72dp+系统区)，纵向延伸到 playbar 背后（对齐 Flutter extendBody）
        Box(
            Modifier.padding(
                top = padding.calculateTopPadding(),
                bottom = 72.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
        ) {
            when (tab) {
                0 -> HomeScreen(app, onOpenAlbum)
                1 -> LibraryTabs(app, onOpenAlbum, onOpenArtist, onOpenPlaylist)
                2 -> SearchScreen(app, onOpenAlbum, onOpenArtist)
                3 -> SettingsScreen(app, onLogout)
            }
        }
    }
}

/** 媒体库：歌曲 / 专辑 / 播放列表 / 艺术家（对齐 Flutter 顺序） */
@Composable
private fun LibraryTabs(
    app: MalenaApp,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    val labels = listOf(stringResource(R.string.tab_songs), stringResource(R.string.tab_albums), stringResource(R.string.tab_playlists), stringResource(R.string.tab_artists))
    Column(Modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.nav_library),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
        )
        TabRow(selectedTabIndex = tab) {
            labels.forEachIndexed { i, label ->
                Tab(
                    selected = tab == i,
                    onClick = { tab = i },
                    text = { Text(label, fontWeight = if (tab == i) FontWeight.W600 else FontWeight.Normal) },
                )
            }
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> SongsTab(app)
                1 -> AlbumsTab(app, onOpenAlbum)
                2 -> PlaylistsTab(app, onOpenPlaylist)
                3 -> ArtistsTab(app, onOpenArtist)
            }
        }
    }
}

/** 排序按钮排：全圆角药丸，选中深色背景浅色字，未选中浅色背景深色字，后面无大背景 */
@Composable
private fun SortChips(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (key, label) ->
            val isSelected = selected == key
            Box(
                Modifier.clip(RoundedCornerShape(50))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.inverseSurface
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    .clickable { onSelect(key) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isSelected) FontWeight.W600 else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.inverseOnSurface
                    else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun SongsTab(app: MalenaApp) {
    val repo = app.serverRepository
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var sort by remember { mutableStateOf("name") }
    LaunchedEffect(Unit) {
        try { songs = repo.getRandomSongs(100) } catch (_: Exception) { }
        loading = false
    }
    val sorted = remember(songs, sort) {
        when (sort) {
            "artist" -> songs.sortedBy { (it.artist ?: "").lowercase() }
            "album" -> songs.sortedBy { (it.album ?: "").lowercase() }
            "duration" -> songs.sortedByDescending { it.duration }
            else -> songs.sortedBy { it.title.lowercase() }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SortChips(
                listOf(
                    "name" to stringResource(R.string.sort_name),
                    "artist" to stringResource(R.string.sort_artist),
                    "album" to stringResource(R.string.sort_album),
                    "duration" to stringResource(R.string.sort_duration),
                ), sort,
            ) { sort = it }
            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(sorted, key = { it.id }) { song ->
                        SongRow(app, song) {
                            PlayerConnection.playSongs(sorted, sorted.indexOf(song), repo.client)
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = {
                if (songs.isNotEmpty()) {
                    PlayerConnection.playSongs(songs.shuffled(), 0, repo.client)
                }
            },
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = if (rememberPlayerState(app).hasMedia) 104.dp else 16.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.shuffle_play))
        }
    }
}

/** 歌曲行：封面 48 圆角14、歌名加粗、副标题格式大写徽章在歌手前、右侧时长 */
@Composable
fun SongRow(app: MalenaApp, song: Song, onClick: () -> Unit) {
    val repo = app.serverRepository
    ListItem(
        headlineContent = {
            Text(song.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 音质 tag 对齐 Flutter AudioQualityBadge：透明底、primary 60% 透明 0.8dp 边框、
                // 圆角4、内边距 h4/v1、右距6上距1、9sp 加粗 primary、文案「MP3 320K」
                song.suffix?.takeIf { it.isNotEmpty() }?.let { suffix ->
                    Box(
                        Modifier.padding(top = 1.dp)
                            .border(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            if (song.bitRate != null) "${suffix.uppercase()} ${song.bitRate}K" else suffix.uppercase(),
                            fontSize = 9.sp, fontWeight = FontWeight.Bold,
                            lineHeight = 9.9.sp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Text(song.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        leadingContent = {
            AsyncImage(
                model = repo.client.coverUri(song.coverArt, 200),
                contentDescription = song.title,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        },
        trailingContent = {
            Text(formatDuration(song.duration), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        modifier = Modifier.clickable { onClick() },
    )
}

/** 专辑列表行（对齐 Flutter：与歌单同视图，名称加粗，副标题「歌手 · N 首歌曲」） */
@Composable
fun AlbumsTab(app: MalenaApp, onOpenAlbum: (String) -> Unit) {
    val repo = app.serverRepository
    var albums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var offset by remember { mutableIntStateOf(0) }
    var endReached by remember { mutableStateOf(false) }
    var listType by remember { mutableStateOf("alphabeticalByName") }
    val scope = rememberCoroutineScope()
    val typeLabels = listOf(
        "alphabeticalByName" to stringResource(R.string.sort_name), "newest" to stringResource(R.string.sort_newest),
        "recent" to stringResource(R.string.home_recent), "frequent" to stringResource(R.string.sort_frequent), "random" to stringResource(R.string.sort_random),
    )

    LaunchedEffect(listType) {
        loading = true; endReached = false
        try {
            albums = repo.getAlbumList(listType, 50, 0)
            offset = 50
        } catch (_: Exception) { }
        loading = false
    }

    Column(Modifier.fillMaxSize()) {
        SortChips(typeLabels, listType) { listType = it }
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            items(albums, key = { it.id }) { album ->
                ListItem(
                    headlineContent = {
                        Text(album.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    supportingContent = {
                        Text(
                            (album.artist ?: stringResource(R.string.unknown_artist)) + " · " + stringResource(R.string.song_count, album.songCount),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingContent = {
                        AsyncImage(
                            model = repo.client.coverUri(album.coverArt, 200),
                            contentDescription = album.name,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                    },
                    modifier = Modifier.clickable { onOpenAlbum(album.id) },
                )
            }
            if (!endReached && albums.isNotEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        if (loadingMore) {
                            CircularProgressIndicator()
                        } else {
                            TextButton(onClick = {
                                loadingMore = true
                                scope.launch {
                                    try {
                                        val more = repo.getAlbumList(listType, 50, offset)
                                        albums = albums + more
                                        offset += 50
                                        if (more.isEmpty()) endReached = true
                                    } catch (_: Exception) { }
                                    loadingMore = false
                                }
                            }) { Text(stringResource(R.string.action_load_more)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArtistsTab(app: MalenaApp, onOpenArtist: (String) -> Unit) {
    val repo = app.serverRepository
    var artists by remember { mutableStateOf<List<Artist>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var sort by remember { mutableStateOf("name") }
    LaunchedEffect(Unit) {
        try { artists = repo.getArtists() } catch (_: Exception) { }
        loading = false
    }
    val sorted = remember(artists, sort) {
        if (sort == "albumCount") artists.sortedByDescending { it.albumCount }
        else artists.sortedBy { it.name.lowercase() }
    }
    Column(Modifier.fillMaxSize()) {
        SortChips(
            listOf(
                "name" to stringResource(R.string.sort_name),
                "albumCount" to stringResource(R.string.sort_album_count),
            ), sort,
        ) { sort = it }
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            items(sorted, key = { it.id }) { artist ->
            ListItem(
                headlineContent = { Text(artist.name, fontWeight = FontWeight.Bold) },
                supportingContent = { Text(stringResource(R.string.album_count, artist.albumCount)) },
                leadingContent = {
                    Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary)
                },
                modifier = Modifier.clickable { onOpenArtist(artist.id) },
            )
            }
        }
    }
}

@Composable
fun PlaylistsTab(app: MalenaApp, onOpenPlaylist: (String) -> Unit) {
    val repo = app.serverRepository
    var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var reload by remember { mutableIntStateOf(0) }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("name") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(reload) {
        try { playlists = repo.getPlaylists() } catch (_: Exception) { }
        loading = false
    }
    val sorted = remember(playlists, sort) {
        if (sort == "songCount") playlists.sortedByDescending { it.songCount }
        else playlists.sortedBy { it.name.lowercase() }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SortChips(
                listOf(
                    "name" to stringResource(R.string.sort_name),
                    "songCount" to stringResource(R.string.sort_song_count),
                ), sort,
            ) { sort = it }
            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
                    if (sorted.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.no_playlists), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
                    items(sorted, key = { it.id }) { pl ->
                ListItem(
                    headlineContent = { Text(pl.name, fontWeight = FontWeight.Bold) },
                    supportingContent = { Text(stringResource(R.string.song_count, pl.songCount)) },
                    leadingContent = {
                        AsyncImage(
                            model = repo.client.coverUri(pl.coverArt, 200),
                            contentDescription = pl.name,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                    },
                    modifier = Modifier.clickable { onOpenPlaylist(pl.id) },
                )
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { showCreate = true },
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = if (rememberPlayerState(app).hasMedia) 104.dp else 16.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.new_playlist))
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.new_playlist)) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text(stringResource(R.string.playlist_name_hint)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newName.isNotBlank(),
                    onClick = {
                        val name = newName.trim()
                        showCreate = false
                        scope.launch {
                            try {
                                repo.createPlaylist(name)
                                newName = ""
                                reload++
                            } catch (_: Exception) { }
                        }
                    },
                ) { Text(stringResource(R.string.action_create)) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
