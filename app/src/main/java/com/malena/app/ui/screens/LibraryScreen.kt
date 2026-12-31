package com.malena.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.data.Album
import com.malena.app.data.Artist
import com.malena.app.data.Playlist
import com.malena.app.data.Song
import com.malena.app.player.PlayerConnection
import kotlinx.coroutines.launch


@Composable
private fun KeepAliveTabs(tab: Int, count: Int, content: @Composable (Int) -> Unit) {
    val visited = remember { mutableStateListOf(tab) }
    if (tab !in visited) visited.add(tab)
    Box(Modifier.fillMaxSize()) {
        for (i in 0 until count) {
            if (i in visited) {
                Box(if (i == tab) Modifier.fillMaxSize() else Modifier.size(0.dp)) { content(i) }
            }
        }
    }
}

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
    // playbar 实测高度（单一数据源）：底部栏测量后提供给各列表算留白
    var playBarHeight by remember { mutableStateOf(0.dp) }
    val density = androidx.compose.ui.platform.LocalDensity.current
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
                Box(Modifier.onSizeChanged { playBarHeight = with(density) { it.height.toDp() } }) {
                    NowPlayingBar(app = app, onOpen = onOpenNowPlaying)
                }
                NavigationBar(
                    modifier = Modifier.height(72.dp),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    tabs.forEachIndexed { i, (label, icon, iconFill) ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            // 导航键跟随主题（对齐 Flutter NavigationBarTheme）：
                            // 选中 onSecondaryContainer + secondaryContainer 药丸，未选中 onSurfaceVariant
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            icon = {
                                Icon(
                                    androidx.compose.ui.res.painterResource(if (tab == i) iconFill else icon),
                                    contentDescription = label,
                                    // PNG 自带深灰色，必须显式 tint 才跟随主题
                                    tint = if (tab == i) MaterialTheme.colorScheme.onSecondaryContainer
                                           else MaterialTheme.colorScheme.onSurfaceVariant,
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
            CompositionLocalProvider(LocalBottomOverlay provides playBarHeight) {
            KeepAliveTabs(tab, 4) { i ->
                when (i) {
                    0 -> HomeScreen(app, onOpenAlbum, onOpenArtist)
                    1 -> LibraryTabs(app, onOpenAlbum, onOpenArtist, onOpenPlaylist)
                    2 -> SearchScreen(app, onOpenAlbum, onOpenArtist)
                    3 -> SettingsScreen(app, onLogout)
                }
            }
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
        Row(
            Modifier.fillMaxWidth().padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.nav_library),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
                modifier = Modifier.weight(1f).padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
            )
        }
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
            KeepAliveTabs(tab, 4) { i ->
                when (i) {
                    0 -> SongsTab(app, onOpenAlbum, onOpenArtist)
                    1 -> AlbumsTab(app, onOpenAlbum, onOpenArtist)
                    2 -> PlaylistsTab(app, onOpenPlaylist)
                    3 -> ArtistsTab(app, onOpenArtist)
                }
            }
        }
    }
}

/** 排序按钮排：全圆角药丸，颜色跟随主题（选中 primary 深底 onPrimary 浅字，未选中 surfaceContainerHigh），后面无大背景 */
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
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    .clickable { onSelect(key) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isSelected) FontWeight.W600 else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * 歌曲页：全量分页加载（search3 空查询 500/页，后台连续翻页直到取完；
 * 服务器不支持空查询时改走专辑枚举兜底），排序药丸保留、作用于已加载全量。
 */
