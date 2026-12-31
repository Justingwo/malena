package com.malena.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import com.malena.app.MalenaApp
import com.malena.app.data.ServerConfig
import kotlinx.coroutines.launch
import java.net.URI

/** 登录页（对齐 Flutter）：无服务器名称/明文选项，登录按钮为输入框下方正中药丸描边 */
@Composable
fun LoginScreen(app: MalenaApp, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val repo = app.serverRepository

    var address by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Malena", fontSize = 40.sp, fontWeight = FontWeight.W600, color = MaterialTheme.colorScheme.primary)
        Text(
            "Subsonic / Navidrome 音乐播放器",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(40.dp))

        OutlinedTextField(
            value = address, onValueChange = { address = it },
            label = { Text("服务器地址 (http://...)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = username, onValueChange = { username = it },
            label = { Text("用户名") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password, onValueChange = { password = it },
            label = { Text("密码") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )

        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }

        Spacer(Modifier.height(24.dp))
        // 与退出按钮同款：居中药丸、主色 1.5 描边、圆角100、15号加粗
        OutlinedButton(
            onClick = {
                if (address.isBlank() || username.isBlank() || password.isBlank()) {
                    error = "请填写完整信息"
                    return@OutlinedButton
                }
                testing = true
                error = null
                scope.launch {
                    val addr = address.trim()
                    val host = try { URI(addr).host ?: addr } catch (_: Exception) { addr }
                    val cfg = ServerConfig(
                        name = host,
                        address = addr,
                        username = username.trim(),
                        password = password,
                        useTokenAuth = true,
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
                Text("保存", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
