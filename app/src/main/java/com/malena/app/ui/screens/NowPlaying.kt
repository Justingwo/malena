package com.malena.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.player.PlayerConnection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** 封面立体感（对齐 Flutter CardClip：黑 18% 模糊8 下移3）：Compose shadow 近似 */
@Composable
fun Modifier.coverEdge(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val edge = if (dark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.14f)
    return this.border(0.5.dp, edge, shape)
}

@Composable
fun Modifier.coverShadow(radius: androidx.compose.ui.unit.Dp = 14.dp, elevation: androidx.compose.ui.unit.Dp = 6.dp): Modifier =
    this.shadow(elevation, RoundedCornerShape(radius), clip = false,
        ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
        .coverEdge(RoundedCornerShape(radius))

/** 底部悬浮层实测高度（playbar 实际高度，单一数据源）：LibraryScreen 测量后提供，
 *  各列表底部留白 = 该高度 + 12dp；无 playbar 时为 0，不重复计算 */
val LocalBottomOverlay = compositionLocalOf { 0.dp }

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

/** 页面系统栏匹配：状态栏透明、图标明暗按页面底色；系统导航键背景 = 页面底，离开恢复 app 导航栏色 */
@Composable
fun SystemBarsForPage(pageColor: Color) {
    val restoreColor = MaterialTheme.colorScheme.surfaceContainer
    val view = LocalView.current
    DisposableEffect(pageColor, restoreColor) {
        val window = (view.context as? android.app.Activity)?.window
        if (window != null && !view.isInEditMode) {
            val darkPage = pageColor.luminance() < 0.5f
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = pageColor.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkPage
                isAppearanceLightNavigationBars = !darkPage
            }
        }
        onDispose {
            if (window != null && !view.isInEditMode) {
                window.navigationBarColor = restoreColor.toArgb()
                val darkNav = restoreColor.luminance() < 0.5f
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkNav
                    isAppearanceLightNavigationBars = !darkNav
                }
            }
        }
    }
}


/**
 * playbar 水波进度背景：水从左向右灌满整个 playbar 背景，
 * 已播放比例决定水体宽度，右边缘是持续波动的水面（双层波 + 高光线 + 气泡）。
 * 水色取主题色浅色（primary 低透明度叠在底色上，三主题自动跟随）。
 */
