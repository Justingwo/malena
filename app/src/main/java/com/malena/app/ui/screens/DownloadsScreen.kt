package com.malena.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.data.DownloadStatus
import com.malena.app.data.Song
import com.malena.app.player.PlayerConnection

fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> "%.1f GB".format(bytes / (1024.0 * 1024 * 1024))
    bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
    bytes >= 1024 -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

/**
 * 下载管理页：队列状态（排队/下载中进度/失败重试）+ 已下载列表
 * （点按本地播放、删除单首、清空全部）。入口在媒体库标题栏与设置页。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(
    app: MalenaApp,
    onBack: () -> Unit,
    onOpenArtist: ((String) -> Unit)? = null,
    onOpenAlbum: ((String) -> Unit)? = null,
) {
    val repo = app.serverRepository
    val dm = app.downloadManager
    val entries by dm.entries.collectAsState()
    val tasks by dm.tasks.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Song?>(null) }

    val downloadedSongs = remember(entries) {
        entries.sortedByDescending { it.downloadedAt }.map { it.song }
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(stringResource(R.string.downloads), onBack, actions = {
            if (entries.isNotEmpty() || tasks.isNotEmpty()) {
                IconButton(onClick = { confirmClear = true }) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.clear_all_downloads),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        })

        if (entries.isNotEmpty()) {
            Text(
                stringResource(
                    R.string.downloads_summary,
                    entries.size,
                    formatBytes(dm.totalSizeBytes()),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        if (entries.isEmpty() && tasks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(32.dp),
                ) {
                    Icon(
                        Icons.Rounded.DownloadDone,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.downloads_empty), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.downloads_empty_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            return@Column
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            // 下载队列：状态 + 进度 + 取消/重试
            items(tasks, key = { "task_${it.song.id}" }) { task ->
                ListItem(
                    headlineContent = {
                        Text(task.song.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    supportingContent = {
                        Column {
                            Text(
                                when (task.status) {
                                    DownloadStatus.QUEUED -> stringResource(R.string.download_queued)
                                    DownloadStatus.DOWNLOADING ->
                                        if (task.progress >= 0)
                                            stringResource(R.string.download_downloading) +
                                                " ${(task.progress * 100).toInt()}%"
                                        else stringResource(R.string.download_downloading)
                                    DownloadStatus.FAILED ->
                                        stringResource(R.string.download_failed) +
                                            (task.error?.let { ": $it" } ?: "")
                                },
                                color = if (task.status == DownloadStatus.FAILED)
                                    MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (task.status == DownloadStatus.DOWNLOADING) {
                                Spacer(Modifier.height(4.dp))
                                if (task.progress >= 0) {
                                    LinearProgressIndicator(
                                        progress = { task.progress.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(3.dp),
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().height(3.dp),
                                    )
                                }
                            }
                        }
                    },
                    leadingContent = {
                        AsyncImage(
                            model = repo.client.coverUri(task.song.coverArt, 200),
                            contentDescription = task.song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                    },
                    trailingContent = {
                        Row {
                            if (task.status == DownloadStatus.FAILED) {
                                IconButton(onClick = { dm.retry(task.song.id, repo.client) }) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.download_retry),
                                    )
                                }
                            }
                            IconButton(onClick = { dm.cancel(task.song.id) }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cancel_download),
                                )
                            }
                        }
                    },
                )
            }

            // 已下载：点按本地播放（队列为全部已下载），长按菜单，右侧删除
            items(entries.sortedByDescending { it.downloadedAt }, key = { "entry_${it.song.id}" }) { entry ->
                ListItem(
                    headlineContent = {
                        Text(entry.song.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    supportingContent = {
                        Text(
                            (entry.song.artist ?: "") + " · " + formatBytes(entry.sizeBytes),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingContent = {
                        AsyncImage(
                            model = repo.client.coverUri(entry.song.coverArt, 200),
                            contentDescription = entry.song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                    },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                formatDuration(entry.song.duration),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            IconButton(onClick = { dm.delete(entry.song.id) }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.delete_download),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    modifier = Modifier.combinedClickable(
                        onClick = {
                            PlayerConnection.playSongs(
                                downloadedSongs,
                                downloadedSongs.indexOf(entry.song),
                                repo.client,
                            )
                        },
                        onLongClick = { menuFor = entry.song },
                    ),
                )
            }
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

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_all_downloads)) },
            text = { Text(stringResource(R.string.clear_all_downloads_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    dm.clearAll()
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
