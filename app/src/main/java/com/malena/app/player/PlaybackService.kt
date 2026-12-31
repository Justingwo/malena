package com.malena.app.player

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.malena.app.data.DownloadManager
import com.malena.app.data.Song
import com.malena.app.data.SubsonicClient
import kotlinx.coroutines.launch
import java.io.File

/** 播放服务：Media3 MediaSessionService + ExoPlayer，带通知栏媒体控制与流式缓存 */
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private var cache: SimpleCache? = null

    override fun onCreate() {
        super.onCreate()
        // 边下边播缓存：最多 256MB，超出自动淘汰最久未用
        cache = SimpleCache(
            File(cacheDir, "stream_cache"),
            LeastRecentlyUsedCacheEvictor(256L * 1024 * 1024),
            androidx.media3.database.StandaloneDatabaseProvider(this),
        )
        val dataSourceFactory = CacheDataSource.Factory()
            .setCache(cache!!)
            .setUpstreamDataSourceFactory(DefaultDataSource.Factory(this))
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        // 通知栏适配：小图标用 ic_stat_name 白色剪影（对齐 Flutter audio_service），
        // 点通知打开 MainActivity
        setMediaNotificationProvider(
            androidx.media3.session.DefaultMediaNotificationProvider(this).apply {
                setSmallIcon(com.malena.app.R.drawable.ic_stat_name)
            },
        )
        val sessionActivity = android.app.PendingIntent.getActivity(
            this, 0,
            android.content.Intent(this, com.malena.app.MainActivity::class.java),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: androidx.media3.session.MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        try {
            cache?.release()
        } catch (_: Exception) {
        }
        cache = null
        super.onDestroy()
    }
}

/** 应用内播放控制器：连接 MediaController，管理队列与播放状态 */
object PlayerConnection {

    var controller: MediaController? = null
        private set

    /** 当前服务器客户端（Scrobble 上报用，playSongs 时设置） */
    var client: SubsonicClient? = null

    /** 当前仓库（电台续播取相似歌曲用） */
    var repository: com.malena.app.data.ServerRepository? = null

    /** 电台模式：队列将尽时自动续相似歌曲（对齐 Flutter QueueMode.radio 语义，取歌改为相似歌曲） */
    private val _radioMode = kotlinx.coroutines.flow.MutableStateFlow(false)
    val radioMode: kotlinx.coroutines.flow.StateFlow<Boolean> = _radioMode

    private val listeners = mutableListOf<Player.Listener>()
    private var pendingConnect: (() -> Unit)? = null
    private var extendingRadio = false

