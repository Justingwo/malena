package com.malena.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.res.stringResource
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.player.PlayerConnection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 播放状态快照 */
data class PlayerUiState(
    val hasMedia: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val artwork: String? = null,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val suffix: String? = null,
    val bitRate: Int? = null,
)

/** 音质 tag（同歌曲列表）：透明底、primary 60% 0.8dp 边框、圆角4、9sp 加粗「MP3 320K」 */
@Composable
fun QualityTag(suffix: String?, bitRate: Int?) {
    suffix?.takeIf { it.isNotEmpty() }?.let {
        Box(
            Modifier.padding(top = 1.dp)
                .border(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
        ) {
            Text(
                if (bitRate != null) "${it.uppercase()} ${bitRate}K" else it.uppercase(),
                fontSize = 9.sp, fontWeight = FontWeight.Bold, lineHeight = 9.9.sp,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun rememberPlayerState(app: MalenaApp): PlayerUiState {
    val repo = app.serverRepository
    var state by remember { mutableStateOf(PlayerUiState()) }

    DisposableEffect(Unit) {
        PlayerConnection.connect(app) {
            // 连接成功后立即刷新一次
        }
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                state = state.copy(isPlaying = isPlaying)
            }
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                state = state.copy(
                    hasMedia = mediaItem != null,
                    title = mediaItem?.mediaMetadata?.title?.toString() ?: "",
                    artist = mediaItem?.mediaMetadata?.artist?.toString() ?: "",
                    artwork = mediaItem?.mediaMetadata?.artworkUri?.toString(),
                    suffix = mediaItem?.mediaMetadata?.extras?.getString("suffix"),
                    bitRate = mediaItem?.mediaMetadata?.extras?.let { if (it.containsKey("bitRate")) it.getInt("bitRate") else null },
                )
            }
        }
        PlayerConnection.addListener(listener)
        onDispose { PlayerConnection.removeListener(listener) }
    }

    // 定时刷新进度
    LaunchedEffect(Unit) {
        while (true) {
            PlayerConnection.controller?.let { c ->
                val meta = c.currentMediaItem?.mediaMetadata
                state = state.copy(
                    hasMedia = c.currentMediaItem != null,
                    isPlaying = c.isPlaying,
                    title = meta?.title?.toString() ?: state.title,
                    artist = meta?.artist?.toString() ?: state.artist,
                    artwork = meta?.artworkUri?.toString() ?: state.artwork,
                    positionMs = c.currentPosition,
                    durationMs = c.duration.coerceAtLeast(0),
                    suffix = meta?.extras?.getString("suffix") ?: state.suffix,
                    bitRate = meta?.extras?.let { if (it.containsKey("bitRate")) it.getInt("bitRate") else null } ?: state.bitRate,
                )
            }
            delay(500)
        }
    }
    return state
}

/** 底部迷你播放条：悬浮圆角20、左右12边距、底部进度线（对齐 Flutter） */
@Composable
fun NowPlayingBar(app: MalenaApp, onOpen: () -> Unit) {
    val state = rememberPlayerState(app)
    if (!state.hasMedia) return
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 2.dp,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable { onOpen() }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = state.artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        QualityTag(state.suffix, state.bitRate)
                        if (!state.suffix.isNullOrEmpty()) Spacer(Modifier.width(6.dp))
                        Text(state.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                FilledIconButton(
                    onClick = { PlayerConnection.togglePlayPause() },
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.play_pause), modifier = Modifier.size(26.dp))
                }
            }
            if (state.durationMs > 0) {
                LinearProgressIndicator(
                    progress = { (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )
            }
        }
    }
}

