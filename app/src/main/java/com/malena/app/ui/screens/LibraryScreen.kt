package com.malena.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.malena.app.MalenaApp
import com.malena.app.data.Album
import com.malena.app.data.Artist
import com.malena.app.data.Playlist
import kotlinx.coroutines.launch

/** 主界面：底部导航（专辑 / 艺术家 / 播放列表 / 搜索 / 设置） */
@Composable
fun LibraryScreen(
    app: MalenaApp,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onLogout: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "专辑" to Icons.Filled.Album,
        "艺术家" to Icons.Filled.Person,
        "收藏" to Icons.Filled.Star,
        "播放列表" to Icons.Filled.QueueMusic,
        "搜索" to Icons.Filled.Search,
        "设置" to Icons.Filled.Settings,
    )

    Scaffold(
        bottomBar = {
            // 对齐原版：导航栏高度 72
            NavigationBar(modifier = Modifier.height(72.dp)) {
                tabs.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                0 -> AlbumsTab(app, onOpenAlbum)
                1 -> ArtistsTab(app, onOpenArtist)
                2 -> FavoritesScreen(app, onOpenAlbum, onOpenArtist)
                3 -> PlaylistsTab(app, onOpenPlaylist)
                4 -> SearchScreen(app, onOpenAlbum, onOpenArtist)
                5 -> SettingsScreen(app, onLogout)
            }
        }
    }
}

// ---------- 专辑网格（带筛选器：排序类型 + 流派） ----------

@Composable
fun AlbumsTab(app: MalenaApp, onOpenAlbum: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val repo = app.serverRepository
    var albums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var offset by remember { mutableIntStateOf(0) }
    var endReached by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()

    // 筛选器状态：排序类型 + 流派
    var listType by remember { mutableStateOf("newest") }
    var genre by remember { mutableStateOf<String?>(null) }
    var genres by remember { mutableStateOf<List<com.malena.app.data.Genre>>(emptyList()) }
    var genreMenuOpen by remember { mutableStateOf(false) }

    val typeLabels = listOf("newest" to "最新添加", "recent" to "最近播放", "frequent" to "最常播放", "random" to "随机")

    LaunchedEffect(listType, genre) {
        loading = true
        endReached = false
        try {
            albums = repo.getAlbumList(listType, 40, 0, genre = genre)
            offset = 40
        } catch (_: Exception) { }
        loading = false
    }

    LaunchedEffect(Unit) {
        try { genres = repo.getGenres() } catch (_: Exception) { }
    }

    fun loadMore() {
        if (loadingMore || endReached) return
        loadingMore = true
        scope.launch {
            try {
                val more = repo.getAlbumList(listType, 40, offset, genre = genre)
                albums = albums + more
                offset += 40
                if (more.isEmpty()) endReached = true
            } catch (_: Exception) { }
            loadingMore = false
        }
    }

    LaunchedEffect(gridState) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { last ->
                if (last != null && last >= albums.size - 6) loadMore()
            }
    }

    if (loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    Column(Modifier.fillMaxSize()) {
        // 筛选行：排序类型 + 流派
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            typeLabels.forEach { (type, label) ->
                FilterChip(
                    selected = listType == type && genre == null,
                    onClick = {
                        listType = type
                        genre = null
                    },
                    label = { Text(label, style = MaterialTheme.typography.bodySmall) },
                )
            }
            Box {
                FilterChip(
                    selected = genre != null,
                    onClick = { genreMenuOpen = true },
                    label = { Text(genre ?: "流派", style = MaterialTheme.typography.bodySmall) },
                )
                DropdownMenu(expanded = genreMenuOpen, onDismissRequest = { genreMenuOpen = false }) {
                    DropdownMenuItem(text = { Text("全部流派") }, onClick = {
                        genre = null
                        genreMenuOpen = false
                    })
                    genres.forEach { g ->
                        DropdownMenuItem(
                            text = { Text("${g.name} (${g.albumCount})") },
                            onClick = {
                                listType = "byGenre"
                                genre = g.name
                                genreMenuOpen = false
                            },
                        )
                    }
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        items(albums, key = { it.id }) { album ->
            Column(Modifier.clickable { onOpenAlbum(album.id) }) {
                AsyncImage(
                    model = repo.client.coverUri(album.coverArt),
                    contentDescription = album.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Spacer(Modifier.height(6.dp))
                Text(album.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                Text(
                    album.artist ?: "未知艺术家",
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
            }
        }
        if (loadingMore) {
            items(listOf("loading")) { Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        }
        }
    }
}

// ---------- 艺术家列表 ----------

@Composable
fun ArtistsTab(app: MalenaApp, onOpenArtist: (String) -> Unit) {
    val repo = app.serverRepository
    var artists by remember { mutableStateOf<List<Artist>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        try { artists = repo.getArtists() } catch (_: Exception) { }
        loading = false
    }

    if (loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    LazyColumn(Modifier.fillMaxSize()) {
        items(artists, key = { it.id }) { artist ->
            ListItem(
                headlineContent = { Text(artist.name) },
                supportingContent = { Text("${artist.albumCount} 张专辑") },
                leadingContent = {
                    Icon(Icons.Filled.Person, null, tint = MaterialTheme.colorScheme.primary)
                },
                modifier = Modifier.clickable { onOpenArtist(artist.id) },
            )
        }
    }
}

// ---------- 播放列表 ----------

@Composable
fun PlaylistsTab(app: MalenaApp, onOpenPlaylist: (String) -> Unit) {
    val repo = app.serverRepository
    var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var reload by remember { mutableIntStateOf(0) }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(reload) {
        try { playlists = repo.getPlaylists() } catch (_: Exception) { }
        loading = false
    }

    Box(Modifier.fillMaxSize()) {
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Box
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (playlists.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("还没有播放列表，点右下角新建", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                    }
                }
            }
            items(playlists, key = { it.id }) { pl ->
                ListItem(
                    headlineContent = { Text(pl.name) },
                    supportingContent = { Text("${pl.songCount} 首") },
                    leadingContent = {
                        AsyncImage(
                            model = repo.client.coverUri(pl.coverArt, 200),
                            contentDescription = pl.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                    },
                    modifier = Modifier.clickable { onOpenPlaylist(pl.id) },
                )
            }
        }
        FloatingActionButton(
            onClick = { showCreate = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "新建播放列表")
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("新建播放列表") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("列表名称") },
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
                ) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("取消") } },
        )
    }
}