    private val scope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO,
    )

    /** 最近一次已上报的歌曲 id，避免重复上报 */
    private var lastScrobbledId: String? = null

    private val scrobbleListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId
            if (id != null && id != lastScrobbledId) {
                lastScrobbledId = id
                client?.let { c -> scope.launch { c.scrobble(id) } }
            }
            maybeExtendRadio()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) maybeExtendRadio(resumeIfEnded = true)
        }
    }

    fun connect(context: Context, onReady: () -> Unit = {}) {
        controller?.let { onReady(); return }
        synchronized(listeners) { pendingConnect = onReady }
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            try {
                controller = future.get()
                synchronized(listeners) {
                    controller?.addListener(scrobbleListener)
                    listeners.forEach { controller?.addListener(it) }
                    pendingConnect?.invoke()
                    pendingConnect = null
                }
            } catch (_: Exception) {
            }
        }, androidx.core.content.ContextCompat.getMainExecutor(context))
    }

    fun addListener(listener: Player.Listener) {
        synchronized(listeners) { listeners.add(listener) }
        controller?.addListener(listener)
    }

    fun removeListener(listener: Player.Listener) {
        synchronized(listeners) { listeners.remove(listener) }
        controller?.removeListener(listener)
    }

    /** 组装 MediaItem：已下载的歌用本地文件，否则走服务器流（由 SimpleCache 边下边播） */
    fun buildItem(song: Song, client: SubsonicClient): MediaItem {
        val local = DownloadManager.instanceOrNull()?.localFile(song.id)
        val uri = if (local != null) android.net.Uri.fromFile(local) else android.net.Uri.parse(client.streamUri(song.id))
        return MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                    .setAlbumTitle(song.album)
                    .setArtworkUri(client.coverUri(song.coverArt)?.let { android.net.Uri.parse(it) })
                    .setExtras(android.os.Bundle().apply {
                        putString("artistId", song.artistId)
                        putString("albumId", song.albumId)
                        putString("suffix", song.suffix)
                        song.bitRate?.let { putInt("bitRate", it) }
                    })
                    .build(),
            )
            .build()
    }

    fun playSongs(songs: List<Song>, startIndex: Int, client: SubsonicClient) {
        val c = controller ?: return
        this.client = client
        _radioMode.value = false
        c.setMediaItems(songs.map { buildItem(it, client) }, startIndex, 0)
        c.prepare()
        c.play()
    }

    // ---------- 电台模式 ----------

    /**
     * 以一首歌为种子开电台：种子立即播放，相似歌曲异步续入队列，
     * 之后队列剩余 ≤3 首时自动再续（getSimilarSongs2 → 歌手热门 → 随机兜底）。
     */
    fun playRadio(seed: Song, repo: com.malena.app.data.ServerRepository) {
        val c = controller ?: return
        client = repo.client
        repository = repo
        _radioMode.value = true
        c.shuffleModeEnabled = false
        c.repeatMode = Player.REPEAT_MODE_OFF
        c.setMediaItems(listOf(buildItem(seed, repo.client)), 0, 0)
        c.prepare()
        c.play()
        scope.launch { extendRadio(seed.id, seed.artist) }
    }

    /** 正在播放页开启电台：不打断当前歌，砍掉队列后续并续入相似歌曲 */
    fun startRadioFromCurrent(repo: com.malena.app.data.ServerRepository) {
        val c = controller ?: return
        val current = c.currentMediaItem ?: return
        client = repo.client
        repository = repo
        _radioMode.value = true
        c.shuffleModeEnabled = false
        c.repeatMode = Player.REPEAT_MODE_OFF
        // 移除当前之后的队列项
        while (c.mediaItemCount > c.currentMediaItemIndex + 1) {
            c.removeMediaItem(c.mediaItemCount - 1)
        }
        scope.launch {
            extendRadio(current.mediaId, current.mediaMetadata.artist?.toString())
        }
    }

    /** 关闭电台：只停自动续播，当前队列照常播完 */
    fun stopRadio() {
        _radioMode.value = false
    }

    private fun maybeExtendRadio(resumeIfEnded: Boolean = false) {
        if (!_radioMode.value || extendingRadio) return
        val c = controller ?: return
        val remaining = c.mediaItemCount - c.currentMediaItemIndex
        if (!resumeIfEnded && remaining > 3) return
        val current = c.currentMediaItem ?: return
        scope.launch {
            extendRadio(current.mediaId, current.mediaMetadata.artist?.toString())
            if (resumeIfEnded && _radioMode.value) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    val ctrl = controller ?: return@withContext
                    if (ctrl.playbackState == Player.STATE_ENDED &&
                        ctrl.currentMediaItemIndex + 1 < ctrl.mediaItemCount
                    ) {
                        ctrl.seekToNext()
                        ctrl.prepare()
                        ctrl.play()
                    }
                }
            }
        }
    }

    /** 取一批相似歌曲追加到队列尾（排除队列已有） */
    private suspend fun extendRadio(seedId: String, artist: String?) {
        val repo = repository ?: return
        synchronized(this) {
            if (extendingRadio) return
            extendingRadio = true
        }
        try {
            val exclude = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                queueItems().map { it.mediaId }.toSet()
            }
            val songs = repo.radioSongs(seedId, artist, exclude)
            if (songs.isEmpty() || !_radioMode.value) return
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                val c = controller ?: return@withContext
                if (!_radioMode.value) return@withContext
                val existing = queueItems().map { it.mediaId }.toSet()
                val items = songs.filterNot { it.id in existing }
                    .map { buildItem(it, repo.client) }
                if (items.isNotEmpty()) c.addMediaItems(items)
            }
        } catch (_: Exception) {
        } finally {
            synchronized(this) { extendingRadio = false }
        }
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    // ---------- 队列管理 ----------

    fun queueItems(): List<MediaItem> =
        controller?.let { c -> (0 until c.mediaItemCount).map { c.getMediaItemAt(it) } } ?: emptyList()

    fun currentIndex(): Int = controller?.currentMediaItemIndex ?: 0

    fun playIndex(index: Int) {
        val c = controller ?: return
        c.seekTo(index, 0)
        c.play()
    }

    fun removeFromQueue(index: Int) {
        controller?.removeMediaItem(index)
    }

    fun moveInQueue(from: Int, to: Int) {
        controller?.moveMediaItem(from, to)
    }

    /** 清空队列并停止播放（同时关闭电台自动续播） */
    fun clearQueue() {
        _radioMode.value = false
        controller?.run {
            stop()
            clearMediaItems()
        }
    }
}
