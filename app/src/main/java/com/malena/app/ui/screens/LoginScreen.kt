package com.malena.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.data.ServerConfig
import com.malena.app.data.ServerMode
import kotlinx.coroutines.launch
import java.net.URI

/**
 * 登录页（用户定版布局）：
 * 背景图片 + 圆形 logo → 账号/密码两个输入框 → 一排：登录按钮 + 配置纯图标按钮。
 * 点配置弹窗选模式（公网/局域网/混合）、填实例地址保存，再输账号密码登录。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(app: MalenaApp, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val repo = app.serverRepository
    val existing by repo.configFlow.collectAsState()

    var mode by remember { mutableStateOf(existing?.mode ?: ServerMode.HYBRID) }
    var publicAddress by remember { mutableStateOf(existing?.publicAddress ?: "") }
    var lanAddress by remember { mutableStateOf(existing?.lanAddress ?: "") }
    var username by remember { mutableStateOf(existing?.username ?: "") }
    var password by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showConfig by remember { mutableStateOf(false) }

    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val configured = when (mode) {
        ServerMode.PUBLIC -> publicAddress.isNotBlank()
        ServerMode.LAN -> lanAddress.isNotBlank()
        ServerMode.HYBRID -> publicAddress.isNotBlank() && lanAddress.isNotBlank()
    }

    Box(Modifier.fillMaxSize().background(scheme.surface)) {
        // 背景图片：默认封面全屏铺满 + 虚化
        Image(
            painter = painterResource(R.drawable.placeholder),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(18.dp),
        )
        // 主题色渐变罩层，保证文字可读、跟随三主题
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        scheme.surface.copy(alpha = 0.35f),
                        scheme.surface.copy(alpha = 0.72f),
                        scheme.surface.copy(alpha = 0.94f),
                    )
                )
            )
        )

        Column(
            modifier = Modifier.fillMaxSize()
                .statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 圆形 logo
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(104.dp)
                    .shadow(14.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color(0xFF7617B0))
                    .border(
                        0.5.dp,
                        if (dark) Color.White.copy(0.25f) else Color.Black.copy(0.14f),
                        CircleShape,
                    ),
            )
            Spacer(Modifier.height(36.dp))

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = scheme.surface.copy(alpha = 0.72f),
                unfocusedContainerColor = scheme.surface.copy(alpha = 0.58f),
            )
            // 两个输入框：账号、密码
            OutlinedTextField(
                value = username, onValueChange = { username = it },
                label = { Text(stringResource(R.string.login_username)) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                shape = RoundedCornerShape(28.dp), colors = fieldColors,
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = password, onValueChange = { password = it },
                label = { Text(stringResource(R.string.login_password)) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                shape = RoundedCornerShape(28.dp), colors = fieldColors,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )

            error?.let {
                Spacer(Modifier.height(14.dp))
                Text(it, color = scheme.error, fontSize = 13.sp, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(24.dp))
            // 一排：登录按钮（占满剩余宽）+ 配置纯图标按钮
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = {
                        val pub = publicAddress.trim(); val lan = lanAddress.trim()
                        val needPub = mode != ServerMode.LAN; val needLan = mode != ServerMode.PUBLIC
                        if ((needPub && pub.isBlank()) || (needLan && lan.isBlank())) {
                            error = app.getString(R.string.login_config_first)
                            showConfig = true
                            return@OutlinedButton
                        }
                        if (username.isBlank() || password.isBlank()) {
                            error = app.getString(R.string.login_fill_all); return@OutlinedButton
                        }
                        testing = true; error = null
                        scope.launch {
                            val primary = if (mode == ServerMode.LAN) lan else pub
                            val host = try { URI(primary).host ?: primary } catch (_: Exception) { primary }
                            val cfg = ServerConfig(
                                name = host, address = primary, username = username.trim(),
                                password = password, mode = mode,
                                publicAddress = pub, lanAddress = lan,
                            )
                            try {
                                val active = repo.ping(cfg)
                                repo.save(cfg.copy(address = active))
                                repo.client.activeAddress = active
                                onDone()
                            } catch (e: Exception) {
                                error = app.getString(R.string.login_connect_failed, e.message)
                            }
                            testing = false
                        }
                    },
                    enabled = !testing,
                    modifier = Modifier.width(168.dp).height(52.dp),
                    shape = RoundedCornerShape(100.dp),
                    border = BorderStroke(1.5.dp, scheme.primary),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = scheme.primary.copy(alpha = 0.10f)
                    ),
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
                ) {
                    if (testing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary, trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f))
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_login), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
                // 配置纯图标按钮（未配置时带小红点提示）
                BadgedBox(
                    badge = {
                        if (!configured) Badge(containerColor = scheme.error)
                    },
                ) {
                    FilledTonalIconButton(
                        onClick = { showConfig = true },
                        modifier = Modifier.size(52.dp),
                        shape = CircleShape,
                    ) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.login_config),
                        )
                    }
                }
            }
        }
    }

    // 配置弹窗：选模式 + 填实例地址，保存后回到登录页输账号密码
    if (showConfig) {
        var draftMode by remember { mutableStateOf(mode) }
        var draftPublic by remember { mutableStateOf(publicAddress) }
        var draftLan by remember { mutableStateOf(lanAddress) }
        AlertDialog(
            onDismissRequest = { showConfig = false },
            title = { Text(stringResource(R.string.login_config)) },
            text = {
                Column {
                    // 模式下拉选择
                    var modeExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = modeExpanded, onExpandedChange = { modeExpanded = it }) {
                        OutlinedTextField(
                            value = stringResource(when (draftMode) {
                                ServerMode.PUBLIC -> R.string.login_mode_public
                                ServerMode.LAN -> R.string.login_mode_lan
                                ServerMode.HYBRID -> R.string.login_mode_hybrid
                            }),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.login_mode_label)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modeExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp),
                        )
                        ExposedDropdownMenu(expanded = modeExpanded, onDismissRequest = { modeExpanded = false }) {
                            listOf(
                                ServerMode.PUBLIC to R.string.login_mode_public,
                                ServerMode.LAN to R.string.login_mode_lan,
                                ServerMode.HYBRID to R.string.login_mode_hybrid,
                            ).forEach { (m, label) ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(label)) },
                                    onClick = { draftMode = m; modeExpanded = false },
                                    leadingIcon = if (draftMode == m) {{ Icon(Icons.Rounded.Check, contentDescription = null) }} else null,
                                )
                            }
                        }
                    }
                    if (draftMode == ServerMode.HYBRID) {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.login_hybrid_hint), fontSize = 12.sp, color = scheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(16.dp))
                    if (draftMode != ServerMode.LAN) {
                        OutlinedTextField(
                            value = draftPublic, onValueChange = { draftPublic = it },
                            label = { Text(stringResource(R.string.login_public_address)) },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            shape = RoundedCornerShape(28.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    if (draftMode != ServerMode.PUBLIC) {
                        OutlinedTextField(
                            value = draftLan, onValueChange = { draftLan = it },
                            label = { Text(stringResource(R.string.login_lan_address)) },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            shape = RoundedCornerShape(28.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    mode = draftMode
                    publicAddress = draftPublic.trim()
                    lanAddress = draftLan.trim()
                    error = null
                    showConfig = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showConfig = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

private fun Color.luminance(): Float =
    0.299f * red + 0.587f * green + 0.114f * blue

