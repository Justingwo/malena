package com.malena.app.player

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.malena.app.data.Song
import com.malena.app.data.SubsonicClient

/** 播放服务：Media3 MediaSessionService + ExoPlayer，带通知栏媒体控制 */
class PlaybackService : androidx.media3.session.MediaSessionService() {

    private var session: androidx.media3.session.MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = androidx.media3.exoplayer.ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        session = androidx.media3.session.MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: androidx.media3.session.MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}

/** 应用内播放控制器：连接 MediaController，管理队列与播放状态 */
object PlayerConnection {

    var controller: MediaController? = null
        private set

    private val listeners = mutableListOf<Player.Listener>()
    private var pendingConnect: (() -> Unit)? = null

    fun connect(context: Context, onReady: () -> Unit = {}) {
        controller?.let { onReady(); return }
        synchronized(listeners) { pendingConnect = onReady }
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            try {
                controller = future.get()
                synchronized(listeners) {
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

    fun playSongs(songs: List<Song>, startIndex: Int, client: SubsonicClient) {
        val c = controller ?: return
        val items = songs.map { song ->
            MediaItem.Builder()
                .setMediaId(song.id)
                .setUri(client.streamUri(song.id))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artist)
                        .setAlbumTitle(song.album)
                        .setArtworkUri(client.coverUri(song.coverArt)?.let { android.net.Uri.parse(it) })
                        .build(),
                )
                .build()
        }
        c.setMediaItems(items, startIndex, 0)
        c.prepare()
        c.play()
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }
}
