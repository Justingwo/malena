package com.malena.app.ui.screens

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.data.Album
import com.malena.app.data.Artist
import com.malena.app.data.GenreUtils
import com.malena.app.data.Song
import com.malena.app.player.PlayerConnection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 搜索页（对齐 Flutter）：全圆角搜索框；空查询显示流派白名单 12 类卡片 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
    app: MalenaApp,
    active: Boolean = true,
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
    var searchError by remember { mutableStateOf<String?>(null) }
    var searchRetry by remember { mutableIntStateOf(0) }
    var genreError by remember { mutableStateOf<String?>(null) }
    var genreLoading by remember { mutableStateOf(true) }
    var genreRetry by remember { mutableIntStateOf(0) }
    // 每类分页：已加载条数即下页 offset；返回满页才可能有更多
    var artistsMore by remember { mutableStateOf(false) }
    var albumsMore by remember { mutableStateOf(false) }
    var songsMore by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf<String?>(null) }
    var moreError by remember { mutableStateOf<String?>(null) }
    var genreGroups by remember { mutableStateOf<List<GenreUtils.GenreGroup>>(emptyList()) }
    var openGenre by remember { mutableStateOf<GenreUtils.GenreGroup?>(null) }
    var menuSong by remember { mutableStateOf<Song?>(null) }
    var menuAlbum by remember { mutableStateOf<Album?>(null) }
    var menuArtist by remember { mutableStateOf<Artist?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(genreRetry) {
        genreLoading = true
        try {
            genreGroups = GenreUtils.group(repo.getGenres())
            genreError = null
        } catch (e: Exception) { genreError = e.message }
        genreLoading = false
    }

    LaunchedEffect(query, searchRetry) {
        if (query.isBlank()) {
            artists = emptyList(); albums = emptyList(); songs = emptyList()
            searched = false
            searchError = null
            return@LaunchedEffect
        }
        delay(350)
        searching = true
        try {
            val (a, al, s) = repo.search(query.trim())
            artists = a; albums = al; songs = s
            artistsMore = a.size >= 10; albumsMore = al.size >= 20; songsMore = s.size >= 30
            searchError = null
            moreError = null
        } catch (e: Exception) {
            searchError = e.message
        }
        searching = false
        searched = true
    }

    // 查看更多：只翻该类（其余 count=0），追加去重；失败保留按钮可重试
    fun loadMore(kind: String) {
        if (loadingMore != null) return
        loadingMore = kind
        moreError = null
        scope.launch {
            try {
                when (kind) {
                    "artists" -> {
                        val (a, _, _) = repo.search(query.trim(), artistOffset = artists.size, albumCount = 0, songCount = 0)
                        artists = (artists + a).distinctBy { it.id }
                        artistsMore = a.size >= 10
                    }
                    "albums" -> {
                        val (_, al, _) = repo.search(query.trim(), artistCount = 0, albumOffset = albums.size, songCount = 0)
                        albums = (albums + al).distinctBy { it.id }
                        albumsMore = al.size >= 20
                    }
                    else -> {
                        val (_, _, s) = repo.search(query.trim(), artistCount = 0, albumCount = 0, songOffset = songs.size)
                        songs = (songs + s).distinctBy { it.id }
                        songsMore = s.size >= 30
                    }
                }
            } catch (e: Exception) {
                moreError = e.message
            }
            loadingMore = null
        }
    }

    // 流派页是状态覆盖层不在返回栈里；保活的隐藏页不拦截
    BackHandler(enabled = active && openGenre != null) { openGenre = null }
    val genre = openGenre
    if (genre != null) {
        GenreSongsScreen(app, genre, onBack = { openGenre = null }, onOpenAlbum = onOpenAlbum, onOpenArtist = onOpenArtist)
        return
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.nav_search),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
        )
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )
        Spacer(Modifier.height(12.dp))
        if (searching) {
            LoadingState()
            return@Column
        }
        if (searched && searchError != null && artists.isEmpty() && albums.isEmpty() && songs.isEmpty()) {
            ErrorState(searchError, onRetry = { searchRetry++ })
            return@Column
        }
        if (!searched) {
            if (genreLoading && genreGroups.isEmpty()) {
                LoadingState()
                return@Column
            }
            if (genreError != null && genreGroups.isEmpty()) {
                ErrorState(genreError, onRetry = { genreRetry++ })
                return@Column
            }
            // 流派卡片双列网格：圆角16高92、低饱和底色、右下角斜放代表封面、歌曲数
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                // weight(1f) 占满剩余高度保证可滚动（fillMaxSize 在 Column 内会把网格撑到
                // 标题+搜索框之外，底部行被 playbar/导航栏挡住且拉不动）
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = LocalBottomOverlay.current + 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (genreGroups.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(stringResource(R.string.genre_none), stringResource(R.string.state_empty_hint), fill = false)
                    }
                }
                items(genreGroups, key = { it.display }) { group ->
                    GenreCard(app, group) { openGenre = group }
                }
            }
            return@Column
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomOverlay.current + 12.dp)) {
            if (songs.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.tab_songs)) }
                itemsIndexed(songs, key = { _, it -> "s_${it.id}" }) { index, song ->
                    SongRow(app, song, onLongClick = { menuSong = song }) {
                        PlayerConnection.playSongs(songs, songs.indexOf(song), repo.client)
                    }
                    if (index < songs.lastIndex) ListDivider()
                }
            }
            if (songsMore) {
                item { ViewMoreButton(loadingMore == "songs") { loadMore("songs") } }
            }
            if (albums.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.tab_albums)) }
                itemsIndexed(albums, key = { _, it -> "al_${it.id}" }) { index, album ->
                    ListItem(
                        headlineContent = { Text(album.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text((album.artist ?: stringResource(R.string.unknown_artist)) + " · " + stringResource(R.string.song_count, album.songCount), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = {
                            AsyncImage(
                                placeholder = painterResource(R.drawable.placeholder_thumb),
                                error = painterResource(R.drawable.placeholder_thumb),
                                model = repo.client.coverUri(album.coverArt, 200),
                                contentDescription = album.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(48.dp).coverShadow(14.dp, 6.dp).clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            )
                        },
                        modifier = Modifier.combinedClickable(
                            onClick = { onOpenAlbum(album.id) },
                            onLongClick = { menuAlbum = album },
                        ),
                    )
                    if (index < albums.lastIndex) ListDivider()
                }
            }
            if (albumsMore) {
                item { ViewMoreButton(loadingMore == "albums") { loadMore("albums") } }
            }
            if (artists.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.tab_artists)) }
                itemsIndexed(artists, key = { _, it -> "a_${it.id}" }) { index, artist ->
                    ListItem(
                        headlineContent = { Text(artist.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(stringResource(R.string.album_count, artist.albumCount)) },
                        leadingContent = { AsyncImage(
                            placeholder = painterResource(R.drawable.placeholder_thumb),
                            error = painterResource(R.drawable.placeholder_thumb),
                            model = repo.client.coverUri(artist.coverArt ?: artist.id, 200),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).coverEdge(androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape),
                        ) },
                        modifier = Modifier.combinedClickable(
                            onClick = { onOpenArtist(artist.id) },
                            onLongClick = { menuArtist = artist },
                        ),
                    )
                    if (index < artists.lastIndex) ListDivider()
                }
            }
            if (artistsMore) {
                item { ViewMoreButton(loadingMore == "artists") { loadMore("artists") } }
            }
            moreError?.let { err ->
                item { ErrorBanner(err, onRetry = { moreError = null }) }
            }
            if (searchError != null && (artists.isNotEmpty() || albums.isNotEmpty() || songs.isNotEmpty())) {
                item { ErrorBanner(searchError, onRetry = { searchRetry++ }) }
            }
            if (artists.isEmpty() && albums.isEmpty() && songs.isEmpty()) {
                item { EmptyState(stringResource(R.string.search_no_results), fill = false) }
            }
        }
    }

    menuSong?.let { song ->
        SongContextSheet(app, song, onDismiss = { menuSong = null },
            onOpenArtist = onOpenArtist, onOpenAlbum = onOpenAlbum)
    }
    menuAlbum?.let { album ->
        AlbumContextSheet(app, album, onDismiss = { menuAlbum = null },
            onOpenAlbum = onOpenAlbum, onOpenArtist = onOpenArtist)
    }
    menuArtist?.let { artist ->
        ArtistContextSheet(app, artist, onDismiss = { menuArtist = null },
            onOpenArtist = onOpenArtist)
    }
}

