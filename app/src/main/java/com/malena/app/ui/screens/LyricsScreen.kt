package com.malena.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.data.Song
import com.malena.app.player.PlayerConnection
import kotlinx.coroutines.delay

private data class LyricLine(val timeMs: Long?, val text: String)

private fun parseLyrics(raw: String): List<LyricLine> {
    val timeRegex = Regex("""\[(\d+):(\d+(?:\.\d+)?)]""")
    val metaRegex = Regex("""^\[(ti|ar|al|by|offset|length|re|ve):.*]$""", RegexOption.IGNORE_CASE)
    val offsetMs = Regex("""\[offset:([+-]?\d+)]""", RegexOption.IGNORE_CASE)
        .find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    val parsed = raw.lines().flatMap { line ->
        val trimmed = line.trim()
        if (trimmed.isEmpty() || metaRegex.matches(trimmed)) return@flatMap emptyList()
        val text = trimmed.replace(timeRegex, "").trim()
        if (text.isEmpty()) return@flatMap emptyList()
        val times = timeRegex.findAll(trimmed).map {
            val min = it.groupValues[1].toLong()
            val sec = it.groupValues[2].toDouble()
            (min * 60_000 + sec * 1000).toLong() + offsetMs
        }.toList()
        if (times.isEmpty()) listOf(LyricLine(null, text))
        else times.map { LyricLine(it.coerceAtLeast(0L), text) }
    }
    // 有时间戳的行按时间排序，保证当前行判定与自动滚动顺序正确
    return if (parsed.any { it.timeMs != null }) {
        parsed.sortedWith(compareBy { it.timeMs ?: Long.MAX_VALUE })
    } else parsed
}

/** 全屏歌词（对齐 Flutter）：当前行 24 号高亮自动滚动 */
@Composable
fun LyricsScreen(app: MalenaApp, onBack: () -> Unit) {
    val repo = app.serverRepository
    val controller = PlayerConnection.controller
    val mediaId = controller?.currentMediaItem?.mediaId
    val meta = controller?.currentMediaItem?.mediaMetadata
    var lines by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    val listState = rememberLazyListState()

    LaunchedEffect(mediaId) {
        loading = true
        lines = emptyList()
        if (mediaId != null) {
            val song = Song(
                id = mediaId,
                title = meta?.title?.toString() ?: "",
                artist = meta?.artist?.toString(),
                album = meta?.albumTitle?.toString(),
                duration = ((controller?.duration ?: 0L) / 1000).toInt().coerceAtLeast(0),
            )
            val raw = try { repo.getLyrics(song) } catch (_: Exception) { null }
            lines = raw?.let { parseLyrics(it) } ?: emptyList()
        }
        loading = false
    }

    LaunchedEffect(Unit) {
        while (true) {
            positionMs = PlayerConnection.controller?.currentPosition ?: 0L
            delay(300)
        }
    }

    val currentIndex = remember(lines, positionMs) {
        var idx = -1
        lines.forEachIndexed { i, line ->
            if (line.timeMs != null && positionMs >= line.timeMs) idx = i
        }
        idx
    }
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) {
            listState.animateScrollToItem(maxOf(0, currentIndex - 3))
        }
    }

    val pageColor = MaterialTheme.colorScheme.surface
    SystemBarsForPage(pageColor)
    Column(
        Modifier.fillMaxSize().background(pageColor)
            .statusBarsPadding().navigationBarsPadding().padding(16.dp),
    ) {
        DetailTopBar(meta?.title?.toString() ?: stringResource(R.string.lyrics), onBack)
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant)
            }
            lines.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.lyrics_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                itemsIndexed(lines) { i, line ->
                    val active = i == currentIndex
                    Text(
                        line.text,
                        fontSize = if (active) 24.sp else 20.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}
