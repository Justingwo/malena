package com.malena.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.malena.app.MalenaApp
import kotlinx.coroutines.launch

/** 设置页：服务器信息、下载与缓存管理、退出登录 */
@Composable
fun SettingsScreen(app: MalenaApp, onLogout: () -> Unit) {
    val repo = app.serverRepository
    val dm = app.downloadManager
    val config by repo.configFlow.collectAsState()
    val downloads by dm.entries.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var clearingCache by remember { mutableStateOf(false) }

    fun formatSize(bytes: Long): String = when {
        bytes >= 1L shl 30 -> "%.1f GB".format(bytes / 1024.0 / 1024 / 1024)
        bytes >= 1L shl 20 -> "%.1f MB".format(bytes / 1024.0 / 1024)
        bytes >= 1L shl 10 -> "%.0f KB".format(bytes / 1024.0)
        else -> "$bytes B"
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("设置", style = MaterialTheme.typography.headlineSmall)

        // 服务器信息
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Cloud, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("服务器", style = MaterialTheme.typography.titleMedium)
                }
                Text(config?.name ?: "未连接", style = MaterialTheme.typography.bodyLarge)
                Text(config?.address ?: "-", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                Text("用户：${config?.username ?: "-"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
            }
        }

        // 下载管理
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Download, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("已下载歌曲", style = MaterialTheme.typography.titleMedium)
                }
                Text("${downloads.size} 首 · 共 ${formatSize(dm.totalSizeBytes())}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                if (downloads.isNotEmpty()) {
                    TextButton(onClick = { dm.clearAll() }) {
                        Icon(Icons.Filled.Delete, null)
                        Spacer(Modifier.width(4.dp))
                        Text("清空下载")
                    }
                }
            }
        }

        // 流式缓存
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("播放缓存", style = MaterialTheme.typography.titleMedium)
                Text("在线播放会边下边缓存（上限 256MB，自动淘汰旧内容）", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                TextButton(enabled = !clearingCache, onClick = {
                    clearingCache = true
                    scope.launch {
                        try {
                            context.cacheDir.resolve("stream_cache").listFiles()?.forEach { it.deleteRecursively() }
                        } catch (_: Exception) {
                        }
                        clearingCache = false
                    }
                }) {
                    if (clearingCache) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Delete, null)
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("清除播放缓存")
                }
            }
        }

        // 退出登录
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                TextButton(onClick = {
                    scope.launch {
                        repo.clear()
                        onLogout()
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.Logout, null)
                    Spacer(Modifier.width(4.dp))
                    Text("退出登录")
                }
            }
        }

        Text(
            "Malena Kotlin 版 · 第二阶段",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
        )
    }
}