/** 正在播放页：大封面 + 进度 + 控制 + 收藏 + 队列入口 */
@Composable
fun NowPlayingScreen(app: MalenaApp, onBack: () -> Unit) {
    val state = rememberPlayerState(app)
    val controller = PlayerConnection.controller
    val repo = app.serverRepository
    val scope = rememberCoroutineScope()
    var showQueue by remember { mutableStateOf(false) }
    var starredIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val radioMode by PlayerConnection.radioMode.collectAsState()

    LaunchedEffect(Unit) {
        try { starredIds = repo.starredIds() } catch (_: Exception) { }
    }

    val currentSongId = controller?.currentMediaItem?.mediaId
    val isStarred = currentSongId != null && starredIds.contains(currentSongId)

    // 背景对齐 Flutter：colorScheme.surface 纯色（封面取色渐变已砍，MediaItemGradient 为空）
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DetailTopBar(stringResource(R.string.now_playing), onBack, actions = {
            IconButton(onClick = { showQueue = true }) {
                Icon(Icons.Rounded.QueueMusic, contentDescription = stringResource(R.string.queue), modifier = Modifier.size(30.dp))
            }
        })
        Spacer(Modifier.weight(0.5f))
        AsyncImage(
            model = state.artwork,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth(0.85f).aspectRatio(1f).clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Spacer(Modifier.weight(0.5f))
        Text(state.title.ifEmpty { stringResource(R.string.not_playing) }, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            QualityTag(state.suffix, state.bitRate)
            if (!state.suffix.isNullOrEmpty()) Spacer(Modifier.width(6.dp))
            Text(state.artist, fontSize = 16.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (radioMode) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Radio, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    stringResource(R.string.radio_mode),
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(Modifier.height(20.dp))

        if (state.durationMs > 0) {
            var dragging by remember { mutableStateOf(false) }
            var dragPos by remember { mutableFloatStateOf(0f) }
            Slider(
                value = if (dragging) dragPos else (state.positionMs.toFloat() / state.durationMs),
                onValueChange = {
                    dragging = true
                    dragPos = it
                },
                onValueChangeFinished = {
                    controller?.seekTo((dragPos * state.durationMs).toLong())
                    dragging = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration((state.positionMs / 1000).toInt()), fontSize = 12.sp)
                Text(formatDuration((state.durationMs / 1000).toInt()), fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            IconButton(onClick = {
                if (currentSongId != null) {
                    val wasStarred = isStarred
                    starredIds = if (wasStarred) starredIds - currentSongId else starredIds + currentSongId
                    scope.launch {
                        try {
                            if (wasStarred) repo.unstar(listOf(currentSongId)) else repo.star(listOf(currentSongId))
                        } catch (_: Exception) { }
                    }
                }
            }, modifier = Modifier.size(48.dp)) {
                Icon(
                    if (isStarred) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.star),
                    tint = if (isStarred) androidx.compose.ui.graphics.Color(0xFFE53935) else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    modifier = Modifier.size(36.dp),
                )
            }
            IconButton(onClick = { controller?.seekToPrevious() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.prev_track), modifier = Modifier.size(60.dp))
            }
            FilledIconButton(onClick = { PlayerConnection.togglePlayPause() }, modifier = Modifier.size(90.dp)) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.play_pause),
                    modifier = Modifier.size(52.dp),
                )
            }
            IconButton(onClick = { controller?.seekToNext() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.next_track), modifier = Modifier.size(60.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        var shuffleOn by remember { mutableStateOf(false) }
        var repeatMode by remember { mutableIntStateOf(0) }
        var showLyrics by remember { mutableStateOf(false) }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    shuffleOn = !shuffleOn
                    controller?.shuffleModeEnabled = shuffleOn
                },
                enabled = !radioMode,
            ) {
                Icon(
                    Icons.Rounded.Shuffle, contentDescription = stringResource(R.string.shuffle_play), modifier = Modifier.size(30.dp),
                    tint = if (shuffleOn && !radioMode) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = {
                if (radioMode) {
                    PlayerConnection.stopRadio()
                } else {
                    PlayerConnection.startRadioFromCurrent(repo)
                }
            }) {
                Icon(
                    Icons.Rounded.Radio,
                    contentDescription = stringResource(
                        if (radioMode) R.string.radio_stop else R.string.radio_play,
                    ),
                    modifier = Modifier.size(30.dp),
                    tint = if (radioMode) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = {
                repeatMode = (repeatMode + 1) % 3
                controller?.repeatMode = repeatMode
            }) {
                Icon(
                    if (repeatMode == 1) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = stringResource(R.string.repeat), modifier = Modifier.size(30.dp),
                    tint = if (repeatMode != 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { showLyrics = true }) {
                Icon(Icons.Rounded.Mic, contentDescription = stringResource(R.string.lyrics), modifier = Modifier.size(30.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
        if (showLyrics) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showLyrics = false },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    LyricsScreen(app = app, onBack = { showLyrics = false })
                }
            }
        }
    }

    if (showQueue) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showQueue = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(color = MaterialTheme.colorScheme.background) {
                QueueScreen(onClose = { showQueue = false })
            }
        }
    }
}
