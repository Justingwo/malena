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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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

/** 登录页：封面拼贴虚化背景 + 双音符 logo + 毛玻璃卡片 + 药丸模式切换，跟随三主题 */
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

    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f

    Box(Modifier.fillMaxSize().background(scheme.surface)) {
        // 封面拼贴背景：默认封面与双音符图标错落平铺，整体倾斜放大后虚化
        Column(
            Modifier.fillMaxSize()
                .graphicsLayer { rotationZ = -7f; scaleX = 1.35f; scaleY = 1.35f }
                .blur(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            repeat(7) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(4) { col ->
                        Image(
                            painter = painterResource(
                                if ((row + col) % 3 == 0) R.drawable.ic_launcher_foreground
                                else R.drawable.placeholder
                            ),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).aspectRatio(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if ((row + col) % 3 == 0) Color(0xFF7617B0) else scheme.surfaceVariant),
                        )
                    }
                }
            }
        }
        // 主题色罩层，保证文字可读、跟随三主题
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        scheme.surface.copy(alpha = 0.45f),
                        scheme.surface.copy(alpha = 0.78f),
                        scheme.surface.copy(alpha = 0.94f),
                    )
                )
            )
        )

        Column(
            modifier = Modifier.fillMaxSize()
                .statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 双音符 logo
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(88.dp)
                    .shadow(12.dp, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF7617B0))
                    .border(0.5.dp, if (dark) Color.White.copy(0.25f) else Color.Black.copy(0.14f), RoundedCornerShape(24.dp)),
            )
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.app_name), fontSize = 40.sp, fontWeight = FontWeight.W600, color = scheme.primary)
            Text(stringResource(R.string.login_subtitle), fontSize = 14.sp, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(28.dp))

            // 毛玻璃卡片
            Column(
                Modifier.fillMaxWidth()
                    .shadow(16.dp, RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp))
                    .background(scheme.surface.copy(alpha = if (dark) 0.62f else 0.72f))
                    .border(
                        1.dp,
                        if (dark) Color.White.copy(0.18f) else Color.White.copy(0.65f),
                        RoundedCornerShape(28.dp),
                    )
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // 模式切换：药丸
                Row(
                    Modifier.fillMaxWidth()
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHighest.copy(alpha = 0.75f))
                        .padding(4.dp),
                ) {
                    listOf(
                        ServerMode.PUBLIC to R.string.login_mode_public,
                        ServerMode.LAN to R.string.login_mode_lan,
                        ServerMode.HYBRID to R.string.login_mode_hybrid,
                    ).forEach { (m, label) ->
                        val selected = mode == m
                        val bg by animateColorAsState(
                            if (selected) scheme.primary else Color.Transparent, tween(250), label = "pillBg"
                        )
                        val fg by animateColorAsState(
                            if (selected) scheme.onPrimary else scheme.onSurfaceVariant, tween(250), label = "pillFg"
                        )
                        Box(
                            Modifier.weight(1f).clip(CircleShape).background(bg)
                                .clickable { mode = m }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(label), color = fg, fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                if (mode == ServerMode.HYBRID) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.login_hybrid_hint), fontSize = 12.sp, color = scheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(16.dp))

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = scheme.surface.copy(alpha = 0.55f),
                    unfocusedContainerColor = scheme.surface.copy(alpha = 0.45f),
                )
                if (mode != ServerMode.LAN) {
                    OutlinedTextField(
                        value = publicAddress, onValueChange = { publicAddress = it },
                        label = { Text(stringResource(R.string.login_public_address)) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        shape = RoundedCornerShape(28.dp), colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    Spacer(Modifier.height(12.dp))
                }
                if (mode != ServerMode.PUBLIC) {
                    OutlinedTextField(
                        value = lanAddress, onValueChange = { lanAddress = it },
                        label = { Text(stringResource(R.string.login_lan_address)) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        shape = RoundedCornerShape(28.dp), colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    Spacer(Modifier.height(12.dp))
                }
                OutlinedTextField(
                    value = username, onValueChange = { username = it },
                    label = { Text(stringResource(R.string.login_username)) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(28.dp), colors = fieldColors,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text(stringResource(R.string.login_password)) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(28.dp), colors = fieldColors,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )

                error?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, color = scheme.error, fontSize = 13.sp)
                }

                Spacer(Modifier.height(24.dp))
                OutlinedButton(
                    onClick = {
                        val pub = publicAddress.trim(); val lan = lanAddress.trim()
                        val needPub = mode != ServerMode.LAN; val needLan = mode != ServerMode.PUBLIC
                        if ((needPub && pub.isBlank()) || (needLan && lan.isBlank()) || username.isBlank() || password.isBlank()) {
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
                    shape = RoundedCornerShape(100.dp),
                    border = BorderStroke(1.5.dp, scheme.primary),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = scheme.primary.copy(alpha = 0.10f)
                    ),
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
                ) {
                    if (testing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_login), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun Color.luminance(): Float =
    0.299f * red + 0.587f * green + 0.114f * blue