@Composable
private fun ViewMoreButton(loading: Boolean, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant)
        } else {
            TextButton(onClick = onClick) { Text(stringResource(R.string.action_view_more)) }
        }
    }
}

@Composable
private fun GenreCard(app: MalenaApp, group: GenreUtils.GenreGroup, onClick: () -> Unit) {
    val repo = app.serverRepository
    var cover by remember(group.display) { mutableStateOf<String?>(null) }
    LaunchedEffect(group.display) {
        try {
            val first = group.rawNames.firstOrNull()?.let { repo.getSongsByGenre(it, 1).firstOrNull() }
            cover = repo.client.coverUri(first?.coverArt, 300)
        } catch (_: Exception) { }
    }
    // 低饱和底色：HSL 饱和0.35 亮度0.36，按流派名哈希取色相（对齐 Flutter）
    val hue = (group.display.hashCode().mod(360)).toFloat()
    val bg = Color.hsl(hue, 0.35f, 0.36f)
    Box(
        Modifier.fillMaxWidth().height(92.dp).coverShadow(16.dp, 8.dp).clip(RoundedCornerShape(16.dp))
            .background(bg).clickable { onClick() },
    ) {
        cover?.let {
            AsyncImage(
                placeholder = painterResource(R.drawable.placeholder_thumb),
                error = painterResource(R.drawable.placeholder_thumb),
                model = it, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(64.dp).align(Alignment.BottomEnd)
                    .offset(x = 8.dp, y = 12.dp).rotate(18f)
                    .coverEdge(RoundedCornerShape(8.dp)).clip(RoundedCornerShape(8.dp)),
            )
        }
        Column(Modifier.align(Alignment.CenterStart).padding(start = 14.dp, end = 48.dp)) {
            Text(genreDisplayName(group.display), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.song_count, group.songCount), color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun GenreSongsScreen(
    app: MalenaApp,
    group: GenreUtils.GenreGroup,
    onBack: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val repo = app.serverRepository
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var menuFor by remember { mutableStateOf<Song?>(null) }
    LaunchedEffect(group.display, retry) {
        loading = true
        val all = mutableListOf<Song>()
        var firstError: String? = null
        for (raw in group.rawNames) {
            try { all += repo.getSongsByGenre(raw, 200) } catch (e: Exception) {
                if (firstError == null) firstError = e.message
            }
        }
        songs = all.distinctBy { it.id }
        // 全部失败才算错误态；部分成功展示已有歌曲并在顶部提示
        error = firstError
        loading = false
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Text(genreDisplayName(group.display), style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp))
        }
        if (loading && songs.isEmpty()) {
            LoadingState()
            return@Column
        }
        if (error != null && songs.isEmpty()) {
            ErrorState(error, onRetry = { retry++ })
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomOverlay.current + 12.dp)) {
            error?.let { err -> item { ErrorBanner(err, onRetry = { retry++ }) } }
            itemsIndexed(songs, key = { _, it -> it.id }) { index, song ->
                SongRow(app, song, onLongClick = { menuFor = song }) {
                    PlayerConnection.playSongs(songs, songs.indexOf(song), repo.client)
                }
                if (index < songs.lastIndex) ListDivider()
            }
            if (songs.isEmpty()) {
                item { EmptyState(stringResource(R.string.genre_no_songs), fill = false) }
            }
        }
    }

    menuFor?.let { song ->
        SongContextSheet(app, song, onDismiss = { menuFor = null },
            onOpenArtist = onOpenArtist, onOpenAlbum = onOpenAlbum)
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** 流派白名单显示名本地化（GenreUtils 内部仍用中文名作键） */
@androidx.compose.runtime.Composable
private fun genreDisplayName(display: String): String = stringResource(
    when (display) {
        "摇滚" -> R.string.genre_rock
        "古典" -> R.string.genre_classical
        "流行" -> R.string.genre_pop
        "新世纪" -> R.string.genre_new_age
        "民谣" -> R.string.genre_folk
        "歌剧" -> R.string.genre_opera
        "迪斯科" -> R.string.genre_disco
        "舞曲" -> R.string.genre_dance
        "蓝调" -> R.string.genre_blues
        "原声带" -> R.string.genre_soundtrack
        "动漫" -> R.string.genre_anime
        "电影" -> R.string.genre_film
        else -> R.string.genre_none
    }
)
