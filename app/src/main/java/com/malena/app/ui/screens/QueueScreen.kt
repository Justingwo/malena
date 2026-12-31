package com.malena.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.media3.common.MediaItem
import com.malena.app.R
import com.malena.app.player.PlayerConnection

/** 队列项：uid 保证拖拽重排时 key 稳定（同一首歌可重复入队） */
private data class QueueEntry(val uid: Int, val item: MediaItem)

/** 播放队列：查看、跳播、长按拖拽排序、移除、清空（带确认） */
@Composable
fun QueueScreen(onClose: () -> Unit) {
    var entries by remember {
        mutableStateOf(PlayerConnection.queueItems().mapIndexed { i, item -> QueueEntry(i, item) })
    }
    var currentUid by remember {
        mutableStateOf(entries.getOrNull(PlayerConnection.currentIndex())?.uid)
    }
    var confirmClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    fun refresh() {
        entries = PlayerConnection.queueItems().mapIndexed { i, item -> QueueEntry(i, item) }
        currentUid = entries.getOrNull(PlayerConnection.currentIndex())?.uid
    }

    // 拖拽状态
    var draggingUid by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.queue_title, entries.size), style = MaterialTheme.typography.titleMedium)
                if (entries.size > 1) {
                    Text(
                        stringResource(R.string.queue_drag_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (entries.isNotEmpty()) {
                IconButton(onClick = { confirmClear = true }) {
                    Icon(
                        Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.queue_clear),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.queue_empty), color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
            }
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), state = listState) {
            itemsIndexed(entries, key = { _, entry -> entry.uid }) { index, entry ->
                val item = entry.item
                val isCurrent = entry.uid == currentUid
                val isDragging = entry.uid == draggingUid
                ListItem(
                    headlineContent = {
                        Text(
                            item.mediaMetadata.title?.toString() ?: stringResource(R.string.unknown_track),
                            maxLines = 1,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                        )
                    },
                    supportingContent = {
                        Text(
                            item.mediaMetadata.artist?.toString() ?: "",
                            maxLines = 1,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        )
                    },
                    leadingContent = {
                        Icon(
                            Icons.Rounded.MusicNote,
                            null,
                            tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                        )
                    },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.DragHandle,
                                contentDescription = stringResource(R.string.queue_drag_hint),
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                            )
                            IconButton(onClick = {
                                val idx = entries.indexOfFirst { it.uid == entry.uid }
                                if (idx >= 0) {
                                    PlayerConnection.removeFromQueue(idx)
                                    refresh()
                                }
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_remove))
                            }
                        }
                    },
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            shadowElevation = if (isDragging) 8f else 0f
                        }
                        .background(
                            if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh
                            else MaterialTheme.colorScheme.background,
                        )
                        .clickable {
                            val idx = entries.indexOfFirst { it.uid == entry.uid }
                            if (idx >= 0) {
                                PlayerConnection.playIndex(idx)
                                currentUid = entry.uid
                            }
                        }
                        .pointerInput(entry.uid) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingUid = entry.uid
                                    dragOffsetY = 0f
                                },
                                onDragEnd = {
                                    draggingUid = null
                                    dragOffsetY = 0f
                                    // 以播放器实际队列为准刷新（current 位置可能已变）
                                    currentUid = entries
                                        .getOrNull(PlayerConnection.currentIndex())?.uid
                                },
                                onDragCancel = {
                                    draggingUid = null
                                    dragOffsetY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetY += dragAmount.y
                                    // 跨过相邻项高度一半以上就与之交换，同步 moveMediaItem
                                    while (true) {
                                        val from = entries.indexOfFirst { it.uid == entry.uid }
                                        if (from < 0) break
                                        val visible = listState.layoutInfo.visibleItemsInfo
                                        fun heightAt(i: Int): Int =
                                            visible.firstOrNull { it.index == i }?.size
                                                ?: visible.firstOrNull { it.index == from }?.size
                                                ?: 0
                                        when {
                                            dragOffsetY > 0 && from < entries.size - 1 -> {
                                                val h = heightAt(from + 1)
                                                if (h <= 0 || dragOffsetY < h / 2f) break
                                                entries = entries.toMutableList().apply {
                                                    add(from + 1, removeAt(from))
                                                }
                                                PlayerConnection.moveInQueue(from, from + 1)
                                                dragOffsetY -= h
                                            }
                                            dragOffsetY < 0 && from > 0 -> {
                                                val h = heightAt(from - 1)
                                                if (h <= 0 || -dragOffsetY < h / 2f) break
                                                entries = entries.toMutableList().apply {
                                                    add(from - 1, removeAt(from))
                                                }
                                                PlayerConnection.moveInQueue(from, from - 1)
                                                dragOffsetY += h
                                            }
                                            else -> break
                                        }
                                    }
                                },
                            )
                        },
                )
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.queue_clear)) },
            text = { Text(stringResource(R.string.queue_clear_confirm)) },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    PlayerConnection.clearQueue()
                    refresh()
                }) { Text(stringResource(R.string.queue_clear), color = MaterialTheme.colorScheme.error) }
            },
        )
    }
}
