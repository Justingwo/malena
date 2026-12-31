package com.malena.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.malena.app.player.PlayerConnection

/** 播放队列：查看、跳播、上移/下移、移除 */
@Composable
fun QueueScreen(onClose: () -> Unit) {
    var items by remember { mutableStateOf(PlayerConnection.queueItems()) }
    var current by remember { mutableStateOf(PlayerConnection.currentIndex()) }

    fun refresh() {
        items = PlayerConnection.queueItems()
        current = PlayerConnection.currentIndex()
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "关闭")
            }
            Text("播放队列（${items.size} 首）", style = MaterialTheme.typography.titleMedium)
        }
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("队列为空", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
            }
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(items.size, key = { items[it].mediaId + "_$it" }) { index ->
                val item = items[index]
                val isCurrent = index == current
                ListItem(
                    headlineContent = {
                        Text(
                            item.mediaMetadata.title?.toString() ?: "未知曲目",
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
                        Row {
                            IconButton(onClick = {
                                if (index > 0) {
                                    PlayerConnection.moveInQueue(index, index - 1)
                                    refresh()
                                }
                            }, enabled = index > 0) {
                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "上移")
                            }
                            IconButton(onClick = {
                                if (index < items.size - 1) {
                                    PlayerConnection.moveInQueue(index, index + 1)
                                    refresh()
                                }
                            }, enabled = index < items.size - 1) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "下移")
                            }
                            IconButton(onClick = {
                                PlayerConnection.removeFromQueue(index)
                                refresh()
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = "移除")
                            }
                        }
                    },
                    modifier = Modifier.clickable {
                        PlayerConnection.playIndex(index)
                        refresh()
                    },
                )
            }
        }
    }
}
