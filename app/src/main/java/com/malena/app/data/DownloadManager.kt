package com.malena.app.data

import com.malena.app.R

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 单首已下载歌曲的记录 */
data class DownloadEntry(
    val song: Song,
    val filePath: String,
    val sizeBytes: Long,
    val downloadedAt: Long,
)

/**
 * 歌曲下载管理：下载到应用私有目录，元数据存 JSON。
 * 播放时优先使用本地文件（见 PlayerConnection），流式播放的边下边播缓存由 PlaybackService 的 SimpleCache 负责。
 */
class DownloadManager private constructor(private val context: Context) {

    companion object {
        @Volatile
        private var instance: DownloadManager? = null

        fun get(context: Context): DownloadManager =
            instance ?: synchronized(this) {
                instance ?: DownloadManager(context.applicationContext).also { instance = it }
            }

        /** 已初始化时返回实例（供播放内核等无 Context 场景使用） */
        fun instanceOrNull(): DownloadManager? = instance
    }

    private val dir: File
        get() = File(context.filesDir, "downloads").apply { mkdirs() }

    private val metaFile: File
        get() = File(context.filesDir, "downloads.json")

    private val _entries = MutableStateFlow<List<DownloadEntry>>(emptyList())
    val entries: StateFlow<List<DownloadEntry>> = _entries.asStateFlow()

    private val _downloading = MutableStateFlow<Set<String>>(emptySet())
    val downloading: StateFlow<Set<String>> = _downloading.asStateFlow()

    init {
        loadMeta()
    }

    private fun loadMeta() {
        _entries.value = try {
            val arr = JSONArray(metaFile.takeIf { it.exists() }?.readText() ?: "[]")
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DownloadEntry(
                    song = Song(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        artist = o.optString("artist", "").ifEmpty { null },
                        albumId = o.optString("albumId", "").ifEmpty { null },
                        album = o.optString("album", "").ifEmpty { null },
                        duration = o.optInt("duration"),
                        coverArt = o.optString("coverArt", "").ifEmpty { null },
                    ),
                    filePath = o.getString("filePath"),
                    sizeBytes = o.getLong("size"),
                    downloadedAt = o.getLong("at"),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveMeta() {
        try {
            val arr = JSONArray()
            _entries.value.forEach { e ->
                arr.put(JSONObject().apply {
                    put("id", e.song.id)
                    put("title", e.song.title)
                    e.song.artist?.let { put("artist", it) }
                    e.song.albumId?.let { put("albumId", it) }
                    e.song.album?.let { put("album", it) }
                    put("duration", e.song.duration)
                    e.song.coverArt?.let { put("coverArt", it) }
                    put("filePath", e.filePath)
                    put("size", e.sizeBytes)
                    put("at", e.downloadedAt)
                })
            }
            metaFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun fileFor(id: String): File =
        File(dir, id.replace(Regex("[^A-Za-z0-9_-]"), "_"))

    fun isDownloaded(id: String): Boolean =
        _entries.value.any { it.song.id == id } && localFile(id) != null

    fun localFile(id: String): File? =
        _entries.value.firstOrNull { it.song.id == id }
            ?.let { File(it.filePath).takeIf { f -> f.exists() } }

    fun totalSizeBytes(): Long = _entries.value.sumOf { it.sizeBytes }

    /** 下载一首歌；已下载则直接返回本地文件 */
    suspend fun download(song: Song, client: SubsonicClient): Result<File> = withContext(Dispatchers.IO) {
        localFile(song.id)?.let { return@withContext Result.success(it) }
        if (_downloading.value.contains(song.id)) {
            return@withContext Result.failure(Exception(context.getString(R.string.error_already_downloading)))
        }
        _downloading.value = _downloading.value + song.id
        try {
            val target = fileFor(song.id)
            client.downloadToFile(song.id, target)
            val entry = DownloadEntry(
                song = song,
                filePath = target.absolutePath,
                sizeBytes = target.length(),
                downloadedAt = System.currentTimeMillis(),
            )
            _entries.value = _entries.value + entry
            saveMeta()
            Result.success(target)
        } catch (e: Exception) {
            fileFor(song.id).delete()
            Result.failure(e)
        } finally {
            _downloading.value = _downloading.value - song.id
        }
    }

    /** 删除一首已下载的歌 */
    fun delete(songId: String) {
        val entry = _entries.value.firstOrNull { it.song.id == songId } ?: return
        File(entry.filePath).delete()
        _entries.value = _entries.value.filterNot { it.song.id == songId }
        saveMeta()
    }

    /** 清空全部下载 */
    fun clearAll() {
        _entries.value.forEach { File(it.filePath).delete() }
        _entries.value = emptyList()
        saveMeta()
    }
}
