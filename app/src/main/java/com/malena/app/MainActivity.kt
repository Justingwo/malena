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