@Composable
private fun SongsTab(
    app: MalenaApp,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val repo = app.serverRepository
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf("name") }
    var menuFor by remember { mutableStateOf<Song?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    // 全量分页加载；首次渐进发布，下拉刷新时攒齐再整体替换（旧列表不闪空）
    suspend fun loadSongs(progressive: Boolean) {
        var acc: List<Song> = emptyList()
        fun publish() {
            if (progressive) {
                songs = acc
                loading = false
                loadingMore = true
            }
        }
        try {
            val pageSize = 500
            var offset = 0
            var first = repo.getSongsPage(offset, pageSize)
            if (first.isEmpty()) {
                // 兜底：不支持空查询搜索的服务器，按专辑枚举全部歌曲
                var albumOffset = 0
                while (true) {
                    val albums = repo.getAlbumList("alphabeticalByName", pageSize, albumOffset)
                    if (albums.isEmpty()) break
                    for (album in albums) {
                        val albumSongs = try {
                            repo.getAlbum(album.id).second
                        } catch (_: Exception) {
                            emptyList()
                        }
                        if (albumSongs.isNotEmpty()) {
                            acc = (acc + albumSongs).distinctBy { it.id }
                            publish()
                        }
                    }
                    albumOffset += albums.size
                    if (albums.size < pageSize) break
                }
            } else {
                while (true) {
                    acc = (acc + first).distinctBy { it.id }
                    publish()
                    offset += first.size
                    if (first.size < pageSize) break
                    first = repo.getSongsPage(offset, pageSize)
                    if (first.isEmpty()) break
                }
            }
            if (acc.isNotEmpty() || progressive) songs = acc
            error = null
        } catch (e: Exception) {
            error = e.message
            if (acc.isNotEmpty()) songs = acc
        }
        loading = false
        loadingMore = false
    }

    LaunchedEffect(Unit) { loadSongs(progressive = true) }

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
            if (!loading && songs.isNotEmpty()) {
                Text(
                    if (loadingMore) stringResource(R.string.loading_songs, songs.size)
                    else stringResource(R.string.songs_loaded, songs.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, bottom = 4.dp),
                )
            }
            if (loading && songs.isEmpty()) {
                LoadingState()
            } else if (error != null && songs.isEmpty()) {
                ErrorState(error, onRetry = { scope.launch { loading = true; loadSongs(progressive = true) } })
            } else {
                MalenaPullRefresh(
                    isRefreshing = refreshing,
                    onRefresh = {
                        scope.launch {
                            refreshing = true
                            loadSongs(progressive = false)
                            refreshing = false
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomOverlay.current + 12.dp)) {
                    error?.let { err -> item { ErrorBanner(err, onRetry = { scope.launch { loadSongs(progressive = false) } }) } }
                    if (sorted.isEmpty() && !loadingMore) {
                        item { EmptyState(stringResource(R.string.state_empty_songs), stringResource(R.string.state_empty_hint), fill = false) }
                    }
                    items(sorted, key = { it.id }) { song ->
                        SongRow(app, song, onLongClick = { menuFor = song }) {
                            // 队列上限 500 首：以点击位置为中心取窗口（对齐 Flutter 队列分页）
                            val idx = sorted.indexOf(song)
                            val from = (idx - 100).coerceIn(0, (sorted.size - 500).coerceAtLeast(0))
                            val window = sorted.subList(from, (from + 500).coerceAtMost(sorted.size))
                            PlayerConnection.playSongs(window, idx - from, repo.client)
                        }
                    }
                    if (loadingMore) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = {
                if (songs.isNotEmpty()) {
                    PlayerConnection.playSongs(songs.shuffled().take(500), 0, repo.client)
                }
            },
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = LocalBottomOverlay.current + 16.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.shuffle_play))
        }
    }

    menuFor?.let { song ->
        SongContextSheet(
            app = app,
            song = song,
            onDismiss = { menuFor = null },
            onOpenArtist = onOpenArtist,
            onOpenAlbum = onOpenAlbum,
        )
    }
}

