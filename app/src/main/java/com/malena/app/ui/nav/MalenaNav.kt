package com.malena.app.ui.nav

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.ui.screens.AlbumDetailScreen
import com.malena.app.ui.screens.ArtistDetailScreen
import com.malena.app.ui.screens.LibraryScreen
import com.malena.app.ui.screens.LocalBottomOverlay
import com.malena.app.ui.screens.LoginScreen
import com.malena.app.ui.screens.NowPlayingBar
import com.malena.app.ui.screens.NowPlayingScreen
import com.malena.app.ui.screens.PlaylistDetailScreen

@Composable
fun MalenaNav(config: com.malena.app.data.ServerConfig?, loaded: Boolean) {
    val navController = rememberNavController()
    val app = LocalContext.current.applicationContext as MalenaApp
    var tab by remember { mutableIntStateOf(0) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    // playbar 实测高度（单一数据源）：全局底部栏测量后提供给各列表算留白
    var playBarHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    // 导航栏按规范：只主界面显示，详情页/播放页/歌词页/登录页隐藏
    val showNavBar = route == "main" && !showNowPlaying && !showLyrics
    val showBottomBar = showNavBar || (route != "login" && !showNowPlaying && !showLyrics)
    // 底部导航图标对齐 Flutter：自制 PNG，选中用填充版，24dp
    val tabs = listOf(
        Triple(stringResource(R.string.nav_home), R.drawable.nav_home, R.drawable.nav_home_fill),
        Triple(stringResource(R.string.nav_library), R.drawable.nav_library, R.drawable.nav_library_fill),
        Triple(stringResource(R.string.nav_search), R.drawable.nav_search, R.drawable.nav_search_fill),
        Triple(stringResource(R.string.nav_settings), R.drawable.nav_settings, R.drawable.nav_settings_fill),
    )

    if (!loaded) {
        // 启动加载页：背景与转圈继承当前主题，不露写死的窗口底色
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }
        return
    }

    // 系统返回键：覆盖层（歌词/播放页）不在 NavHost 返回栈里，先关覆盖层；
    // 主界面非首页先回首页；详情页由 NavHost 正常 pop；首页才退出
    BackHandler(enabled = showLyrics || showNowPlaying || (route == "main" && tab != 0)) {
        when {
            showLyrics -> showLyrics = false
            showNowPlaying -> showNowPlaying = false
            else -> tab = 0
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    // playbar 悬浮在导航栏上方（播放页本身不显示 playbar）；
                    // playbar 背后不垫背景，整列透明透出页面内容；
                    // 只有导航栏与其下方系统导航键区域用 surfaceContainer
                    Column {
                        if (!showNowPlaying) {
                            Box(Modifier.onSizeChanged { playBarHeight = with(density) { it.height.toDp() } }) {
                                NowPlayingBar(app = app, onOpen = { showNowPlaying = true })
                            }
                        }
                        if (showNavBar) NavigationBar(
                            modifier = Modifier.height(72.dp),
                            windowInsets = WindowInsets(0, 0, 0, 0),
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            tabs.forEachIndexed { i, (label, icon, iconFill) ->
                                NavigationBarItem(
                                    selected = tab == i,
                                    onClick = {
                                        tab = i
                                        showNowPlaying = false
                                        // 从详情页点导航：回到主界面对应页
                                        navController.popBackStack("main", false)
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    icon = {
                                        Icon(
                                            painterResource(if (tab == i) iconFill else icon),
                                            contentDescription = label,
                                            tint = if (tab == i) MaterialTheme.colorScheme.onSecondaryContainer
                                                   else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    },
                                    label = { Text(label, fontSize = 12.sp, fontWeight = if (tab == i) FontWeight.W600 else FontWeight.W500) },
                                )
                            }
                        }
                        // 系统导航键区域留白：主界面垫导航栏底色；详情页无导航栏时
                        // 也要留出系统 inset，否则 playbar 会掉到系统导航栏下面
                        Box(
                            Modifier.fillMaxWidth()
                                .then(
                                    if (showNavBar) Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
                                    else Modifier
                                )
                                .navigationBarsPadding(),
                        )
                    }
                }
            },
        ) { padding ->
            // 内容只避开导航栏(72dp+系统区)，纵向延伸到 playbar 背后（对齐 Flutter extendBody）；
            // 登录/歌词页无导航栏，内容全屏
            Box(
                Modifier.padding(
                    top = padding.calculateTopPadding(),
                    bottom = if (showNavBar) 72.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() else 0.dp,
                ),
            ) {
                CompositionLocalProvider(
                    LocalBottomOverlay provides if (showBottomBar) {
                        // 详情页内容不避开系统导航键，列表留白要把 inset 一并算上
                        playBarHeight + if (showNavBar) 0.dp
                        else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    } else 0.dp
                ) {
                    Box(Modifier.fillMaxSize()) {
                    NavHost(navController = navController, startDestination = if (config == null) "login" else "main") {
                        composable("login") {
                            LoginScreen(app = app, onDone = {
                                navController.navigate("main") { popUpTo("login") { inclusive = true } }
                            })
                        }
                        composable("main") {
                            Box {
                                LibraryScreen(
                                    app = app,
                                    tab = tab,
                                    onOpenAlbum = { navController.navigate("album/$it") },
                                    onOpenArtist = { navController.navigate("artist/$it") },
                                    onOpenPlaylist = { navController.navigate("playlist/$it") },
                                    onLogout = {
                                        showNowPlaying = false
                                        showLyrics = false
                                        navController.navigate("login") {
                                            popUpTo("main") { inclusive = true }
                                        }
                                    },
                                )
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
                    // 播放页同窗口全屏覆盖（不用 Dialog），从任意页点 playbar 都能打开；
                    // 导航栏在全局层常驻（歌词页除外，歌词时 showNavBar=false）
                    if (showNowPlaying) {
                        Box(Modifier.fillMaxSize()) {
                            NowPlayingScreen(
                                app = app,
                                onBack = { showNowPlaying = false },
                                showLyrics = showLyrics,
                                onShowLyricsChange = { showLyrics = it },
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}
