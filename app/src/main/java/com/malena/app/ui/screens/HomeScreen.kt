package com.malena.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Album
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.data.Album
import com.malena.app.data.Song
import com.malena.app.player.PlayerConnection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 首页（对齐 Flutter browse_page）：随心听轮播 + 播放最多/最近播放/已收藏单曲分区 */
@Composable
fun HomeScreen(app: MalenaApp, onOpenAlbum: (String) -> Unit, onOpenArtist: (String) -> Unit = {}) {
    val repo = app.serverRepository
    var carouselSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var carouselAlbums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var frequent by remember { mutableStateOf<List<Song>>(emptyList()) }
    var recent by remember { mutableStateOf<List<Song>>(emptyList()) }
    var starred by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var menuFor by remember { mutableStateOf<Song?>(null) }

    suspend fun loadHome() {
        var firstError: String? = null
        fun note(e: Exception) { if (firstError == null) firstError = e.message }
        try { carouselSongs = repo.getRandomSongs(4) } catch (e: Exception) { note(e) }
        try { carouselAlbums = repo.getAlbumList("random", 4, 0) } catch (e: Exception) { note(e) }
        // 播放最多/最近播放：专辑排名关联取单曲（每张专辑取第一首）
        suspend fun songsByRank(type: String): List<Song> = try {
            repo.getAlbumList(type, 10, 0).mapNotNull { album ->
                try { repo.getAlbum(album.id).second.firstOrNull() } catch (e: Exception) { note(e); null }
            }
        } catch (e: Exception) { note(e); emptyList() }
        frequent = songsByRank("frequent")
        recent = songsByRank("recent")
        try { starred = repo.getStarred().songs.take(20) } catch (e: Exception) { note(e) }
        error = firstError
    }
    val homeEmpty = frequent.isEmpty() && recent.isEmpty() && starred.isEmpty() &&
        carouselSongs.isEmpty() && carouselAlbums.isEmpty()

    LaunchedEffect(Unit) {
        loadHome()
        loading = false
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
    // 固定顶栏：不随列表滑动
    Text(
        stringResource(R.string.nav_home),
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
            .padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
    )
    Box(Modifier.weight(1f)) {
    MalenaPullRefresh(
        isRefreshing = refreshing,
        onRefresh = {
            scope.launch {
                refreshing = true
                loadHome()
                refreshing = false
            }
        },
    ) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomOverlay.current + 12.dp)) {
        if (carouselSongs.isNotEmpty() || carouselAlbums.isNotEmpty()) {
            item { ShuffleCarousel(app, carouselSongs, carouselAlbums, onOpenAlbum) }
        }
        if (loading && homeEmpty) {
            item { LoadingState(Modifier.height(240.dp)) }
        }
        if (!loading && error != null && homeEmpty) {
            item {
                ErrorState(error, onRetry = {
                    scope.launch { loading = true; loadHome(); loading = false }
                }, modifier = Modifier.height(320.dp))
            }
        } else if (!loading && error != null) {
            item { ErrorBanner(error, onRetry = { scope.launch { loadHome() } }) }
        }
        if (frequent.isNotEmpty()) item { SongSection(app, stringResource(R.string.home_frequent), frequent, Icons.Rounded.TrendingUp) { menuFor = it } }
        if (recent.isNotEmpty()) item { SongSection(app, stringResource(R.string.home_recent), recent, Icons.Rounded.History) { menuFor = it } }
        if (starred.isNotEmpty()) item { SongSection(app, stringResource(R.string.home_starred), starred, Icons.Rounded.Favorite) { menuFor = it } }
        if (!loading && error == null && homeEmpty) {
            item { EmptyState(stringResource(R.string.home_empty), fill = false) }
        }
    }
    }
    }
    }

    // 电台 FAB（对齐 Flutter 首页 RadioPlayFab）：随机一首为种子开相似歌曲电台
    FloatingActionButton(
        onClick = {
            scope.launch {
                val seed = (carouselSongs + frequent + starred).randomOrNull()
                    ?: try { repo.getRandomSongs(1).firstOrNull() } catch (e: Exception) { error = e.message; null }
                if (seed != null) PlayerConnection.playRadio(seed, repo)
                else if (error == null) error = app.getString(R.string.radio_failed)
            }
        },
        modifier = Modifier.align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = LocalBottomOverlay.current + 16.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Icon(Icons.Rounded.Radio, contentDescription = stringResource(R.string.radio_play))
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

private sealed interface CarouselItem {
    data class OfSong(val song: Song) : CarouselItem
    data class OfAlbum(val album: Album) : CarouselItem
}

@Composable
private fun ShuffleCarousel(
    app: MalenaApp,
    songs: List<Song>,
    albums: List<Album>,
    onOpenAlbum: (String) -> Unit,
) {
    val repo = app.serverRepository
    // 冻结首批非空结果，防同步换图（对齐 Flutter）
    val items = remember(songs, albums) {
        buildList<CarouselItem> {
            songs.forEach { add(CarouselItem.OfSong(it)) }
            albums.forEach { add(CarouselItem.OfAlbum(it)) }
        }
    }
    if (items.isEmpty()) return
    // 内部轮换：固定卡片内内容交叉淡入+轻微横移，不整页滑动；左右拖动可手动切换
    var index by remember(items) { mutableIntStateOf(0) }
    LaunchedEffect(index, items.size) {
        delay(7000)
        if (items.size > 1) index = (index + 1) % items.size
    }
    Column {
        Row(
            Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Casino, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.home_shuffle), style = MaterialTheme.typography.titleMedium)
        }
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(200.dp)
                .coverShadow(20.dp, 12.dp).clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .pointerInput(items.size) {
                    var dragX = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragX = 0f },
                        onHorizontalDrag = { _, amount -> dragX += amount },
                        onDragEnd = {
                            if (items.size > 1 && kotlin.math.abs(dragX) > 60f) {
                                index = if (dragX < 0) (index + 1) % items.size
                                else (index - 1 + items.size) % items.size
                            }
                        },
                    )
                },
        ) {
            AnimatedContent(
                targetState = index,
                transitionSpec = {
                    (fadeIn(tween(600)) + slideInHorizontally(tween(600)) { it / 8 }) togetherWith
                        (fadeOut(tween(600)) + slideOutHorizontally(tween(600)) { -it / 8 })
                },
                label = "shuffleCarousel",
            ) { page ->
                val item = items[page]
                val cover: String?
                val title: String
                val subtitle: String
                val typeLabel: String
                val typeIcon: ImageVector
                val onClick: () -> Unit
                when (item) {
                    is CarouselItem.OfSong -> {
                        cover = repo.client.coverUri(item.song.coverArt)
                        title = item.song.title
                        subtitle = item.song.artist ?: ""
                        typeLabel = stringResource(R.string.carousel_song)
                        typeIcon = Icons.Rounded.MusicNote
                        onClick = { PlayerConnection.playSongs(songs, songs.indexOf(item.song), repo.client) }
                    }
                    is CarouselItem.OfAlbum -> {
                        cover = repo.client.coverUri(item.album.coverArt)
                        title = item.album.name
                        subtitle = item.album.artist ?: ""
                        typeLabel = stringResource(R.string.carousel_album)
                        typeIcon = Icons.Rounded.Album
                        onClick = { onOpenAlbum(item.album.id) }
                    }
                }
                Box(Modifier.fillMaxSize().clickable { onClick() }) {
                    AsyncImage(
                        placeholder = painterResource(R.drawable.placeholder_thumb),
                        error = painterResource(R.drawable.placeholder_thumb),
                        model = cover, contentDescription = title, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))),
                        ),
                    )
                    Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                        // 歌曲/专辑标识：歌曲名/专辑名正上方，图标在前
                        Row(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(typeIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(typeLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.W600)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (subtitle.isNotEmpty()) {
                            Text(subtitle, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        // 小点点：当前点拉长成胶囊，宽度/颜色平滑过渡
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.indices.forEach { i ->
                val selected = i == index
                val dotWidth by animateDpAsState(if (selected) 22.dp else 6.dp, tween(400), label = "dotWidth")
                val dotColor by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                    tween(400), label = "dotColor",
                )
                Box(
                    Modifier.padding(horizontal = 3.dp).width(dotWidth).height(6.dp)
                        .clip(RoundedCornerShape(50)).background(dotColor)
                        .clickable { index = i },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongSection(app: MalenaApp, title: String, songs: List<Song>, icon: ImageVector, onLongClick: (Song) -> Unit = {}) {
    val repo = app.serverRepository
    Column(Modifier.padding(top = 20.dp)) {
        Row(
            Modifier.padding(start = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(songs, key = { it.id }) { song ->
                Column(
                    Modifier.width(140.dp).combinedClickable(
                        onClick = {
                            PlayerConnection.playSongs(songs, songs.indexOf(song), repo.client)
                        },
                        onLongClick = { onLongClick(song) },
                    ),
                ) {
                    AsyncImage(
                        placeholder = painterResource(R.drawable.placeholder_thumb),
                        error = painterResource(R.drawable.placeholder_thumb),
                        model = repo.client.coverUri(song.coverArt, 400),
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(140.dp).coverShadow(14.dp, 8.dp).clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(song.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        song.artist ?: "",
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
