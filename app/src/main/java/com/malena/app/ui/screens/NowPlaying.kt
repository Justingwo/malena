package com.malena.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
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
)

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
                )
            }
            delay(500)
        }
    }
    return state
}

/** 底部迷你播放条 */
@Composable
fun NowPlayingBar(app: MalenaApp, onOpen: () -> Unit) {
    val state = rememberPlayerState(app)
    if (!state.hasMedia) return

    Surface(color = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 4.dp) {
        Row(
            Modifier.fillMaxWidth().clickable { onOpen() }.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = state.artwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surface),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                Text(state.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
            IconButton(onClick = { PlayerConnection.togglePlayPause() }) {
                Icon(if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "播放/暂停")
            }
            IconButton(onClick = { PlayerConnection.controller?.seekToNext() }) {
                Icon(Icons.Filled.SkipNext, contentDescription = "下一首")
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

    LaunchedEffect(Unit) {
        try { starredIds = repo.starredIds() } catch (_: Exception) { }
    }

    val currentSongId = controller?.currentMediaItem?.mediaId
    val isStarred = currentSongId != null && starredIds.contains(currentSongId)

    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        DetailTopBar("正在播放", onBack, actions = {
            IconButton(onClick = { showQueue = true }) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "播放队列")
            }
        })
        Spacer(Modifier.weight(0.5f))
        AsyncImage(
            model = state.artwork,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth(0.85f).aspectRatio(1f).clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Spacer(Modifier.weight(0.5f))
        Text(state.title.ifEmpty { "未在播放" }, fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(state.artist, fontSize = 15.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    if (isStarred) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "收藏",
                    tint = if (isStarred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    modifier = Modifier.size(28.dp),
                )
            }
            IconButton(onClick = { controller?.seekToPrevious() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "上一首", modifier = Modifier.size(40.dp))
            }
            FilledIconButton(onClick = { PlayerConnection.togglePlayPause() }, modifier = Modifier.size(72.dp)) {
                Icon(
                    if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = "播放/暂停",
                    modifier = Modifier.size(40.dp),
                )
            }
            IconButton(onClick = { controller?.seekToNext() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Filled.SkipNext, contentDescription = "下一首", modifier = Modifier.size(40.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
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
