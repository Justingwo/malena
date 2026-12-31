package com.malena.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.malena.app.BuildConfig
import com.malena.app.MalenaApp
import com.malena.app.data.shareLogs
import com.malena.app.R
import kotlinx.coroutines.launch

private const val DONATE_ADDRESS = "0x29740029786C508627b083e6fc0B48AFE9bd6C76"

/** 设置页（对齐 Flutter）：服务器/网络/个性化/关于 分区 + 居中退出药丸 */
@Composable
fun SettingsScreen(app: MalenaApp, onLogout: () -> Unit, onOpenDownloads: () -> Unit = {}) {
    val repo = app.serverRepository
    val config by repo.configFlow.collectAsState()
    val themeMode by repo.themeFlow.collectAsState()
    val lyricsSource by repo.lyricsFlow.collectAsState()
    val streamFormat by repo.formatFlow.collectAsState()
    val maxBitRateWifi by repo.bitrateWifiFlow.collectAsState()
    val maxBitRateMobile by repo.bitrateMobileFlow.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    var showTheme by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showFormat by remember { mutableStateOf(false) }
    var showBitrateWifi by remember { mutableStateOf(false) }
    var showBitrateMobile by remember { mutableStateOf(false) }
    var showDonate by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 96.dp)) {
            Text(
                stringResource(R.string.nav_settings),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
            )

            SectionHeader(stringResource(R.string.settings_server))
            // 只显示服务器地址，不显示名称和绿点（对齐 Flutter）
            ListItem(
                headlineContent = { Text(config?.address ?: stringResource(R.string.settings_not_connected)) },
                leadingContent = { Icon(Icons.Rounded.CloudQueue, null) },
            )
            val downloadEntries by app.downloadManager.entries.collectAsState()
            val downloadTasks by app.downloadManager.tasks.collectAsState()
            SettingRow(
                icon = Icons.Rounded.Download, title = stringResource(R.string.downloads),
                value = if (downloadTasks.isNotEmpty())
                    stringResource(R.string.download_downloading) + " " + downloadTasks.size
                else stringResource(
                    R.string.downloads_summary,
                    downloadEntries.size,
                    formatBytes(app.downloadManager.totalSizeBytes()),
                ),
            ) { onOpenDownloads() }
            SectionDivider()

            SectionHeader(stringResource(R.string.settings_network))
            SettingRow(
                icon = Icons.Outlined.AudioFile, title = stringResource(R.string.settings_stream_format),
                value = when (streamFormat) {
                    "" -> stringResource(R.string.settings_server_default)
                    else -> streamFormat.uppercase()
                },
            ) { showFormat = true }
            SettingRow(
                icon = Icons.Rounded.Wifi, title = stringResource(R.string.settings_max_bitrate_wifi),
                value = if (maxBitRateWifi == 0) stringResource(R.string.settings_unlimited) else "$maxBitRateWifi kbps",
            ) { showBitrateWifi = true }
            SettingRow(
                icon = Icons.Rounded.CellTower, title = stringResource(R.string.settings_max_bitrate_mobile),
                value = if (maxBitRateMobile == 0) stringResource(R.string.settings_unlimited) else "$maxBitRateMobile kbps",
            ) { showBitrateMobile = true }
            SectionDivider()

            SectionHeader(stringResource(R.string.settings_personalization))
            SettingRow(
                icon = Icons.Outlined.Palette, title = stringResource(R.string.settings_theme),
                value = when (themeMode) {
                    "apple" -> "Apple"
                    "spotify" -> "Spotify"
                    else -> "Material 3"
                },
            ) { showTheme = true }
            SettingRow(
                icon = Icons.Rounded.MicNone, title = stringResource(R.string.settings_lyrics_source),
                value = when (lyricsSource) {
                    "lrclib" -> "LRCLIB"
                    "off" -> stringResource(R.string.action_close)
                    else -> stringResource(R.string.settings_server)
                },
            ) { showLyrics = true }
            SectionDivider()

            SectionHeader(stringResource(R.string.settings_about))
            ListItem(
                headlineContent = { Text(stringResource(R.string.app_name)) },
                leadingContent = { Icon(Icons.Outlined.Info, null) },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.ChevronRight, null, modifier = Modifier.size(20.dp), tint = Color.Gray)
                    }
                },
            )
            SettingRow(icon = Icons.Rounded.Gavel, title = stringResource(R.string.settings_licenses), value = null) { showLicenses = true }
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_project_homepage)) },
                leadingContent = { Icon(Icons.Rounded.Home, null) },
                trailingContent = {
                    Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(20.dp), tint = Color.Gray)
                },
                modifier = Modifier.clickable {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Justingwo/malena")))
                },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_support)) },
                leadingContent = { Icon(Icons.Rounded.FavoriteBorder, null) },
                trailingContent = {
                    Icon(Icons.Rounded.ChevronRight, null, modifier = Modifier.size(20.dp), tint = Color.Gray)
                },
                modifier = Modifier.clickable { showDonate = true },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_share_logs)) },
                leadingContent = { Icon(Icons.Rounded.Share, null) },
                trailingContent = {
                    Icon(Icons.Rounded.ChevronRight, null, modifier = Modifier.size(20.dp), tint = Color.Gray)
                },
                modifier = Modifier.clickable {
                    scope.launch {
                        try {
                            shareLogs(context)
                        } catch (_: Exception) {
                            snackbar.showSnackbar(context.getString(R.string.settings_share_logs_failed))
                        }
                    }
                },
            )
            SectionDivider()

            if (config != null) {
                Spacer(Modifier.height(32.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    OutlinedButton(
                        onClick = { confirmLogout = true },
                        shape = RoundedCornerShape(100.dp),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_logout), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (showTheme) {
        ChoiceDialog(
            title = stringResource(R.string.settings_theme),
            options = listOf("material3" to "Material 3", "apple" to "Apple", "spotify" to "Spotify"),
            current = themeMode,
            onDismiss = { showTheme = false },
        ) { v -> scope.launch { repo.setTheme(v) }; showTheme = false }
    }
    if (showLyrics) {
        ChoiceDialog(
            title = stringResource(R.string.settings_lyrics_source),
            options = listOf("server" to stringResource(R.string.settings_server), "lrclib" to "LRCLIB", "off" to stringResource(R.string.action_close)),
            current = lyricsSource,
            onDismiss = { showLyrics = false },
        ) { v -> scope.launch { repo.setLyricsSource(v) }; showLyrics = false }
    }
    if (showFormat) {
        ChoiceDialog(
            title = stringResource(R.string.settings_stream_format),
            options = listOf("" to stringResource(R.string.settings_server_default), "mp3" to "MP3", "opus" to "OPUS", "ogg" to "OGG"),
            current = streamFormat,
            onDismiss = { showFormat = false },
        ) { v -> scope.launch { repo.setStreamFormat(v) }; showFormat = false }
    }
    // 比特率选项对齐 Flutter：0/24/32/64/96/128/192/256/320
    val bitrateOptions = listOf("0" to stringResource(R.string.settings_unlimited)) +
        listOf(24, 32, 64, 96, 128, 192, 256, 320).map { it.toString() to "$it kbps" }
    if (showBitrateWifi) {
        ChoiceDialog(
            title = stringResource(R.string.settings_max_bitrate_wifi),
            options = bitrateOptions,
            current = maxBitRateWifi.toString(),
            onDismiss = { showBitrateWifi = false },
        ) { v -> scope.launch { repo.setMaxBitRateWifi(v.toIntOrNull() ?: 0) }; showBitrateWifi = false }
    }
    if (showBitrateMobile) {
        ChoiceDialog(
            title = stringResource(R.string.settings_max_bitrate_mobile),
            options = bitrateOptions,
            current = maxBitRateMobile.toString(),
            onDismiss = { showBitrateMobile = false },
        ) { v -> scope.launch { repo.setMaxBitRateMobile(v.toIntOrNull() ?: 0) }; showBitrateMobile = false }
    }
    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.settings_licenses)) },
            text = {
                Text(stringResource(R.string.license_text))
            },
            confirmButton = { TextButton(onClick = { showLicenses = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
    if (showDonate) {
        AlertDialog(
            onDismissRequest = { showDonate = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.settings_support)) },
            text = {
                Column {
                    Text(stringResource(R.string.donate_message))
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        CoinBadge("Ξ", "ETH", Color(0xFF627EEA))
                        CoinBadge("₮", "USDT", Color(0xFF26A17B))
                        CoinBadge("$", "USDC", Color(0xFF2775CA))
                        CoinBadge("B", "BNB", Color(0xFFF0B90B))
                        CoinBadge("P", "POL", Color(0xFF8247E5))
                    }
                    Spacer(Modifier.height(16.dp))
                    SelectionContainer {
                        Text(DONATE_ADDRESS, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.donate_evm))
                }
            },
            dismissButton = { TextButton(onClick = { showDonate = false }) { Text(stringResource(R.string.action_close)) } },
            confirmButton = {
                Button(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("donate", DONATE_ADDRESS))
                    showDonate = false
                    scope.launch { snackbar.showSnackbar(context.getString(R.string.donate_copied)) }
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.donate_copy))
                }
            },
        )
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.settings_logout)) },
            text = { Text(stringResource(R.string.settings_logout_confirm)) },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text(stringResource(R.string.action_cancel)) } },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    scope.launch {
                        repo.clear()
                        onLogout()
                    }
                }) { Text(stringResource(R.string.action_exit)) }
            },
        )
    }
}

@Composable
private fun CoinBadge(symbol: String, name: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(color),
            contentAlignment = Alignment.Center,
        ) {
            Text(symbol, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(name, fontSize = 11.sp)
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun SectionDivider() {
    Spacer(Modifier.height(8.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String?, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        leadingContent = { Icon(icon, null) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (value != null) {
                    Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    Spacer(Modifier.width(4.dp))
                }
                Icon(Icons.Rounded.ChevronRight, null, modifier = Modifier.size(20.dp), tint = Color.Gray)
            }
        },
        modifier = Modifier.clickable { onClick() },
    )
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    current: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (value, label) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(value) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = value == current, onClick = { onPick(value) })
                        Spacer(Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