/** 歌曲行：封面 48 圆角14、歌名加粗、副标题格式大写徽章在歌手前、右侧时长 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRow(app: MalenaApp, song: Song, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val repo = app.serverRepository
    ListItem(
        headlineContent = {
            Text(song.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 音质 tag 对齐 Flutter AudioQualityBadge：透明底、primary 60% 透明 0.8dp 边框、
                // 圆角4、内边距 h4/v1、右距6上距1、9sp 加粗 primary、文案「MP3 320K」
                QualityTag(song.suffix, song.bitRate)
                if (!song.suffix.isNullOrEmpty()) Spacer(Modifier.width(6.dp))
                Text(song.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        leadingContent = {
            AsyncImage(
                placeholder = painterResource(R.drawable.placeholder_thumb),
                error = painterResource(R.drawable.placeholder_thumb),
                model = repo.client.coverUri(song.coverArt, 200),
                contentDescription = song.title,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.size(48.dp).coverShadow(14.dp, 6.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        },
        trailingContent = {
            Text(formatDuration(song.duration), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        modifier = Modifier.height(64.dp).combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
        ),
    )
}

/** 专辑列表行（对齐 Flutter：与歌单同视图，名称加粗，副标题「歌手 · N 首歌曲」） */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumsTab(app: MalenaApp, onOpenAlbum: (String) -> Unit, onOpenArtist: (String) -> Unit) {
    val repo = app.serverRepository
    var albums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var offset by remember { mutableIntStateOf(0) }
    var endReached by remember { mutableStateOf(false) }
    var listType by remember { mutableStateOf("alphabeticalByName") }
    var menuFor by remember { mutableStateOf<Album?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val typeLabels = listOf(
        "alphabeticalByName" to stringResource(R.string.sort_name), "newest" to stringResource(R.string.sort_newest),
        "recent" to stringResource(R.string.home_recent), "frequent" to stringResource(R.string.sort_frequent), "random" to stringResource(R.string.sort_random),
    )

    suspend fun loadAlbums() {
        endReached = false
        try {
            albums = repo.getAlbumList(listType, 50, 0)
            offset = 50
            error = null
        } catch (e: Exception) { error = e.message }
    }

    fun loadMoreAlbums() {
        if (loadingMore) return
        loadingMore = true
        scope.launch {
            try {
                val more = repo.getAlbumList(listType, 50, offset)
                albums = (albums + more).distinctBy { it.id }
                offset += 50
                if (more.isEmpty()) endReached = true
                error = null
            } catch (e: Exception) { error = e.message }
            loadingMore = false
        }
    }

    LaunchedEffect(listType) {
        loading = true
        loadAlbums()
        loading = false
    }

    Column(Modifier.fillMaxSize()) {
        SortChips(typeLabels, listType) { listType = it }
        if (loading && albums.isEmpty()) {
            LoadingState()
            return@Column
        }
        if (error != null && albums.isEmpty()) {
            ErrorState(error, onRetry = { scope.launch { loading = true; loadAlbums(); loading = false } })
            return@Column
        }
        MalenaPullRefresh(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    loadAlbums()
                    refreshing = false
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomOverlay.current + 12.dp)) {
            error?.let { err -> item { ErrorBanner(err, onRetry = { loadMoreAlbums() }) } }
            if (albums.isEmpty()) {
                item { EmptyState(stringResource(R.string.state_empty_albums), stringResource(R.string.state_empty_hint), fill = false) }
            }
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
                            placeholder = painterResource(R.drawable.placeholder_thumb),
                            error = painterResource(R.drawable.placeholder_thumb),
                            model = repo.client.coverUri(album.coverArt, 200),
                            contentDescription = album.name,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.size(48.dp).coverShadow(14.dp, 6.dp).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                    },
                    modifier = Modifier.height(64.dp).combinedClickable(
                        onClick = { onOpenAlbum(album.id) },
                        onLongClick = { menuFor = album },
                    ),
                )
            }
            if (!endReached && albums.isNotEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        if (loadingMore) {
                            CircularProgressIndicator()
                        } else {
                            TextButton(onClick = { loadMoreAlbums() }) { Text(stringResource(R.string.action_load_more)) }
                        }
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
            onOpenArtist = onOpenArtist,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArtistsTab(app: MalenaApp, onOpenArtist: (String) -> Unit) {
    val repo = app.serverRepository
    var artists by remember { mutableStateOf<List<Artist>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var sort by remember { mutableStateOf("name") }
    var menuFor by remember { mutableStateOf<Artist?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    suspend fun loadArtists() {
        try { artists = repo.getArtists(); error = null } catch (e: Exception) { error = e.message }
    }
    LaunchedEffect(Unit) {
        loadArtists()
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
        if (loading && artists.isEmpty()) {
            LoadingState()
            return@Column
        }
        if (error != null && artists.isEmpty()) {
            ErrorState(error, onRetry = { scope.launch { loading = true; loadArtists(); loading = false } })
            return@Column
        }
        MalenaPullRefresh(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    loadArtists()
                    refreshing = false
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomOverlay.current + 12.dp)) {
            error?.let { err -> item { ErrorBanner(err, onRetry = { scope.launch { loadArtists() } }) } }
            if (sorted.isEmpty()) {
                item { EmptyState(stringResource(R.string.state_empty_artists), stringResource(R.string.state_empty_hint), fill = false) }
            }
            items(sorted, key = { it.id }) { artist ->
            ListItem(
                headlineContent = { Text(artist.name, fontWeight = FontWeight.Bold) },
                supportingContent = { Text(stringResource(R.string.album_count, artist.albumCount)) },
                leadingContent = {
                    AsyncImage(
                            placeholder = painterResource(R.drawable.placeholder_thumb),
                            error = painterResource(R.drawable.placeholder_thumb),
                            model = repo.client.coverUri(artist.coverArt ?: artist.id, 200),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape),
                        )
                },
                modifier = Modifier.height(64.dp).combinedClickable(
                    onClick = { onOpenArtist(artist.id) },
                    onLongClick = { menuFor = artist },
                ),
            )
            }
        }
        }
    }

    menuFor?.let { artist ->
        ArtistContextSheet(
            app = app,
            artist = artist,
            onDismiss = { menuFor = null },
            onOpenArtist = onOpenArtist,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlaylistsTab(app: MalenaApp, onOpenPlaylist: (String) -> Unit) {
    val repo = app.serverRepository
    var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var reload by remember { mutableIntStateOf(0) }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("name") }
    var menuFor by remember { mutableStateOf<Playlist?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(reload) {
        try { playlists = repo.getPlaylists(); error = null } catch (e: Exception) { error = e.message }
        loading = false
        refreshing = false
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
            if (loading && playlists.isEmpty()) {
                LoadingState()
            } else if (error != null && playlists.isEmpty()) {
                ErrorState(error, onRetry = { loading = true; reload++ })
            } else {
                MalenaPullRefresh(
                    isRefreshing = refreshing,
                    onRefresh = { refreshing = true; reload++ },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomOverlay.current + 12.dp)) {
                    error?.let { err -> item { ErrorBanner(err, onRetry = { reload++ }) } }
                    if (sorted.isEmpty()) {
                        item { EmptyState(stringResource(R.string.no_playlists), fill = false) }
                    }
                    items(sorted, key = { it.id }) { pl ->
                ListItem(
                    headlineContent = { Text(pl.name, fontWeight = FontWeight.Bold) },
                    supportingContent = { Text(stringResource(R.string.song_count, pl.songCount)) },
                    leadingContent = {
                        AsyncImage(
                            placeholder = painterResource(R.drawable.placeholder_thumb),
                            error = painterResource(R.drawable.placeholder_thumb),
                            model = repo.client.coverUri(pl.coverArt, 200),
                            contentDescription = pl.name,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.size(48.dp).coverShadow(14.dp, 6.dp).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                    },
                    modifier = Modifier.height(64.dp).combinedClickable(
                        onClick = { onOpenPlaylist(pl.id) },
                        onLongClick = { menuFor = pl },
                    ),
                )
                    }
                }
                }
            }
        }
        FloatingActionButton(
            onClick = { showCreate = true },
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = LocalBottomOverlay.current + 16.dp),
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
                                error = null
                                reload++
                            } catch (e: Exception) { error = e.message }
                        }
                    },
                ) { Text(stringResource(R.string.action_create)) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    menuFor?.let { pl ->
        PlaylistContextSheet(
            app = app,
            playlist = pl,
            onDismiss = { menuFor = null },
            onOpenPlaylist = onOpenPlaylist,
            onDeleted = { reload++ },
        )
    }
}