@Composable
private fun WaterProgressBackground(progress: Float, isPlaying: Boolean, modifier: Modifier = Modifier) {
    // 进度每 500ms 更新一次，用 550ms 线性动画衔接，水位平滑推进不跳格
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 550, easing = LinearEasing),
        label = "waterProgress",
    )
    val transition = rememberInfiniteTransition(label = "waterWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 2000 else 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    val bubblePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "bubblePhase",
    )
    val primary = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        if (animatedProgress <= 0f) return@Canvas
        val fillWidth = size.width * animatedProgress
        val amplitude = 5.dp.toPx()
        val wavelength = 34.dp.toPx()

        fun waterPath(width: Float, phaseOffset: Float, amp: Float): Path {
            val path = Path()
            path.moveTo(0f, 0f)
            var y = 0f
            while (y <= size.height) {
                val x = width + sin((y / wavelength) * 2f * PI.toFloat() + phase + phaseOffset) * amp
                path.lineTo(x.coerceIn(0f, size.width), y)
                y += 4f
            }
            path.lineTo((width + sin((size.height / wavelength) * 2f * PI.toFloat() + phase + phaseOffset) * amp).coerceIn(0f, size.width), size.height)
            path.lineTo(0f, size.height)
            path.close()
            return path
        }

        if (animatedProgress >= 0.999f) {
            drawRect(primary.copy(alpha = 0.26f))
        } else {
            // 后层波：更浅、相位错开，营造水体层次
            drawPath(waterPath(fillWidth - 7.dp.toPx(), PI.toFloat() * 0.9f, amplitude * 0.75f), primary.copy(alpha = 0.14f))
            // 主水体
            drawPath(waterPath(fillWidth, 0f, amplitude), primary.copy(alpha = 0.26f))
            // 水面高光线：沿波浪边缘描一笔稍深的主题色
            val edge = Path()
            var y = 0f
            var first = true
            while (y <= size.height) {
                val x = (fillWidth + sin((y / wavelength) * 2f * PI.toFloat() + phase) * amplitude).coerceIn(0f, size.width)
                if (first) { edge.moveTo(x, y); first = false } else edge.lineTo(x, y)
                y += 4f
            }
            drawPath(edge, primary.copy(alpha = 0.45f), style = Stroke(width = 1.6.dp.toPx()))
        }

        // 气泡：在水体内缓缓上升，位置固定种子、大小不一，低透明度不抢文字
        val bubbles = listOf(
            0.10f to 2.2f, 0.24f to 1.4f, 0.38f to 2.8f, 0.52f to 1.6f,
            0.66f to 2.4f, 0.80f to 1.3f, 0.92f to 2.0f,
        )
        bubbles.forEachIndexed { i, (xFraction, radiusDp) ->
            val bx = fillWidth * xFraction
            if (bx < 8.dp.toPx()) return@forEachIndexed
            val speed = 0.55f + (i % 3) * 0.22f
            val rise = ((bubblePhase * speed + i * 0.17f) % 1f)
            val by = size.height * (1f - rise)
            val wobble = sin(phase * 2f + i * 1.7f) * 1.5.dp.toPx()
            drawCircle(
                color = primary.copy(alpha = 0.20f),
                radius = radiusDp.dp.toPx(),
                center = Offset(bx + wobble, by),
            )
        }
    }
}

/** 底部迷你播放条：悬浮圆角20、左右12边距，背景水波灌满表示进度。
 *  按住向上拖：跟随手指上移，渐渐变圆（圆角加大）、变小、淡出；
 *  拖过阈值松手清空播放状态，半途松手弹回原位。 */
@Composable
fun NowPlayingBar(app: MalenaApp, onOpen: () -> Unit) {
    val state = rememberPlayerState(app)
    val density = LocalDensity.current
    val thresholdPx = with(density) { 140.dp.toPx() }
    val dragY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    if (!state.hasMedia) return
    val progress = (-dragY.value / thresholdPx).coerceIn(0f, 1f)
    val corner = (20f + 18f * progress).dp
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(corner),
        shadowElevation = 2.dp,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
            .graphicsLayer {
                translationY = dragY.value
                scaleX = 1f - 0.55f * progress
                scaleY = 1f - 0.25f * progress
                alpha = if (progress < 0.7f) 1f else 1f - (progress - 0.7f) / 0.3f
            }
            .pointerInput(thresholdPx) {
                detectVerticalDragGestures(
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            dragY.snapTo(
                                (dragY.value + dragAmount).coerceIn(-thresholdPx * 1.15f, 0f)
                            )
                        }
                    },
                    onDragEnd = {
                        scope.launch {
                            if (-dragY.value >= thresholdPx) {
                                dragY.animateTo(-thresholdPx * 1.15f, tween(160))
                                PlayerConnection.clearQueue()
                                dragY.snapTo(0f)
                            } else {
                                dragY.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 400f))
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch { dragY.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 400f)) }
                    },
                )
            },
    ) {
        Box(Modifier.clip(RoundedCornerShape(corner))) {
            if (state.durationMs > 0) {
                WaterProgressBackground(
                    progress = (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f),
                    isPlaying = state.isPlaying,
                    modifier = Modifier.matchParentSize(),
                )
            }
            Row(
                Modifier.fillMaxWidth().clickable { onOpen() }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    placeholder = painterResource(R.drawable.placeholder_thumb),
                    error = painterResource(R.drawable.placeholder_thumb),
                    model = state.artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).coverShadow(14.dp, 4.dp).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
        }
    }
}

