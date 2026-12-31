package com.malena.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.malena.app.MalenaApp
import com.malena.app.data.ServerConfig
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(app: MalenaApp, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val repo = app.serverRepository

    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var tokenAuth by remember { mutableStateOf(true) }
    var testing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Malena", fontSize = 40.sp, color = MaterialTheme.colorScheme.primary)
        Text("Subsonic / Navidrome 音乐播放器", fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
        Spacer(Modifier.height(40.dp))

        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text("服务器名称（可选）") },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            singleLine = true,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = address, onValueChange = { address = it },
            label = { Text("服务器地址 (http://...)") },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = username, onValueChange = { username = it },
            label = { Text("用户名") },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            singleLine = true,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password, onValueChange = { password = it },
            label = { Text("密码") },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Checkbox(checked = tokenAuth, onCheckedChange = { tokenAuth = it })
            Text("令牌鉴权（推荐）", fontSize = 13.sp)
        }

        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                if (address.isBlank() || username.isBlank() || password.isBlank()) {
                    error = "请填写完整信息"
                    return@Button
                }
                testing = true
                error = null
                scope.launch {
                    val cfg = ServerConfig(
                        name = name.ifBlank { "我的服务器" },
                        address = address.trim(),
                        username = username.trim(),
                        password = password,
                        useTokenAuth = tokenAuth,
                    )
                    try {
                        repo.ping(cfg)
                        repo.save(cfg)
                        onDone()
                    } catch (e: Exception) {
                        error = "连接失败: ${e.message}"
                    }
                    testing = false
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            enabled = !testing,
        ) {
            if (testing) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                Text("连接并保存")
            }
        }
    }
}
