package com.malena.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.malena.app.data.ServerConfig
import com.malena.app.ui.nav.MalenaNav
import com.malena.app.ui.theme.MalenaTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    val configState = MutableStateFlow<ServerConfig?>(null)
    val loaded = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Android 13+ 播放通知需运行时授权，否则通知栏媒体控件不显示
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        val repo = (application as MalenaApp).serverRepository
        lifecycleScope.launch {
            repo.loadPrefs()
            repo.load()
            configState.value = repo.configFlow.value
            loaded.value = true
        }
        setContent {
            val themeMode by repo.themeFlow.collectAsState()
            MalenaTheme(mode = themeMode) {
                val config by configState.collectAsState()
                val isLoaded by loaded.collectAsState()
                MalenaNav(config = config, loaded = isLoaded)
            }
        }
    }
}

@Composable
private fun Preview() { MaterialTheme {} }
