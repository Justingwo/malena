package com.malena.app.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.malena.app.MalenaApp
import com.malena.app.ui.screens.AlbumDetailScreen
import com.malena.app.ui.screens.ArtistDetailScreen
import com.malena.app.ui.screens.LibraryScreen
import com.malena.app.ui.screens.LoginScreen
import com.malena.app.ui.screens.NowPlayingScreen
import com.malena.app.ui.screens.PlaylistDetailScreen

@Composable
fun MalenaNav(config: com.malena.app.data.ServerConfig?, loaded: Boolean) {
    val navController = rememberNavController()
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as MalenaApp

    if (!loaded) return

    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxSize(),
        color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
    ) {
    NavHost(navController = navController, startDestination = if (config == null) "login" else "main") {
        composable("login") {
            LoginScreen(app = app, onDone = {
                navController.navigate("main") { popUpTo("login") { inclusive = true } }
            })
        }
        composable("main") {
            var showNowPlaying by remember { mutableStateOf(false) }
            androidx.compose.foundation.layout.Box {
                    LibraryScreen(
                        app = app,
                        onOpenAlbum = { navController.navigate("album/$it") },
                        onOpenArtist = { navController.navigate("artist/$it") },
                        onOpenPlaylist = { navController.navigate("playlist/$it") },
                        onLogout = {
                            navController.navigate("login") {
                                popUpTo("main") { inclusive = true }
                            }
                        },
                        onOpenNowPlaying = { showNowPlaying = true },
                    )
            }
            if (showNowPlaying) {
                NowPlayingDialog(onClose = { showNowPlaying = false }) {
                    NowPlayingScreen(app = app, onBack = { showNowPlaying = false })
                }
            }
        }
        composable("album/{albumId}") { entry ->
            val id = entry.arguments?.getString("albumId") ?: return@composable
            AlbumDetailScreen(
                app = app,
                albumId = id,
                onBack = { navController.popBackStack() },
                onOpenArtist = { navController.navigate("artist/$it") },
            )
        }
        composable("artist/{artistId}") { entry ->
            val id = entry.arguments?.getString("artistId") ?: return@composable
            ArtistDetailScreen(
                app = app,
                artistId = id,
                onBack = { navController.popBackStack() },
                onOpenAlbum = { navController.navigate("album/$it") },
                onOpenArtist = { navController.navigate("artist/$it") },
            )
        }
        composable("playlist/{playlistId}") { entry ->
            val id = entry.arguments?.getString("playlistId") ?: return@composable
            PlaylistDetailScreen(
                app = app,
                playlistId = id,
                onBack = { navController.popBackStack() },
                onOpenArtist = { navController.navigate("artist/$it") },
                onOpenAlbum = { navController.navigate("album/$it") },
            )
        }
    }
    }
}

@Composable
private fun NowPlayingDialog(onClose: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        content()
    }
}