/** 正在播放页：大封面 + 进度 + 控制 + 收藏 + 队列入口 */
@Composable
fun NowPlayingScreen(app: MalenaApp, onBack: () -> Unit, showLyrics: Boolean, onShowLyricsChange: (Boolean) -> Unit) {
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

    val surfaceColor = MaterialTheme.colorScheme.surface
    SystemBarsForPage(surfaceColor)
    Box(Modifier.fillMaxSize()) {
    // 背景对齐 Flutter：colorScheme.surface 纯色（封面取色渐变已砍，MediaItemGradient 为空）
    Column(
        Modifier.fillMaxSize().background(surfaceColor)
            .statusBarsPadding().navigationBarsPadding()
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
            placeholder = painterResource(R.drawable.placeholder_thumb),
            error = painterResource(R.drawable.placeholder_thumb),
            model = state.artwork,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth(0.85f).aspectRatio(1f).coverShadow(20.dp, 16.dp).clip(RoundedCornerShape(20.dp))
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
        var playMode by remember {
            mutableIntStateOf(
                when {
                    controller?.shuffleModeEnabled == true -> 1
                    controller?.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE -> 2
                    controller?.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ALL -> 3
                    else -> 0
                }
            )
        } // 0关 1随机 2单曲循环 3列表循环
        // 上一排：模式合并 上一曲 播放 下一曲 桃心
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 随机/单曲循环/列表循环合并：按一次变一下 随机→单曲→列表→关。
            // 电台模式下也可点：点击先退出电台再切模式（此前 enabled=!radioMode 导致点不动）
            IconButton(
                onClick = {
                    if (radioMode) PlayerConnection.stopRadio()
                    playMode = (playMode + 1) % 4
                    controller?.shuffleModeEnabled = playMode == 1
                    controller?.repeatMode = when (playMode) {
                        2 -> androidx.media3.common.Player.REPEAT_MODE_ONE
                        3 -> androidx.media3.common.Player.REPEAT_MODE_ALL
                        else -> androidx.media3.common.Player.REPEAT_MODE_OFF
                    }
                },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    when (playMode) {
                        1 -> Icons.Rounded.Shuffle
                        2 -> Icons.Rounded.RepeatOne
                        else -> Icons.Rounded.Repeat
                    },
                    contentDescription = stringResource(R.string.shuffle_play) + "/" + stringResource(R.string.repeat),
                    modifier = Modifier.size(28.dp),
                    tint = if (playMode != 0 && !radioMode) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { controller?.seekToPrevious() }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.prev_track), modifier = Modifier.size(44.dp))
            }
            FilledIconButton(onClick = { PlayerConnection.togglePlayPause() }, modifier = Modifier.size(76.dp)) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.play_pause),
                    modifier = Modifier.size(44.dp),
                )
            }
            IconButton(onClick = { controller?.seekToNext() }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.next_track), modifier = Modifier.size(44.dp))
            }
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
                    tint = if (isStarred) Color(0xFFE53935) else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        // 下一排：电台(左) 歌词(右)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (radioMode) PlayerConnection.stopRadio()
                    else PlayerConnection.startRadioFromCurrent(repo)
                },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    Icons.Rounded.Radio,
                    contentDescription = stringResource(if (radioMode) R.string.radio_stop else R.string.radio_play),
                    modifier = Modifier.size(28.dp),
                    tint = if (radioMode) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { onShowLyricsChange(true) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.Subtitles, contentDescription = stringResource(R.string.lyrics), modifier = Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
    if (showLyrics) {
        Box(Modifier.fillMaxSize()) { LyricsScreen(app = app, onBack = { onShowLyricsChange(false) }) }
    }

    BackHandler(enabled = showQueue) { showQueue = false }
    if (showQueue) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()) {
            QueueScreen(onClose = { showQueue = false })
        }
    }
    }
}
