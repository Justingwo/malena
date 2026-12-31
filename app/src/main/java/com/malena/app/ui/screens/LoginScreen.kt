package com.malena.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.data.ServerConfig
import com.malena.app.data.ServerMode
import kotlinx.coroutines.launch
import java.net.URI

/** 登录页：跟随主题（Material3/Apple/Spotify），公网/局域网/混合三模式 */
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

    Column(
        modifier = Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.app_name), fontSize = 40.sp, fontWeight = FontWeight.W600, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.login_subtitle), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(32.dp))

        // 模式选择：公网 / 局域网 / 混合
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf(
                ServerMode.PUBLIC to R.string.login_mode_public,
                ServerMode.LAN to R.string.login_mode_lan,
                ServerMode.HYBRID to R.string.login_mode_hybrid,
            ).forEachIndexed { i, (m, label) ->
                SegmentedButton(
                    selected = mode == m, onClick = { mode = m },
                    shape = SegmentedButtonDefaults.itemShape(i, 3),
                ) { Text(stringResource(label)) }
            }
        }
        if (mode == ServerMode.HYBRID) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.login_hybrid_hint), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))

        if (mode != ServerMode.LAN) {
            OutlinedTextField(
                value = publicAddress, onValueChange = { publicAddress = it },
                label = { Text(stringResource(R.string.login_public_address)) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            Spacer(Modifier.height(12.dp))
        }
        if (mode != ServerMode.PUBLIC) {
            OutlinedTextField(
                value = lanAddress, onValueChange = { lanAddress = it },
                label = { Text(stringResource(R.string.login_lan_address)) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            Spacer(Modifier.height(12.dp))
        }
        OutlinedTextField(
            value = username, onValueChange = { username = it },
            label = { Text(stringResource(R.string.login_username)) },
            modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(28.dp),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password, onValueChange = { password = it },
            label = { Text(stringResource(R.string.login_password)) },
            modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(28.dp),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )

        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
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
                        password = password, useTokenAuth = true, mode = mode,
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
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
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
